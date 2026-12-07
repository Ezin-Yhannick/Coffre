import 'package:flutter/material.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/widgets/primary_button.dart';
import 'package:mfa_app/widgets/bottom_nav.dart';
import 'package:mfa_app/widgets/app_text_field.dart';
import 'package:mfa_app/features/profile/password_strength.dart';
import 'package:mfa_app/features/profile/profile_repository.dart';

class ChangePasswordScreen extends StatefulWidget {
  final ProfileRepository repository;

  const ChangePasswordScreen({super.key, required this.repository});

  @override
  State<ChangePasswordScreen> createState() => _ChangePasswordScreenState();
}

class _ChangePasswordScreenState extends State<ChangePasswordScreen> {
  final _actuelCtrl = TextEditingController();
  final _nouveauCtrl = TextEditingController();
  final _confirmCtrl = TextEditingController();

  bool _actuelVisible = false;
  bool _nouveauVisible = false;
  bool _confirmVisible = false;
  bool _deconnecterAutres = true;
  bool _loading = false;
  String? _error;
  String? _success;

  Color _couleurForce(String force) {
    switch (force) {
      case 'Faible':
        return Colors.red;
      case 'Moyen':
        return Colors.orange;
      case 'Fort':
        return Colors.green;
      default:
        return Colors.grey;
    }
  }

  Future<void> _envoyer() async {
    final actuel = _actuelCtrl.text;
    final nouveau = _nouveauCtrl.text;
    final confirmation = _confirmCtrl.text;

    if (actuel.isEmpty || nouveau.isEmpty || confirmation.isEmpty) {
      setState(() => _error = 'Tous les champs sont requis');
      return;
    }
    if (!PasswordStrength.estValide(nouveau)) {
      setState(() =>
          _error = 'Le nouveau mot de passe ne respecte pas toutes les règles');
      return;
    }
    if (nouveau != confirmation) {
      setState(
          () => _error = 'Les nouveaux mots de passe ne correspondent pas');
      return;
    }

    setState(() {
      _loading = true;
      _error = null;
      _success = null;
    });

    try {
      await widget.repository.changerMotDePasse(actuel, nouveau);
      if (!mounted) return;
      setState(() {
        _loading = false;
        _success =
            'Mot de passe modifié. Un code OTP vous sera demandé par email.';
      });
      _viderChamps();
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _loading = false;
        _error = 'Échec de la modification du mot de passe';
      });
      _viderChamps();
    }
  }

  void _viderChamps() {
    _actuelCtrl.clear();
    _nouveauCtrl.clear();
    _confirmCtrl.clear();
  }

  @override
  void dispose() {
    _actuelCtrl.dispose();
    _nouveauCtrl.dispose();
    _confirmCtrl.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colors;
    final nouveau = _nouveauCtrl.text;
    final force = nouveau.isEmpty ? '-' : PasswordStrength.force(nouveau);
    final manquantes = nouveau.isEmpty
        ? <String>[]
        : PasswordStrength.reglesManquantes(nouveau);

    return Scaffold(
      backgroundColor: colors.bg,
      appBar: AppBar(
        title: const Text('Mot de passe'),
        backgroundColor: colors.surface,
        foregroundColor: colors.text,
        elevation: 0,
      ),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          AppTextField(
            label: 'Mot de passe actuel',
            controller: _actuelCtrl,
            icon: Icons.lock,
            obscureText: !_actuelVisible,
            onChanged: (_) => setState(() {}),
            enableSuggestions: false,
            autocorrect: false,
            enableInteractiveSelection: false,
          ),
          const SizedBox(height: 16),
          AppTextField(
            label: 'Nouveau mot de passe',
            controller: _nouveauCtrl,
            icon: Icons.lock_open,
            obscureText: !_nouveauVisible,
            onChanged: (_) => setState(() {}),
          ),
          const SizedBox(height: 8),
          Text(
            force == '-' ? '' : 'Force : $force',
            style: TextStyle(
              color: _couleurForce(force),
              fontWeight: FontWeight.w600,
              fontSize: 14,
            ),
          ),
          ...manquantes.map(
            (r) => Padding(
              padding: const EdgeInsets.only(left: 8, top: 2),
              child: Text(
                '• $r',
                style: TextStyle(color: colors.muted, fontSize: 12),
              ),
            ),
          ),
          const SizedBox(height: 16),
          AppTextField(
            label: 'Confirmer le nouveau mot de passe',
            controller: _confirmCtrl,
            icon: Icons.lock_outline,
            obscureText: !_confirmVisible,
            onChanged: (_) => setState(() {}),
          ),
          const SizedBox(height: 16),
          CheckboxListTile(
            title: const Text('Déconnecter mes autres appareils'),
            subtitle:
                const Text('Recommandé après un changement de mot de passe'),
            value: _deconnecterAutres,
            onChanged: (v) => setState(() => _deconnecterAutres = v ?? true),
            activeColor: colors.primary,
            controlAffinity: ListTileControlAffinity.trailing,
          ),
          const SizedBox(height: 8),
          Container(
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: colors.surface2,
              borderRadius: BorderRadius.circular(16),
              border: Border.all(color: colors.border),
            ),
            child: Row(
              children: [
                const Icon(Icons.info_outline, color: Colors.blue, size: 20),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(
                    'Un code envoyé par email vous sera demandé avant validation (étape OTP).',
                    style: TextStyle(color: colors.muted, fontSize: 13),
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 20),
          PrimaryButton(
            label: 'Enregistrer',
            onPressed: _loading ? null : _envoyer,
          ),
          if (_error != null) ...[
            const SizedBox(height: 12),
            Text(_error!, style: TextStyle(color: colors.danger)),
          ],
          if (_success != null) ...[
            const SizedBox(height: 12),
            Text(_success!, style: TextStyle(color: Colors.green)),
          ],
        ],
      ),
      bottomNavigationBar: Builder(
        builder: (_) => BottomNav(currentIndex: 3, onTap: (_) {}),
      ),
    );
  }
}
