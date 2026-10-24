import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../cubit/detox_cubit.dart';
import '../cubit/detox_state.dart';
import '../utils/time_utils.dart';
import 'schedule_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> with SingleTickerProviderStateMixin {
  Timer? _timer;
  Duration _remainingTime = Duration.zero;
  late AnimationController _pulseController;
  late Animation<double> _pulseAnimation;

  @override
  void initState() {
    super.initState();
    _startTimer();
    _pulseController = AnimationController(vsync: this, duration: const Duration(seconds: 1))..repeat(reverse: true);
    _pulseAnimation = Tween<double>(begin: 1.0, end: 1.1).animate(_pulseController);
  }

  @override
  void dispose() {
    _timer?.cancel();
    _pulseController.dispose();
    super.dispose();
  }

  void _startTimer() {
    _timer = Timer.periodic(const Duration(seconds: 1), (_) {
      if (mounted) {
        final state = context.read<DetoxCubit>().state;
        if (state.isActive) {
          final endTime = TimeUtils.getActiveEndTime(state.startTime, state.endTime);
          final diff = endTime.difference(DateTime.now());
          if (diff.isNegative) {
            // It will be re-synced by the native event shortly, just show 0
            setState(() => _remainingTime = Duration.zero);
          } else {
            setState(() => _remainingTime = diff);
          }
        }
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    return BlocConsumer<DetoxCubit, DetoxCubitState>(
      listener: (context, state) {
        if (state.isActive) {
          final endTime = TimeUtils.getActiveEndTime(state.startTime, state.endTime);
          final diff = endTime.difference(DateTime.now());
          setState(() {
            _remainingTime = diff.isNegative ? Duration.zero : diff;
          });
        }
      },
      builder: (context, state) {
        return Scaffold(
          backgroundColor: state.isActive ? Colors.red.shade50 : Colors.grey.shade50,
          appBar: AppBar(
            title: const Text('Night Guard', style: TextStyle(fontWeight: FontWeight.w600)),
            backgroundColor: state.isActive ? Colors.red.shade100 : Colors.white,
            elevation: 0,
            actions: [
              // Hide settings entirely if active
              if (!state.isActive && !state.isLoading)
                IconButton(
                  icon: const Icon(Icons.settings),
                  onPressed: () {
                    Navigator.push(context, MaterialPageRoute(builder: (_) => const ScheduleScreen()));
                  },
                )
            ],
          ),
          body: state.isLoading 
            ? const Center(child: CircularProgressIndicator())
            : SafeArea(
                child: Padding(
                  padding: const EdgeInsets.all(16.0),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      _buildPermissionWarnings(context, state),
                      Expanded(
                        child: state.isActive ? _buildActiveState(context, state) : _buildInactiveState(context, state),
                      ),
                    ],
                  ),
                ),
              ),
        );
      },
    );
  }

  Widget _buildActiveState(BuildContext context, DetoxCubitState state) {
    return Center(
      child: SingleChildScrollView(
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
          ScaleTransition(
            scale: _pulseAnimation,
            child: const Icon(Icons.shield, size: 100, color: Colors.red),
          ),
          const SizedBox(height: 32),
          const Text(
            "DETOX ACTIVE",
            style: TextStyle(fontSize: 28, fontWeight: FontWeight.bold, color: Colors.red, letterSpacing: 2),
          ),
          const SizedBox(height: 16),
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 32, vertical: 16),
            decoration: BoxDecoration(
              color: Colors.white,
              borderRadius: BorderRadius.circular(16),
              boxShadow: const [BoxShadow(color: Colors.black12, blurRadius: 10, spreadRadius: 2)],
            ),
            child: Text(
              TimeUtils.formatDuration(_remainingTime),
              style: const TextStyle(fontSize: 56, fontWeight: FontWeight.w900, fontFamily: 'monospace'),
            ),
          ),
          const SizedBox(height: 24),
          Text(
            "Session ends at ${TimeUtils.formatTime(context, state.endTime)}",
            style: const TextStyle(fontSize: 16, color: Colors.black54, fontWeight: FontWeight.w500),
          ),
          const SizedBox(height: 8),
          const Text(
            "Device is locked down.",
            style: TextStyle(fontSize: 14, color: Colors.black38),
          ),
        ],
        ),
      ),
    );
  }

  Widget _buildInactiveState(BuildContext context, DetoxCubitState state) {
    return Center(
      child: SingleChildScrollView(
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
          Icon(Icons.shield_outlined, size: 80, color: Colors.green.shade300),
          const SizedBox(height: 24),
          Text(
            "Detox Inactive",
            style: TextStyle(fontSize: 28, fontWeight: FontWeight.bold, color: Colors.green.shade700),
          ),
          const SizedBox(height: 32),
          if (state.isScheduled) ...[
            Card(
              elevation: 2,
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
              child: Padding(
                padding: const EdgeInsets.all(24.0),
                child: Column(
                  children: [
                    const Text("Next session starts at", style: TextStyle(fontSize: 16, color: Colors.black54)),
                    const SizedBox(height: 8),
                    Text(
                      TimeUtils.formatTime(context, state.startTime),
                      style: const TextStyle(fontSize: 36, fontWeight: FontWeight.bold),
                    ),
                    const Padding(
                      padding: EdgeInsets.symmetric(vertical: 16.0),
                      child: Divider(),
                    ),
                    Row(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        const Icon(Icons.schedule, size: 16, color: Colors.black54),
                        const SizedBox(width: 8),
                        Text(
                          "${TimeUtils.formatTime(context, state.startTime)} to ${TimeUtils.formatTime(context, state.endTime)}",
                          style: const TextStyle(fontSize: 14, color: Colors.black87, fontWeight: FontWeight.w500),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
            ),
          ] else ...[
            Card(
              elevation: 0,
              color: Colors.blue.shade50,
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
              child: const Padding(
                padding: EdgeInsets.all(32.0),
                child: Column(
                  children: [
                    Icon(Icons.add_alarm, size: 48, color: Colors.blue),
                    SizedBox(height: 16),
                    Text(
                      "No schedule set",
                      style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold, color: Colors.blue),
                    ),
                    SizedBox(height: 8),
                    Text(
                      "Tap the settings icon in the top right to configure your daily detox window.",
                      textAlign: TextAlign.center,
                      style: TextStyle(color: Colors.black54),
                    ),
                  ],
                ),
              ),
            ),
          ],
        ],
        ),
      ),
    );
  }

  Widget _buildPermissionWarnings(BuildContext context, DetoxCubitState state) {
    List<Widget> warnings = [];

    if (!state.hasOverlayPermission) {
      warnings.add(_warningCard(
        "Action Required", 
        "Allow Night Guard to display over other apps to block usage.", 
        "Grant", 
        () => context.read<DetoxCubit>().requestOverlayPermission()
      ));
    }

    if (!state.canScheduleExact) {
      warnings.add(_warningCard(
        "Action Required", 
        "Allow exact alarms so your detox starts on time.", 
        "Grant", 
        () => context.read<DetoxCubit>().requestExactAlarmPermission()
      ));
    }

    if (!state.hasAdminPermission) {
      warnings.add(_warningCard(
        "Action Required",
        "Enable device administrator to prevent uninstalling during detox.",
        "Enable",
        () => context.read<DetoxCubit>().requestAdminPermission()
      ));
    }

    if (!state.hasUsageStatsPermission) {
      warnings.add(_warningCard(
        "Action Required",
        "Enable usage access to detect and block uninstallation attempts.",
        "Grant",
        () => context.read<DetoxCubit>().requestUsageStatsPermission()
      ));
    }

    if (!state.isIgnoringBatteryOptimizations) {
      warnings.add(_warningCard(
        "Action Required",
        "Disable battery optimizations to prevent the app from being killed in the background.",
        "Grant",
        () => context.read<DetoxCubit>().requestIgnoreBatteryOptimizations()
      ));
    }

    if (!state.hasAccessibilityPermission) {
      warnings.add(_warningCard(
        "Action Required",
        "Enable accessibility service to detect and prevent unauthorized settings tampering.",
        "Enable",
        () => context.read<DetoxCubit>().requestAccessibilityPermission()
      ));
    }

    if (warnings.isEmpty) return const SizedBox.shrink();

    return Column(children: warnings);
  }

  Widget _warningCard(String title, String subtitle, String action, VoidCallback onTap) {
    return Card(
      color: Colors.orange.shade50,
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(12),
        side: BorderSide(color: Colors.orange.shade300, width: 1),
      ),
      margin: const EdgeInsets.only(bottom: 12),
      child: ListTile(
        leading: Icon(Icons.warning_amber_rounded, color: Colors.orange.shade700, size: 32),
        title: Text(title, style: TextStyle(fontWeight: FontWeight.bold, color: Colors.orange.shade900)),
        subtitle: Text(subtitle, style: TextStyle(color: Colors.orange.shade800)),
        trailing: FilledButton.tonal(
          style: FilledButton.styleFrom(
            backgroundColor: Colors.orange.shade100,
            foregroundColor: Colors.orange.shade900,
          ),
          onPressed: onTap,
          child: Text(action),
        ),
      ),
    );
  }
}
