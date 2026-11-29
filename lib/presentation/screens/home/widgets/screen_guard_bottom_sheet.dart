import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../../core/theme/night_guard_colors.dart';
import '../../../../core/widgets/info_banner.dart';
import '../../../../core/widgets/status_pill.dart';
import '../../../../core/widgets/surface_card.dart';
import '../../../../domain/entities/detox_permission.dart';
import '../../../cubit/detox_cubit.dart';
import '../../../cubit/screen_guard_cubit.dart';
import '../../../cubit/screen_guard_state.dart';
import 'permissions_bottom_sheet.dart';

/// Modal sheet for controlling the native AI Screen Guard, strict mode, and OEM battery settings.
class ScreenGuardBottomSheet extends StatefulWidget {
  final bool isSessionActive;
  final bool enableLivePolling;

  const ScreenGuardBottomSheet({
    super.key,
    required this.isSessionActive,
    this.enableLivePolling = true,
  });

  static Future<void> show(
    BuildContext context, {
    required bool isSessionActive,
  }) {
    final cubit = context.read<ScreenGuardCubit>();
    cubit.refresh();
    DetoxCubit? detoxCubit;
    try {
      detoxCubit = BlocProvider.of<DetoxCubit>(context, listen: false);
    } catch (_) {
      detoxCubit = null;
    }

    return showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: NightGuardColors.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(28)),
        side: BorderSide(color: NightGuardColors.border),
      ),
      builder: (_) {
        final sheet = ScreenGuardBottomSheet(isSessionActive: isSessionActive);
        if (detoxCubit != null) {
          return MultiBlocProvider(
            providers: [
              BlocProvider.value(value: cubit),
              BlocProvider.value(value: detoxCubit),
            ],
            child: sheet,
          );
        }
        return BlocProvider.value(value: cubit, child: sheet);
      },
    );
  }

  @override
  State<ScreenGuardBottomSheet> createState() => _ScreenGuardBottomSheetState();
}

class _ScreenGuardBottomSheetState extends State<ScreenGuardBottomSheet> {
  Timer? _pollTimer;
  bool _showDiagnostics = false;

  @override
  void initState() {
    super.initState();
    if (widget.enableLivePolling) {
      _pollTimer = Timer.periodic(const Duration(seconds: 2), (_) {
        if (!mounted) return;
        final cubit = context.read<ScreenGuardCubit>();
        if (cubit.state.status.isRunning && !cubit.state.isBusy) {
          cubit.refresh();
        }
      });
    }
  }

  @override
  void dispose() {
    _pollTimer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    DetoxCubit? detoxCubit;
    try {
      detoxCubit = BlocProvider.of<DetoxCubit>(context, listen: true);
    } catch (_) {
      detoxCubit = null;
    }
    final effectiveSessionActive =
        detoxCubit?.state.status.schedule.isActive ?? widget.isSessionActive;

    return BlocBuilder<ScreenGuardCubit, ScreenGuardState>(
      builder: (context, state) {
        final cubit = context.read<ScreenGuardCubit>();
        final status = state.status;
        final isInterrupted =
            !status.isRunning &&
            (status.wasInterrupted || status.lastStopReason.isNotEmpty);
        final pillColor = status.isRunning
            ? (status.isPausedScreenOff
                  ? NightGuardColors.amber
                  : NightGuardColors.emerald)
            : isInterrupted
            ? NightGuardColors.amber
            : NightGuardColors.textMuted;
        final pillLabel = status.isRunning
            ? (status.isPausedScreenOff ? 'Paused' : 'Active')
            : isInterrupted
            ? 'Interrupted'
            : 'Inactive';

        final oemLower = status.oemManufacturer.toLowerCase();
        final isHuaweiOrHonor =
            oemLower.contains('huawei') || oemLower.contains('honor');
        final baseStopMessage = status.lastStopReason.isNotEmpty
            ? status.lastStopReason
            : 'AI Screen Guard was stopped in the background. Tap Start to resume.';
        final interruptedMessage = isHuaweiOrHonor
            ? '$baseStopMessage On Huawei/EMUI, also lock Night Guard in Recent Apps (swipe down on its card) so closing the app does not stop screen capture.'
            : baseStopMessage;

        return SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(20, 12, 20, 24),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Center(
                  child: Container(
                    width: 40,
                    height: 4,
                    margin: const EdgeInsets.only(bottom: 20),
                    decoration: BoxDecoration(
                      color: NightGuardColors.border,
                      borderRadius: BorderRadius.circular(2),
                    ),
                  ),
                ),
                Row(
                  children: [
                    const Expanded(
                      child: Text(
                        'AI Screen Guard',
                        style: TextStyle(
                          fontSize: 20,
                          fontWeight: FontWeight.bold,
                          color: NightGuardColors.textPrimary,
                        ),
                      ),
                    ),
                    StatusPill(
                      label: pillLabel,
                      color: pillColor,
                      letterSpacing: 0.9,
                    ),
                  ],
                ),
                const SizedBox(height: 6),
                const Text(
                  'Runs 100% locally via NudeNet FP32 on CPU/XNNPACK with silent Android 11+ capture (MediaProjection fallback on Android 9-10).',
                  style: TextStyle(
                    fontSize: 13,
                    color: NightGuardColors.textSecondary,
                    height: 1.35,
                  ),
                ),
                if (!status.modelsReady) ...[
                  const SizedBox(height: 14),
                  const InfoBanner(
                    message:
                        'ONNX model nudenet_320n.onnx not found in assets/models/. Run tools/prepare_models.py.',
                    accentColor: NightGuardColors.amber,
                    isAlert: true,
                  ),
                ],
                if (isInterrupted) ...[
                  const SizedBox(height: 14),
                  InfoBanner(
                    message: interruptedMessage,
                    accentColor: NightGuardColors.amber,
                    isAlert: true,
                  ),
                ],
                if (status.lastScreenSecure ||
                    status.framesSkippedSecure > 0) ...[
                  const SizedBox(height: 14),
                  const InfoBanner(
                    message:
                        'Private/Incognito tabs and protected apps block Android screen capture (FLAG_SECURE). AI image detection works on normal browser tabs and standard apps.',
                    accentColor: NightGuardColors.amber,
                    isAlert: true,
                  ),
                ],
                if (state.errorMessage != null) ...[
                  const SizedBox(height: 14),
                  InfoBanner(
                    message: state.errorMessage!,
                    accentColor: NightGuardColors.crimson,
                    isAlert: true,
                  ),
                  if (_permissionFixLabel(state.errorCode) != null) ...[
                    const SizedBox(height: 8),
                    OutlinedButton.icon(
                      onPressed: () => _handlePermissionFix(
                        context,
                        state.errorCode!,
                        detoxCubit,
                      ),
                      icon: const Icon(Icons.build_circle_outlined, size: 18),
                      label: Text(_permissionFixLabel(state.errorCode)!),
                      style: OutlinedButton.styleFrom(
                        foregroundColor: NightGuardColors.amber,
                        side: BorderSide(
                          color: NightGuardColors.amber.withValues(alpha: 0.45),
                        ),
                        padding: const EdgeInsets.symmetric(vertical: 11),
                      ),
                    ),
                  ],
                ],
                const SizedBox(height: 16),
                FilledButton.icon(
                  onPressed:
                      state.isBusy ||
                          (status.isRunning && effectiveSessionActive)
                      ? null
                      : cubit.toggleGuard,
                  icon: Icon(
                    status.isRunning
                        ? Icons.stop_circle_outlined
                        : Icons.play_circle_outline_rounded,
                  ),
                  label: Text(
                    status.isRunning
                        ? 'Stop AI Screen Guard'
                        : 'Start AI Screen Guard',
                    style: const TextStyle(fontWeight: FontWeight.w700),
                  ),
                  style: FilledButton.styleFrom(
                    backgroundColor: status.isRunning
                        ? NightGuardColors.crimson
                        : NightGuardColors.indigo,
                    padding: const EdgeInsets.symmetric(vertical: 14),
                  ),
                ),
                const SizedBox(height: 14),
                SurfaceCard(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 14,
                    vertical: 10,
                  ),
                  borderRadius: 16,
                  backgroundColor: NightGuardColors.canvas,
                  child: Row(
                    children: [
                      const Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              'Strict Mode',
                              style: TextStyle(
                                fontWeight: FontWeight.w600,
                                fontSize: 14,
                                color: NightGuardColors.textPrimary,
                              ),
                            ),
                            SizedBox(height: 2),
                            Text(
                              'Also blocks high-confidence exposed buttocks (>=78%, >=1.5% area).',
                              style: TextStyle(
                                fontSize: 12,
                                color: NightGuardColors.textSecondary,
                              ),
                            ),
                          ],
                        ),
                      ),
                      Switch(
                        value: status.isStrictMode,
                        onChanged: effectiveSessionActive
                            ? null
                            : (val) => cubit.setStrictMode(
                                val,
                                isSessionActive: effectiveSessionActive,
                              ),
                        activeThumbColor: NightGuardColors.textPrimary,
                        activeTrackColor: NightGuardColors.indigo,
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 14),
                SurfaceCard(
                  padding: const EdgeInsets.all(14),
                  borderRadius: 16,
                  backgroundColor: NightGuardColors.canvas,
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Wrap(
                        spacing: 16,
                        runSpacing: 10,
                        children: [
                          _MetricItem(
                            label: 'Capture',
                            value: status.captureMode.isEmpty
                                ? 'Standby'
                                : (status.captureMode.contains('Silent')
                                      ? 'Silent'
                                      : 'Projection'),
                          ),
                          _MetricItem(
                            label: 'Cadence',
                            value: status.formattedCadence,
                          ),
                          _MetricItem(
                            label: 'Blocked',
                            value: '${status.blocksTriggered}',
                          ),
                        ],
                      ),
                      const SizedBox(height: 12),
                      InkWell(
                        onTap: () {
                          setState(() {
                            _showDiagnostics = !_showDiagnostics;
                          });
                        },
                        borderRadius: BorderRadius.circular(10),
                        child: Padding(
                          padding: const EdgeInsets.symmetric(vertical: 4),
                          child: Row(
                            children: [
                              const Icon(
                                Icons.analytics_outlined,
                                size: 16,
                                color: NightGuardColors.textSecondary,
                              ),
                              const SizedBox(width: 6),
                              const Expanded(
                                child: Text(
                                  'Diagnostics',
                                  style: TextStyle(
                                    fontSize: 13,
                                    fontWeight: FontWeight.w600,
                                    color: NightGuardColors.textSecondary,
                                  ),
                                ),
                              ),
                              Icon(
                                _showDiagnostics
                                    ? Icons.expand_less_rounded
                                    : Icons.expand_more_rounded,
                                size: 20,
                                color: NightGuardColors.textSecondary,
                              ),
                            ],
                          ),
                        ),
                      ),
                      if (_showDiagnostics) ...[
                        const Divider(height: 16),
                        Wrap(
                          spacing: 16,
                          runSpacing: 10,
                          children: [
                            _MetricItem(
                              label: 'Captured',
                              value: '${status.framesCaptured}',
                            ),
                            _MetricItem(
                              label: 'Evaluated',
                              value: '${status.framesEvaluated}',
                            ),
                            _MetricItem(
                              label: 'Secure Skipped',
                              value: '${status.framesSkippedSecure}',
                            ),
                            _MetricItem(
                              label: 'Last Score',
                              value:
                                  '${(status.lastMaxScore * 100).toStringAsFixed(0)}%',
                            ),
                            _MetricItem(
                              label: 'Inference',
                              value: '${status.lastInferenceMs}ms',
                            ),
                            _MetricItem(
                              label: 'Model RAM',
                              value: status.modelLoaded ? 'Warm' : 'Idle',
                            ),
                          ],
                        ),
                        const SizedBox(height: 10),
                        Text(
                          'Last App: ${status.lastForegroundApp.isEmpty ? 'Waiting for browser/social app...' : status.lastForegroundApp}',
                          style: const TextStyle(
                            fontSize: 11.5,
                            color: NightGuardColors.textSecondary,
                          ),
                        ),
                        if (status.lastTopLabel.isNotEmpty) ...[
                          const SizedBox(height: 4),
                          Text(
                            'Last Class: ${status.lastTopLabel}',
                            style: const TextStyle(
                              fontSize: 11.5,
                              color: NightGuardColors.gold,
                            ),
                          ),
                        ],
                      ],
                    ],
                  ),
                ),
                const SizedBox(height: 14),
                OutlinedButton.icon(
                  onPressed: cubit.openOemBatterySettings,
                  icon: const Icon(Icons.battery_saver_rounded, size: 18),
                  label: Text(
                    '${status.oemManufacturer} Battery & Autostart Settings',
                  ),
                  style: OutlinedButton.styleFrom(
                    foregroundColor: NightGuardColors.gold,
                    side: BorderSide(
                      color: NightGuardColors.gold.withValues(alpha: 0.45),
                    ),
                    padding: const EdgeInsets.symmetric(vertical: 14),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  String? _permissionFixLabel(String? errorCode) {
    return switch (errorCode) {
      'OVERLAY_PERMISSION_REQUIRED' => 'Grant Display Over Apps',
      'ACCESSIBILITY_PERMISSION_REQUIRED' => 'Enable Accessibility Service',
      'FOREGROUND_DETECTOR_REQUIRED' => 'Open Protection Setup',
      _ => null,
    };
  }

  void _handlePermissionFix(
    BuildContext context,
    String errorCode,
    DetoxCubit? detoxCubit,
  ) {
    if (errorCode == 'OVERLAY_PERMISSION_REQUIRED' && detoxCubit != null) {
      detoxCubit.requestPermission(DetoxPermission.overlay);
      return;
    }
    if (errorCode == 'ACCESSIBILITY_PERMISSION_REQUIRED' &&
        detoxCubit != null) {
      detoxCubit.requestPermission(DetoxPermission.accessibility);
      return;
    }
    if (detoxCubit != null) {
      Navigator.pop(context);
      PermissionsBottomSheet.show(context);
    }
  }
}

class _MetricItem extends StatelessWidget {
  final String label;
  final String value;

  const _MetricItem({required this.label, required this.value});

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: 92,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            label,
            style: const TextStyle(
              fontSize: 11,
              color: NightGuardColors.textMuted,
            ),
          ),
          const SizedBox(height: 2),
          Text(
            value,
            style: const TextStyle(
              fontSize: 14,
              fontWeight: FontWeight.w700,
              color: NightGuardColors.textPrimary,
            ),
          ),
        ],
      ),
    );
  }
}
