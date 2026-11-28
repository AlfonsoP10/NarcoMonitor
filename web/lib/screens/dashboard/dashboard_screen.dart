import 'package:flutter/material.dart';
import '../../widgets/iot_panel.dart';
import '../home/home_screen.dart';
import '../sensors/sensors_screen.dart';
import '../alerts/alerts_screen.dart';
import '../settings/settings_screen.dart';
import '../admin/users_screen.dart';
import '../history/history_screen.dart';
import '../statistics/statistics_screen.dart';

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
      'Sensores',
      'Alertas',
      'Historial de eventos',
      'Configuración',
    ];
    final selected = pages.contains(page) || page == 'Estadísticas' || page == 'Episodios' || (admin && page == 'Gestión de usuarios') ? page : 'Inicio';
    final navIndex = (selected == 'Estadísticas' || selected == 'Episodios') ? 3 : selected == 'Gestión de usuarios' ? 4 : pages.indexOf(selected);
    IconData iconFor(String item) => switch (item) {
      'Inicio' => Icons.dashboard_outlined,
      'Sensores' => Icons.sensors,
      'Alertas' => Icons.notifications_outlined,
      'Configuración' => Icons.settings_outlined,
      'Gestión de usuarios' => Icons.manage_accounts_outlined,
      'Estadísticas' => Icons.bar_chart,
      _ => Icons.history,
    };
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
    } else if (selected == 'Episodios') {
      content = ListView(padding: const EdgeInsets.all(16), children: [const Text('Episodios registrados'), IotPanel(key:ValueKey(widget.token),kind:'episodios',token:widget.token,onUnauthorized:widget.onLogout)]);
    } else if (selected == 'Estadísticas') {
      content = StatisticsScreen(
        key: ValueKey(widget.token),
        token: widget.token,
        onUnauthorized: widget.onLogout,
      );
    } else if (selected == 'Inicio') {
      content = HomeScreen(key: ValueKey(widget.token), user: widget.user, token: widget.token, onUnauthorized: widget.onLogout);
    } else if (selected == 'Sensores') {
      content = SensorsScreen(token:widget.token,onUnauthorized:widget.onLogout);
    } else if (selected == 'Alertas') {
      content = AlertsScreen(token:widget.token,onUnauthorized:widget.onLogout);
    } else {
      content = SettingsScreen(token:widget.token,user: widget.user, busy: widget.busy, onRefresh: widget.onRefresh, onLogout: widget.onLogout, onAdmin: () { if (admin) setState(() => page = 'Gestión de usuarios'); });
    }
    return LayoutBuilder(
      builder: (context, constraints) {
        final wide = constraints.maxWidth >= 600;
        final extended = constraints.maxWidth >= 1024;
        final labels = ['Inicio', 'Sensores', 'Alertas', 'Historial', 'Ajustes'];
        return Scaffold(
          appBar: AppBar(title: Text('NarcoAlert IoT · $selected', maxLines: 1, overflow: TextOverflow.ellipsis), actions: [IconButton(tooltip: 'Cerrar sesión', onPressed: widget.onLogout, icon: const Icon(Icons.logout))]),
          bottomNavigationBar: wide ? null : NavigationBar(selectedIndex: navIndex, onDestinationSelected: (i) => setState(() => page = pages[i]), destinations: [for (var i = 0; i < pages.length; i++) NavigationDestination(icon: Icon(iconFor(pages[i])), label: labels[i])]),
          body: Row(children: [
            if (wide) NavigationRail(extended: extended, selectedIndex: navIndex, onDestinationSelected: (i) => setState(() => page = pages[i]), destinations: [for (var i = 0; i < pages.length; i++) NavigationRailDestination(icon: Icon(iconFor(pages[i])), label: Text(labels[i]))]),
            Expanded(child: Column(children: [
              if (navIndex == 3) Wrap(spacing: 8, children: [ChoiceChip(label: const Text('Eventos'), selected: selected == 'Historial de eventos', onSelected: (_) => setState(() => page = 'Historial de eventos')), ChoiceChip(label: const Text('Métricas'), selected: selected == 'Estadísticas', onSelected: (_) => setState(() => page = 'Estadísticas')), ChoiceChip(label: const Text('Episodios'), selected: selected == 'Episodios', onSelected: (_) => setState(() => page = 'Episodios'))]),
              Expanded(child: content),
            ])),
          ]),
        );
      },
    );
  }
}
