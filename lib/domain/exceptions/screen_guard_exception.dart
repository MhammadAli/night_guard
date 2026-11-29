/// Domain-level exception thrown when an AI Screen Guard operation fails.
class ScreenGuardException implements Exception {
  final String message;
  final String? code;

  const ScreenGuardException(this.message, {this.code});

  @override
  String toString() => message;
}
