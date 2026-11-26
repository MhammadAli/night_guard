import 'package:flutter/material.dart';
import '../theme/night_guard_colors.dart';
import 'surface_card.dart';

/// Reusable status, warning, or error banner card.
class InfoBanner extends StatelessWidget {
  final String message;
  final IconData? icon;
  final Color accentColor;
  final bool isAlert;

  const InfoBanner({
    super.key,
    required this.message,
    this.icon,
    this.accentColor = NightGuardColors.gold,
    this.isAlert = false,
  });

  @override
  Widget build(BuildContext context) {
    return SurfaceCard(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
      borderRadius: 16,
      backgroundColor: isAlert
          ? accentColor.withValues(alpha: 0.12)
          : NightGuardColors.surface,
      borderColor: isAlert
          ? accentColor.withValues(alpha: 0.45)
          : NightGuardColors.border,
      child: Row(
        children: [
          if (icon != null) ...[
            Icon(icon, size: 20, color: accentColor),
            const SizedBox(width: 10),
          ],
          Expanded(
            child: Text(
              message,
              textAlign: icon == null ? TextAlign.center : TextAlign.start,
              style: TextStyle(
                fontSize: 13.5,
                fontWeight: FontWeight.w600,
                color: isAlert ? accentColor : NightGuardColors.textPrimary,
              ),
            ),
          ),
        ],
      ),
    );
  }
}
