import 'theme_storage_stub.dart' if (dart.library.html) 'theme_storage_web.dart' as storage;
import 'package:flutter/material.dart';
final themePreference = ValueNotifier<ThemeMode>(ThemeMode.light);
void loadThemePreference() {
  try { themePreference.value = storage.readTheme() == 'dark' ? ThemeMode.dark : ThemeMode.light; } catch (_) {}
}
void setThemePreference(bool dark) {
  themePreference.value = dark ? ThemeMode.dark : ThemeMode.light;
  try { storage.writeTheme(dark ? 'dark' : 'light'); } catch (_) {}
}
