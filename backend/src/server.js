import express from 'express';
import helmet from 'helmet';
import { rateLimit } from 'express-rate-limit';
import { installAuth } from './auth.js';
import { installEventos } from './eventos.js';
import { installEstadisticas } from './estadisticas.js';
import { installIoT } from './iot.js';
import { installTelemetria } from './telemetria.js';
import { pool } from './db.js';
const app = express();
app.disable('x-powered-by');
app.set('trust proxy', false);
app.use(helmet());
app.use('/api', (_, res, next) => {
  res.set('Cache-Control', 'no-store');
  res.set('Pragma', 'no-cache');
  next();
});
app.use((req, res, next) => {
  const origin = req.get('Origin');
  const allowed = ['http://localhost:8080', 'http://127.0.0.1:8080', ...(process.env.WEB_ORIGINS || '').split(',').map(x => x.trim()).filter(Boolean)];
  res.vary('Origin');
  if (allowed.includes(origin)) {
    res.set('Access-Control-Allow-Origin', origin);
    res.set('Access-Control-Allow-Methods', 'GET, POST, PATCH, OPTIONS');
    res.set('Access-Control-Allow-Headers', 'Content-Type, Authorization');
    if (req.method === 'OPTIONS') return res.sendStatus(204);
  }
  if (origin && !allowed.includes(origin)) return res.status(403).json({ error: 'ORIGEN_NO_PERMITIDO' });
  next();
});
app.use('/api', rateLimit({ windowMs: 60_000, limit: 600, standardHeaders: true, legacyHeaders: false, message: { error: 'DEMASIADOS_INTENTOS' } }));
app.use(express.json({ limit: '16kb' }));
app.get('/api/health', (_, res) => res.json({ servicio: 'NarcoMonitor', version: '0.6.3.1', estado: 'OK' }));
app.get('/api/health/db', async (_, res) => {
  try {
    const { rows } = await pool.query('SELECT count(*)::int AS roles FROM public.roles');
    res.json({ estado: 'OK', baseDatos: 'CONECTADA', roles: rows[0].roles });
  } catch (err) {
    console.error('ComprobaciÃ³n de BD:', err.code || 'DB_ERROR');
    res.status(503).json({ estado: 'ERROR', baseDatos: 'NO_DISPONIBLE' });
  }
});
installAuth(app);
installEventos(app);
installEstadisticas(app);
installIoT(app);
installTelemetria(app);
app.use((_, res) => res.status(404).json({ error: 'RUTA_NO_ENCONTRADA' }));
app.use((err, req, res, next) => {
  if (res.headersSent) return next(err);
  const status = [400, 413, 415].includes(err.status) ? err.status : 500;
  if (status === 500) console.error('API_ERROR_INTERNO');
  res.status(status).json({ error: status === 500 ? 'ERROR_INTERNO' : 'SOLICITUD_INVALIDA' });
});
const server = app.listen(Number(process.env.PORT || 3000), '0.0.0.0', () => console.log('NarcoMonitor API lista'));
for (const signal of ['SIGTERM', 'SIGINT']) process.once(signal, () => server.close(async () => { await pool.end(); process.exit(0); }));
