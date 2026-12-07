import 'package:flutter/material.dart';
import 'package:mfa_app/core/config/app_config.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/widgets/primary_button.dart';
import 'package:mfa_app/widgets/bottom_nav.dart';
import 'audit_entry_model.dart';

class JournalScreen extends StatefulWidget {
  const JournalScreen({super.key});

  @override
  State<JournalScreen> createState() => _JournalScreenState();
}

class _JournalScreenState extends State<JournalScreen> {
  late final JournalRepository _repository;
  List<AuditEntry> _entries = [];
  AuditType? _filter;
  int _page = 1;
  bool _loading = true;
  bool _hasMore = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _repository =
        AppConfig.useMock ? JournalMockRepository() : JournalApiRepository();
    _load();
  }

  Future<void> _load({bool refresh = true}) async {
    if (refresh) {
      _page = 1;
      _entries = [];
      _hasMore = true;
    }
    setState(() {
      _loading = refresh;
      _error = null;
    });
    try {
      final page = await _repository.getAudit(page: _page, limit: 5);
      if (!mounted) return;
      setState(() {
        _entries.addAll(page);
        _page++;
        _hasMore = page.length == 5;
        _loading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _error = 'Impossible de charger le journal';
        _loading = false;
      });
    }
  }

  List<AuditEntry> get _filtered {
    if (_filter == null) return _entries;
    return _entries.where((e) => e.type == _filter).toList();
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colors;

    return Scaffold(
      backgroundColor: colors.bg,
      appBar: AppBar(
        title: const Text('Journal'),
        backgroundColor: colors.surface,
        foregroundColor: colors.text,
        elevation: 0,
      ),
      body: _loading && _entries.isEmpty
          ? const Center(child: CircularProgressIndicator())
          : _error != null && _entries.isEmpty
              ? _errorView(colors)
              : _content(colors),
      bottomNavigationBar: Builder(
        builder: (_) => BottomNav(currentIndex: 2, onTap: (_) {}),
      ),
    );
  }

  Widget _errorView(AppColors colors) => Center(
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Icon(Icons.error_outline, color: colors.danger, size: 48),
            const SizedBox(height: 12),
            Text(_error!, style: TextStyle(color: colors.text)),
            const SizedBox(height: 16),
            PrimaryButton(
              label: 'Réessayer',
              onPressed: _load,
              variant: PrimaryButtonVariant.outlined,
            ),
          ],
        ),
      );

  Widget _content(AppColors colors) {
    final visible = _filtered;
    if (visible.isEmpty) {
      return Center(
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Icon(Icons.history, color: colors.muted, size: 48),
            const SizedBox(height: 12),
            Text('Aucune activité', style: TextStyle(color: colors.muted)),
          ],
        ),
      );
    }
    return Column(
      children: [
        _chips(colors),
        Expanded(
          child: RefreshIndicator(
            onRefresh: () => _load(refresh: true),
            child: ListView.builder(
              padding: const EdgeInsets.all(16),
              itemCount: visible.length + (_hasMore ? 1 : 0),
              itemBuilder: (_, i) {
                if (i == visible.length) {
                  return Padding(
                    padding: const EdgeInsets.symmetric(vertical: 12),
                    child: Center(
                      child: PrimaryButton(
                        label: 'Charger plus',
                        onPressed:
                            _hasMore ? () => _load(refresh: false) : null,
                        variant: PrimaryButtonVariant.outlined,
                      ),
                    ),
                  );
                }
                return _ligne(colors, visible[i]);
              },
            ),
          ),
        ),
      ],
    );
  }

  Widget _chips(AppColors colors) {
    final filtres = [
      (null, 'Tout'),
      (AuditType.connexion, 'Connexions'),
      (AuditType.echec, 'Échecs'),
      (AuditType.appareil, 'Appareils'),
      (AuditType.motDePasse, 'Mot de passe'),
    ];
    return SizedBox(
      height: 40,
      child: ListView.builder(
        scrollDirection: Axis.horizontal,
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
        itemCount: filtres.length,
        itemBuilder: (_, i) {
          final (type, label) = filtres[i];
          final active = _filter == type;
          return Padding(
            padding: const EdgeInsets.only(right: 8),
            child: FilterChip(
              label: Text(label, style: TextStyle(fontSize: 12)),
              selected: active,
              onSelected: (_) => setState(() => _filter = type),
              backgroundColor: colors.surface2,
              selectedColor: colors.primary,
              checkmarkColor: colors.onPrimary,
              labelStyle: TextStyle(
                color: active ? colors.onPrimary : colors.text,
                fontWeight: active ? FontWeight.bold : FontWeight.normal,
              ),
              side: BorderSide(
                color: active ? colors.primary : colors.border,
              ),
              shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(20)),
            ),
          );
        },
      ),
    );
  }

  Widget _ligne(AppColors colors, AuditEntry e) {
    final color = _typeColor(colors, e.type);
    final icon = _icon(e.type);
    return Container(
      margin: const EdgeInsets.only(bottom: 10),
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: colors.surface,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: colors.border),
      ),
      child: Row(
        children: [
          CircleAvatar(
            radius: 14,
            backgroundColor: color.withOpacity(0.15),
            child: Icon(icon, size: 16, color: color),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(e.label,
                    style: TextStyle(
                      color: colors.text,
                      fontWeight: FontWeight.w500,
                    )),
                const SizedBox(height: 2),
                Text(
                  '${e.device} · ${e.ipMasked} · ${e.ville}',
                  style: TextStyle(color: colors.muted, fontSize: 12),
                ),
              ],
            ),
          ),
          Text(_dateRelative(e.date),
              style: TextStyle(color: colors.muted, fontSize: 12)),
        ],
      ),
    );
  }

  IconData _icon(AuditType type) {
    switch (type) {
      case AuditType.connexion:
        return Icons.login;
      case AuditType.echec:
        return Icons.error;
      case AuditType.appareil:
        return Icons.devices;
      case AuditType.motDePasse:
        return Icons.lock;
    }
  }

  Color _typeColor(AppColors colors, AuditType type) {
    return switch (type) {
      AuditType.connexion => colors.success,
      AuditType.appareil => colors.success,
      AuditType.echec => colors.danger,
      AuditType.motDePasse => colors.danger,
    };
  }

  String _dateRelative(DateTime d) {
    final now = DateTime.now();
    final diff = now.difference(d);
    if (diff.inDays >= 1) return 'il y a ${diff.inDays}j';
    if (diff.inHours >= 1) return 'il y a ${diff.inHours}h';
    if (diff.inMinutes >= 1) return 'il y a ${diff.inMinutes}min';
    return 'à l\'instant';
  }
}
