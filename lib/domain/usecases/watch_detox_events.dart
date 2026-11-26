import '../repositories/detox_repository.dart';

/// Streams native detox session start/end events.
class WatchDetoxEvents {
  final DetoxRepository _repository;

  const WatchDetoxEvents(this._repository);

  Stream<DetoxSessionEvent> call() => _repository.watchSessionEvents();
}
