import 'package:flutter/material.dart';

class AppTheme {
  static const navy = Color(0xFF0F243E);
  static const teal = Color(0xFF0D9488);
  static const background = Color(0xFFF1F5F9);
  static ThemeData get light => ThemeData(
    useMaterial3: true,
    colorScheme: ColorScheme.fromSeed(seedColor: teal)
        .copyWith(primary: const Color(0xFF08766D)),
    scaffoldBackgroundColor: background,
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: const Color(0xFFF8FAFC),
      border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        minimumSize: const Size(0, 52),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
      ),
    ),
  );
}
