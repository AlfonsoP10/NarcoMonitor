import { auth } from './auth.js';
import { pool } from './db.js';

const estados = ['EN_CURSO', 'FINALIZADO', 'INTERRUMPIDO'];
const fecha = x => typeof x === 'string' &&
  /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,3})?(Z|[+-]\d{2}:\d{2})$/.test(x) &&
  Number.isFinite(Date.parse(x));

export function installEstadisticas(app) {
  app.get('/api/estadisticas', auth, async (req, res) => {
    const { desde, hasta, estado } = req.query;
    if (Object.keys(req.query).some(k => !['desde', 'hasta', 'estado'].includes(k)) ||
        (desde !== undefined && !fecha(desde)) ||
        (hasta !== undefined && !fecha(hasta)) ||
        (desde && hasta && Date.parse(desde) >= Date.parse(hasta)) ||
        (estado !== undefined && !estados.includes(estado))) {
      return res.status(400).json({ error: 'DATOS_INVALIDOS' });
    }
    const p = [req.usuario.id];
    const w = ['usuario_id = $1'];
    if (desde) { p.push(desde); w.push(`fecha_inicio >= $${p.length}`); }
    if (hasta) { p.push(hasta); w.push(`fecha_inicio < $${p.length}`); }
    if (estado) { p.push(estado); w.push(`estado = $${p.length}`); }
    const where = w.join(' AND ');
    // A single SQL statement gives both aggregates and chart samples the same snapshot.
    const { rows: [r] } = await pool.query(`
      WITH filtrados AS (
        SELECT id, fecha_inicio, duracion_ms, ear_minimo, umbral_ear, estado, alarma_activada
        FROM public.eventos WHERE ${where}
      ), recientes AS (
        SELECT * FROM filtrados ORDER BY fecha_inicio DESC, id DESC LIMIT 100
      )
      SELECT
        count(*)::int AS total,
        count(*) FILTER (WHERE estado = 'FINALIZADO')::int AS finalizados,
        count(*) FILTER (WHERE estado = 'EN_CURSO')::int AS en_curso,
        count(*) FILTER (WHERE estado = 'INTERRUMPIDO')::int AS interrumpidos,
        COALESCE(sum(duracion_ms), 0)::float8 AS duracion_total_ms,
        avg(duracion_ms)::float8 AS duracion_promedio_ms,
        min(duracion_ms)::float8 AS duracion_minima_ms,
        max(duracion_ms)::float8 AS duracion_maxima_ms,
        min(ear_minimo)::float8 AS ear_minimo_global,
        avg(ear_minimo)::float8 AS ear_minimo_promedio,
        count(*) FILTER (WHERE alarma_activada)::int AS con_alarma,
        COALESCE((SELECT jsonb_agg(to_jsonb(a) ORDER BY a.fecha_inicio, a.id)
          FROM recientes a), '[]'::jsonb) AS serie
      FROM filtrados`, p);
    const { serie, ...resumen } = r;
    resumen.porcentaje_con_alarma = r.total ? r.con_alarma * 100 / r.total : 0;
    res.set('Cache-Control', 'no-store');
    res.json({
      resumen,
      serie,
      limite_serie: 100,
      serie_truncada: r.total > serie.length,
      filtros: { desde: desde ?? null, hasta: hasta ?? null, estado: estado ?? null }
    });
  });
}
