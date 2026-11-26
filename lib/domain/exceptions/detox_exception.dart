/// Domain-level exception thrown when a detox operation fails or violates rules.
class DetoxException implements Exception {
  final String message;

  const DetoxException(this.message);

  @override
  String toString() => message;
}
