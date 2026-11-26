import '../../domain/entities/detox_status.dart';

/// Presentation state for the Night Guard dashboard and schedule configuration.
class DetoxState {
  final DetoxStatus status;
  final bool isLoading;
  final bool isSubmitting;
  final String? errorMessage;

  const DetoxState({
    this.status = const DetoxStatus.initial(),
    this.isLoading = true,
    this.isSubmitting = false,
    this.errorMessage,
  });

  DetoxState copyWith({
    DetoxStatus? status,
    bool? isLoading,
    bool? isSubmitting,
    String? errorMessage,
    bool clearError = false,
  }) {
    return DetoxState(
      status: status ?? this.status,
      isLoading: isLoading ?? this.isLoading,
      isSubmitting: isSubmitting ?? this.isSubmitting,
      errorMessage: clearError ? null : (errorMessage ?? this.errorMessage),
    );
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    return other is DetoxState &&
        other.status == status &&
        other.isLoading == isLoading &&
        other.isSubmitting == isSubmitting &&
        other.errorMessage == errorMessage;
  }

  @override
  int get hashCode =>
      Object.hash(status, isLoading, isSubmitting, errorMessage);
}
