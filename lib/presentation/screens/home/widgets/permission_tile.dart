import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/detox_permission.dart';
import '../../../models/permission_ui_model.dart';

/// Single permission item row inside the Protection Setup bottom sheet.
class PermissionTile extends StatelessWidget {
  final DetoxPermission permission;
  final bool isGranted;
  final VoidCallback onRequest;

  const PermissionTile({
    super.key,
    required this.permission,
    required this.isGranted,
    required this.onRequest,
  });

  @override
  Widget build(BuildContext context) {
    final info = permission.uiInfo;
    final accent = isGranted
        ? NightGuardColors.emerald
        : NightGuardColors.amber;

    return SurfaceCard(
      padding: const EdgeInsets.all(14),
      borderRadius: 16,
      backgroundColor: NightGuardColors.canvas,
      borderColor: isGranted
          ? NightGuardColors.emerald.withValues(alpha: 0.25)
          : NightGuardColors.border,
      child: Row(
        children: [
          IconBadge(
            icon: info.icon,
            color: accent,
            backgroundAlpha: 0.14,
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  info.title,
                  style: const TextStyle(
                    fontWeight: FontWeight.w600,
                    fontSize: 14,
                    color: NightGuardColors.textPrimary,
                  ),
                ),
                const SizedBox(height: 2),
                Text(
                  info.subtitle,
                  style: const TextStyle(
                    fontSize: 12,
                    color: NightGuardColors.textSecondary,
                    height: 1.3,
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(width: 10),
          if (isGranted)
            const Icon(
              Icons.check_circle_rounded,
              color: NightGuardColors.emerald,
              size: 24,
            )
          else
            FilledButton(
              onPressed: onRequest,
              style: FilledButton.styleFrom(
                backgroundColor: NightGuardColors.indigo,
                padding: const EdgeInsets.symmetric(
                  horizontal: 14,
                  vertical: 8,
                ),
                minimumSize: const Size(0, 36),
              ),
              child: Text(
                info.actionLabel,
                style: const TextStyle(fontSize: 12.5),
              ),
            ),
        ],
      ),
    );
  }
}
