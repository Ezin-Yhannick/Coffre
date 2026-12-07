class PasswordStrength {
  static const _communs = {
    'password',
    '123456',
    '123456789',
    'qwerty',
    'azerty',
    'motdepasse',
    'admin',
    'welcome',
    'monmotdepasse',
    '12345678',
  };

  static String force(String mdp) {
    int score = 0;
    if (mdp.length >= 12) score++;
    if (RegExp(r'[A-Z]').hasMatch(mdp)) score++;
    if (RegExp(r'[a-z]').hasMatch(mdp)) score++;
    if (RegExp(r'[0-9]').hasMatch(mdp)) score++;
    if (RegExp(r'[!@#\$%^&*(),.?":{}|<>]').hasMatch(mdp)) score++;
    if (score <= 2) return 'Faible';
    if (score <= 4) return 'Moyen';
    return 'Fort';
  }

  static bool estValide(String mdp) {
    return mdp.length >= 12 &&
        RegExp(r'[A-Z]').hasMatch(mdp) &&
        RegExp(r'[a-z]').hasMatch(mdp) &&
        RegExp(r'[0-9]').hasMatch(mdp) &&
        RegExp(r'[!@#\$%^&*(),.?":{}|<>]').hasMatch(mdp) &&
        !_communs.contains(mdp.toLowerCase());
  }

  static List<String> reglesManquantes(String mdp) {
    final manquantes = <String>[];
    if (mdp.length < 12) manquantes.add('12 caractères minimum');
    if (!RegExp(r'[A-Z]').hasMatch(mdp)) manquantes.add('majuscule');
    if (!RegExp(r'[a-z]').hasMatch(mdp)) manquantes.add('minuscule');
    if (!RegExp(r'[0-9]').hasMatch(mdp)) manquantes.add('chiffre');
    if (!RegExp(r'[!@#\$%^&*(),.?":{}|<>]').hasMatch(mdp)) {
      manquantes.add('symbole');
    }
    if (_communs.contains(mdp.toLowerCase()))
      manquantes.add('mot de passe trop courant');
    return manquantes;
  }

  static bool estTropCommun(String mdp) => _communs.contains(mdp.toLowerCase());
}
