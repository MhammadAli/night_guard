import 'package:flutter/services.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../data/datasources/screen_guard_platform_datasource.dart';
import 'screen_guard_state.dart';

/// Coordinates native AI Screen Guard controls and lightweight stats polling.
class ScreenGuardCubit extends Cubit<ScreenGuardState> {
  final ScreenGuardPlatformDataSource _dataSource;

  ScreenGuardCubit({required this._dataSource})
    : super(const ScreenGuardState()) {
    refresh();
  }

  Future<void> refresh() async {
    if (isClosed) return;
    try {
      final status = await _dataSource.getStatus();
      if (!isClosed) {
        emit(state.copyWith(status: status, isLoading: false, clearError: true));
      }
    } catch (e) {
      if (!isClosed) {
        emit(state.copyWith(isLoading: false, errorMessage: _formatError(e)));
      }
    }
  }

  Future<void> toggleGuard() async {
    if (state.isBusy || isClosed) return;
    emit(state.copyWith(isBusy: true, clearError: true));
    try {
      if (state.status.isRunning) {
        final stopped = await _dataSource.stopGuard();
        if (!stopped) {
          final refreshed = await _dataSource.getStatus();
          if (!isClosed) {
            emit(
              state.copyWith(
                status: refreshed,
                isBusy: false,
                errorMessage:
                    'AI Screen Guard cannot be stopped during an active detox session.',
              ),
            );
          }
          return;
        }
      } else {
        await _dataSource.startGuard();
      }
      final updated = await _dataSource.getStatus();
      if (!isClosed) {
        emit(state.copyWith(status: updated, isBusy: false, clearError: true));
      }
    } catch (e) {
      if (!isClosed) {
        emit(
          state.copyWith(
            isBusy: false,
            errorMessage: _formatError(e),
            errorCode: e is PlatformException ? e.code : null,
          ),
        );
      }
    }
  }

  Future<void> setStrictMode(
    bool enabled, {
    required bool isSessionActive,
  }) async {
    if (isSessionActive) {
      emit(
        state.copyWith(
          errorMessage: 'Strict mode cannot be changed during an active session.',
        ),
      );
      return;
    }

    final previous = state.status;
    emit(
      state.copyWith(
        status: previous.copyWith(isStrictMode: enabled),
        clearError: true,
      ),
    );

    try {
      final ok = await _dataSource.setStrictMode(enabled);
      if (!ok) {
        emit(
          state.copyWith(
            status: previous,
            errorMessage: 'Failed to update strict mode setting.',
          ),
        );
        return;
      }
      final refreshed = await _dataSource.getStatus();
      emit(state.copyWith(status: refreshed, clearError: true));
    } catch (e) {
      emit(
        state.copyWith(
          status: previous,
          errorMessage: _formatError(e),
        ),
      );
    }
  }

  Future<void> openOemBatterySettings() async {
    try {
      await _dataSource.openOemBatterySettings();
    } catch (e) {
      emit(state.copyWith(errorMessage: _formatError(e)));
    }
  }

  void clearError() {
    if (state.errorMessage != null) {
      emit(state.copyWith(clearError: true));
    }
  }

  String _formatError(Object error) {
    if (error is PlatformException) {
      return error.message ?? error.code;
    }
    return error.toString();
  }
}
