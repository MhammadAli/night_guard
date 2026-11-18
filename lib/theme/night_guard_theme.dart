import 'package:flutter/material.dart';

/// Shared Midnight Navy & Gold visual tokens aligned with the Night Sentinel identity.
class NightGuardColors {
  NightGuardColors._();

  static const Color canvas = Color(0xFF060B1A);
  static const Color surface = Color(0xFF0F1830);
  static const Color surfaceElevated = Color(0xFF162244);
  static const Color border = Color(0xFF23325B);

  static const Color indigo = Color(0xFF5B5FEF);
  static const Color indigoSoft = Color(0xFF818CF8);
  static const Color gold = Color(0xFFFBBF24);
  static const Color emerald = Color(0xFF10B981);
  static const Color crimson = Color(0xFFEF4444);
  static const Color amber = Color(0xFFF59E0B);

  static const Color textPrimary = Color(0xFFF8FAFC);
  static const Color textSecondary = Color(0xFF94A3B8);
  static const Color textMuted = Color(0xFF64748B);
}

class NightGuardTheme {
  NightGuardTheme._();

  static ThemeData get darkTheme {
    final colorScheme = ColorScheme.fromSeed(
      seedColor: NightGuardColors.indigo,
      brightness: Brightness.dark,
      surface: NightGuardColors.surface,
      primary: NightGuardColors.indigo,
      secondary: NightGuardColors.gold,
      error: NightGuardColors.crimson,
    );

    return ThemeData(
      useMaterial3: true,
      brightness: Brightness.dark,
      colorScheme: colorScheme,
      scaffoldBackgroundColor: NightGuardColors.canvas,
      appBarTheme: const AppBarTheme(
        backgroundColor: NightGuardColors.canvas,
        foregroundColor: NightGuardColors.textPrimary,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
      ),
      cardTheme: CardThemeData(
        color: NightGuardColors.surface,
        elevation: 0,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(20),
          side: const BorderSide(color: NightGuardColors.border, width: 1),
        ),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: NightGuardColors.indigo,
          foregroundColor: NightGuardColors.textPrimary,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(14),
          ),
          textStyle: const TextStyle(fontWeight: FontWeight.w600),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(14),
          ),
        ),
      ),
      dividerColor: NightGuardColors.border,
      timePickerTheme: TimePickerThemeData(
        backgroundColor: NightGuardColors.surface,
        dialBackgroundColor: NightGuardColors.surfaceElevated,
        hourMinuteColor: NightGuardColors.surfaceElevated,
        hourMinuteTextColor: NightGuardColors.textPrimary,
        dialHandColor: NightGuardColors.indigo,
        dialTextColor: NightGuardColors.textPrimary,
        entryModeIconColor: NightGuardColors.gold,
        dayPeriodColor: NightGuardColors.indigo.withValues(alpha: 0.25),
        dayPeriodTextColor: NightGuardColors.textPrimary,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(24),
          side: const BorderSide(color: NightGuardColors.border),
        ),
      ),
    );
  }
}
