import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import '../../../core/theme/night_guard_colors.dart';
import '../../../core/widgets/info_banner.dart';
import '../../../core/widgets/surface_card.dart';
import '../../../domain/entities/custom_lists_config.dart';
import '../../../domain/entities/installed_app.dart';
import '../../cubit/detox_cubit.dart';
import '../../cubit/detox_state.dart';

/// Manages split Blacklist/Whitelist rules for Apps, Words/Phrases, Domains, and Extra Filters.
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
    _tabController = TabController(length: 4, vsync: this);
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
        onToggleApp: (pkg, add) async {
          final err = await cubit.setAppRule(
            listType: _listMode,
            packageName: pkg,
            add: add,
          );
          if (err != null && mounted) {
            _setFeedback(err, isError: true);
          }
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
            ? 'Saved phrase normalized without spaces: "${saved.normalized}"'
            : 'Saved exact standalone word: "${saved.normalized}"',
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text(
          'Custom Lists & Filters',
          style: TextStyle(fontWeight: FontWeight.w700),
        ),
        bottom: TabBar(
          controller: _tabController,
          isScrollable: true,
          tabs: const [
            Tab(text: 'Apps'),
            Tab(text: 'Words & Phrases'),
            Tab(text: 'Domains'),
            Tab(text: 'Extra Filters'),
          ],
        ),
      ),
      body: BlocBuilder<DetoxCubit, DetoxState>(
        builder: (context, state) {
          final status = state.status;
          final lists = status.customLists;
          final isLocked = status.schedule.isActive;
          final cubit = context.read<DetoxCubit>();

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
                    _buildExtraFiltersTab(cubit, lists, isLocked),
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
              ? 'Whitelisted apps are excluded from AI Screen Guard and social text scanning.'
              : 'Blacklisted apps are immediately blocked whenever you try to open them.',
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
            SurfaceCard(
              padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
              borderRadius: 14,
              child: Row(
                children: [
                  const Icon(
                    Icons.android_rounded,
                    size: 20,
                    color: NightGuardColors.gold,
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Text(
                      pkg,
                      style: const TextStyle(
                        fontSize: 13.5,
                        color: NightGuardColors.textPrimary,
                      ),
                    ),
                  ),
                  IconButton(
                    icon: const Icon(
                      Icons.close_rounded,
                      color: NightGuardColors.crimson,
                    ),
                    onPressed: () async {
                      final err = await context.read<DetoxCubit>().setAppRule(
                        listType: _listMode,
                        packageName: pkg,
                        add: false,
                      );
                      if (err != null && mounted) {
                        _setFeedback(err, isError: true);
                      }
                    },
                  ),
                ],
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
        const InfoBanner(
          message:
              'Tip: Write multi-word phrases (e.g. "adult video") instead of short single words to avoid false positives. Phrases are normalized with all spaces removed; single words match only as exact standalone words.',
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
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              for (final p in phrases)
                InputChip(
                  label: Text('Phrase: $p'),
                  onDeleted: () async {
                    final err = await context.read<DetoxCubit>().removeCustomWord(
                      listType: _listMode,
                      value: p,
                      isPhrase: true,
                    );
                    if (err != null && mounted) {
                      _setFeedback(err, isError: true);
                    }
                  },
                ),
              for (final w in words)
                InputChip(
                  label: Text('Word: $w'),
                  onDeleted: () async {
                    final err = await context.read<DetoxCubit>().removeCustomWord(
                      listType: _listMode,
                      value: w,
                      isPhrase: false,
                    );
                    if (err != null && mounted) {
                      _setFeedback(err, isError: true);
                    }
                  },
                ),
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
              ? 'Domains are checked against Night Guard\'s blocked database first — banned domains cannot be whitelisted.'
              : 'Domains are checked against the built-in database first to avoid duplicates.',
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
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              for (final domain in domains)
                InputChip(
                  label: Text(domain),
                  onDeleted: () async {
                    final err = await context
                        .read<DetoxCubit>()
                        .removeCustomDomain(listType: _listMode, domain: domain);
                    if (err != null && mounted) {
                      _setFeedback(err, isError: true);
                    }
                  },
                ),
            ],
          ),
      ],
    );
  }

  Widget _buildExtraFiltersTab(
    DetoxCubit cubit,
    CustomListsConfig lists,
    bool isLocked,
  ) {
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        _FilterToggleCard(
          title: 'Strict SafeSearch Enforcement',
          subtitle:
              'Forces strict SafeSearch across Google, Bing, DuckDuckGo, Yahoo, Yandex & Brave.',
          value: lists.safeSearchEnabled,
          locked: isLocked && lists.safeSearchEnabled,
          onChanged: cubit.setNoVpnSafeSearch,
        ),
        const SizedBox(height: 10),
        _FilterToggleCard(
          title: 'Shopping Sites',
          subtitle: 'Block major online shopping platforms.',
          value: lists.shoppingBlocked,
          locked: isLocked && lists.shoppingBlocked,
          onChanged: (v) => cubit.setExtraCategory('shopping', v),
        ),
        const SizedBox(height: 10),
        _FilterToggleCard(
          title: 'Dating Sites',
          subtitle: 'Block dating sites and web portals.',
          value: lists.datingBlocked,
          locked: isLocked && lists.datingBlocked,
          onChanged: (v) => cubit.setExtraCategory('dating', v),
        ),
        const SizedBox(height: 10),
        _FilterToggleCard(
          title: 'Gaming Sites',
          subtitle: 'Block browser gaming and game store portals.',
          value: lists.gamingBlocked,
          locked: isLocked && lists.gamingBlocked,
          onChanged: (v) => cubit.setExtraCategory('gaming', v),
        ),
        const SizedBox(height: 10),
        _FilterToggleCard(
          title: 'AI Chat & Generation Sites',
          subtitle: 'Block web-based AI tools and image generators.',
          value: lists.aiBlocked,
          locked: isLocked && lists.aiBlocked,
          onChanged: (v) => cubit.setExtraCategory('ai', v),
        ),
      ],
    );
  }
}

class _FilterToggleCard extends StatelessWidget {
  final String title;
  final String subtitle;
  final bool value;
  final bool locked;
  final ValueChanged<bool> onChanged;

  const _FilterToggleCard({
    required this.title,
    required this.subtitle,
    required this.value,
    required this.locked,
    required this.onChanged,
  });

  @override
  Widget build(BuildContext context) {
    return SurfaceCard(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
      borderRadius: 16,
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  title,
                  style: const TextStyle(
                    fontWeight: FontWeight.w600,
                    fontSize: 14.5,
                    color: NightGuardColors.textPrimary,
                  ),
                ),
                const SizedBox(height: 2),
                Text(
                  subtitle,
                  style: const TextStyle(
                    fontSize: 12,
                    color: NightGuardColors.textSecondary,
                  ),
                ),
              ],
            ),
          ),
          Switch(
            value: value,
            onChanged: locked ? null : onChanged,
            activeThumbColor: NightGuardColors.textPrimary,
            activeTrackColor: NightGuardColors.indigo,
          ),
        ],
      ),
    );
  }
}

class _InstalledAppPickerSheet extends StatefulWidget {
  final Future<List<InstalledApp>> appsFuture;
  final String listMode;
  final Set<String> selectedPackages;
  final Future<void> Function(String packageName, bool add) onToggleApp;

  const _InstalledAppPickerSheet({
    required this.appsFuture,
    required this.listMode,
    required this.selectedPackages,
    required this.onToggleApp,
  });

  @override
  State<_InstalledAppPickerSheet> createState() =>
      _InstalledAppPickerSheetState();
}

class _InstalledAppPickerSheetState extends State<_InstalledAppPickerSheet> {
  String _query = '';
  late final Set<String> _selected = Set<String>.from(widget.selectedPackages);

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
                        return CheckboxListTile(
                          value: isSelected,
                          title: Text(app.appName),
                          subtitle: Text(
                            app.packageName,
                            style: const TextStyle(fontSize: 11.5),
                          ),
                          onChanged: (checked) async {
                            final add = checked ?? false;
                            await widget.onToggleApp(app.packageName, add);
                            if (!mounted) return;
                            setState(() {
                              if (add) {
                                _selected.add(app.packageName);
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
