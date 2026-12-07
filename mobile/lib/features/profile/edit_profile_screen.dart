import 'package:flutter/material.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/widgets/primary_button.dart';
import 'package:mfa_app/widgets/bottom_nav.dart';
import 'package:mfa_app/widgets/app_text_field.dart';
import 'package:mfa_app/features/profile/profile_model.dart';
import 'package:mfa_app/features/profile/profile_repository.dart';

class EditProfileScreen extends StatefulWidget {
  final Profile initialProfile;
  final ProfileRepository repository;

  const EditProfileScreen({
    super.key,
    required this.initialProfile,
    required this.repository,
  });

  @override
  State<EditProfileScreen> createState() => _EditProfileScreenState();
}

class _EditProfileScreenState extends State<EditProfileScreen> {
  late final TextEditingController _prenomCtrl;
  late final TextEditingController _nomCtrl;
  late final TextEditingController _emailCtrl;
  late final TextEditingController _telCtrl;

  String? _emailOriginal;
  bool _codeValide = false;
  bool _loading = false;
  String? _error;
  String? _success;

  final _formKey = GlobalKey<FormState>();

  @override
  void initState() {
    super.initState();
    _prenomCtrl = TextEditingController(text: widget.initialProfile.prenom);
    _nomCtrl = TextEditingController(text: widget.initialProfile.nom);
    _emailCtrl = TextEditingController(text: widget.initialProfile.email);
    _telCtrl =
        TextEditingController(text: widget.initialProfile.telephone ?? '');
    _emailOriginal = widget.initialProfile.email;
  }

  @override
  void dispose() {
    _prenomCtrl.dispose();
    _nomCtrl.dispose();
    _emailCtrl.dispose();
    _telCtrl.dispose();
    super.dispose();
  }

  String? _validerPrenom(String? v) {
    if (v == null || v.isEmpty) return 'Prénom requis';
    return null;
  }

  String? _validerNom(String? v) {
    if (v == null || v.isEmpty) return 'Nom requis';
    return null;
  }

  String? _validerEmail(String? v) {
    if (v == null || v.isEmpty) return 'Email requis';
    if (!RegExp(r'^[\w-\.]+@([\w-]+\.)+[\w-]{2,4}$').hasMatch(v)) {
      return 'Email invalide';
    }
    return null;
  }

  String? _validerTelephone(String? v) {
    if (v == null || v.isEmpty) return null;
    if (!RegExp(r'^\+?[\d\s]{7,20}$').hasMatch(v)) {
      return 'Téléphone invalide';
    }
    return null;
  }

  bool get _emailModifie => _emailCtrl.text.trim() != _emailOriginal!.trim();

  Future<void> _enregistrer() async {
    if (!_formKey.currentState!.validate()) return;
    if (_emailModifie && !_codeValide) {
      setState(() => _error = 'Veuillez saisir le code de vérification envoyé');
      return;
    }
    setState(() {
      _loading = true;
      _error = null;
      _success = null;
    });
    try {
      await widget.repository.updateProfile(Profile(
        id: widget.initialProfile.id,
        prenom: _prenomCtrl.text.trim(),
        nom: _nomCtrl.text.trim(),
        email: _emailCtrl.text.trim(),
        telephone: _telCtrl.text.trim().isEmpty ? null : _telCtrl.text.trim(),
        emailVerifie:
            _emailModifie ? false : widget.initialProfile.emailVerifie,
        avatarInitials: widget.initialProfile.avatarInitials,
      ));
      if (!mounted) return;
      setState(() {
        _loading = false;
        _success = 'Modifications enregistrées';
        _codeValide = false;
      });
      _clearSensible();
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _loading = false;
        _error = 'Échec de l\'enregistrement';
      });
    }
  }

  void _clearSensible() {
    _telCtrl.clear();
  }

  Widget _codeOtp() {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const Text(
          'Code de vérification (6 chiffres)',
          style: TextStyle(fontSize: 14, fontWeight: FontWeight.w500),
        ),
        const SizedBox(height: 8),
        Row(
          mainAxisAlignment: MainAxisAlignment.spaceEvenly,
          children: List.generate(6, (_) => _codeCase()),
        ),
        const SizedBox(height: 8),
        Text(
          _codeValide ? 'Code validé' : 'Code non validé',
          style: TextStyle(
            color: _codeValide ? Colors.green : Colors.grey,
            fontSize: 12,
          ),
        ),
      ],
    );
  }

  Widget _codeCase() {
    return SizedBox(
      width: 44,
      height: 54,
      child: TextField(
        textAlign: TextAlign.center,
        maxLength: 1,
        keyboardType: TextInputType.number,
        decoration: const InputDecoration(
          counterText: '',
          border: OutlineInputBorder(
              borderRadius: BorderRadius.all(Radius.circular(16))),
        ),
        onChanged: (v) {
          setState(
              () => _codeValide = v.length == 1 && int.tryParse(v) != null);
        },
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colors;

    return Scaffold(
      backgroundColor: colors.bg,
      appBar: AppBar(
        title: const Text('Mes informations'),
        backgroundColor: colors.surface,
        foregroundColor: colors.text,
        elevation: 0,
      ),
      body: Form(
        key: _formKey,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            AppTextField(
              label: 'Prénom',
              controller: _prenomCtrl,
              icon: Icons.person,
              validator: _validerPrenom,
            ),
            const SizedBox(height: 16),
            AppTextField(
              label: 'Nom',
              controller: _nomCtrl,
              icon: Icons.person_outline,
              validator: _validerNom,
            ),
            const SizedBox(height: 16),
            AppTextField(
              label: 'Email',
              controller: _emailCtrl,
              icon: Icons.email,
              validator: _validerEmail,
            ),
            const SizedBox(height: 16),
            AppTextField(
              label: 'Téléphone (facultatif)',
              controller: _telCtrl,
              icon: Icons.phone,
              validator: _validerTelephone,
            ),
            const SizedBox(height: 16),
            if (_emailModifie) ...[
              Container(
                padding: const EdgeInsets.all(16),
                decoration: BoxDecoration(
                  color: colors.successBg,
                  borderRadius: BorderRadius.circular(16),
                  border: Border.all(color: colors.successBorder),
                ),
                child: Text(
                  'Un code de vérification sera envoyé à la nouvelle adresse.',
                  style: TextStyle(color: colors.success),
                ),
              ),
              const SizedBox(height: 16),
              _codeOtp(),
              const SizedBox(height: 16),
            ],
            Row(
              children: [
                Expanded(
                  child: PrimaryButton(
                    label: 'Enregistrer les modifications',
                    onPressed: _loading ? null : _enregistrer,
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: PrimaryButton(
                    label: 'Annuler',
                    onPressed: _loading ? null : () => Navigator.pop(context),
                    variant: PrimaryButtonVariant.outlined,
                  ),
                ),
              ],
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
      ),
      bottomNavigationBar: Builder(
        builder: (_) => BottomNav(currentIndex: 3, onTap: (_) {}),
      ),
    );
  }
}
