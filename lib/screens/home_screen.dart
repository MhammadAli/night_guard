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

class _HomeScreenState extends State<HomeScreen> {
  Timer? _timer;
  Duration _remainingTime = Duration.zero;

  @override
  void initState() {
    super.initState();
    _startTimer();
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  void _startTimer() {
    _timer = Timer.periodic(const Duration(seconds: 1), (_) {
      if (mounted) {
        final state = context.read<DetoxCubit>().state;
        if (state.isActive) {
          final endTime = TimeUtils.getActiveEndTime(state.startTime, state.endTime);
          final diff = endTime.difference(DateTime.now());
          setState(() {
             _remainingTime = diff;
          });
        }
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Detox Home'),
        actions: [
          IconButton(
            icon: const Icon(Icons.settings),
            onPressed: () {
              Navigator.push(context, MaterialPageRoute(builder: (_) => const ScheduleScreen()));
            },
          )
        ],
      ),
      body: BlocConsumer<DetoxCubit, DetoxCubitState>(
        listener: (context, state) {
          if (state.isActive) {
            // Update immediately without waiting for next tick
            final endTime = TimeUtils.getActiveEndTime(state.startTime, state.endTime);
            setState(() {
              _remainingTime = endTime.difference(DateTime.now());
            });
          }
        },
        builder: (context, state) {
          if (state.isLoading) {
            return const Center(child: CircularProgressIndicator());
          }

          return Padding(
            padding: const EdgeInsets.all(16.0),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                _buildPermissionWarnings(context, state),
                Expanded(
                  child: Center(
                    child: Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        if (state.isActive) ...[
                          const Icon(Icons.shield, size: 64, color: Colors.red),
                          const SizedBox(height: 16),
                          const Text(
                            "DETOX ACTIVE",
                            style: TextStyle(fontSize: 24, fontWeight: FontWeight.bold, color: Colors.red),
                          ),
                          const SizedBox(height: 8),
                          Text(
                            TimeUtils.formatDuration(_remainingTime),
                            style: const TextStyle(fontSize: 48, fontWeight: FontWeight.bold),
                          ),
                          const SizedBox(height: 8),
                          Text("Until ${TimeUtils.formatTime(context, state.endTime)}"),
                        ] else ...[
                          const Icon(Icons.shield_outlined, size: 64, color: Colors.green),
                          const SizedBox(height: 16),
                          const Text(
                            "Detox Inactive",
                            style: TextStyle(fontSize: 24, fontWeight: FontWeight.bold, color: Colors.green),
                          ),
                          const SizedBox(height: 16),
                          if (state.isScheduled) ...[
                            Text(
                              "Next session starts at ${TimeUtils.formatTime(context, state.startTime)}",
                              style: const TextStyle(fontSize: 18),
                              textAlign: TextAlign.center,
                            ),
                            const SizedBox(height: 8),
                            Text(
                              "Schedule: ${TimeUtils.formatTime(context, state.startTime)} - ${TimeUtils.formatTime(context, state.endTime)}",
                              style: const TextStyle(fontSize: 14, color: Colors.grey),
                            ),
                          ] else
                            const Text(
                              "No schedule set. Tap the settings icon to configure.",
                              style: TextStyle(fontSize: 16),
                              textAlign: TextAlign.center,
                            ),
                        ],
                      ],
                    ),
                  ),
                ),
              ],
            ),
          );
        },
      ),
    );
  }

  Widget _buildPermissionWarnings(BuildContext context, DetoxCubitState state) {
    List<Widget> warnings = [];

    if (!state.hasOverlayPermission) {
      warnings.add(_warningCard(
        "Overlay Permission Required", 
        "Required to display the detox block screen.", 
        "Fix", 
        () => context.read<DetoxCubit>().requestOverlayPermission()
      ));
    }

    if (!state.canScheduleExact) {
      warnings.add(_warningCard(
        "Exact Alarms Required", 
        "Required to start the detox at exactly the right time.", 
        "Fix", 
        () => context.read<DetoxCubit>().requestExactAlarmPermission()
      ));
    }

    if (warnings.isEmpty) return const SizedBox.shrink();

    return Column(children: warnings);
  }

  Widget _warningCard(String title, String subtitle, String action, VoidCallback onTap) {
    return Card(
      color: Colors.red.shade100,
      margin: const EdgeInsets.only(bottom: 8),
      child: ListTile(
        leading: const Icon(Icons.warning, color: Colors.red),
        title: Text(title, style: const TextStyle(fontWeight: FontWeight.bold, color: Colors.red)),
        subtitle: Text(subtitle),
        trailing: ElevatedButton(
          onPressed: onTap,
          child: Text(action),
        ),
      ),
    );
  }
}
