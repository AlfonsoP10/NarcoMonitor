import 'package:flutter/material.dart';

import '../admin/users_screen.dart';
import '../history/history_screen.dart';

class DashboardScreen extends StatefulWidget {
  const DashboardScreen({
    super.key,
    required this.user,
    required this.token,
    required this.onLogout,
    required this.onRefresh,
    required this.busy,
  });
  final Map<String, dynamic> user;
  final String token;
  final VoidCallback onLogout;
  final Future<void> Function() onRefresh;
  final bool busy;
  @override
  State<DashboardScreen> createState() => _DashboardScreenState();
}

class _DashboardScreenState extends State<DashboardScreen> {
  String page = 'Inicio';
  @override
  Widget build(BuildContext context) {
    final admin = widget.user['rol'] == 'ADMIN';
    final pages = [
      'Inicio',
      'Historial de eventos',
      'Estadísticas',
      'Mi perfil',
      if (admin) 'Gestión de usuarios',
    ];
    final selected = pages.contains(page) ? page : 'Inicio';
    Widget menu(bool drawer) => Container(
      color: const Color(0xff0f243e),
      width: 245,
      child: SafeArea(
        child: Column(
          children: [
            const Padding(
              padding: EdgeInsets.all(24),
              child: Text(
                'NarcoMonitor',
                style: TextStyle(
                  color: Colors.white,
                  fontSize: 22,
                  fontWeight: FontWeight.bold,
                ),
              ),
            ),
            Expanded(
              child: ListView(
                children: [
                  for (final item in pages)
                    ListTile(
                      selected: selected == item,
                      selectedTileColor: const Color(0xff08776e),
                      selectedColor: Colors.white,
                      textColor: Colors.white,
                      iconColor: Colors.white,
                      leading: Icon(switch (item) {
                        'Inicio' => Icons.dashboard_outlined,
                        'Mi perfil' => Icons.person_outline,
                        'Gestión de usuarios' => Icons.manage_accounts_outlined,
                        'Estadísticas' => Icons.bar_chart,
                        _ => Icons.history,
                      }),
                      title: Text(item),
                      onTap: () {
                        setState(() => page = item);
                        if (drawer) {
                          Navigator.pop(context);
                        }
                      },
                    ),
                ],
              ),
            ),
            ListTile(
              textColor: Colors.white,
              iconColor: Colors.white,
              leading: const Icon(Icons.logout),
              title: const Text('Cerrar sesión'),
              onTap: () {
                if (drawer) {
                  Navigator.pop(context);
                }
                widget.onLogout();
              },
            ),
          ],
        ),
      ),
    );
    Widget content;
    if (selected == 'Gestión de usuarios' && admin) {
      content = UsersScreen(
        token: widget.token,
        onUnauthorized: widget.onLogout,
      );
    } else if (selected == 'Historial de eventos') {
      content = HistoryScreen(
        token: widget.token,
        onUnauthorized: widget.onLogout,
      );
    } else {
      content = ListView(
        padding: const EdgeInsets.all(24),
        children: [
          Text(
            selected == 'Inicio'
                ? 'Bienvenido, ${widget.user['nombre']}'
                : selected,
            style: Theme.of(context).textTheme.headlineSmall,
          ),
          const SizedBox(height: 16),
          if (selected == 'Inicio') ...[
            const Text('Consulta tu información de monitoreo ocular.'),
            const SizedBox(height: 16),
            Wrap(
              spacing: 12,
              runSpacing: 12,
              children: [
                for (final label in [
                  'Eventos registrados',
                  'Duración acumulada',
                  'Sesiones de monitoreo',
                ])
                  SizedBox(
                    width: 220,
                    child: Card(
                      child: Padding(
                        padding: const EdgeInsets.all(20),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(label),
                            const Text('—', style: TextStyle(fontSize: 30)),
                            const Text('Integración pendiente'),
                          ],
                        ),
                      ),
                    ),
                  ),
              ],
            ),
            const SizedBox(height: 20),
            const Card(
              child: Padding(
                padding: EdgeInsets.all(20),
                child: Text(
                  'Prototipo universitario de apoyo al monitoreo ocular. No es un sistema de diagnóstico médico.',
                ),
              ),
            ),
          ] else if (selected == 'Mi perfil') ...[
            Text('Nombre: ${widget.user['nombre']}'),
            Text('Correo: ${widget.user['correo']}'),
            Text('Rol: ${widget.user['rol']}'),
            const SizedBox(height: 16),
            Align(
              alignment: Alignment.centerLeft,
              child: FilledButton(
                onPressed: widget.busy
                    ? null
                    : () async {
                        await widget.onRefresh();
                      },
                child: const Text('Verificar sesión'),
              ),
            ),
          ] else
            const Card(
              child: Padding(
                padding: EdgeInsets.all(20),
                child: Text('Integración de datos pendiente para W0.6.'),
              ),
            ),
        ],
      );
    }
    return LayoutBuilder(
      builder: (context, constraints) {
        final wide = constraints.maxWidth >= 850;
        return Scaffold(
          appBar: AppBar(
            title: Text(selected),
            actions: [
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 12),
                child: Center(child: Text('${widget.user['rol']}')),
              ),
            ],
          ),
          drawer: wide ? null : Drawer(child: menu(true)),
          body: Row(
            children: [
              if (wide) menu(false),
              Expanded(child: content),
            ],
          ),
        );
      },
    );
  }
}
