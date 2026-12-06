import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_svg/flutter_svg.dart';
import 'package:mfa_app/core/theme/app_theme.dart';

enum AuthProvider { google, github, microsoft, facebook }

extension AuthProviderLabel on AuthProvider {
  String get label {
    switch (this) {
      case AuthProvider.google:
        return 'Google';
      case AuthProvider.github:
        return 'GitHub';
      case AuthProvider.microsoft:
        return 'Microsoft';
      case AuthProvider.facebook:
        return 'Facebook';
    }
  }

  String get initial {
    switch (this) {
      case AuthProvider.google:
        return 'G';
      case AuthProvider.github:
        return 'G';
      case AuthProvider.microsoft:
        return 'M';
      case AuthProvider.facebook:
        return 'F';
    }
  }

  String get asset {
    switch (this) {
      case AuthProvider.google:
        return 'mobile/assets/logos/google.svg';
      case AuthProvider.github:
        return 'mobile/assets/logos/github.svg';
      case AuthProvider.microsoft:
        return 'mobile/assets/logos/microsoft.svg';
      case AuthProvider.facebook:
        return 'mobile/assets/logos/facebook.svg';
    }
  }
}

/// Pédro : logo d'un fournisseur d'identité.
///
/// Affiche le fichier SVG officiel s'il est présent et valide ; sinon affiche
/// un cercle avec l'initiale du fournisseur (jamais de faux logo généré).
/// GitHub bénéficie d'une variante claire/sombre adaptée au thème (couleur =
/// couleur de texte du thème : foncée en clair, claire en sombre).
class ProviderLogo extends StatefulWidget {
  const ProviderLogo({
    super.key,
    required this.provider,
    this.size = 24,
  });

  final AuthProvider provider;
  final double size;

  @override
  State<ProviderLogo> createState() => _ProviderLogoState();
}

class _ProviderLogoState extends State<ProviderLogo> {
  bool _svgValid = false;
  bool _loaded = false;

  @override
  void initState() {
    super.initState();
    _checkSvg();
  }

  Future<void> _checkSvg() async {
    final valid = await _isValidSvg(widget.provider.asset);
    if (!mounted) return;
    setState(() {
      _svgValid = valid;
      _loaded = true;
    });
  }

  /// Vérifie qu'un asset est un SVG valide (commence par <svg).
  /// Retourne false si le fichier est absent, vide ou invalide.
  Future<bool> _isValidSvg(String asset) async {
    try {
      final data = await rootBundle.load(asset);
      if (data.lengthInBytes == 0) return false;
      return utf8.decode(data.buffer.asUint8List()).trim().startsWith('<svg');
    } catch (_) {
      return false;
    }
  }

  ColorFilter? _colorFilter(AppColors colors) {
    // GitHub : variante claire/sombre adaptée au thème (couleur du texte :
    // foncée en clair, claire en sombre).
    if (widget.provider == AuthProvider.github) {
      return ColorFilter.mode(colors.text, BlendMode.srcIn);
    }
    return null;
  }

  Widget _initialCircle(AppColors colors) {
    return CircleAvatar(
      radius: widget.size / 2,
      backgroundColor: colors.primary.withOpacity(0.2),
      child: Text(
        widget.provider.initial,
        style: TextStyle(
          color: colors.primary,
          fontWeight: FontWeight.bold,
          fontSize: widget.size * 0.5,
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colors;
    if (!_loaded || !_svgValid) {
      return _initialCircle(colors);
    }
    return SvgPicture.asset(
      widget.provider.asset,
      width: widget.size,
      height: widget.size,
      colorFilter: _colorFilter(colors),
    );
  }
}
