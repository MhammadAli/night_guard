import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../cubit/detox_cubit.dart';
import '../cubit/detox_state.dart';
import '../theme/night_guard_theme.dart';
import '../utils/time_utils.dart';
import 'schedule_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen>
    with SingleTickerProviderStateMixin {
  Timer? _timer;
  Duration _remainingTime = Duration.zero;
  late AnimationController _pulseController;
  late Animation<double> _pulseAnimation;

  @override
  void initState() {
    super.initState();
    _startTimer();
    _pulseController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 1400),
    )..repeat(reverse: true);
    _pulseAnimation = Tween<double>(begin: 0.96, end: 1.06).animate(
      CurvedAnimation(parent: _pulseController, curve: Curves.easeInOut),
    );
  }

  @override
  void dispose() {
    _timer?.cancel();
    _pulseController.dispose();
    super.dispose();
  }

  void _startTimer() {
    _timer = Timer.periodic(const Duration(seconds: 1), (_) {
      if (!mounted) return;
      final state = context.read<DetoxCubit>().state;
      if (state.isActive) {
        final endTime = TimeUtils.getActiveEndTime(
          state.startTime,
          state.endTime,
        );
        final diff = endTime.difference(DateTime.now());
        setState(() {
          _remainingTime = diff.isNegative ? Duration.zero : diff;
        });
      }
    });
  }

  List<_PermissionItem> _permissionItems(
    BuildContext context,
    DetoxCubitState state,
  ) {
    final cubit = context.read<DetoxCubit>();
    return [
      _PermissionItem(
        title: 'Display Over Other Apps',
        subtitle: 'Required to show the full-screen lock & block overlay.',
        actionLabel: 'Grant',
        icon: Icons.layers_outlined,
        isGranted: state.hasOverlayPermission,
        onRequest: cubit.requestOverlayPermission,
      ),
      _PermissionItem(
        title: 'Accessibility Service',
        subtitle:
            'Monitors browsers for blocked sites and protects Night Guard settings.',
        actionLabel: 'Enable',
        icon: Icons.accessibility_new_rounded,
        isGranted: state.hasAccessibilityPermission,
        onRequest: cubit.requestAccessibilityPermission,
      ),
      _PermissionItem(
        title: 'Usage Access',
        subtitle: 'Watchdog fallback to detect and block tampering attempts.',
        actionLabel: 'Grant',
        icon: Icons.query_stats_rounded,
        isGranted: state.hasUsageStatsPermission,
        onRequest: cubit.requestUsageStatsPermission,
      ),
      _PermissionItem(
        title: 'Exact Alarms',
        subtitle: 'Ensures your scheduled detox window starts right on time.',
        actionLabel: 'Grant',
        icon: Icons.alarm_on_rounded,
        isGranted: state.canScheduleExact,
        onRequest: cubit.requestExactAlarmPermission,
      ),
      _PermissionItem(
        title: 'Battery Optimization',
        subtitle: 'Keeps Night Guard reliable in the background overnight.',
        actionLabel: 'Allow',
        icon: Icons.battery_charging_full_rounded,
        isGranted: state.isIgnoringBatteryOptimizations,
        onRequest: cubit.requestIgnoreBatteryOptimizations,
      ),
    ];
  }

  void _openScheduleScreen() {
    Navigator.push(
      context,
      MaterialPageRoute(builder: (_) => const ScheduleScreen()),
    );
  }

  void _openPermissionsSheet() {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: NightGuardColors.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(28)),
        side: BorderSide(color: NightGuardColors.border),
      ),
      builder: (sheetContext) {
        return BlocBuilder<DetoxCubit, DetoxCubitState>(
          builder: (context, state) {
            final items = _permissionItems(context, state);
            final grantedCount = items.where((item) => item.isGranted).length;
            return SafeArea(
              child: Padding(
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
                            'Protection Setup',
                            style: TextStyle(
                              fontSize: 20,
                              fontWeight: FontWeight.bold,
                              color: NightGuardColors.textPrimary,
                            ),
                          ),
                        ),
                        _StatusPill(
                          label: '$grantedCount/${items.length} Ready',
                          color: grantedCount == items.length
                              ? NightGuardColors.emerald
                              : NightGuardColors.amber,
                        ),
                      ],
                    ),
                    const SizedBox(height: 6),
                    const Text(
                      'Grant these system permissions so Night Guard stays active and tamper-resistant.',
                      style: TextStyle(
                        fontSize: 13,
                        color: NightGuardColors.textSecondary,
                      ),
                    ),
                    const SizedBox(height: 16),
                    Flexible(
                      child: ListView.separated(
                        shrinkWrap: true,
                        itemCount: items.length,
                        separatorBuilder: (_, _) => const SizedBox(height: 10),
                        itemBuilder: (context, index) =>
                            _PermissionRow(item: items[index]),
                      ),
                    ),
                  ],
                ),
              ),
            );
          },
        );
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    return BlocConsumer<DetoxCubit, DetoxCubitState>(
      listener: (context, state) {
        if (state.isActive) {
          final endTime = TimeUtils.getActiveEndTime(
            state.startTime,
            state.endTime,
          );
          final diff = endTime.difference(DateTime.now());
          setState(() {
            _remainingTime = diff.isNegative ? Duration.zero : diff;
          });
        }
      },
      builder: (context, state) {
        final items = _permissionItems(context, state);
        final missingCount = items.where((item) => !item.isGranted).length;

        return Scaffold(
          appBar: AppBar(
            title: Row(
              children: [
                Container(
                  width: 36,
                  height: 36,
                  decoration: BoxDecoration(
                    gradient: LinearGradient(
                      colors: state.isActive
                          ? [NightGuardColors.crimson, const Color(0xFF991B1B)]
                          : [NightGuardColors.indigo, const Color(0xFF312E81)],
                      begin: Alignment.topLeft,
                      end: Alignment.bottomRight,
                    ),
                    borderRadius: BorderRadius.circular(11),
                    border: Border.all(
                      color: state.isActive
                          ? NightGuardColors.crimson.withValues(alpha: 0.5)
                          : NightGuardColors.gold.withValues(alpha: 0.35),
                    ),
                  ),
                  child: Icon(
                    state.isActive
                        ? Icons.lock_rounded
                        : Icons.nightlight_round,
                    size: 19,
                    color: state.isActive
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
            ),
            actions: [
              if (!state.isActive && !state.isLoading)
                Padding(
                  padding: const EdgeInsets.only(right: 12),
                  child: TextButton.icon(
                    onPressed: _openScheduleScreen,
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
                    onRefresh: () => context.read<DetoxCubit>().refresh(),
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
                              mainAxisAlignment: missingCount > 0
                                  ? MainAxisAlignment.spaceBetween
                                  : MainAxisAlignment.center,
                              children: [
                                if (missingCount > 0) ...[
                                  _SetupBanner(
                                    totalCount: items.length,
                                    missingCount: missingCount,
                                    onTap: _openPermissionsSheet,
                                  ),
                                  const SizedBox(height: 20),
                                ],
                                if (state.isActive)
                                  _buildActiveState(context, state)
                                else
                                  _buildInactiveState(
                                    context,
                                    state,
                                    missingCount == 0,
                                  ),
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

  Widget _buildActiveState(BuildContext context, DetoxCubitState state) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 32),
      decoration: BoxDecoration(
        gradient: LinearGradient(
          colors: [
            NightGuardColors.crimson.withValues(alpha: 0.16),
            NightGuardColors.surface,
          ],
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
        ),
        borderRadius: BorderRadius.circular(28),
        border: Border.all(
          color: NightGuardColors.crimson.withValues(alpha: 0.4),
        ),
      ),
      child: Column(
        children: [
          ScaleTransition(
            scale: _pulseAnimation,
            child: Container(
              width: 104,
              height: 104,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                color: NightGuardColors.crimson.withValues(alpha: 0.14),
                border: Border.all(
                  color: NightGuardColors.crimson.withValues(alpha: 0.45),
                  width: 2,
                ),
                boxShadow: [
                  BoxShadow(
                    color: NightGuardColors.crimson.withValues(alpha: 0.25),
                    blurRadius: 28,
                    spreadRadius: 2,
                  ),
                ],
              ),
              child: const Icon(
                Icons.shield_rounded,
                size: 52,
                color: NightGuardColors.crimson,
              ),
            ),
          ),
          const SizedBox(height: 24),
          const _StatusPill(
            label: 'DETOX LOCKDOWN ACTIVE',
            color: NightGuardColors.crimson,
          ),
          const SizedBox(height: 24),
          Container(
            width: double.infinity,
            padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 22),
            decoration: BoxDecoration(
              color: NightGuardColors.canvas,
              borderRadius: BorderRadius.circular(20),
              border: Border.all(color: NightGuardColors.border),
            ),
            child: FittedBox(
              fit: BoxFit.scaleDown,
              child: Text(
                TimeUtils.formatDuration(_remainingTime),
                textAlign: TextAlign.center,
                style: const TextStyle(
                  fontSize: 52,
                  fontWeight: FontWeight.w800,
                  fontFamily: 'monospace',
                  letterSpacing: 2,
                  color: NightGuardColors.textPrimary,
                  fontFeatures: [FontFeature.tabularFigures()],
                ),
              ),
            ),
          ),
          const SizedBox(height: 20),
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              const Icon(
                Icons.wb_sunny_outlined,
                size: 18,
                color: NightGuardColors.gold,
              ),
              const SizedBox(width: 8),
              Text(
                'Session ends at ${TimeUtils.formatTime(context, state.endTime)}',
                style: const TextStyle(
                  fontSize: 15,
                  color: NightGuardColors.textPrimary,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ],
          ),
          const SizedBox(height: 8),
          const Text(
            'Device is locked down. Rest well.',
            style: TextStyle(
              fontSize: 13,
              color: NightGuardColors.textSecondary,
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildInactiveState(
    BuildContext context,
    DetoxCubitState state,
    bool allPermissionsReady,
  ) {
    final accent = allPermissionsReady
        ? NightGuardColors.emerald
        : NightGuardColors.amber;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Column(
          children: [
            Container(
              width: 88,
              height: 88,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                color: NightGuardColors.surface,
                border: Border.all(color: accent.withValues(alpha: 0.4), width: 1.5),
                boxShadow: [
                  BoxShadow(
                    color: NightGuardColors.indigo.withValues(alpha: 0.25),
                    blurRadius: 24,
                    spreadRadius: 2,
                  ),
                ],
              ),
              child: Stack(
                alignment: Alignment.center,
                children: [
                  Icon(Icons.shield_outlined, size: 48, color: accent),
                  const Icon(Icons.nightlight_round, size: 20, color: NightGuardColors.gold),
                ],
              ),
            ),
            const SizedBox(height: 18),
            const Text(
              'Detox Inactive',
              style: TextStyle(
                fontSize: 26,
                fontWeight: FontWeight.w800,
                color: NightGuardColors.textPrimary,
                letterSpacing: -0.4,
              ),
            ),
          ],
        ),
        const SizedBox(height: 28),

        // Schedule Summary / Empty Card
        if (state.isScheduled)
          _buildScheduledCard(context, state)
        else
          _buildEmptyScheduleCard(),
      ],
    );
  }

  Widget _buildScheduledCard(BuildContext context, DetoxCubitState state) {
    final durationLabel = TimeUtils.formatWindowDuration(
      state.startTime,
      state.endTime,
    );

    return Container(
      padding: const EdgeInsets.all(22),
      decoration: BoxDecoration(
        color: NightGuardColors.surface,
        borderRadius: BorderRadius.circular(24),
        border: Border.all(color: NightGuardColors.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              const Icon(
                Icons.schedule_rounded,
                size: 18,
                color: NightGuardColors.gold,
              ),
              const SizedBox(width: 8),
              const Expanded(
                child: Text(
                  'Next Detox Session',
                  style: TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                    color: NightGuardColors.textSecondary,
                  ),
                ),
              ),
              Container(
                padding: const EdgeInsets.symmetric(
                  horizontal: 10,
                  vertical: 4,
                ),
                decoration: BoxDecoration(
                  color: NightGuardColors.indigo.withValues(alpha: 0.16),
                  borderRadius: BorderRadius.circular(20),
                  border: Border.all(
                    color: NightGuardColors.indigo.withValues(alpha: 0.4),
                  ),
                ),
                child: Text(
                  durationLabel,
                  style: const TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w700,
                    color: NightGuardColors.indigoSoft,
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 14),
          Text(
            TimeUtils.formatTime(context, state.startTime),
            style: const TextStyle(
              fontSize: 36,
              fontWeight: FontWeight.w800,
              color: NightGuardColors.textPrimary,
              letterSpacing: -0.5,
            ),
          ),
          const SizedBox(height: 16),
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
            decoration: BoxDecoration(
              color: NightGuardColors.canvas,
              borderRadius: BorderRadius.circular(14),
              border: Border.all(color: NightGuardColors.border),
            ),
            child: Row(
              children: [
                const Icon(
                  Icons.nightlight_round,
                  size: 16,
                  color: NightGuardColors.indigoSoft,
                ),
                const SizedBox(width: 6),
                Text(
                  TimeUtils.formatTime(context, state.startTime),
                  style: const TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                    color: NightGuardColors.textPrimary,
                  ),
                ),
                const Expanded(
                  child: Padding(
                    padding: EdgeInsets.symmetric(horizontal: 10),
                    child: Divider(thickness: 1),
                  ),
                ),
                const Icon(
                  Icons.wb_sunny_rounded,
                  size: 16,
                  color: NightGuardColors.gold,
                ),
                const SizedBox(width: 6),
                Text(
                  TimeUtils.formatTime(context, state.endTime),
                  style: const TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                    color: NightGuardColors.textPrimary,
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 14),
          OutlinedButton.icon(
            onPressed: _openScheduleScreen,
            icon: const Icon(Icons.edit_outlined, size: 18),
            label: const Text('Edit Daily Window'),
            style: OutlinedButton.styleFrom(
              foregroundColor: NightGuardColors.textPrimary,
              side: const BorderSide(color: NightGuardColors.border),
              padding: const EdgeInsets.symmetric(vertical: 13),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildEmptyScheduleCard() {
    return Container(
      padding: const EdgeInsets.all(24),
      decoration: BoxDecoration(
        color: NightGuardColors.surface,
        borderRadius: BorderRadius.circular(24),
        border: Border.all(color: NightGuardColors.border),
      ),
      child: Column(
        children: [
          Container(
            width: 52,
            height: 52,
            decoration: BoxDecoration(
              color: NightGuardColors.indigo.withValues(alpha: 0.16),
              borderRadius: BorderRadius.circular(16),
            ),
            child: const Icon(
              Icons.add_alarm_rounded,
              size: 28,
              color: NightGuardColors.indigoSoft,
            ),
          ),
          const SizedBox(height: 14),
          const Text(
            'No Detox Schedule Set',
            style: TextStyle(
              fontSize: 17,
              fontWeight: FontWeight.bold,
              color: NightGuardColors.textPrimary,
            ),
          ),
          const SizedBox(height: 6),
          const Text(
            'Configure a daily bedtime window to lock distractions overnight.',
            textAlign: TextAlign.center,
            style: TextStyle(
              fontSize: 13.5,
              color: NightGuardColors.textSecondary,
              height: 1.4,
            ),
          ),
          const SizedBox(height: 18),
          SizedBox(
            width: double.infinity,
            child: FilledButton.icon(
              onPressed: _openScheduleScreen,
              icon: const Icon(Icons.schedule_rounded, size: 18),
              label: const Text('Set Detox Window'),
              style: FilledButton.styleFrom(
                padding: const EdgeInsets.symmetric(vertical: 14),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _SetupBanner extends StatelessWidget {
  final int totalCount;
  final int missingCount;
  final VoidCallback onTap;

  const _SetupBanner({
    required this.totalCount,
    required this.missingCount,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final isComplete = missingCount == 0;
    final grantedCount = totalCount - missingCount;
    final accent = isComplete
        ? NightGuardColors.emerald
        : NightGuardColors.amber;

    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(18),
      child: Container(
        padding: const EdgeInsets.all(16),
        decoration: BoxDecoration(
          color: accent.withValues(alpha: 0.08),
          borderRadius: BorderRadius.circular(18),
          border: Border.all(color: accent.withValues(alpha: 0.35)),
        ),
        child: Column(
          children: [
            Row(
              children: [
                Container(
                  width: 38,
                  height: 38,
                  decoration: BoxDecoration(
                    color: accent.withValues(alpha: 0.16),
                    borderRadius: BorderRadius.circular(11),
                  ),
                  child: Icon(
                    isComplete
                        ? Icons.verified_user_rounded
                        : Icons.warning_amber_rounded,
                    color: accent,
                    size: 20,
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        isComplete
                            ? 'All System Guards Active'
                            : 'Protection Setup ($grantedCount/$totalCount)',
                        style: const TextStyle(
                          fontWeight: FontWeight.w700,
                          fontSize: 14.5,
                          color: NightGuardColors.textPrimary,
                        ),
                      ),
                      const SizedBox(height: 2),
                      Text(
                        isComplete
                            ? 'Tap to review system permissions'
                            : '$missingCount permission${missingCount > 1 ? 's' : ''} needed for full protection',
                        style: const TextStyle(
                          fontSize: 12.5,
                          color: NightGuardColors.textSecondary,
                        ),
                      ),
                    ],
                  ),
                ),
                const SizedBox(width: 8),
                Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 12,
                    vertical: 7,
                  ),
                  decoration: BoxDecoration(
                    color: accent.withValues(alpha: 0.18),
                    borderRadius: BorderRadius.circular(10),
                  ),
                  child: Text(
                    isComplete ? 'View' : 'Fix Now',
                    style: TextStyle(
                      fontSize: 12.5,
                      fontWeight: FontWeight.w700,
                      color: accent,
                    ),
                  ),
                ),
              ],
            ),
            if (!isComplete) ...[
              const SizedBox(height: 12),
              ClipRRect(
                borderRadius: BorderRadius.circular(4),
                child: LinearProgressIndicator(
                  value: grantedCount / totalCount,
                  minHeight: 5,
                  backgroundColor: NightGuardColors.canvas,
                  valueColor: AlwaysStoppedAnimation<Color>(accent),
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }
}

class _PermissionItem {
  final String title;
  final String subtitle;
  final String actionLabel;
  final IconData icon;
  final bool isGranted;
  final Future<void> Function() onRequest;

  const _PermissionItem({
    required this.title,
    required this.subtitle,
    required this.actionLabel,
    required this.icon,
    required this.isGranted,
    required this.onRequest,
  });
}

class _PermissionRow extends StatelessWidget {
  final _PermissionItem item;

  const _PermissionRow({required this.item});

  @override
  Widget build(BuildContext context) {
    final accent = item.isGranted
        ? NightGuardColors.emerald
        : NightGuardColors.amber;

    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: NightGuardColors.canvas,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(
          color: item.isGranted
              ? NightGuardColors.emerald.withValues(alpha: 0.25)
              : NightGuardColors.border,
        ),
      ),
      child: Row(
        children: [
          Container(
            width: 40,
            height: 40,
            decoration: BoxDecoration(
              color: accent.withValues(alpha: 0.14),
              borderRadius: BorderRadius.circular(12),
            ),
            child: Icon(item.icon, color: accent, size: 20),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  item.title,
                  style: const TextStyle(
                    fontWeight: FontWeight.w600,
                    fontSize: 14,
                    color: NightGuardColors.textPrimary,
                  ),
                ),
                const SizedBox(height: 2),
                Text(
                  item.subtitle,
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
          if (item.isGranted)
            const Icon(
              Icons.check_circle_rounded,
              color: NightGuardColors.emerald,
              size: 24,
            )
          else
            FilledButton(
              onPressed: item.onRequest,
              style: FilledButton.styleFrom(
                backgroundColor: NightGuardColors.indigo,
                padding: const EdgeInsets.symmetric(
                  horizontal: 14,
                  vertical: 8,
                ),
                minimumSize: const Size(0, 36),
              ),
              child: Text(
                item.actionLabel,
                style: const TextStyle(fontSize: 12.5),
              ),
            ),
        ],
      ),
    );
  }
}

class _StatusPill extends StatelessWidget {
  final String label;
  final Color color;

  const _StatusPill({required this.label, required this.color});

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.14),
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: color.withValues(alpha: 0.4)),
      ),
      child: Text(
        label,
        style: TextStyle(
          fontSize: 11.5,
          fontWeight: FontWeight.w700,
          letterSpacing: 0.9,
          color: color,
        ),
      ),
    );
  }
}
