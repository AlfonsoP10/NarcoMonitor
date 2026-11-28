import 'package:flutter/material.dart';
import '../../widgets/iot_panel.dart';
import '../../widgets/narco_components.dart';
import '../../core/theme/theme_preferences.dart';
class SettingsScreen extends StatelessWidget {
 const SettingsScreen({super.key, required this.token, required this.user, required this.busy, required this.onRefresh, required this.onLogout, required this.onAdmin});
 final String token;
 final Map<String,dynamic> user;
 final bool busy;
 final Future<void> Function() onRefresh;
 final VoidCallback onLogout, onAdmin;
 @override
 Widget build(BuildContext context) => ListView(padding: const EdgeInsets.all(16), children: [
 const SectionHeader(title: 'Configuración'), const SizedBox(height: 16),
 NarcoPanel(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
 const SectionHeader(title: 'Apariencia'),
 ValueListenableBuilder<ThemeMode>(valueListenable: themePreference, builder: (context, mode, _) => SwitchListTile(title: const Text('Tema oscuro'), subtitle: const Text('Preferencia guardada en este navegador'), value: mode == ThemeMode.dark, onChanged: setThemePreference)),
 IotPanel(key:ValueKey(token),kind:"preferencias",token:token,onUnauthorized:onLogout),
 ])), const SizedBox(height: 12),
 NarcoPanel(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
 const SectionHeader(title: 'Cuenta'), Text('Nombre: ${user['nombre']}'), Text('Correo: ${user['correo']}'), Text('Rol: ${user['rol']}'), const SizedBox(height: 12),
 FilledButton(onPressed: busy ? null : () async { await onRefresh(); }, child: const Text('Verificar sesión')),
 if (user['rol'] == 'ADMIN') ListTile(title: const Text('Gestión de usuarios'), onTap: onAdmin),
 ListTile(title: const Text('Cerrar sesión'), leading: const Icon(Icons.logout), onTap: onLogout),
 ])),
 const SizedBox(height: 12),
 const NarcoPanel(child: SectionHeader(title: 'Acerca del sistema', detail: 'NarcoAlert IoT · Prototipo universitario. Los avisos y la calibración se administran en Android.')),
 ]);
}
