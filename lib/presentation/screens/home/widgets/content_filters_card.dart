import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/content_category.dart';
import 'category_filter_tile.dart';

/// Card displaying per-category website blocking switches on the Home screen.
class ContentFiltersCard extends StatelessWidget {
  final Set<ContentCategory> enabledCategories;
  final bool isLocked;
  final void Function(ContentCategory category, bool enabled) onToggle;

  const ContentFiltersCard({
    super.key,
    required this.enabledCategories,
    required this.isLocked,
    required this.onToggle,
  });

  @override
  Widget build(BuildContext context) {
    final activeCount = ContentCategory.values
        .where(enabledCategories.contains)
        .length;

    return SurfaceCard(
      padding: const EdgeInsets.all(22),
      borderRadius: 24,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              const Icon(
                Icons.shield_outlined,
                size: 18,
                color: NightGuardColors.gold,
              ),
              const SizedBox(width: 8),
              const Expanded(
                child: Text(
                  'Content Filters',
                  style: TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                    color: NightGuardColors.textSecondary,
                  ),
                ),
              ),
              StatusPill(
                label: isLocked
                    ? 'Locked'
                    : '$activeCount/${ContentCategory.values.length} Active',
                color: isLocked
                    ? NightGuardColors.crimson
                    : NightGuardColors.emerald,
                letterSpacing: 0.2,
              ),
            ],
          ),
          const SizedBox(height: 8),
          Text(
            isLocked
                ? 'Category switches are locked while a detox session is active.'
                : 'Choose which site categories are blocked across browsers.',
            style: const TextStyle(
              fontSize: 12.5,
              color: NightGuardColors.textSecondary,
              height: 1.35,
            ),
          ),
          const SizedBox(height: 14),
          for (var i = 0; i < ContentCategory.values.length; i++) ...[
            if (i > 0) const SizedBox(height: 10),
            CategoryFilterTile(
              category: ContentCategory.values[i],
              isEnabled: enabledCategories.contains(ContentCategory.values[i]),
              isLocked: isLocked,
              onChanged: (enabled) => onToggle(ContentCategory.values[i], enabled),
            ),
          ],
        ],
      ),
    );
  }
}
