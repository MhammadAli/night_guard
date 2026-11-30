import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../core/theme/night_guard_colors.dart';
import '../../../core/utils/time_formatter.dart';
import '../../../core/widgets/info_banner.dart';
import '../../../core/widgets/surface_card.dart';
import '../../../domain/entities/custom_lists_config.dart';
import '../../../domain/entities/installed_app.dart';
import '../../cubit/detox_cubit.dart';
import '../../cubit/detox_state.dart';

/// Manages split Blacklist/Whitelist rules for Apps, Words/Phrases, and Domains.
class CustomRulesScreen extends StatefulWidget {
  const CustomRulesScreen({super.key});

  @override
  State<CustomRulesScreen> createState() => _CustomRulesScreenState();
}

class _CustomRulesScreenState extends State<CustomRulesScreen>
    with SingleTickerProviderStateMixin {
  late final TabController _tabController;
  String _listMode = 'blacklist';
  final _domainController = TextEditingController();
  final _wordController = TextEditingController();
  String? _inlineFeedback;
  bool _inlineIsError = false;
  bool _isMutating = false;

  @override
  void initState() {
    super.initState();
    _tabController = TabController(length: 3, vsync: this);
  }

  @override
  void dispose() {
    _tabController.dispose();
    _domainController.dispose();
    _wordController.dispose();
    super.dispose();
  }

  void _setFeedback(String? msg, {bool isError = false}) {
    setState(() {
      _inlineFeedback = msg;
      _inlineIsError = isError;
    });
  }

  Future<bool> _confirmBlacklistRemoval(
    BuildContext context, {
    required String itemLabel,
  }) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        backgroundColor: NightGuardColors.surface,
        title: const Text('Remove from Blacklist?'),
        content: Text(
          'To prevent impulsive changes, "$itemLabel" will stay blocked for 24 hours before being removed automatically. You can cancel anytime.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('Keep Blocked'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: const Text('Start 24h Timer'),
          ),
        ],
      ),
    );
    return confirmed == true;
  }

  Future<void> _openAppPicker(CustomListsConfig lists) async {
    final cubit = context.read<DetoxCubit>();
    final appsFuture = cubit.getInstalledApps();
    if (!mounted) return;

    await showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      backgroundColor: NightGuardColors.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
      ),
      builder: (ctx) => _InstalledAppPickerSheet(
        appsFuture: appsFuture,
        listMode: _listMode,
        selectedPackages: _listMode == 'whitelist'
            ? lists.whitelistedApps.toSet()
            : lists.blockedApps.toSet(),
        pendingRemovalPackages: _listMode == 'blacklist'
            ? lists.pendingBlockedAppsUnlockAtMillis
            : const {},
        confirmBlacklistRemoval: (appLabel) =>
            _confirmBlacklistRemoval(ctx, itemLabel: appLabel),
        onToggleApp: (pkg, add) async {
          final err = await cubit.setAppRule(
            listType: _listMode,
            packageName: pkg,
            add: add,
          );
          if (err != null && mounted) {
            _setFeedback(err, isError: true);
          }
          return err == null;
        },
      ),
    );
  }

  Future<void> _submitDomain() async {
    final raw = _domainController.text.trim();
    if (raw.isEmpty || _isMutating) return;
    setState(() => _isMutating = true);
    final err = await context.read<DetoxCubit>().addCustomDomain(
      listType: _listMode,
      domain: raw,
    );
    if (!mounted) return;
    setState(() => _isMutating = false);
    if (err != null) {
      _setFeedback(err, isError: true);
    } else {
      _domainController.clear();
      _setFeedback(
        _listMode == 'whitelist'
            ? 'Domain added to whitelist.'
            : 'Domain added to blocklist.',
      );
    }
  }

  Future<void> _submitWord() async {
    final raw = _wordController.text.trim();
    if (raw.isEmpty || _isMutating) return;
    setState(() => _isMutating = true);
    final outcome = await context.read<DetoxCubit>().addCustomWord(
      listType: _listMode,
      input: raw,
    );
    if (!mounted) return;
    setState(() => _isMutating = false);
    if (outcome.error != null) {
      _setFeedback(outcome.error, isError: true);
    } else {
      _wordController.clear();
      final saved = outcome.result!;
      _setFeedback(
        saved.isPhrase
            ? 'Added phrase rule: "$raw"'
            : 'Added whole-word rule: "${saved.normalized}"',
      );
    }
  }

  Future<void> _removeApp(String pkg) async {
    if (_listMode == 'blacklist') {
      final confirmed = await _confirmBlacklistRemoval(
        context,
        itemLabel: pkg,
      );
      if (!confirmed || !mounted) return;
    }
    final err = await context.read<DetoxCubit>().setAppRule(
      listType: _listMode,
      packageName: pkg,
      add: false,
    );
    if (!mounted) return;
    if (err != null) {
      _setFeedback(err, isError: true);
    } else if (_listMode == 'blacklist') {
      _setFeedback('24-hour removal timer started for $pkg.');
    }
  }

  Future<void> _removeWordOrPhrase({
    required String value,
    required bool isPhrase,
  }) async {
    if (_listMode == 'blacklist') {
      final confirmed = await _confirmBlacklistRemoval(
        context,
        itemLabel: value,
      );
      if (!confirmed || !mounted) return;
    }
    final err = await context.read<DetoxCubit>().removeCustomWord(
      listType: _listMode,
      value: value,
      isPhrase: isPhrase,
    );
    if (!mounted) return;
    if (err != null) {
      _setFeedback(err, isError: true);
    } else if (_listMode == 'blacklist') {
      _setFeedback('24-hour removal timer started for "$value".');
    }
  }

  Future<void> _removeDomain(String domain) async {
    if (_listMode == 'blacklist') {
      final confirmed = await _confirmBlacklistRemoval(
        context,
        itemLabel: domain,
      );
      if (!confirmed || !mounted) return;
    }
    final err = await context.read<DetoxCubit>().removeCustomDomain(
      listType: _listMode,
      domain: domain,
    );
    if (!mounted) return;
    if (err != null) {
      _setFeedback(err, isError: true);
    } else if (_listMode == 'blacklist') {
      _setFeedback('24-hour removal timer started for $domain.');
    }
  }

  Future<void> _cancelPendingRemoval({
    required String itemType,
    required String value,
    required String label,
  }) async {
    final err = await context.read<DetoxCubit>().cancelBlacklistRemoval(
      itemType: itemType,
      value: value,
    );
    if (!mounted) return;
    if (err != null) {
      _setFeedback(err, isError: true);
    } else {
      _setFeedback('Canceled removal timer for "$label".');
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text(
          'Custom Lists',
          style: TextStyle(fontWeight: FontWeight.w700),
        ),
        bottom: TabBar(
          controller: _tabController,
          tabs: const [
            Tab(text: 'Apps'),
            Tab(text: 'Words & Phrases'),
            Tab(text: 'Domains'),
          ],
        ),
      ),
      body: BlocBuilder<DetoxCubit, DetoxState>(
        builder: (context, state) {
          final status = state.status;
          final lists = status.customLists;
          final isLocked = status.schedule.isActive;

          return Column(
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 12, 16, 4),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    if (isLocked) ...[
                      const InfoBanner(
                        message:
                            'Detox session active: removing blocked rules or adding whitelist exceptions is locked.',
                        accentColor: NightGuardColors.amber,
                        isAlert: true,
                      ),
                      const SizedBox(height: 10),
                    ],
                    if (_inlineFeedback != null) ...[
                      InfoBanner(
                        message: _inlineFeedback!,
                        accentColor: _inlineIsError
                            ? NightGuardColors.crimson
                            : NightGuardColors.emerald,
                        isAlert: _inlineIsError,
                      ),
                      const SizedBox(height: 10),
                    ],
                  ],
                ),
              ),
              Expanded(
                child: TabBarView(
                  controller: _tabController,
                  children: [
                    _buildAppsTab(lists),
                    _buildWordsTab(lists),
                    _buildDomainsTab(lists),
                  ],
                ),
              ),
            ],
          );
        },
      ),
    );
  }

  Widget _buildModeSwitch() {
    return Row(
      children: [
        Expanded(
          child: ChoiceChip(
            label: const Center(child: Text('Blacklist (Block)')),
            selected: _listMode == 'blacklist',
            onSelected: (_) {
              setState(() {
                _listMode = 'blacklist';
                _inlineFeedback = null;
              });
            },
          ),
        ),
        const SizedBox(width: 10),
        Expanded(
          child: ChoiceChip(
            label: const Center(child: Text('Whitelist (Allow)')),
            selected: _listMode == 'whitelist',
            onSelected: (_) {
              setState(() {
                _listMode = 'whitelist';
                _inlineFeedback = null;
              });
            },
          ),
        ),
      ],
    );
  }

  Widget _buildAppsTab(CustomListsConfig lists) {
    final activeList = _listMode == 'whitelist'
        ? lists.whitelistedApps
        : lists.blockedApps;

    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        _buildModeSwitch(),
        const SizedBox(height: 12),
        InfoBanner(
          message: _listMode == 'whitelist'
              ? 'Whitelisted apps are excluded from AI Screen Guard and text scanning.'
              : 'Blacklisted apps are immediately blocked whenever you try to open them. Removing takes 24 hours.',
          accentColor: NightGuardColors.indigoSoft,
        ),
        const SizedBox(height: 14),
        FilledButton.icon(
          onPressed: () => _openAppPicker(lists),
          icon: const Icon(Icons.apps_rounded, size: 18),
          label: Text(
            _listMode == 'whitelist'
                ? 'Choose Installed App to Whitelist'
                : 'Choose Installed App to Block',
          ),
          style: FilledButton.styleFrom(
            padding: const EdgeInsets.symmetric(vertical: 14),
          ),
        ),
        const SizedBox(height: 16),
        if (activeList.isEmpty)
          const Text(
            'No apps in this list yet.',
            style: TextStyle(color: NightGuardColors.textSecondary),
          )
        else
          for (final pkg in activeList) ...[
            _BlacklistRuleCard(
              icon: Icons.android_rounded,
              label: pkg,
              unlockAtMillis: _listMode == 'blacklist'
                  ? lists.pendingBlockedAppsUnlockAtMillis[pkg]
                  : null,
              onRemove: () => _removeApp(pkg),
              onCancelRemoval: () => _cancelPendingRemoval(
                itemType: 'app',
                value: pkg,
                label: pkg,
              ),
            ),
            const SizedBox(height: 8),
          ],
      ],
    );
  }

  Widget _buildWordsTab(CustomListsConfig lists) {
    final words = _listMode == 'whitelist'
        ? lists.whitelistedWords
        : lists.blockedWords;
    final phrases = _listMode == 'whitelist'
        ? lists.whitelistedPhrases
        : lists.blockedPhrases;

    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        _buildModeSwitch(),
        const SizedBox(height: 12),
        InfoBanner(
          message: _listMode == 'blacklist'
              ? 'Multi-word phrases help avoid accidental blocks. Single words match only as whole words. Removing takes 24 hours.'
              : 'Tip: Multi-word phrases (e.g. "adult video") help avoid accidental blocks. Single words match only as whole words.',
          accentColor: NightGuardColors.gold,
        ),
        const SizedBox(height: 14),
        Row(
          children: [
            Expanded(
              child: TextField(
                controller: _wordController,
                decoration: const InputDecoration(
                  hintText: 'Enter phrase or exact word',
                  border: OutlineInputBorder(),
                ),
                onSubmitted: (_) => _submitWord(),
              ),
            ),
            const SizedBox(width: 10),
            FilledButton(
              onPressed: _isMutating ? null : _submitWord,
              child: const Text('Add'),
            ),
          ],
        ),
        const SizedBox(height: 16),
        if (phrases.isEmpty && words.isEmpty)
          const Text(
            'No words or phrases in this list yet.',
            style: TextStyle(color: NightGuardColors.textSecondary),
          )
        else
          Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              for (final p in phrases) ...[
                _BlacklistRuleCard(
                  icon: Icons.short_text_rounded,
                  label: 'Phrase: $p',
                  unlockAtMillis: _listMode == 'blacklist'
                      ? lists.pendingBlockedPhrasesUnlockAtMillis[p]
                      : null,
                  onRemove: () => _removeWordOrPhrase(value: p, isPhrase: true),
                  onCancelRemoval: () => _cancelPendingRemoval(
                    itemType: 'phrase',
                    value: p,
                    label: p,
                  ),
                ),
                const SizedBox(height: 8),
              ],
              for (final w in words) ...[
                _BlacklistRuleCard(
                  icon: Icons.text_fields_rounded,
                  label: 'Word: $w',
                  unlockAtMillis: _listMode == 'blacklist'
                      ? lists.pendingBlockedWordsUnlockAtMillis[w]
                      : null,
                  onRemove: () =>
                      _removeWordOrPhrase(value: w, isPhrase: false),
                  onCancelRemoval: () => _cancelPendingRemoval(
                    itemType: 'word',
                    value: w,
                    label: w,
                  ),
                ),
                const SizedBox(height: 8),
              ],
            ],
          ),
      ],
    );
  }

  Widget _buildDomainsTab(CustomListsConfig lists) {
    final domains = _listMode == 'whitelist'
        ? lists.whitelistedDomains
        : lists.blockedDomains;

    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        _buildModeSwitch(),
        const SizedBox(height: 12),
        InfoBanner(
          message: _listMode == 'whitelist'
              ? 'Domains already covered by active built-in protection or your Blacklist cannot be whitelisted.'
              : 'Add specific websites you want blocked across browsers. Removing takes 24 hours.',
          accentColor: NightGuardColors.indigoSoft,
        ),
        const SizedBox(height: 14),
        Row(
          children: [
            Expanded(
              child: TextField(
                controller: _domainController,
                keyboardType: TextInputType.url,
                decoration: const InputDecoration(
                  hintText: 'e.g. example.com',
                  border: OutlineInputBorder(),
                ),
                onSubmitted: (_) => _submitDomain(),
              ),
            ),
            const SizedBox(width: 10),
            FilledButton(
              onPressed: _isMutating ? null : _submitDomain,
              child: const Text('Add'),
            ),
          ],
        ),
        const SizedBox(height: 16),
        if (domains.isEmpty)
          const Text(
            'No custom domains in this list yet.',
            style: TextStyle(color: NightGuardColors.textSecondary),
          )
        else
          Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              for (final domain in domains) ...[
                _BlacklistRuleCard(
                  icon: Icons.language_rounded,
                  label: domain,
                  unlockAtMillis: _listMode == 'blacklist'
                      ? lists.pendingBlockedDomainsUnlockAtMillis[domain]
                      : null,
                  onRemove: () => _removeDomain(domain),
                  onCancelRemoval: () => _cancelPendingRemoval(
                    itemType: 'domain',
                    value: domain,
                    label: domain,
                  ),
                ),
                const SizedBox(height: 8),
              ],
            ],
          ),
      ],
    );
  }
}

class _BlacklistRuleCard extends StatelessWidget {
  final IconData icon;
  final String label;
  final int? unlockAtMillis;
  final VoidCallback onRemove;
  final VoidCallback onCancelRemoval;

  const _BlacklistRuleCard({
    required this.icon,
    required this.label,
    required this.unlockAtMillis,
    required this.onRemove,
    required this.onCancelRemoval,
  });

  @override
  Widget build(BuildContext context) {
    final hasCooldown = unlockAtMillis != null && unlockAtMillis! > 0;
    return SurfaceCard(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
      borderRadius: 14,
      borderColor: hasCooldown
          ? NightGuardColors.amber.withValues(alpha: 0.45)
          : NightGuardColors.border,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              Icon(
                icon,
                size: 20,
                color: hasCooldown
                    ? NightGuardColors.amber
                    : NightGuardColors.gold,
              ),
              const SizedBox(width: 10),
              Expanded(
                child: Text(
                  label,
                  style: const TextStyle(
                    fontSize: 13.5,
                    color: NightGuardColors.textPrimary,
                  ),
                ),
              ),
              if (!hasCooldown)
                IconButton(
                  icon: const Icon(
                    Icons.close_rounded,
                    color: NightGuardColors.crimson,
                  ),
                  onPressed: onRemove,
                ),
            ],
          ),
          if (hasCooldown) ...[
            const SizedBox(height: 6),
            Row(
              children: [
                const Icon(
                  Icons.hourglass_bottom_rounded,
                  size: 14,
                  color: NightGuardColors.amber,
                ),
                const SizedBox(width: 6),
                Expanded(
                  child: Text(
                    'Removing in ${TimeFormatter.formatRemainingCooldown(unlockAtMillis!)}',
                    style: const TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w600,
                      color: NightGuardColors.amber,
                    ),
                  ),
                ),
                TextButton(
                  onPressed: onCancelRemoval,
                  style: TextButton.styleFrom(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 10,
                      vertical: 4,
                    ),
                    minimumSize: Size.zero,
                    tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  ),
                  child: const Text('Cancel'),
                ),
              ],
            ),
          ],
        ],
      ),
    );
  }
}

class _InstalledAppPickerSheet extends StatefulWidget {
  final Future<List<InstalledApp>> appsFuture;
  final String listMode;
  final Set<String> selectedPackages;
  final Map<String, int> pendingRemovalPackages;
  final Future<bool> Function(String appLabel) confirmBlacklistRemoval;
  final Future<bool> Function(String packageName, bool add) onToggleApp;

  const _InstalledAppPickerSheet({
    required this.appsFuture,
    required this.listMode,
    required this.selectedPackages,
    required this.pendingRemovalPackages,
    required this.confirmBlacklistRemoval,
    required this.onToggleApp,
  });

  @override
  State<_InstalledAppPickerSheet> createState() =>
      _InstalledAppPickerSheetState();
}

class _InstalledAppPickerSheetState extends State<_InstalledAppPickerSheet> {
  String _query = '';
  late final Set<String> _selected = Set<String>.from(widget.selectedPackages);
  late final Map<String, int> _pending = Map<String, int>.from(
    widget.pendingRemovalPackages,
  );

  @override
  Widget build(BuildContext context) {
    return SafeArea(
      child: SizedBox(
        height: MediaQuery.of(context).size.height * 0.78,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 14, 16, 16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(
                widget.listMode == 'whitelist'
                    ? 'Select App to Whitelist'
                    : 'Select App to Block',
                style: const TextStyle(
                  fontSize: 18,
                  fontWeight: FontWeight.bold,
                  color: NightGuardColors.textPrimary,
                ),
              ),
              const SizedBox(height: 10),
              TextField(
                decoration: const InputDecoration(
                  prefixIcon: Icon(Icons.search_rounded),
                  hintText: 'Search installed apps...',
                  border: OutlineInputBorder(),
                ),
                onChanged: (v) => setState(() => _query = v.trim().toLowerCase()),
              ),
              const SizedBox(height: 12),
              Expanded(
                child: FutureBuilder<List<InstalledApp>>(
                  future: widget.appsFuture,
                  builder: (context, snapshot) {
                    if (snapshot.connectionState == ConnectionState.waiting) {
                      return const Center(child: CircularProgressIndicator());
                    }
                    final all = snapshot.data ?? const [];
                    final filtered = _query.isEmpty
                        ? all
                        : all
                              .where(
                                (a) =>
                                    a.appName.toLowerCase().contains(_query) ||
                                    a.packageName.toLowerCase().contains(
                                      _query,
                                    ),
                              )
                              .toList();
                    if (filtered.isEmpty) {
                      return const Center(
                        child: Text('No matching installed apps found.'),
                      );
                    }
                    return ListView.separated(
                      itemCount: filtered.length,
                      separatorBuilder: (_, _) => const SizedBox(height: 6),
                      itemBuilder: (_, index) {
                        final app = filtered[index];
                        final isSelected = _selected.contains(app.packageName);
                        final unlockAt = _pending[app.packageName];
                        final isPendingRemoval =
                            widget.listMode == 'blacklist' &&
                            unlockAt != null &&
                            unlockAt > 0;
                        return CheckboxListTile(
                          value: isSelected,
                          title: Text(app.appName),
                          subtitle: Text(
                            isPendingRemoval
                                ? '${app.packageName} • Removing in ${TimeFormatter.formatRemainingCooldown(unlockAt)}'
                                : app.packageName,
                            style: TextStyle(
                              fontSize: 11.5,
                              color: isPendingRemoval
                                  ? NightGuardColors.amber
                                  : null,
                            ),
                          ),
                          onChanged: isPendingRemoval
                              ? null
                              : (checked) async {
                                  final add = checked ?? false;
                                  if (!add && widget.listMode == 'blacklist') {
                                    final confirmed = await widget
                                        .confirmBlacklistRemoval(app.appName);
                                    if (!confirmed || !mounted) return;
                                    final ok = await widget.onToggleApp(
                                      app.packageName,
                                      false,
                                    );
                                    if (ok && mounted) {
                                      setState(() {
                                        _pending[app.packageName] =
                                            DateTime.now()
                                                .millisecondsSinceEpoch +
                                            24 * 60 * 60 * 1000;
                                      });
                                    }
                                    return;
                                  }

                                  final ok = await widget.onToggleApp(
                                    app.packageName,
                                    add,
                                  );
                                  if (!ok || !mounted) return;
                                  setState(() {
                                    if (add) {
                                      _selected.add(app.packageName);
                                      _pending.remove(app.packageName);
                                    } else {
                                      _selected.remove(app.packageName);
                                    }
                                  });
                                },
                        );
                      },
                    );
                  },
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
