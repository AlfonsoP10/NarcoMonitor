import '../utils/zona_horaria.dart';

class Evento {
  Evento.fromJson(Map<String, dynamic> j)
    : id = j['id'] as String,
      inicio = ZonaHoraria.desdeIso(j['fecha_inicio'] as String),
      fin = j['fecha_fin'] == null
          ? null
          : ZonaHoraria.desdeIso(j['fecha_fin'] as String),
      duracion = num.parse(j['duracion_ms'].toString()),
      ear = num.parse(j['ear_minimo'].toString()),
      umbral = num.parse(j['umbral_ear'].toString()),
      alarma = j['alarma_activada'] as bool,
      estado = j['estado'] as String,
      motivo = j['motivo_finalizacion'] as String?;
  final String id, estado;
  final String? motivo;
  final DateTime inicio;
  final DateTime? fin;
  final num duracion, ear, umbral;
  final bool alarma;
}
