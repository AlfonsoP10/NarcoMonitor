import 'dart:convert';

import 'package:http/http.dart' as http;

class AuthFailure implements Exception {
  final String message;
  const AuthFailure(this.message);
}

class AuthService {
  static const base = String.fromEnvironment(
    'API_URL',
    defaultValue: 'http://localhost:3000',
  );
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
    final data = jsonDecode(response.body) as Map<String, dynamic>;
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw AuthFailure(switch (data['error']) {
        'CORREO_REGISTRADO' => 'Este correo ya está registrado.',
        'CREDENCIALES_INVALIDAS' =>
          'Credenciales incorrectas o cuenta no disponible.',
        'DATOS_INVALIDOS' => 'Revisa los datos ingresados.',
        'DEMASIADOS_INTENTOS' => 'Demasiados intentos. Intenta más tarde.',
        'TOKEN_INVALIDO' || 'CUENTA_NO_DISPONIBLE' =>
          'Sesión no disponible. Inicia sesión nuevamente.',
        _ => 'No se pudo completar la solicitud.',
      });
    }
    return data;
  }
}
