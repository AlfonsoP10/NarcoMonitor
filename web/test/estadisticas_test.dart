import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:narcomonitor_web/models/estadisticas.dart';
import 'package:narcomonitor_web/services/estadisticas_service.dart';

Map<String, dynamic> datos({bool vacio = false}) => {
  'resumen': {
    'total': vacio ? 0 : 2,
    'finalizados': vacio ? 0 : 2,
    'en_curso': 0,
    'interrumpidos': 0,
    'duracion_total_ms': vacio ? 0 : '7700',
    'duracion_promedio_ms': vacio ? null : 3850,
    'duracion_minima_ms': vacio ? null : 3200,
    'duracion_maxima_ms': vacio ? null : 4500,
    'ear_minimo_global': vacio ? null : 0.075,
    'ear_minimo_promedio': vacio ? null : 0.0785,
    'con_alarma': vacio ? 0 : 2,
    'porcentaje_con_alarma': vacio ? 0 : 100,
  },
  'serie': vacio
      ? []
      : [
          for (final n in [0, 1])
            {
              'id': 'evento-$n',
              'fecha_inicio': n == 0
                  ? '2026-11-23T12:00:00Z'
                  : '2026-11-23T13:00:00Z',
              'duracion_ms': n == 0 ? 3200 : 4500,
              'ear_minimo': n == 0 ? 0.082 : 0.075,
              'umbral_ear': 0.2,
              'estado': 'FINALIZADO',
              'alarma_activada': true,
            },
        ],
  'limite_serie': 100,
  'serie_truncada': false,
  'filtros': {'desde': null, 'hasta': null, 'estado': null},
};

void main() {
  test('Interpreta resumen y serie', () {
    final e = Estadisticas.fromJson(datos());
    expect(e.resumen.total, 2);
    expect(e.resumen.duracionTotalMs, 7700);
    expect(e.resumen.duracionPromedioMs, 3850);
    expect(e.resumen.earMinimoGlobal, closeTo(0.075, 0.00001));
    expect(e.serie.length, 2);
    expect(e.serie.last.duracionMs, 4500);
    expect(e.serie.first.inicio.toUtc(), DateTime.utc(2026, 11, 23, 12));
  });

  test('Conserva valores nulos sin registros', () {
    final e = Estadisticas.fromJson(datos(vacio: true));
    expect(e.resumen.total, 0);
    expect(e.resumen.duracionPromedioMs, isNull);
    expect(e.resumen.earMinimoGlobal, isNull);
    expect(e.serie, isEmpty);
  });

  test('Conserva indicador de serie truncada', () {
    final j = datos()..['serie_truncada'] = true;
    expect(Estadisticas.fromJson(j).serieTruncada, isTrue);
  });

  test('GET autenticado con filtros UTC', () async {
    final client = MockClient((r) async {
      expect(r.method, 'GET');
      expect(r.url.path, '/api/estadisticas');
      expect(r.headers['authorization'], 'Bearer token-prueba');
      expect(r.url.queryParameters['estado'], 'FINALIZADO');
      expect(r.url.queryParameters['desde'], '2026-11-23T00:00:00.000Z');
      expect(r.url.queryParameters.containsKey('hasta'), isFalse);
      return http.Response(jsonEncode(datos()), 200);
    });
    addTearDown(client.close);
    final e = await EstadisticasService(client: client).consultar(
      'token-prueba',
      filtros: FiltrosEstadisticas(
        estado: 'FINALIZADO',
        desde: DateTime.utc(2026, 11, 23),
      ),
    );
    expect(e.resumen.total, 2);
  });

  test('HTTP 401 indica sesion invalida', () async {
    final client = MockClient((_) async => http.Response('{}', 401));
    addTearDown(client.close);
    await expectLater(
      EstadisticasService(client: client).consultar('token'),
      throwsA(isA<SesionEstadisticasInvalida>()),
    );
  });

  test('HTTP 500 no se interpreta como historial vacio', () async {
    final client = MockClient((_) async => http.Response('{}', 500));
    addTearDown(client.close);
    await expectLater(
      EstadisticasService(client: client).consultar('token'),
      throwsA(isA<Exception>()),
    );
  });
}
