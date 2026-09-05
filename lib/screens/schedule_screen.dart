import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../cubit/detox_cubit.dart';
import '../cubit/detox_state.dart';
import '../utils/time_utils.dart';

class ScheduleScreen extends StatefulWidget {
  const ScheduleScreen({super.key});

  @override
  State<ScheduleScreen> createState() => _ScheduleScreenState();
}

class _ScheduleScreenState extends State<ScheduleScreen> {
  late TimeOfDay _startTime;
  late TimeOfDay _endTime;

  @override
  void initState() {
    super.initState();
    final state = context.read<DetoxCubit>().state;
    _startTime = state.startTime;
    _endTime = state.endTime;
  }

  Future<void> _selectTime(bool isStart) async {
    final initialTime = isStart ? _startTime : _endTime;
    final selectedTime = await showTimePicker(
      context: context,
      initialTime: initialTime,
    );

    if (selectedTime != null && mounted) {
      setState(() {
        if (isStart) {
          _startTime = selectedTime;
        } else {
          _endTime = selectedTime;
        }
      });
    }
  }

  void _saveSchedule() {
    if (_startTime.hour == _endTime.hour && _startTime.minute == _endTime.minute) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Start time and end time cannot be exactly the same.')),
      );
      return;
    }
    
    context.read<DetoxCubit>().saveSchedule(_startTime, _endTime);
    Navigator.pop(context);
  }
  
  void _deleteSchedule() {
    context.read<DetoxCubit>().cancelSchedule();
    Navigator.pop(context);
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Detox Schedule'),
      ),
      body: BlocBuilder<DetoxCubit, DetoxCubitState>(
        builder: (context, state) {
          return Padding(
            padding: const EdgeInsets.all(16.0),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                const Text(
                  "Daily Detox Window",
                  style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
                ),
                const SizedBox(height: 16),
                ListTile(
                  title: const Text("Start Time"),
                  subtitle: Text(TimeUtils.formatTime(context, _startTime)),
                  trailing: const Icon(Icons.edit),
                  onTap: () => _selectTime(true),
                ),
                const Divider(),
                ListTile(
                  title: const Text("End Time"),
                  subtitle: Text(TimeUtils.formatTime(context, _endTime)),
                  trailing: const Icon(Icons.edit),
                  onTap: () => _selectTime(false),
                ),
                const Spacer(),
                if (state.error != null)
                  Padding(
                    padding: const EdgeInsets.only(bottom: 16.0),
                    child: Text(
                      state.error!,
                      style: const TextStyle(color: Colors.red),
                      textAlign: TextAlign.center,
                    ),
                  ),
                ElevatedButton(
                  onPressed: _saveSchedule,
                  style: ElevatedButton.styleFrom(
                    padding: const EdgeInsets.all(16),
                  ),
                  child: const Text("Save Schedule", style: TextStyle(fontSize: 16)),
                ),
                if (state.isScheduled) ...[
                  const SizedBox(height: 16),
                  TextButton(
                    onPressed: _deleteSchedule,
                    style: TextButton.styleFrom(
                      foregroundColor: Colors.red,
                    ),
                    child: const Text("Delete Schedule"),
                  ),
                ]
              ],
            ),
          );
        }
      ),
    );
  }
}
