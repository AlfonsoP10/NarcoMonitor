import '../utils/zona_horaria.dart';

class ResumenEstadisticas {
  ResumenEstadisticas.fromJson(Map<String, dynamic> j)
    : total = int.parse(j['total'].toString()),
      finalizados = int.parse(j['finalizados'].toString()),
      enCurso = int.parse(j['en_curso'].toString()),
      interrumpidos = int.parse(j['interrumpidos'].toString()),
      duracionTotalMs = num.parse(j['duracion_total_ms'].toString()),
      duracionPromedioMs = _numero(j['duracion_promedio_ms']),
      duracionMinimaMs = _numero(j['duracion_minima_ms']),
      duracionMaximaMs = _numero(j['duracion_maxima_ms']),
      earMinimoGlobal = _numero(j['ear_minimo_global']),
      earMinimoPromedio = _numero(j['ear_minimo_promedio']),
      conAlarma = int.parse(j['con_alarma'].toString()),
      porcentajeConAlarma = num.parse(j['porcentaje_con_alarma'].toString());

  final int total, finalizados, enCurso, interrumpidos, conAlarma;
  final num duracionTotalMs, porcentajeConAlarma;
  final num? duracionPromedioMs, duracionMinimaMs, duracionMaximaMs;
  final num? earMinimoGlobal, earMinimoPromedio;

  static num? _numero(Object? v) => v == null ? null : num.parse(v.toString());
}

class PuntoEstadistico {
  PuntoEstadistico.fromJson(Map<String, dynamic> j)
    : id = j['id'] as String,
      inicio = ZonaHoraria.desdeIso(j['fecha_inicio'] as String),
      duracionMs = num.parse(j['duracion_ms'].toString()),
      earMinimo = num.parse(j['ear_minimo'].toString()),
      umbralEar = num.parse(j['umbral_ear'].toString()),
      estado = j['estado'] as String,
      alarmaActivada = j['alarma_activada'] as bool;

  final String id, estado;
  final DateTime inicio;
  final num duracionMs, earMinimo, umbralEar;
  final bool alarmaActivada;
}

class FiltrosEstadisticas {
  const FiltrosEstadisticas({this.desde, this.hasta, this.estado});
  factory FiltrosEstadisticas.fromJson(Map<String, dynamic> j) =>
      FiltrosEstadisticas(
        desde: j['desde'] == null ? null : DateTime.parse(j['desde'] as String),
        hasta: j['hasta'] == null ? null : DateTime.parse(j['hasta'] as String),
        estado: j['estado'] as String?,
      );
  final DateTime? desde, hasta;
  final String? estado;
}

class Estadisticas {
  Estadisticas.fromJson(Map<String, dynamic> j)
    : resumen = ResumenEstadisticas.fromJson(
        j['resumen'] as Map<String, dynamic>,
      ),
      serie = List.unmodifiable(
        (j['serie'] as List).map(
          (e) => PuntoEstadistico.fromJson(e as Map<String, dynamic>),
        ),
      ),
      limiteSerie = int.parse(j['limite_serie'].toString()),
      serieTruncada = j['serie_truncada'] as bool,
      filtros = FiltrosEstadisticas.fromJson(
        j['filtros'] as Map<String, dynamic>,
      );

  final ResumenEstadisticas resumen;
  final List<PuntoEstadistico> serie;
  final int limiteSerie;
  final bool serieTruncada;
  final FiltrosEstadisticas filtros;
}
