import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../core/theme/night_guard_colors.dart';
import '../../../core/widgets/info_banner.dart';
import '../../cubit/detox_cubit.dart';
import '../../cubit/detox_state.dart';
import '../../cubit/screen_guard_cubit.dart';
import '../schedule/schedule_screen.dart';
import 'widgets/ai_screen_guard_card.dart';
import 'widgets/content_filters_card.dart';
import 'widgets/detox_status_header.dart';
import 'widgets/empty_schedule_card.dart';
import 'widgets/permissions_bottom_sheet.dart';
import 'widgets/protection_setup_banner.dart';
import 'widgets/scheduled_session_card.dart';

/// Main dashboard displaying permission readiness and the daily detox schedule.
class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key});

  void _openScheduleScreen(BuildContext context) {
    Navigator.push(
      context,
      MaterialPageRoute<void>(builder: (_) => const ScheduleScreen()),
    );
  }

  @override
  Widget build(BuildContext context) {
    return BlocBuilder<DetoxCubit, DetoxState>(
      builder: (context, state) {
        final status = state.status;
        final schedule = status.schedule;

        return Scaffold(
          appBar: AppBar(
            title: _AppBarTitle(isActive: schedule.isActive),
            actions: [
              if (!state.isLoading && !schedule.isActive)
                Padding(
                  padding: const EdgeInsets.only(right: 12),
                  child: TextButton.icon(
                    onPressed: () => _openScheduleScreen(context),
                    icon: const Icon(Icons.tune_rounded, size: 18),
                    label: const Text('Schedule'),
                    style: TextButton.styleFrom(
                      foregroundColor: NightGuardColors.textPrimary,
                      backgroundColor: NightGuardColors.surface,
                      padding: const EdgeInsets.symmetric(
                        horizontal: 14,
                        vertical: 8,
                      ),
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(12),
                        side: const BorderSide(color: NightGuardColors.border),
                      ),
                    ),
                  ),
                ),
            ],
          ),
          body: state.isLoading
              ? const Center(child: CircularProgressIndicator())
              : SafeArea(
                  child: RefreshIndicator(
                    onRefresh: () async {
                      await context.read<DetoxCubit>().refresh();
                      if (context.mounted) {
                        try {
                          await BlocProvider.of<ScreenGuardCubit>(
                            context,
                            listen: false,
                          ).refresh();
                        } catch (_) {
                          // ScreenGuardCubit is optional in isolated widget tests.
                        }
                      }
                    },
                    color: NightGuardColors.gold,
                    backgroundColor: NightGuardColors.surface,
                    child: LayoutBuilder(
                      builder: (context, constraints) {
                        return SingleChildScrollView(
                          physics: const AlwaysScrollableScrollPhysics(),
                          padding: const EdgeInsets.fromLTRB(20, 8, 20, 24),
                          child: ConstrainedBox(
                            constraints: BoxConstraints(
                              minHeight: constraints.maxHeight - 32,
                            ),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.stretch,
                              mainAxisAlignment: !status.allPermissionsGranted
                                  ? MainAxisAlignment.spaceBetween
                                  : MainAxisAlignment.center,
                              children: [
                                if (!status.allPermissionsGranted) ...[
                                  ProtectionSetupBanner(
                                    grantedCount:
                                        status.grantedPermissionsCount,
                                    totalCount: status.totalPermissionsCount,
                                    onTap: () =>
                                        PermissionsBottomSheet.show(context),
                                  ),
                                  const SizedBox(height: 20),
                                ],
                                if (state.errorMessage != null) ...[
                                  InfoBanner(
                                    message: state.errorMessage!,
                                    icon: Icons.error_outline_rounded,
                                    accentColor: NightGuardColors.crimson,
                                    isAlert: true,
                                  ),
                                  const SizedBox(height: 20),
                                ],
                                DetoxStatusHeader(
                                  isActive: schedule.isActive,
                                  allPermissionsGranted:
                                      status.allPermissionsGranted,
                                ),
                                const SizedBox(height: 28),
                                if (schedule.isScheduled)
                                  ScheduledSessionCard(
                                    schedule: schedule,
                                    onEdit: () => _openScheduleScreen(context),
                                  )
                                else
                                  EmptyScheduleCard(
                                    onConfigure: () =>
                                        _openScheduleScreen(context),
                                  ),
                                const SizedBox(height: 20),
                                ContentFiltersCard(
                                  enabledCategories: status.enabledCategories,
                                  isLocked: schedule.isActive,
                                  onToggle: (category, enabled) => context
                                      .read<DetoxCubit>()
                                      .toggleCategory(category, enabled),
                                ),
                                const SizedBox(height: 16),
                                const AiScreenGuardCard(),
                                const SizedBox(height: 16),
                              ],
                            ),
                          ),
                        );
                      },
                    ),
                  ),
                ),
        );
      },
    );
  }
}

class _AppBarTitle extends StatelessWidget {
  final bool isActive;

  const _AppBarTitle({required this.isActive});

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        Container(
          width: 36,
          height: 36,
          decoration: BoxDecoration(
            gradient: LinearGradient(
              colors: isActive
                  ? [NightGuardColors.crimson, const Color(0xFF991B1B)]
                  : [NightGuardColors.indigo, const Color(0xFF312E81)],
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
            ),
            borderRadius: BorderRadius.circular(11),
            border: Border.all(
              color: isActive
                  ? NightGuardColors.crimson.withValues(alpha: 0.5)
                  : NightGuardColors.gold.withValues(alpha: 0.35),
            ),
          ),
          child: Icon(
            isActive ? Icons.lock_rounded : Icons.nightlight_round,
            size: 19,
            color: isActive
                ? NightGuardColors.textPrimary
                : NightGuardColors.gold,
          ),
        ),
        const SizedBox(width: 12),
        const Text(
          'Night Guard',
          style: TextStyle(
            fontWeight: FontWeight.w700,
            fontSize: 20,
            letterSpacing: -0.3,
          ),
        ),
      ],
    );
  }
}
