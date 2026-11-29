/// Launchable Android application returned by native PackageManager queries.
class InstalledApp {
  final String packageName;
  final String appName;

  const InstalledApp({required this.packageName, required this.appName});

  factory InstalledApp.fromMap(Map<Object?, Object?> map) {
    return InstalledApp(
      packageName: map['packageName'] as String? ?? '',
      appName: map['appName'] as String? ?? '',
    );
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    return other is InstalledApp &&
        other.packageName == packageName &&
        other.appName == appName;
  }

  @override
  int get hashCode => Object.hash(packageName, appName);
}
