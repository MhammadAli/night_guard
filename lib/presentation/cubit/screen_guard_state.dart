import '../../domain/entities/screen_guard_status.dart';

/// Immutable presentation state for the AI Screen Guard dashboard and modal sheet.
class ScreenGuardState {
  final ScreenGuardStatus status;
  final bool isLoading;
  final bool isBusy;
  final String? errorMessage;

  const ScreenGuardState({
    this.status = const ScreenGuardStatus.initial(),
    this.isLoading = true,
    this.isBusy = false,
    this.errorMessage,
  });

  ScreenGuardState copyWith({
    ScreenGuardStatus? status,
    bool? isLoading,
    bool? isBusy,
    String? errorMessage,
    bool clearError = false,
  }) {
    return ScreenGuardState(
      status: status ?? this.status,
      isLoading: isLoading ?? this.isLoading,
      isBusy: isBusy ?? this.isBusy,
      errorMessage: clearError ? null : (errorMessage ?? this.errorMessage),
    );
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    return other is ScreenGuardState &&
        other.status == status &&
        other.isLoading == isLoading &&
        other.isBusy == isBusy &&
        other.errorMessage == errorMessage;
  }

  @override
  int get hashCode => Object.hash(status, isLoading, isBusy, errorMessage);
}
