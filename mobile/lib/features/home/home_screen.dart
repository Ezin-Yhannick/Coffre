import 'package:flutter/material.dart';
import 'package:mfa_app/core/config/app_config.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/widgets/primary_button.dart';
import 'package:mfa_app/widgets/bottom_nav.dart';
import 'home_repository.dart';
import 'home_user_model.dart';
import '../journal/audit_entry_model.dart';

String _dateFr(DateTime d) {
  const jours = [
    'lundi',
    'mardi',
    'mercredi',
    'jeudi',
    'vendredi',
    'samedi',
    'dimanche'
  ];
  const mois = [
    'janvier',
    'février',
    'mars',
    'avril',
    'mai',
    'juin',
    'juillet',
    'août',
    'septembre',
    'octobre',
    'novembre',
    'décembre'
  ];
  final j = jours[d.weekday - 1];
  return '${j[0].toUpperCase()}${j.substring(1)} ${d.day} ${mois[d.month - 1]} ${d.year}';
}

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  late final HomeRepository _repository;
  HomeUser? _user;
  CurrentDevice? _device;
  HomeStats? _stats;
  List<AuditEntry> _recent = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _repository =
        AppConfig.useMock ? HomeMockRepository() : HomeApiRepository();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final results = await Future.wait([
        _repository.getUser(),
        _repository.getCurrentDevice(),
        _repository.getStats(),
        _repository.getRecentActivity(),
      ]);
      if (!mounted) return;
      setState(() {
        _user = results[0] as HomeUser;
        _device = results[1] as CurrentDevice;
        _stats = results[2] as HomeStats;
        _recent = List<AuditEntry>.from(results[3] as List);
        _loading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _error = 'Impossible de charger l\'accueil';
        _loading = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colors;

    return Scaffold(
      backgroundColor: colors.bg,
      body: SafeArea(
        child: _loading
            ? const Center(child: CircularProgressIndicator())
            : _error != null
                ? _errorView(colors)
                : _content(colors),
      ),
      bottomNavigationBar: Builder(
        builder: (_) => BottomNav(currentIndex: 0, onTap: (_) {}),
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

  Widget _content(AppColors colors) => ListView(
        padding: const EdgeInsets.all(16),
        children: [
          _header(colors),
          const SizedBox(height: 20),
          _carteAppareil(colors),
          const SizedBox(height: 20),
          _statsRow(colors),
          const SizedBox(height: 20),
          _activiteRecente(colors),
          const SizedBox(height: 20),
          _conseil(colors),
        ],
      );

  Widget _header(AppColors colors) {
    final prenom = _user?.prenom ?? '…';
    final initials = _user?.avatarInitials ?? '??';
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            CircleAvatar(
              radius: 24,
              backgroundColor: colors.primary.withOpacity(0.2),
              child: Text(
                initials,
                style: TextStyle(
                  color: colors.primary,
                  fontWeight: FontWeight.bold,
                  fontSize: 18,
                ),
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'Bienvenue, $prenom',
                    style: TextStyle(
                      color: colors.text,
                      fontSize: 20,
                      fontWeight: FontWeight.bold,
                    ),
                  ),
                  Text(
                    _dateFr(DateTime.now()),
                    style: TextStyle(color: colors.muted, fontSize: 14),
                  ),
                ],
              ),
            ),
          ],
        ),
      ],
    );
  }

  Widget _carteAppareil(AppColors colors) {
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: colors.surface,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: colors.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Icon(Icons.phone_android, color: colors.primary),
              const SizedBox(width: 8),
              Text(
                'Cet appareil',
                style: TextStyle(
                  color: colors.text,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),
          Text(
            _device?.name ?? '—',
            style: TextStyle(
              color: colors.text,
              fontSize: 18,
              fontWeight: FontWeight.bold,
            ),
          ),
          const SizedBox(height: 6),
          Text(
            '${_device?.os ?? '—'} · ${_device?.ipMasked ?? '—'}',
            style: TextStyle(color: colors.muted, fontSize: 14),
          ),
          const SizedBox(height: 6),
          Text(
            'Connecté ${_device?.connectedAt ?? '—'}',
            style: TextStyle(color: colors.success, fontSize: 14),
          ),
        ],
      ),
    );
  }

  Widget _statsRow(AppColors colors) {
    return Row(
      children: [
        _statCard(colors, 'Appareils', _stats?.appareils.toString() ?? '—'),
        const SizedBox(width: 12),
        _statCard(colors, 'Connexions', _stats?.connexions.toString() ?? '—'),
        const SizedBox(width: 12),
        _statCard(colors, 'Alertes', _stats?.alertes.toString() ?? '—'),
      ],
    );
  }

  Widget _statCard(AppColors colors, String label, String value) {
    return Expanded(
      child: Container(
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(
          color: colors.surface2,
          borderRadius: BorderRadius.circular(16),
          border: Border.all(color: colors.border),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(value,
                style: TextStyle(
                  color: colors.text,
                  fontSize: 20,
                  fontWeight: FontWeight.bold,
                )),
            const SizedBox(height: 4),
            Text(label, style: TextStyle(color: colors.muted, fontSize: 12)),
          ],
        ),
      ),
    );
  }

  Widget _activiteRecente(AppColors colors) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          mainAxisAlignment: MainAxisAlignment.spaceBetween,
          children: [
            Text(
              'Activité récente',
              style: TextStyle(
                color: colors.text,
                fontSize: 16,
                fontWeight: FontWeight.bold,
              ),
            ),
            TextButton(
              onPressed: () {},
              child: const Text('Tout voir'),
            ),
          ],
        ),
        const SizedBox(height: 12),
        ..._recent.take(3).map((e) => _activiteItem(colors, e)),
      ],
    );
  }

  Widget _activiteItem(AppColors colors, AuditEntry e) {
    final color = _typeColor(colors, e.type);
    return Padding(
      padding: const EdgeInsets.only(bottom: 10),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            width: 8,
            height: 8,
            decoration: BoxDecoration(color: color, shape: BoxShape.circle),
          ),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(e.label,
                    style: TextStyle(
                      color: colors.text,
                      fontWeight: FontWeight.w500,
                    )),
                Text(
                  '${e.device} · ${e.ipMasked}',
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

  Widget _conseil(AppColors colors) {
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: colors.successBg,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: colors.successBorder),
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Icon(Icons.security, color: Colors.green),
          const SizedBox(width: 12),
          Expanded(
            child: Text(
              'Conseil : activez le verrouillage biométrique '
              'pour sécuriser vos connexions.',
              style: TextStyle(color: colors.success),
            ),
          ),
        ],
      ),
    );
  }
}
