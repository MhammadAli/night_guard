import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../cubit/detox_cubit.dart';
import '../../../cubit/detox_state.dart';
import '../../rules/custom_rules_screen.dart';

/// Compact Home card navigating to Custom Rules (Apps, Words/Phrases, Domains, Extra Filters).
class CustomRulesCard extends StatelessWidget {
  const CustomRulesCard({super.key});

  @override
  Widget build(BuildContext context) {
    return BlocBuilder<DetoxCubit, DetoxState>(
      builder: (context, state) {
        final lists = state.status.customLists;
        final ruleCount = lists.totalRulesCount;
        final safeLabel = lists.safeSearchEnabled ? 'SafeSearch On' : 'SafeSearch Off';

        return SurfaceCard(
          onTap: () {
            Navigator.push(
              context,
              MaterialPageRoute<void>(
                builder: (_) => const CustomRulesScreen(),
              ),
            );
          },
          padding: const EdgeInsets.all(20),
          borderRadius: 24,
          child: Row(
            children: [
              const IconBadge(
                icon: Icons.rule_folder_rounded,
                color: NightGuardColors.gold,
                size: 44,
                borderRadius: 14,
                backgroundAlpha: 0.15,
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        const Expanded(
                          child: Text(
                            'Custom Lists & Filters',
                            style: TextStyle(
                              fontSize: 15.5,
                              fontWeight: FontWeight.w700,
                              color: NightGuardColors.textPrimary,
                            ),
                          ),
                        ),
                        StatusPill(
                          label: '$ruleCount Rules',
                          color: ruleCount > 0
                              ? NightGuardColors.gold
                              : NightGuardColors.textMuted,
                          letterSpacing: 0.3,
                        ),
                      ],
                    ),
                    const SizedBox(height: 5),
                    Text(
                      'Apps, exact words/phrases, domains • $safeLabel',
                      style: const TextStyle(
                        fontSize: 12.5,
                        color: NightGuardColors.textSecondary,
                        height: 1.35,
                      ),
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              const Icon(
                Icons.chevron_right_rounded,
                color: NightGuardColors.textMuted,
              ),
            ],
          ),
        );
      },
    );
  }
}
