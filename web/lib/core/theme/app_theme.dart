import 'package:flutter/material.dart';

class AppTheme {
  static const navy = Color(0xFF101827);
  static const teal = Color(0xFF14B8A6);
  static const background = navy;
  static const surface = Color(0xFF1E293B);
  static const foreground = Color(0xFFF8FAFC);
  static const muted = Color(0xFF94A3B8);
  static const outline = Color(0xFF94A3B8);

  static ThemeData get dark => build(true);
  static ThemeData get light => build(false);
  static ThemeData build(bool dark) {
    final navy = dark ? const Color(0xFF101827) : const Color(0xFFF5F7FA);
    final teal = dark ? const Color(0xFF5EEAD4) : const Color(0xFF0F766E);
    final surface = dark ? const Color(0xFF1E293B) : Colors.white;
    final foreground = dark ? const Color(0xFFF8FAFC) : const Color(0xFF172B3A);
    final muted = dark ? const Color(0xFF94A3B8) : const Color(0xFF526477);
    final outline = dark ? const Color(0xFF94A3B8) : const Color(0xFF64748B);
    final background = navy;
    final line = dark ? const Color(0xFF334155) : const Color(0xFFDCE4EA);
    final scheme = ColorScheme.fromSeed(seedColor: teal, brightness: dark ? Brightness.dark : Brightness.light).copyWith(
      primary: teal, onPrimary: dark ? navy : Colors.white,
      surface: surface, onSurface: foreground, onSurfaceVariant: muted,
      surfaceContainerLow: surface, surfaceContainer: surface,
      outline: outline, error: dark ? const Color(0xFFFCA5A5) : const Color(0xFFB91C1C),
    );
    final base = ThemeData(useMaterial3: true, colorScheme: scheme);
    return base.copyWith(
      scaffoldBackgroundColor: background,
      appBarTheme: AppBarTheme(backgroundColor: surface, foregroundColor: foreground, elevation: 0),
      cardTheme: CardThemeData(color: surface, elevation: 0,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16), side: BorderSide(color: line))),
      inputDecorationTheme: InputDecorationTheme(filled: true, fillColor: navy,
        border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
        focusedBorder: OutlineInputBorder(borderRadius: BorderRadius.circular(12), borderSide: BorderSide(color: teal, width: 2)),
        enabledBorder: OutlineInputBorder(borderRadius: BorderRadius.circular(12), borderSide: BorderSide(color: outline))),
      filledButtonTheme: FilledButtonThemeData(style: FilledButton.styleFrom(
        minimumSize: const Size(0, 52), shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)))),
      outlinedButtonTheme: OutlinedButtonThemeData(style: OutlinedButton.styleFrom(
        minimumSize: const Size(0, 52), shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)))),
      textButtonTheme: TextButtonThemeData(style: TextButton.styleFrom(minimumSize: const Size(0, 48))),
      iconButtonTheme: IconButtonThemeData(style: IconButton.styleFrom(minimumSize: const Size(48, 48))),
      dividerColor: line,
    );
  }
  // Compatibilidad con referencias anteriores al tema.

}
