import 'dart:async';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../domain/entities/day_time.dart';
import '../../domain/entities/detox_permission.dart';
import '../../domain/entities/detox_status.dart';
import '../../domain/exceptions/detox_exception.dart';
import '../../domain/repositories/detox_repository.dart';
import '../../domain/usecases/cancel_detox_schedule.dart';
import '../../domain/usecases/get_detox_status.dart';
import '../../domain/usecases/request_detox_permission.dart';
import '../../domain/usecases/save_detox_schedule.dart';
import '../../domain/usecases/watch_detox_events.dart';
import 'detox_state.dart';

/// Coordinates domain use cases and native session event updates for the UI.
class DetoxCubit extends Cubit<DetoxState> {
  final GetDetoxStatus _getDetoxStatus;
  final SaveDetoxSchedule _saveDetoxSchedule;
  final CancelDetoxSchedule _cancelDetoxSchedule;
  final RequestDetoxPermission _requestDetoxPermission;
  final WatchDetoxEvents _watchDetoxEvents;

  StreamSubscription<DetoxSessionEvent>? _eventSubscription;

  DetoxCubit({
    required this._getDetoxStatus,
    required this._saveDetoxSchedule,
    required this._cancelDetoxSchedule,
    required this._requestDetoxPermission,
    required this._watchDetoxEvents,
  }) : super(const DetoxState()) {
    loadInitialStatus();
    _eventSubscription = _watchDetoxEvents().listen((_) => refresh());
  }

  Future<void> loadInitialStatus() async {
    emit(state.copyWith(isLoading: true, clearError: true));
    try {
      final status = await _getDetoxStatus();
      emit(state.copyWith(status: status, isLoading: false, clearError: true));
    } catch (e) {
      emit(state.copyWith(isLoading: false, errorMessage: _formatError(e)));
    }
  }

  Future<void> refresh() async {
    try {
      final status = await _getDetoxStatus();
      emit(state.copyWith(status: status, isLoading: false, clearError: true));
    } catch (e) {
      emit(state.copyWith(isLoading: false, errorMessage: _formatError(e)));
    }
  }

  Future<bool> saveSchedule(DayTime start, DayTime end) {
    return _runScheduleMutation(
      () => _saveDetoxSchedule(
        startTime: start,
        endTime: end,
        isCurrentlyActive: state.status.schedule.isActive,
      ),
    );
  }

  Future<bool> cancelSchedule() {
    return _runScheduleMutation(
      () => _cancelDetoxSchedule(
        isCurrentlyActive: state.status.schedule.isActive,
      ),
    );
  }

  Future<void> requestPermission(DetoxPermission permission) async {
    try {
      await _requestDetoxPermission(permission);
    } catch (e) {
      emit(state.copyWith(errorMessage: _formatError(e)));
    }
  }

  void clearError() {
    if (state.errorMessage != null) {
      emit(state.copyWith(clearError: true));
    }
  }

  Future<bool> _runScheduleMutation(Future<DetoxStatus> Function() action) async {
    emit(state.copyWith(isSubmitting: true, clearError: true));
    try {
      final updated = await action();
      emit(
        state.copyWith(status: updated, isSubmitting: false, clearError: true),
      );
      return true;
    } catch (e) {
      emit(state.copyWith(isSubmitting: false, errorMessage: _formatError(e)));
      return false;
    }
  }

  String _formatError(Object error) {
    if (error is DetoxException) return error.message;
    return error.toString();
  }

  @override
  Future<void> close() async {
    await _eventSubscription?.cancel();
    return super.close();
  }
}
