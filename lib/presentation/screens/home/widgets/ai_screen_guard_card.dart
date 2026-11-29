import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/icon_badge.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../cubit/detox_cubit.dart';
import '../../../cubit/screen_guard_cubit.dart';
import '../../../cubit/screen_guard_state.dart';
import 'screen_guard_bottom_sheet.dart';

/// Compact dashboard card opening the on-device AI Screen Guard configuration sheet.
class AiScreenGuardCard extends StatelessWidget {
  const AiScreenGuardCard({super.key});

  ScreenGuardCubit? _maybeReadCubit(BuildContext context) {
    try {
      return BlocProvider.of<ScreenGuardCubit>(context, listen: false);
    } catch (_) {
      return null;
    }
  }

  @override
  Widget build(BuildContext context) {
    final cubit = _maybeReadCubit(context);
    if (cubit == null) {
      return const SizedBox.shrink();
    }

    return BlocBuilder<ScreenGuardCubit, ScreenGuardState>(
      bloc: cubit,
      builder: (context, state) {
        final status = state.status;
        final isActive = status.isRunning;
        final isInterrupted = !isActive && status.wasInterrupted;
        final accent = isActive
            ? NightGuardColors.emerald
            : isInterrupted || !status.modelsReady
            ? NightGuardColors.amber
            : NightGuardColors.indigoSoft;

        final modeLabel = status.captureMode.isEmpty
            ? 'On-device AI'
            : status.captureMode;
        final subtitle = isActive
            ? '$modeLabel • ${status.formattedCadence} cadence • ${status.blocksTriggered} blocked'
            : isInterrupted
            ? 'Stopped in background — tap to re-enable'
            : status.modelsReady
            ? '100% offline NudeNet AI screen protection'
            : 'Model asset missing — run tools/prepare_models.py';
        final pillLabel = isActive
            ? 'Active'
            : isInterrupted
            ? 'Paused'
            : 'Off';
        final pillColor = isActive
            ? NightGuardColors.emerald
            : isInterrupted
            ? NightGuardColors.amber
            : NightGuardColors.textMuted;

        return SurfaceCard(
          onTap: () {
            final isSessionActive =
                context.read<DetoxCubit>().state.status.schedule.isActive;
            ScreenGuardBottomSheet.show(
              context,
              isSessionActive: isSessionActive,
            );
          },
          padding: const EdgeInsets.all(20),
          borderRadius: 24,
          child: Row(
            children: [
              IconBadge(
                icon: isActive
                    ? Icons.visibility_rounded
                    : Icons.visibility_off_rounded,
                color: accent,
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
                            'AI Screen Guard',
                            style: TextStyle(
                              fontSize: 15.5,
                              fontWeight: FontWeight.w700,
                              color: NightGuardColors.textPrimary,
                            ),
                          ),
                        ),
                        StatusPill(
                          label: pillLabel,
                          color: pillColor,
                          letterSpacing: 0.3,
                        ),
                      ],
                    ),
                    const SizedBox(height: 5),
                    Text(
                      subtitle,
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
