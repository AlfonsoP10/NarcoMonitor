import 'dart:async';
import 'dart:convert';

import '../../services/auth_service.dart';

import 'package:flutter/material.dart';

import '../../widgets/brand_panel.dart';
import '../../core/theme/theme_preferences.dart';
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
                final wide = constraints.maxWidth >= 960;
                final form = Center(
                  child: SingleChildScrollView(
                    padding: const EdgeInsets.all(24),
                    child: ConstrainedBox(
                      constraints: const BoxConstraints(maxWidth: 760),
                      child: Card(
                        elevation: 8,
                        shadowColor: const Color(0x33102B39),
                        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(28), side: BorderSide(color: Theme.of(context).dividerColor)),
                        child: Padding(
                          padding: EdgeInsets.all(wide ? 48 : 24),
                          child: Theme(
                            data: Theme.of(context).copyWith(inputDecorationTheme: Theme.of(context).inputDecorationTheme.copyWith(contentPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 24))),
                            child: Form(
                            key: _form,
                            child: Column(
                              mainAxisSize: MainAxisSize.min,
                              crossAxisAlignment: CrossAxisAlignment.stretch,
                              children: [
                                if (!wide) const BrandIdentity(compact: true),
                                Row(mainAxisAlignment: MainAxisAlignment.end, children: [
                                  IconButton(tooltip: 'Cambiar tema', onPressed: () => setThemePreference(Theme.of(context).brightness != Brightness.dark), icon: Icon(Theme.of(context).brightness == Brightness.dark ? Icons.light_mode_outlined : Icons.dark_mode_outlined)),
                                ]),
                                Container(
                                  padding: const EdgeInsets.only(left: 16),
                                  decoration: BoxDecoration(border: Border(left: BorderSide(color: Theme.of(context).colorScheme.primary, width: 4))),
                                  child: Text.rich(TextSpan(text: _register ? 'Crear cuenta' : 'Bienvenido a ', children: [if (!_register) TextSpan(text: 'NarcoAlert', style: TextStyle(color: Theme.of(context).colorScheme.primary))]), style: Theme.of(context).textTheme.headlineMedium?.copyWith(fontSize: wide ? 42 : 28)),
                                ),
                                const SizedBox(height: 12),
                                Text(_register ? 'Completa tus datos para registrarte.' : 'Accede a tu cuenta para consultar el monitoreo, actividad y alertas registradas.', style: Theme.of(context).textTheme.bodyLarge),
                                const SizedBox(height: 32),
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
                                  const SizedBox(height: 22),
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
                                const SizedBox(height: 22),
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
                                  const SizedBox(height: 22),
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
                                const SizedBox(height: 32),
                                DecoratedBox(
                                  decoration: BoxDecoration(gradient: LinearGradient(colors: _busy ? [Colors.grey, Colors.grey] : const [Color(0xFF087F78), Color(0xFF005B59)]), borderRadius: BorderRadius.circular(16)),
                                  child: FilledButton(
                                  style: FilledButton.styleFrom(backgroundColor: Colors.transparent, foregroundColor: Colors.white, disabledBackgroundColor: Colors.transparent, disabledForegroundColor: Colors.white70, minimumSize: const Size(0, 72), textStyle: const TextStyle(fontFamily: 'Montserrat', fontSize: 20, fontWeight: FontWeight.w700), shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16))),
                                  onPressed: _busy ? null : _submit,
                                  child: Row(mainAxisAlignment: MainAxisAlignment.center, children: [
                                    if (_busy) const SizedBox(width: 20, height: 20, child: CircularProgressIndicator(strokeWidth: 2)) else const Icon(Icons.login),
                                    const SizedBox(width: 12),
                                    Flexible(child: Text(
                                    _busy
                                        ? 'Procesando...'
                                        : _register
                                        ? 'Registrarme'
                                        : 'Iniciar sesión',
                                  )),]),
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
                                const Divider(),
                                const SizedBox(height: 12),
                                const Icon(Icons.shield_outlined),
                                const Text('Acceso con cuenta autorizada', textAlign: TextAlign.center),
                                const SizedBox(height: 8),
                                const Text('Prototipo universitario. No es un sistema de diagnóstico médico.', textAlign: TextAlign.center),
                              ],
                            ),
                          ),
                          ),
                        ),
                      ),
                    ),
                  ),
                );
                return wide
                    ? Stack(children: [
                        Row(children: [
                          const Expanded(child: BrandPanel()),
                          Expanded(child: DecoratedBox(decoration: BoxDecoration(gradient: LinearGradient(begin: Alignment.topRight, end: Alignment.bottomLeft, colors: [Theme.of(context).colorScheme.primary.withValues(alpha: .09), Theme.of(context).scaffoldBackgroundColor, Theme.of(context).scaffoldBackgroundColor])), child: form)),
                        ]),
                        Positioned(left: constraints.maxWidth / 2 - 70, top: 0, bottom: 0, width: 140,
                          child: IgnorePointer(child: DecoratedBox(decoration: BoxDecoration(gradient: LinearGradient(colors: [
                            const Color(0xFF103D49).withValues(alpha: 0),
                            Theme.of(context).scaffoldBackgroundColor,
                            Theme.of(context).scaffoldBackgroundColor.withValues(alpha: 0),
                          ], stops: const [0, .5, 1]))))),
                      ])
                    : form;
              },
            ),
          ),
        );
  }
}
