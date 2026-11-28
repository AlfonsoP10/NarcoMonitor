import 'dart:async';
import 'dart:convert';

import '../../services/auth_service.dart';

import 'package:flutter/material.dart';

import '../../widgets/brand_panel.dart';
import '../dashboard/dashboard_screen.dart';

class AuthScreen extends StatefulWidget {
  const AuthScreen({super.key});
  @override
  State<AuthScreen> createState() => _AuthScreenState();
}

class _AuthScreenState extends State<AuthScreen> {
  final _form = GlobalKey<FormState>();
  final _name = TextEditingController();
  final _email = TextEditingController();
  final _password = TextEditingController();
  final _confirm = TextEditingController();
  bool _register = false;
  bool _busy = false;
  String? _token;
  Map<String, dynamic>? _user;
  final _service = AuthService();
  Timer? _sessionTimer;
  bool _checking = false;
  bool _hidden = true;
  bool _confirmHidden = true;
  @override
  void dispose() {
    _sessionTimer?.cancel();
    _name.dispose();
    _email.dispose();
    _password.dispose();
    _confirm.dispose();
    super.dispose();
  }

  void _toggle() {
    _form.currentState?.reset();
    _name.clear();
    _password.clear();
    _confirm.clear();
    setState(() {
      _register = !_register;
      _hidden = true;
      _confirmHidden = true;
    });
  }

  Future<void> _submit() async {
    if (_busy || !_form.currentState!.validate()) return;
    setState(() => _busy = true);
    try {
      final data = await _service.request(
        _register ? 'register' : 'login',
        body: {
          if (_register) 'nombre': _name.text.trim(),
          'correo': _email.text.trim(),
          'password': _password.text,
        },
      );
      if (!mounted) {
        return;
      }
      if (_register) {
        _toggle();
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Cuenta creada. Ahora inicia sesión.')),
        );
      } else {
        final token = data['token'];
        if (token is! String || token.isEmpty) {
          throw const AuthFailure('Token inválido.');
        }
        final profile = await _service.request('me', token: token);
        if (!mounted) {
          return;
        }
        _password.clear();
        _confirm.clear();
        setState(() {
          _user = _validatedUser(profile);
          _token = token;
        });
        _sessionTimer?.cancel();
        _sessionTimer = Timer.periodic(
          const Duration(seconds: 30), (_) => unawaited(_refresh()),
        );
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(
              e is AuthFailure ? e.message : 'No se pudo conectar con la API.',
            ),
          ),
        );
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Map<String, dynamic> _validatedUser(Map<String, dynamic> profile) {
    final user = profile['usuario'];
    if (user is! Map<String, dynamic> ||
        user['id'] is! String || user['activo'] != true ||
        user['rol'] is! String) {
      throw const AuthFailure('Perfil inválido.');
    }
    return user;
  }

  void _clearSession() {
    _sessionTimer?.cancel();
    _sessionTimer = null;
    setState(() {
      _token = null;
      _user = null;
      _checking = false;
      _password.clear();
      _confirm.clear();
    });
  }

  void _logout() {
    final token = _token;
    if (token == null) return;
    _clearSession();
    unawaited(_revoke(token));
  }

  Future<void> _revoke(String token) async {
    try {
      await _service.request('logout', token: token, body: const {})
          .timeout(const Duration(seconds: 5));
    } catch (e) {
      if (e is AuthFailure && e.statusCode == 401) return;
      if (mounted && _token == null) {
        ScaffoldMessenger.of(context).showSnackBar(const SnackBar(
          content: Text('Sesión local cerrada. No se confirmó la revocación remota.'),
        ));
      }
    }
  }

  Future<void> _refresh() async {
    final token = _token;
    if (token == null || _busy || _checking) return;
    setState(() => _checking = true);
    try {
      final profile = await _service.request('me', token: token);
      if (mounted && _token == token) {
        final user = _validatedUser(profile);
        if (user['id'] != _user?['id']) {
          _clearSession();
          return;
        }
        setState(() => _user = user);
      }
    } catch (e) {
      if (mounted && _token == token) {
        if (e is AuthFailure && e.rejected) {
          _clearSession();
          ScaffoldMessenger.of(context).showSnackBar(const SnackBar(
            content: Text('Sesión no disponible. Inicia sesión nuevamente.'),
          ));
        } else {
          ScaffoldMessenger.of(context).showSnackBar(const SnackBar(
            content: Text('No se pudo verificar la sesión. Se reintentará.'),
          ));
        }
      }
    } finally {
      if (mounted && _token == token) setState(() => _checking = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final currentToken = _token;
    return _user != null
      ? DashboardScreen(
          user: _user!,
          token: _token!,
          onLogout: () {
            if (_token == currentToken) _logout();
          },
          onRefresh: _refresh,
          busy: _busy || _checking,
        )
      : Scaffold(
          body: SafeArea(
            child: LayoutBuilder(
              builder: (context, constraints) {
                final wide = constraints.maxWidth >= 900;
                final form = Center(
                  child: SingleChildScrollView(
                    padding: const EdgeInsets.all(24),
                    child: ConstrainedBox(
                      constraints: const BoxConstraints(maxWidth: 460),
                      child: Card(
                        child: Padding(
                          padding: const EdgeInsets.all(28),
                          child: Form(
                            key: _form,
                            child: Column(
                              mainAxisSize: MainAxisSize.min,
                              crossAxisAlignment: CrossAxisAlignment.stretch,
                              children: [
                                if (!wide) ...[
                                  const Icon(
                                    Icons.remove_red_eye_outlined,
                                    size: 42,
                                  ),
                                  const Text(
                                    'NarcoAlert IoT',
                                    textAlign: TextAlign.center,
                                  ),
                                  const SizedBox(height: 20),
                                ],
                                Text(
                                  _register ? 'Crear cuenta' : 'Bienvenido',
                                  style: Theme.of(context)
                                      .textTheme
                                      .headlineMedium
                                      ?.copyWith(fontWeight: FontWeight.bold),
                                ),
                                const SizedBox(height: 8),
                                Text(
                                  _register
                                      ? 'Completa tus datos para registrarte.'
                                      : 'Inicia sesión para acceder a tu cuenta.',
                                ),
                                const SizedBox(height: 24),
                                if (_register) ...[
                                  TextFormField(
                                    enabled: !_busy,
                                    controller: _name,
                                    decoration: const InputDecoration(
                                      labelText: 'Nombre',
                                      prefixIcon: Icon(Icons.person_outline),
                                    ),
                                    validator: (v) => (v ?? '').trim().isEmpty
                                        ? 'Ingresa tu nombre'
                                        : null,
                                  ),
                                  const SizedBox(height: 16),
                                ],
                                TextFormField(
                                  enabled: !_busy,
                                  controller: _email,
                                  keyboardType: TextInputType.emailAddress,
                                  decoration: const InputDecoration(
                                    labelText: 'Correo electrónico',
                                    prefixIcon: Icon(Icons.email_outlined),
                                  ),
                                  validator: (v) =>
                                      RegExp(r'^[^\s@]+@[^\s@]+\.[^\s@]+$')
                                          .hasMatch((v ?? '').trim())
                                      ? null
                                      : 'Ingresa un correo válido',
                                ),
                                const SizedBox(height: 16),
                                TextFormField(
                                  enabled: !_busy,
                                  controller: _password,
                                  obscureText: _hidden,
                                  decoration: InputDecoration(
                                    labelText: 'Contraseña',
                                    prefixIcon: const Icon(Icons.lock_outline),
                                    suffixIcon: IconButton(
                                      tooltip: _hidden
                                          ? 'Mostrar contraseña'
                                          : 'Ocultar contraseña',
                                      onPressed: () =>
                                          setState(() => _hidden = !_hidden),
                                      icon: Icon(
                                        _hidden
                                            ? Icons.visibility_outlined
                                            : Icons.visibility_off_outlined,
                                      ),
                                    ),
                                  ),
                                  validator: (v) => (v ?? '').isEmpty
                                      ? 'Ingresa tu contraseña'
                                      : v!.length < 12 ||
                                            utf8.encode(v).length > 72
                                      ? 'Utiliza de 12 caracteres a 72 bytes'
                                      : null,
                                ),
                                if (_register) ...[
                                  const SizedBox(height: 16),
                                  TextFormField(
                                    enabled: !_busy,
                                    controller: _confirm,
                                    obscureText: _confirmHidden,
                                    decoration: InputDecoration(
                                      labelText: 'Confirmar contraseña',
                                      suffixIcon: IconButton(
                                        tooltip: _confirmHidden
                                            ? 'Mostrar contraseña'
                                            : 'Ocultar contraseña',
                                        onPressed: () => setState(
                                          () =>
                                              _confirmHidden = !_confirmHidden,
                                        ),
                                        icon: Icon(
                                          _confirmHidden
                                              ? Icons.visibility_outlined
                                              : Icons.visibility_off_outlined,
                                        ),
                                      ),
                                    ),
                                    validator: (v) => v != _password.text
                                        ? 'Las contraseñas no coinciden'
                                        : null,
                                  ),
                                ],
                                const SizedBox(height: 24),
                                FilledButton(
                                  onPressed: _busy ? null : _submit,
                                  child: Text(
                                    _busy
                                        ? 'Procesando...'
                                        : _register
                                        ? 'Registrarme'
                                        : 'Iniciar sesión',
                                  ),
                                ),
                                const SizedBox(height: 12),
                                TextButton(
                                  onPressed: _busy ? null : _toggle,
                                  child: Text(
                                    _register
                                        ? 'Ya tengo cuenta · Iniciar sesión'
                                        : '¿No tienes cuenta? Crear cuenta',
                                  ),
                                ),
                                const SizedBox(height: 8),
                                const Text(
                                  'Acceso a NarcoAlert IoT',
                                  textAlign: TextAlign.center,
                                ),
                              ],
                            ),
                          ),
                        ),
                      ),
                    ),
                  ),
                );
                return wide
                    ? Row(
                        children: [
                          const Expanded(child: BrandPanel()),
                          Expanded(child: form),
                        ],
                      )
                    : form;
              },
            ),
          ),
        );
  }
}
