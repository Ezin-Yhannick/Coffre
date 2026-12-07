import 'package:flutter/material.dart';
import 'package:google_fonts/google_fonts.dart';

/// Pédro : jetons de thème (palette claire & sombre reprise des maquettes).
/// Le choix clair/sombre est fait par le téléphone (ThemeMode.system).
class AppColors extends ThemeExtension<AppColors> {
  final Color bg;
  final Color surface;
  final Color surface2;
  final Color border;
  final Color border2;
  final Color text;
  final Color muted;
  final Color primary;
  final Color onPrimary;
  final Color success;
  final Color successBg;
  final Color successBorder;
  final Color danger;
  final Color nav;
  final Color glow;

  const AppColors({
    required this.bg,
    required this.surface,
    required this.surface2,
    required this.border,
    required this.border2,
    required this.text,
    required this.muted,
    required this.primary,
    required this.onPrimary,
    required this.success,
    required this.successBg,
    required this.successBorder,
    required this.danger,
    required this.nav,
    required this.glow,
  });

  factory AppColors.light() => const AppColors(
        bg: Color(0xFFF4F6FC),
        surface: Color(0xFFFFFFFF),
        surface2: Color(0xFFE9EDF8),
        border: Color(0xFFD8DEEE),
        border2: Color(0xFFBAC3DE),
        text: Color(0xFF0E1530),
        muted: Color(0xFF4B5878),
        primary: Color(0xFF3F52DB),
        onPrimary: Color(0xFFFFFFFF),
        success: Color(0xFF067A5A),
        successBg: Color(0xFFE8F7EF),
        successBorder: Color(0xFF9FD8C4),
        danger: Color(0xFFC62840),
        nav: Color(0xFFFFFFFF),
        glow: Color(0x4D3F52DB),
      );

  factory AppColors.dark() => const AppColors(
        bg: Color(0xFF0A0F1E),
        surface: Color(0xFF121A30),
        surface2: Color(0xFF1A2440),
        border: Color(0xFF26314F),
        border2: Color(0xFF36457A),
        text: Color(0xFFEEF1FA),
        muted: Color(0xFFA3ADC8),
        primary: Color(0xFF7B8CFF),
        onPrimary: Color(0xFF0A0F1E),
        success: Color(0xFF3DDBB0),
        successBg: Color(0xFF17352C),
        successBorder: Color(0xFF2E6B53),
        danger: Color(0xFFFF7A8A),
        nav: Color(0xFF0D1428),
        glow: Color(0x4D7B8CFF),
      );

  @override
  AppColors copyWith({
    Color? bg,
    Color? surface,
    Color? surface2,
    Color? border,
    Color? border2,
    Color? text,
    Color? muted,
    Color? primary,
    Color? onPrimary,
    Color? success,
    Color? successBg,
    Color? successBorder,
    Color? danger,
    Color? nav,
    Color? glow,
  }) {
    return AppColors(
      bg: bg ?? this.bg,
      surface: surface ?? this.surface,
      surface2: surface2 ?? this.surface2,
      border: border ?? this.border,
      border2: border2 ?? this.border2,
      text: text ?? this.text,
      muted: muted ?? this.muted,
      primary: primary ?? this.primary,
      onPrimary: onPrimary ?? this.onPrimary,
      success: success ?? this.success,
      successBg: successBg ?? this.successBg,
      successBorder: successBorder ?? this.successBorder,
      danger: danger ?? this.danger,
      nav: nav ?? this.nav,
      glow: glow ?? this.glow,
    );
  }

  @override
  AppColors lerp(covariant ThemeExtension<AppColors>? other, double t) {
    if (t == 0) return this;
    return this;
  }
}

/// Pédro : thèmes Material 3, police Inter, suivent le téléphone.
class AppTheme {
  AppTheme._();

  static ThemeData light() => _build(AppColors.light(), Brightness.light);

  static ThemeData dark() => _build(AppColors.dark(), Brightness.dark);

  static ThemeData _build(AppColors colors, Brightness brightness) {
    return ThemeData(
      useMaterial3: true,
      brightness: brightness,
      colorScheme: ColorScheme(
        brightness: brightness,
        primary: colors.primary,
        onPrimary: colors.onPrimary,
        secondary: colors.success,
        onSecondary: colors.onPrimary,
        surface: colors.surface,
        onSurface: colors.text,
        error: colors.danger,
        onError: colors.onPrimary,
      ),
      scaffoldBackgroundColor: colors.bg,
      extensions: [colors],
      textTheme: GoogleFonts.interTextTheme(),
      elevatedButtonTheme: ElevatedButtonThemeData(
        style: ElevatedButton.styleFrom(
          minimumSize: const Size(double.infinity, 54),
          backgroundColor: colors.primary,
          foregroundColor: colors.onPrimary,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(16),
          ),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: colors.surface2,
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(16),
          borderSide: BorderSide(color: colors.border),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(16),
          borderSide: BorderSide(color: colors.border),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(16),
          borderSide: BorderSide(color: colors.primary, width: 2),
        ),
        errorBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(16),
          borderSide: BorderSide(color: colors.danger),
        ),
      ),
    );
  }
}

/// Extension pour lire les jetons depuis n'importe quel BuildContext.
extension AppColorsContext on BuildContext {
  AppColors get colors =>
      Theme.of(this).extension<AppColors>() ?? AppColors.light();
}
