import 'package:flutter/material.dart';
import 'package:mfa_app/core/config/app_config.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/widgets/primary_button.dart';
import 'package:mfa_app/widgets/bottom_nav.dart';
import 'package:local_auth/local_auth.dart';
import 'profile_model.dart';
import 'profile_repository.dart';

typedef OnLogout = void Function();

class ProfileScreen extends StatefulWidget {
  final OnLogout onLogout;

  const ProfileScreen({super.key, required this.onLogout});

  @override
  State<ProfileScreen> createState() => _ProfileScreenState();
}

class _ProfileScreenState extends State<ProfileScreen> {
  Profile? _profile;
  bool _loading = true;
  String? _error;
  bool _biometric = false;
  bool _notifications = true;
  bool _biometricSupported = false;

  final LocalAuthentication _auth = LocalAuthentication();

  @override
  void initState() {
    super.initState();
    _load();
    _checkBiometric();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final repository =
          AppConfig.useMock ? ProfileMockRepository() : ProfileApiRepository();
      final profile = await repository.getProfile();
      if (!mounted) return;
      setState(() {
        _profile = profile;
        _loading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _error = 'Impossible de charger le profil';
        _loading = false;
      });
    }
  }

  Future<void> _checkBiometric() async {
    try {
      final supported = await _auth.canCheckBiometrics;
      if (!mounted) return;
      setState(() {
        _biometricSupported = supported;
        _biometric = supported;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _biometricSupported = false;
        _biometric = false;
      });
    }
  }

  Future<void> _toggleBiometric(bool value) async {
    if (!_biometricSupported) return;
    try {
      final authenticated = await _auth.authenticate(
        localizedReason: 'Activez le verrouillage biométrique',
      );
      if (!mounted) return;
      setState(() => _biometric = authenticated && value);
    } catch (_) {
      if (!mounted) return;
      setState(() => _biometric = false);
    }
  }

  Future<void> _logout() async {
    final confirmed = await showDialog<bool>(
          context: context,
          builder: (ctx) => AlertDialog(
            title: const Text('Se déconnecter'),
            content: const Text('Voulez-vous vraiment vous déconnecter ?'),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(ctx, false),
                child: const Text('Annuler'),
              ),
              PrimaryButton(
                label: 'Déconnexion',
                onPressed: () => Navigator.pop(ctx, true),
                variant: PrimaryButtonVariant.outlined,
              ),
            ],
          ),
        ) ??
        false;
    if (confirmed && mounted) {
      widget.onLogout();
    }
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colors;

    return Scaffold(
      backgroundColor: colors.bg,
      appBar: AppBar(
        title: const Text('Profil'),
        backgroundColor: colors.surface,
        foregroundColor: colors.text,
        elevation: 0,
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : _error != null
              ? Center(
                  child: Column(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      Text(_error!, style: TextStyle(color: colors.danger)),
                      const SizedBox(height: 16),
                      PrimaryButton(
                        label: 'Réessayer',
                        onPressed: _load,
                        variant: PrimaryButtonVariant.outlined,
                      ),
                    ],
                  ),
                )
              : _list(colors),
      bottomNavigationBar: Builder(
        builder: (_) => BottomNav(currentIndex: 3, onTap: (_) {}),
      ),
    );
  }

  Widget _list(AppColors colors) {
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        _carteIdentite(colors),
        const SizedBox(height: 24),
        _sectionTitre(colors, 'Réglages'),
        const SizedBox(height: 12),
        _ligneModifier(colors),
        const SizedBox(height: 8),
        _ligneMotDePasse(colors),
        const SizedBox(height: 8),
        _ligneBiometrique(colors),
        const SizedBox(height: 8),
        _ligneNotifications(colors),
        const SizedBox(height: 8),
        _ligneApparence(colors),
        const SizedBox(height: 24),
        _boutonDeconnexion(colors),
      ],
    );
  }

  Widget _carteIdentite(AppColors colors) {
    final initials = _profile?.avatarInitials ?? '??';
    return Container(
      padding: const EdgeInsets.all(20),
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
              CircleAvatar(
                radius: 28,
                backgroundColor: colors.primary.withOpacity(0.2),
                child: Text(
                  initials,
                  style: TextStyle(
                    color: colors.primary,
                    fontWeight: FontWeight.bold,
                    fontSize: 20,
                  ),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      _profile?.nomComplet ?? '…',
                      style: TextStyle(
                        color: colors.text,
                        fontSize: 18,
                        fontWeight: FontWeight.bold,
                      ),
                    ),
                    Text(
                      _profile?.email ?? '…',
                      style: TextStyle(color: colors.muted, fontSize: 14),
                    ),
                  ],
                ),
              ),
              Container(
                padding: const EdgeInsets.symmetric(
                  horizontal: 8,
                  vertical: 4,
                ),
                decoration: BoxDecoration(
                  color: _profile?.emailVerifie == true
                      ? colors.success.withOpacity(0.15)
                      : colors.border,
                  borderRadius: BorderRadius.circular(8),
                  border: Border.all(
                    color: _profile?.emailVerifie == true
                        ? colors.success
                        : colors.border,
                  ),
                ),
                child: Text(
                  _profile?.emailVerifie == true
                      ? 'Compte vérifié'
                      : 'Non vérifié',
                  style: TextStyle(
                    color: _profile?.emailVerifie == true
                        ? colors.success
                        : colors.muted,
                    fontSize: 11,
                    fontWeight: FontWeight.bold,
                  ),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }

  Widget _sectionTitre(AppColors colors, String titre) {
    return Text(
      titre,
      style: TextStyle(
        color: colors.text,
        fontSize: 14,
        fontWeight: FontWeight.w600,
      ),
    );
  }

  Widget _ligneModifier(AppColors colors) {
    return _menuLigne(
      colors,
      icon: Icons.edit,
      titre: 'Modifier mes informations',
      sousTitre: 'Prénom, nom, email, téléphone',
      onTap: () {},
    );
  }

  Widget _ligneMotDePasse(AppColors colors) {
    return _menuLigne(
      colors,
      icon: Icons.lock,
      titre: 'Changer le mot de passe',
      sousTitre: 'Sécurisez votre compte',
      onTap: () {},
    );
  }

  Widget _ligneBiometrique(AppColors colors) {
    return SwitchListTile(
      title: Text(
        'Verrouillage biométrique',
        style: TextStyle(color: colors.text),
      ),
      subtitle: Text(
        _biometricSupported
            ? 'Utilisez votre empreinte ou votre visage'
            : 'Non supporté',
        style: TextStyle(color: colors.muted, fontSize: 12),
      ),
      value: _biometric,
      onChanged: _biometricSupported ? _toggleBiometric : null,
      activeThumbColor: colors.primary,
      controlAffinity: ListTileControlAffinity.trailing,
      secondary: Icon(Icons.fingerprint, color: colors.muted),
    );
  }

  Widget _ligneNotifications(AppColors colors) {
    return SwitchListTile(
      title: Text(
        'Notifications',
        style: TextStyle(color: colors.text),
      ),
      subtitle: Text(
        'Recevoir les alertes de sécurité',
        style: TextStyle(color: colors.muted, fontSize: 12),
      ),
      value: _notifications,
      onChanged: (v) => setState(() => _notifications = v),
      activeThumbColor: colors.primary,
      controlAffinity: ListTileControlAffinity.trailing,
      secondary: Icon(Icons.notifications, color: colors.muted),
    );
  }

  Widget _ligneApparence(AppColors colors) {
    return ListTile(
      title: Text(
        'Apparence',
        style: TextStyle(color: colors.text),
      ),
      subtitle: const Text(
        'Automatique, selon le réglage du téléphone',
        style: TextStyle(color: Colors.grey, fontSize: 12),
      ),
      trailing: const Icon(Icons.brightness_auto, color: Colors.grey),
      enabled: false,
    );
  }

  Widget _menuLigne(
    AppColors colors, {
    required IconData icon,
    required String titre,
    required String sousTitre,
    required VoidCallback onTap,
  }) {
    return ListTile(
      leading: Icon(icon, color: colors.primary),
      title: Text(titre, style: TextStyle(color: colors.text)),
      subtitle:
          Text(sousTitre, style: TextStyle(color: colors.muted, fontSize: 12)),
      trailing: const Icon(Icons.chevron_right, color: Colors.grey),
      onTap: onTap,
    );
  }

  Widget _boutonDeconnexion(AppColors colors) {
    return Center(
      child: PrimaryButton(
        label: 'Se déconnecter',
        onPressed: _logout,
        variant: PrimaryButtonVariant.outlined,
      ),
    );
  }
}
