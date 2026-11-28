import 'dart:convert';

import 'package:http/http.dart' as http;

import '../models/estadisticas.dart';
import 'auth_service.dart';

class SesionEstadisticasInvalida implements Exception {}

class EstadisticasService {
  EstadisticasService({this._client});
  final http.Client? _client;

  Future<Estadisticas> consultar(
    String token, {
    FiltrosEstadisticas filtros = const FiltrosEstadisticas(),
  }) async {
    final uri = Uri.parse('${AuthService.base}/api/estadisticas').replace(
      queryParameters: {
        'estado': ?filtros.estado,
        'desde': ?filtros.desde?.toUtc().toIso8601String(),
        'hasta': ?filtros.hasta?.toUtc().toIso8601String(),
      },
    );
    final headers = {'Authorization': 'Bearer $token'};
    final response =
        await (_client?.get(uri, headers: headers) ??
                http.get(uri, headers: headers))
            .timeout(const Duration(seconds: 15));
    if (response.statusCode == 401) {
      throw SesionEstadisticasInvalida();
    }
    if (response.statusCode != 200) {
      throw Exception('HTTP ${response.statusCode}');
    }
    return Estadisticas.fromJson(
      jsonDecode(response.body) as Map<String, dynamic>,
    );
  }
}
