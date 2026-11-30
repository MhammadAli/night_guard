import 'package:flutter/material.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/content_category.dart';
import '../../../models/content_category_ui_model.dart';
import 'category_filter_tile.dart';

/// Card displaying content category protection on the Home screen.
class ContentFiltersCard extends StatelessWidget {
  final Set<ContentCategory> enabledCategories;
  final Map<ContentCategory, int> categoryDisableUnlockAtMillis;
  final bool isLocked;
  final void Function(ContentCategory category, bool enabled) onToggle;
  final void Function(ContentCategory category)? onCancelDisable;

  const ContentFiltersCard({
    super.key,
    required this.enabledCategories,
    this.categoryDisableUnlockAtMillis = const {},
    required this.isLocked,
    required this.onToggle,
    this.onCancelDisable,
  });

  Future<void> _handleToggle(
    BuildContext context,
    ContentCategory category,
    bool enabled,
  ) async {
    if (category.isAlwaysEnabled) return;
    if (enabled) {
      onToggle(category, true);
      return;
    }

    final title = category.uiInfo.title;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        backgroundColor: NightGuardColors.surface,
        title: Text('Disable $title?'),
        content: Text(
          '$title will remain active for 24 hours and turn off automatically when the timer ends. You can cancel anytime.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('Keep On'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('Start 24h Timer'),
          ),
        ],
      ),
    );
    if (confirmed == true) {
      onToggle(category, false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final activeCount = ContentCategory.values
        .where((c) => c.isAlwaysEnabled || enabledCategories.contains(c))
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
                : 'Adult protection stays always active. Other categories have a 24-hour disable delay once enabled.',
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
              isEnabled:
                  ContentCategory.values[i].isAlwaysEnabled ||
                  enabledCategories.contains(ContentCategory.values[i]),
              isLocked: isLocked,
              disableUnlockAtMillis:
                  categoryDisableUnlockAtMillis[ContentCategory.values[i]],
              onChanged: (enabled) =>
                  _handleToggle(context, ContentCategory.values[i], enabled),
              onCancelDisable: onCancelDisable == null
                  ? null
                  : () => onCancelDisable!(ContentCategory.values[i]),
            ),
          ],
        ],
      ),
    );
  }
}
