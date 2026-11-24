import 'package:flutter/material.dart';

import 'core/theme/app_theme.dart';
import 'screens/auth/auth_screen.dart';

void main() => runApp(const NarcoMonitorApp());

class NarcoMonitorApp extends StatelessWidget {
  const NarcoMonitorApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'NarcoMonitor',
    debugShowCheckedModeBanner: false,
    theme: AppTheme.light,
    home: const AuthScreen(),
  );
}
