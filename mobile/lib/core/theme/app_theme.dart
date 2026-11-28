import 'package:flutter/material.dart';

/// Pédro : thème clair et sombre repris des maquettes. Le choix est fait par le téléphone (ThemeMode.system).
class AppTheme {
  static const _dark = ColorScheme(
    brightness: Brightness.dark,
    primary: Color(0xFF7B8CFF),
    onPrimary: Color(0xFF0A0F1E),
    secondary: Color(0xFF3DDBB0),
    onSecondary: Color(0xFF0A0F1E),
    error: Color(0xFFFF7A8A),
    onError: Color(0xFF0A0F1E),
    surface: Color(0xFF121A30),
    onSurface: Color(0xFFEEF1FA),
  );

  static const _light = ColorScheme(
    brightness: Brightness.light,
    primary: Color(0xFF3F52DB),
    onPrimary: Color(0xFFFFFFFF),
    secondary: Color(0xFF067A5A),
    onSecondary: Color(0xFFFFFFFF),
    error: Color(0xFFC62840),
    onError: Color(0xFFFFFFFF),
    surface: Color(0xFFFFFFFF),
    onSurface: Color(0xFF0E1530),
  );

  static ThemeData get dark => ThemeData(
        useMaterial3: true,
        colorScheme: _dark,
        scaffoldBackgroundColor: const Color(0xFF0A0F1E),
      );

  static ThemeData get light => ThemeData(
        useMaterial3: true,
        colorScheme: _light,
        scaffoldBackgroundColor: const Color(0xFFF4F6FC),
      );
}
