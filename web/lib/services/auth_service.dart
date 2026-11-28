import 'dart:convert';

import 'package:http/http.dart' as http;

class AuthFailure implements Exception {
  final String message;
  final int? statusCode;
  const AuthFailure(this.message, {this.statusCode});
  bool get rejected => statusCode == 401 || statusCode == 403;
}

class AuthService {
  static String get base {
    final origin = Uri.base;
    return origin.scheme == 'http' || origin.scheme == 'https'
        ? origin.origin
        : '';
  }
  Future<Map<String, dynamic>> request(
    String path, {
    Map<String, String>? body,
    String? token,
  }) async {
    final uri = Uri.parse('$base/api/auth/$path');
    final headers = <String, String>{
      if (body != null) 'Content-Type': 'application/json',
      if (token != null) 'Authorization': 'Bearer $token',
    };
    final response =
        await (body == null
                ? http.get(uri, headers: headers)
                : http.post(uri, headers: headers, body: jsonEncode(body)))
            .timeout(const Duration(seconds: 15));
    Map<String, dynamic>? data;
    try {
      final decoded = jsonDecode(response.body);
      if (decoded is Map<String, dynamic>) data = decoded;
    } on FormatException {
      // HTTP status remains authoritative even for non-JSON errors.
    }
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw AuthFailure(switch (data?['error']) {
        'CORREO_REGISTRADO' => 'Este correo ya está registrado.',
        'CREDENCIALES_INVALIDAS' =>
          'Credenciales incorrectas o cuenta no disponible.',
        'DATOS_INVALIDOS' => 'Revisa los datos ingresados.',
        'DEMASIADOS_INTENTOS' => 'Demasiados intentos. Intenta más tarde.',
        'TOKEN_INVALIDO' || 'CUENTA_NO_DISPONIBLE' =>
          'Sesión no disponible. Inicia sesión nuevamente.',
        _ => 'No se pudo completar la solicitud.',
      }, statusCode: response.statusCode);
    }
    if (data == null) {
      throw const AuthFailure('Respuesta inválida del servidor.');
    }
    return data;
  }
}
