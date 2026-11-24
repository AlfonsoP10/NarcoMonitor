import 'dart:convert';

import 'package:http/http.dart' as http;

import '../models/evento.dart';
import 'auth_service.dart';

class SesionEventosInvalida implements Exception {}

class EventosService {
  Future<({List<Evento> eventos, int total})> listar(
    String token, {
    required int offset,
    String? estado,
    DateTime? desde,
    DateTime? hasta,
  }) async {
    final uri = Uri.parse('${AuthService.base}/api/eventos').replace(
      queryParameters: {
        'limite': '10',
        'offset': '$offset',
        'estado': ?estado,
        if (desde != null) 'desde': desde.toUtc().toIso8601String(),
        if (hasta != null) 'hasta': hasta.toUtc().toIso8601String(),
      },
    );
    final r = await http
        .get(uri, headers: {'Authorization': 'Bearer $token'})
        .timeout(const Duration(seconds: 15));
    if (r.statusCode == 401) {
      throw SesionEventosInvalida();
    }
    if (r.statusCode != 200) {
      throw Exception('HTTP ${r.statusCode}');
    }
    final j = jsonDecode(r.body) as Map<String, dynamic>;
    return (
      eventos: (j['eventos'] as List)
          .map((e) => Evento.fromJson(e as Map<String, dynamic>))
          .toList(),
      total: int.parse(j['total'].toString()),
    );
  }
}
