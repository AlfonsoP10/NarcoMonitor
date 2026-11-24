import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;

import '../../services/auth_service.dart';

class UsersScreen extends StatefulWidget {
  const UsersScreen({
    super.key,
    required this.token,
    required this.onUnauthorized,
  });
  final String token;
  final VoidCallback onUnauthorized;
  @override
  State<UsersScreen> createState() => _UsersScreenState();
}

class _UsersScreenState extends State<UsersScreen> {
  List<Map<String, dynamic>> users = [];
  bool busy = true;
  String? error;
  Map<String, String> get headers => {
    'Authorization': 'Bearer ${widget.token}',
    'Content-Type': 'application/json',
  };
  @override
  void initState() {
    super.initState();
    load();
  }

  Future<void> load() async {
    if (!mounted) {
      return;
    }
    setState(() {
      busy = true;
      error = null;
    });
    try {
      final response = await http
          .get(
            Uri.parse('${AuthService.base}/api/admin/usuarios'),
            headers: headers,
          )
          .timeout(const Duration(seconds: 15));
      if (!mounted) {
        return;
      }
      if (response.statusCode == 401) {
        widget.onUnauthorized();
        return;
      }
      if (response.statusCode != 200) {
        throw Exception();
      }
      final data = jsonDecode(response.body) as Map<String, dynamic>;
      setState(
        () => users = (data['usuarios'] as List).cast<Map<String, dynamic>>(),
      );
    } catch (_) {
      if (mounted) {
        setState(() => error = 'No se pudo consultar la lista de usuarios.');
      }
    } finally {
      if (mounted) {
        setState(() => busy = false);
      }
    }
  }

  Future<void> change(Map<String, dynamic> user) async {
    final active = user['activo'] != true;
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(active ? 'Activar cuenta' : 'Desactivar cuenta'),
        content: Text('¿Confirmas el cambio para ${user['correo']}?'),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: const Text('Cancelar'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: const Text('Confirmar'),
          ),
        ],
      ),
    );
    if (!mounted || yes != true) {
      return;
    }
    setState(() {
      busy = true;
      error = null;
    });
    try {
      final response = await http
          .patch(
            Uri.parse(
              '${AuthService.base}/api/admin/usuarios/${user['id']}/estado',
            ),
            headers: headers,
            body: jsonEncode({'activo': active}),
          )
          .timeout(const Duration(seconds: 15));
      if (!mounted) {
        return;
      }
      if (response.statusCode == 401) {
        widget.onUnauthorized();
        return;
      }
      if (response.statusCode != 200) {
        throw Exception();
      }
      await load();
    } catch (_) {
      if (mounted) {
        setState(
          () => error = 'No se pudo confirmar el cambio. Actualiza la lista.',
        );
      }
    } finally {
      if (mounted) {
        setState(() => busy = false);
      }
    }
  }

  @override
  Widget build(BuildContext context) => ListView(
    padding: const EdgeInsets.all(24),
    children: [
      Text(
        'Gestión de cuentas',
        style: Theme.of(context).textTheme.headlineSmall,
      ),
      const SizedBox(height: 12),
      Text(
        'Usuarios cargados: ${users.length} · Activos: ${users.where((u) => u['activo'] == true).length} · Inactivos: ${users.where((u) => u['activo'] == false).length}',
      ),
      const Text('La API devuelve hasta 100 cuentas.'),
      Align(
        alignment: Alignment.centerLeft,
        child: TextButton.icon(
          onPressed: busy ? null : load,
          icon: const Icon(Icons.refresh),
          label: const Text('Actualizar'),
        ),
      ),
      if (busy) const LinearProgressIndicator(),
      if (error != null)
        Text(
          error!,
          style: TextStyle(color: Theme.of(context).colorScheme.error),
        ),
      if (!busy && error == null && users.isEmpty)
        const Text('No hay usuarios disponibles.'),
      for (final user in users)
        Card(
          child: Padding(
            padding: const EdgeInsets.all(12),
            child: Wrap(
              spacing: 16,
              runSpacing: 8,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                SizedBox(
                  width: 240,
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        '${user['nombre']}',
                        style: const TextStyle(fontWeight: FontWeight.bold),
                      ),
                      Text('${user['correo']}'),
                    ],
                  ),
                ),
                Text('${user['rol']}'),
                Text(user['activo'] == true ? 'Activo' : 'Inactivo'),
                if (user['rol'] == 'USUARIO')
                  OutlinedButton(
                    onPressed: busy ? null : () => change(user),
                    child: Text(
                      user['activo'] == true ? 'Desactivar' : 'Activar',
                    ),
                  )
                else
                  const Text('Protegido'),
              ],
            ),
          ),
        ),
    ],
  );
}
