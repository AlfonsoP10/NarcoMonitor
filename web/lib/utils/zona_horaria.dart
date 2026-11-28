
import 'package:timezone/data/latest.dart' as tzdata;
import 'package:timezone/timezone.dart' as tz;

class ZonaHoraria {
  ZonaHoraria._();

  static const String identificador = 'America/Mexico_City';

  static bool _inicializada = false;

  static late tz.Location _ubicacion;

  static void inicializar() {
    if (_inicializada) {
      return;
    }

    tzdata.initializeTimeZones();

    _ubicacion = tz.getLocation(identificador);

    _inicializada = true;
  }

  static tz.Location get ubicacion {
    inicializar();
    return _ubicacion;
  }

  /// Convierte un instante a la zona horaria de México.
  static tz.TZDateTime convertir(DateTime fecha) {
    return tz.TZDateTime.from(
      fecha,
      ubicacion,
    );
  }

  /// Interpreta una fecha ISO 8601 recibida del servidor.
  static tz.TZDateTime desdeIso(String fecha) {
    return convertir(DateTime.parse(fecha));
  }

  /// Obtiene la fecha y hora actual de México.
  static tz.TZDateTime ahora() {
    return tz.TZDateTime.now(ubicacion);
  }

  /// Inicio del día seleccionado, expresado en UTC.
  static DateTime inicioDiaUtc(DateTime fecha) {
    return tz.TZDateTime(
      ubicacion,
      fecha.year,
      fecha.month,
      fecha.day,
    ).toUtc();
  }

  /// Inicio del día siguiente, expresado en UTC.
  /// Se utiliza como límite exclusivo de los filtros.
  static DateTime finDiaExclusivoUtc(DateTime fecha) {
    return tz.TZDateTime(
      ubicacion,
      fecha.year,
      fecha.month,
      fecha.day + 1,
    ).toUtc();
  }

  /// Convierte una fecha a una cadena ISO 8601 en UTC.
  static String aIsoUtc(DateTime fecha) {
    return fecha.toUtc().toIso8601String();
  }
}
