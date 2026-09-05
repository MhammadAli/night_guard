import 'package:flutter/material.dart';
import 'detox_manager.dart';
import 'dart:async';

void main() {
  runApp(const MainApp());
}

class MainApp extends StatelessWidget {
  const MainApp({super.key});

  @override
  Widget build(BuildContext context) {
    return const MaterialApp(
      home: DetoxTestScreen(),
    );
  }
}

class DetoxTestScreen extends StatefulWidget {
  const DetoxTestScreen({super.key});

  @override
  State<DetoxTestScreen> createState() => _DetoxTestScreenState();
}

class _DetoxTestScreenState extends State<DetoxTestScreen> {
  DetoxState? _state;
  StreamSubscription? _eventSub;
  String _lastEvent = "None";

  @override
  void initState() {
    super.initState();
    _refreshState();
    _eventSub = DetoxManager.detoxEvents.listen((event) {
      if (!mounted) return;
      setState(() {
        _lastEvent = event;
      });
      _refreshState();
    });
  }

  @override
  void dispose() {
    _eventSub?.cancel();
    super.dispose();
  }

  Future<void> _refreshState() async {
    final state = await DetoxManager.getDetoxState();
    if (!mounted) return;
    setState(() {
      _state = state;
    });
  }

  Future<void> _scheduleTest() async {
    // Schedule a test 1 minute from now, lasting 1 minute
    final now = DateTime.now();
    final start = now.add(const Duration(minutes: 1));
    final end = start.add(const Duration(minutes: 1));

    await DetoxManager.scheduleDetox(
      startHour: start.hour,
      startMinute: start.minute,
      endHour: end.hour,
      endMinute: end.minute,
    );
    _refreshState();
  }

  Future<void> _cancel() async {
    await DetoxManager.cancelDetox();
    _refreshState();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Detox Architecture Test')),
      body: Padding(
        padding: const EdgeInsets.all(16.0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (_state != null) ...[
              if (!_state!.canScheduleExact) ...[
                const Text("Exact Alarm Permission Missing!", style: TextStyle(color: Colors.red)),
                ElevatedButton(
                  onPressed: () => DetoxManager.requestExactAlarmPermission(),
                  child: const Text("Request Exact Alarm"),
                ),
                const SizedBox(height: 16),
              ],
              if (!_state!.hasOverlayPermission) ...[
                const Text("Overlay Permission Missing!", style: TextStyle(color: Colors.red)),
                ElevatedButton(
                  onPressed: () => DetoxManager.requestOverlayPermission(),
                  child: const Text("Request Overlay"),
                ),
                const SizedBox(height: 16),
              ],
              Text("Is Scheduled: ${_state!.isScheduled}"),
              Text("Time: ${_state!.startHour.toString().padLeft(2, '0')}:${_state!.startMinute.toString().padLeft(2, '0')} - ${_state!.endHour.toString().padLeft(2, '0')}:${_state!.endMinute.toString().padLeft(2, '0')}"),
              const SizedBox(height: 8),
              Container(
                padding: const EdgeInsets.all(12),
                color: _state!.isActive ? Colors.red.shade100 : Colors.green.shade100,
                child: Text(
                  "Is Active Now: ${_state!.isActive}",
                  style: const TextStyle(fontWeight: FontWeight.bold),
                ),
              ),
            ],
            const SizedBox(height: 16),
            Text("Last Event: $_lastEvent"),
            const SizedBox(height: 32),
            ElevatedButton(
              onPressed: _scheduleTest,
              child: const Text("Schedule Test (In 1 min, lasts 1 min)"),
            ),
            ElevatedButton(
              onPressed: _cancel,
              child: const Text("Cancel Detox"),
            ),
            ElevatedButton(
              onPressed: _refreshState,
              child: const Text("Refresh State"),
            ),
          ],
        ),
      ),
    );
  }
}
