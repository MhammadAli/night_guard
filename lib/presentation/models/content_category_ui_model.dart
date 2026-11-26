import 'package:flutter/material.dart';
import '../../core/theme/night_guard_colors.dart';
import '../../domain/entities/content_category.dart';

/// UI metadata describing each toggleable content blocklist category.
class ContentCategoryUiInfo {
  final String title;
  final String subtitle;
  final IconData icon;
  final Color accentColor;

  const ContentCategoryUiInfo({
    required this.title,
    required this.subtitle,
    required this.icon,
    required this.accentColor,
  });
}

extension ContentCategoryUiX on ContentCategory {
  ContentCategoryUiInfo get uiInfo => switch (this) {
    ContentCategory.adult => const ContentCategoryUiInfo(
      title: 'Adult Sites',
      subtitle: 'Blocks explicit websites & adult search terms',
      icon: Icons.block_rounded,
      accentColor: NightGuardColors.crimson,
    ),
    ContentCategory.drugs => const ContentCategoryUiInfo(
      title: 'Drugs Sites',
      subtitle: 'Blocks narcotics & substance-related domains',
      icon: Icons.medication_outlined,
      accentColor: NightGuardColors.amber,
    ),
    ContentCategory.gambling => const ContentCategoryUiInfo(
      title: 'Gambling Sites',
      subtitle: 'Blocks betting, casino & wagering platforms',
      icon: Icons.casino_outlined,
      accentColor: NightGuardColors.gold,
    ),
  };
}
