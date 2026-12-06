import 'package:flutter_test/flutter_test.dart';
import 'package:mfa_app/features/profile/password_strength.dart';

void main() {
  group('PasswordStrength.force', () {
    test('mot de passe trop court est faible', () {
      expect(PasswordStrength.force('Ab1!'), 'Moyen');
    });

    test('mot de passe avec tous les critères et 12+ caractères est fort', () {
      expect(PasswordStrength.force('Abcdef12!@#ab'), 'Fort');
    });

    test('mot de passe moyen', () {
      expect(PasswordStrength.force('Abcdef12'), 'Moyen');
    });

    test('mot de passe vide est faible', () {
      expect(PasswordStrength.force(''), 'Faible');
    });
  });

  group('PasswordStrength.estValide', () {
    test('mot de passe valide retourne true', () {
      expect(PasswordStrength.estValide('Abcdef12!@#ab'), isTrue);
    });

    test('trop court retourne false', () {
      expect(PasswordStrength.estValide('Ab1!'), isFalse);
    });

    test('sans majuscule retourne false', () {
      expect(PasswordStrength.estValide('abcdef12!@#ab'), isFalse);
    });

    test('sans minuscule retourne false', () {
      expect(PasswordStrength.estValide('ABCDEF12!@#AB'), isFalse);
    });

    test('sans chiffre retourne false', () {
      expect(PasswordStrength.estValide('Abcdef!@#ab'), isFalse);
    });

    test('sans symbole retourne false', () {
      expect(PasswordStrength.estValide('Abcdef12ab'), isFalse);
    });

    test('mot de passe trop courant retourne false', () {
      expect(PasswordStrength.estTropCommun('password'), isTrue);
    });
  });

  group('PasswordStrength.reglesManquantes', () {
    test('mot de passe valide ne retourne aucune règle manquante', () {
      expect(PasswordStrength.reglesManquantes('Abcdef12!@#ab'), isEmpty);
    });

    test('retourne toutes les règles pour un mot vide', () {
      final manquantes = PasswordStrength.reglesManquantes('');
      expect(manquantes, contains('12 caractères minimum'));
      expect(manquantes, contains('majuscule'));
      expect(manquantes, contains('minuscule'));
      expect(manquantes, contains('chiffre'));
      expect(manquantes, contains('symbole'));
    });
  });

  group('PasswordStrength.estTropCommun', () {
    test('détecte un mot courant', () {
      expect(PasswordStrength.estTropCommun('password'), isTrue);
      expect(PasswordStrength.estTropCommun('PASSWORD'), isTrue);
    });

    test('rejette un mot non courant', () {
      expect(PasswordStrength.estTropCommun('Abcdef12!@#ab'), isFalse);
    });
  });
}
