import 'package:flutter/material.dart';

import 'core/theme/app_theme.dart';
import 'core/theme/theme_preferences.dart';
import 'screens/auth/auth_screen.dart';
import 'utils/zona_horaria.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();

  ZonaHoraria.inicializar();
  loadThemePreference();

  runApp(const NarcoMonitorApp());
}

class NarcoMonitorApp extends StatelessWidget {
  const NarcoMonitorApp({super.key});

  @override
  Widget build(BuildContext context) => ValueListenableBuilder<ThemeMode>(valueListenable: themePreference, builder: (context, mode, child) => MaterialApp(
    title: 'NarcoAlert IoT',
    debugShowCheckedModeBanner: false,
    theme: AppTheme.light,
    darkTheme: AppTheme.dark,
    themeMode: mode,
    home: const AuthScreen(),
  ));
}
