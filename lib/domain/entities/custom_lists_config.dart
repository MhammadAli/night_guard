/// Snapshot of user-managed blacklist/whitelist rules and pending removal cooldowns.
class CustomListsConfig {
  final List<String> blockedApps;
  final List<String> whitelistedApps;
  final List<String> blockedDomains;
  final List<String> whitelistedDomains;
  final List<String> blockedWords;
  final List<String> blockedPhrases;
  final List<String> whitelistedWords;
  final List<String> whitelistedPhrases;
  final Map<String, int> pendingBlockedAppsUnlockAtMillis;
  final Map<String, int> pendingBlockedDomainsUnlockAtMillis;
  final Map<String, int> pendingBlockedWordsUnlockAtMillis;
  final Map<String, int> pendingBlockedPhrasesUnlockAtMillis;

  const CustomListsConfig({
    this.blockedApps = const [],
    this.whitelistedApps = const [],
    this.blockedDomains = const [],
    this.whitelistedDomains = const [],
    this.blockedWords = const [],
    this.blockedPhrases = const [],
    this.whitelistedWords = const [],
    this.whitelistedPhrases = const [],
    this.pendingBlockedAppsUnlockAtMillis = const {},
    this.pendingBlockedDomainsUnlockAtMillis = const {},
    this.pendingBlockedWordsUnlockAtMillis = const {},
    this.pendingBlockedPhrasesUnlockAtMillis = const {},
  });

  const CustomListsConfig.empty() : this();

  int get totalRulesCount =>
      blockedApps.length +
      whitelistedApps.length +
      blockedDomains.length +
      whitelistedDomains.length +
      blockedWords.length +
      blockedPhrases.length +
      whitelistedWords.length +
      whitelistedPhrases.length;

  CustomListsConfig copyWith({
    List<String>? blockedApps,
    List<String>? whitelistedApps,
    List<String>? blockedDomains,
    List<String>? whitelistedDomains,
    List<String>? blockedWords,
    List<String>? blockedPhrases,
    List<String>? whitelistedWords,
    List<String>? whitelistedPhrases,
    Map<String, int>? pendingBlockedAppsUnlockAtMillis,
    Map<String, int>? pendingBlockedDomainsUnlockAtMillis,
    Map<String, int>? pendingBlockedWordsUnlockAtMillis,
    Map<String, int>? pendingBlockedPhrasesUnlockAtMillis,
  }) {
    return CustomListsConfig(
      blockedApps: blockedApps ?? this.blockedApps,
      whitelistedApps: whitelistedApps ?? this.whitelistedApps,
      blockedDomains: blockedDomains ?? this.blockedDomains,
      whitelistedDomains: whitelistedDomains ?? this.whitelistedDomains,
      blockedWords: blockedWords ?? this.blockedWords,
      blockedPhrases: blockedPhrases ?? this.blockedPhrases,
      whitelistedWords: whitelistedWords ?? this.whitelistedWords,
      whitelistedPhrases: whitelistedPhrases ?? this.whitelistedPhrases,
      pendingBlockedAppsUnlockAtMillis:
          pendingBlockedAppsUnlockAtMillis ??
          this.pendingBlockedAppsUnlockAtMillis,
      pendingBlockedDomainsUnlockAtMillis:
          pendingBlockedDomainsUnlockAtMillis ??
          this.pendingBlockedDomainsUnlockAtMillis,
      pendingBlockedWordsUnlockAtMillis:
          pendingBlockedWordsUnlockAtMillis ??
          this.pendingBlockedWordsUnlockAtMillis,
      pendingBlockedPhrasesUnlockAtMillis:
          pendingBlockedPhrasesUnlockAtMillis ??
          this.pendingBlockedPhrasesUnlockAtMillis,
    );
  }

  static bool _listEquals(List<String> a, List<String> b) {
    if (identical(a, b)) return true;
    if (a.length != b.length) return false;
    for (var i = 0; i < a.length; i++) {
      if (a[i] != b[i]) return false;
    }
    return true;
  }

  static bool _mapEquals(Map<String, int> a, Map<String, int> b) {
    if (identical(a, b)) return true;
    if (a.length != b.length) return false;
    for (final entry in a.entries) {
      if (b[entry.key] != entry.value) return false;
    }
    return true;
  }

  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    return other is CustomListsConfig &&
        _listEquals(other.blockedApps, blockedApps) &&
        _listEquals(other.whitelistedApps, whitelistedApps) &&
        _listEquals(other.blockedDomains, blockedDomains) &&
        _listEquals(other.whitelistedDomains, whitelistedDomains) &&
        _listEquals(other.blockedWords, blockedWords) &&
        _listEquals(other.blockedPhrases, blockedPhrases) &&
        _listEquals(other.whitelistedWords, whitelistedWords) &&
        _listEquals(other.whitelistedPhrases, whitelistedPhrases) &&
        _mapEquals(
          other.pendingBlockedAppsUnlockAtMillis,
          pendingBlockedAppsUnlockAtMillis,
        ) &&
        _mapEquals(
          other.pendingBlockedDomainsUnlockAtMillis,
          pendingBlockedDomainsUnlockAtMillis,
        ) &&
        _mapEquals(
          other.pendingBlockedWordsUnlockAtMillis,
          pendingBlockedWordsUnlockAtMillis,
        ) &&
        _mapEquals(
          other.pendingBlockedPhrasesUnlockAtMillis,
          pendingBlockedPhrasesUnlockAtMillis,
        );
  }

  @override
  int get hashCode => Object.hash(
    Object.hashAll(blockedApps),
    Object.hashAll(whitelistedApps),
    Object.hashAll(blockedDomains),
    Object.hashAll(whitelistedDomains),
    Object.hashAll(blockedWords),
    Object.hashAll(blockedPhrases),
    Object.hashAll(whitelistedWords),
    Object.hashAll(whitelistedPhrases),
    Object.hashAllUnordered(
      pendingBlockedAppsUnlockAtMillis.entries.map(
        (e) => Object.hash(e.key, e.value),
      ),
    ),
    Object.hashAllUnordered(
      pendingBlockedDomainsUnlockAtMillis.entries.map(
        (e) => Object.hash(e.key, e.value),
      ),
    ),
    Object.hashAllUnordered(
      pendingBlockedWordsUnlockAtMillis.entries.map(
        (e) => Object.hash(e.key, e.value),
      ),
    ),
    Object.hashAllUnordered(
      pendingBlockedPhrasesUnlockAtMillis.entries.map(
        (e) => Object.hash(e.key, e.value),
      ),
    ),
  );
}
