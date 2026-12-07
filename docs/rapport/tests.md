# Plan de tests — Coffre

Ce document constitue la **checklist exécutable à la main** des tests de
l'application mobile Coffre, complétée par des tests d'intégration Flutter
automatisés pour les écrans 7 à 12 en mode Mock.

> Conventions : chaque test manuel indique les **étapes**, le **résultat
> attendu**, une case **OK / KO** et une zone **capture d'écran**. Les
> résultats de tests sont à renseigner manuellement lors de la campagne de
> recette.

---

## 0. Lancement de l'application sur émulateur avec backend local

### 0.1 Prérequis
- Flutter >= 3.24 (Dart 3.4+)
- Java (JDK) 21
- Docker + Compose
- Android Studio avec un émulateur Android (ou un vrai téléphone)

### 0.2 Démarrer le backend, la base de données et Mailpit

À la racine du dépôt :

```bash
cp .env.example .env
docker compose up --build
```

| Service | URL |
|---------|-----|
| API (Spring Boot) | http://localhost:8080/api/health |
| Mailpit (lecture des OTP par email) | http://localhost:8025 |
| PostgreSQL | localhost:5432 |

> Le fichier `.env` ne doit **jamais** être committé.

### 0.3 Préparer l'application mobile

Une seule fois, dans `mobile/` :

```bash
cd mobile
flutter create . --project-name mfa_app --org com.example --platforms android,ios
flutter pub get
```

### 0.4 Lancer l'app sur l'émulateur (adresse 10.0.2.2)

L'émulateur Android ne peut pas joindre `localhost` de l'ordinateur hôte
(il désigne l'émulateur lui-même). L'hôte de la machine est joignable via
l'adresse spéciale **`10.0.2.2`**.

```bash
flutter run \
  --dart-define=API_URL=http://10.0.2.2:8080/api \
  --dart-define=USE_MOCK=true
```

- `API_URL=http://10.0.2.2:8080/api` : l'émulateur joigne le Spring Boot
  tournant sur l'ordinateur hôte.
- `USE_MOCK=true` (valeur par défaut) : l'application utilise les données
  simulées (Mock) pour les écrans 7 à 12, sans dépendre du vrai backend.

Pour un **vrai téléphone**, remplacer `10.0.2.2` par l'adresse IP de
l'ordinateur sur le réseau local.

Le thème (clair/sombre) suit le réglage du téléphone (`ThemeMode.system`).

---

## 1. Checklist à la main — Parcours complet (émulateur + téléphone réel)

| # | Test | Étapes | Résultat attendu | OK / KO | Capture d'écran |
|---|------|--------|------------------|---------|-----------------|
| 1.1 | Lancement écran d'accueil | Lancer l'app sur l'émulateur. Vérifier l'écran d'accueil (écran 7). | L'écran « Accueil » s'affiche avec « Bienvenue, <Prénom> », la date du jour en français et la carte « Cet appareil ». | [ ] | [ ] |
| 1.2 | Navigation entre les 4 onglets | Cliquer successivement sur Accueil, Appareils, Journal, Profil (barre inférieure). | Chaque onglet affiche son écran correspondant (écrans 7, 8, 9, 10). L'onglet actif est coloré en primary. | [ ] | [ ] |
| 1.3 | Génération du défi QR | Se connecter (parcours 3 facteurs) jusqu'à l'étape QR. L'émulateur affiche le QR code à l'écran. | Un QR code s'affiche sur l'émulateur avec un compte à rebours de 60 s. | [ ] | [ ] |
| 1.4 | Scan par téléphone réel | Scanner le QR code avec le téléphone réel (application de confiance / scanner). | Le téléphone réel détecte le payload du QR et propose d'approuver ou refuser. | [ ] | [ ] |
| 1.5 | Approbation sur le téléphone réel | Approuver le défi sur le téléphone réel. | L'émulateur reçoit le statut APPROVED et renvoie `accessToken` + `refreshToken` ; l'utilisateur est authentifié. | [ ] | [ ] |
| 1.6 | Lecture de l'OTP dans Mailpit | Ouvrir http://localhost:8025 dans un navigateur. Vérifier la réception de l'email OTP à l'étape 2. | L'email contenant le code OTP est présent dans la boîte Mailpit. | [ ] | [ ] |

---

## 2. Checklist à la main — Thème clair/sombre automatique

| # | Test | Étapes | Résultat attendu | OK / KO | Capture d'écran |
|---|------|--------|------------------|---------|-----------------|
| 2.1 | Thème clair | Régler le téléphone en mode clair. Relancer ou reprendre l'app. | Tous les écrans utilisent la palette claire (bg #F4F6FC, surface #FFFFFF, primary #3F52DB…). | [ ] | [ ] |
| 2.2 | Thème sombre | Régler le téléphone en mode sombre. Relancer ou reprendre l'app. | Tous les écrans utilisent la palette sombre (bg #0A0F1E, surface #121A30, primary #7B8CFF…). | [ ] | [ ] |
| 2.3 | Changement à chaud | Basculer le réglage du téléphone clair ↔ sombre alors que l'app est ouverte. | L'interface bascule immédiatement en clair ou sombre sans redémarrage (ThemeMode.system). | [ ] | [ ] |

---

## 3. Checklist à la main — Tests de sécurité et cas limites

| # | Test | Étapes | Résultat attendu | OK / KO | Capture d'écran |
|---|------|--------|------------------|---------|-----------------|
| 3.1 | Rejeu d'un QR déjà utilisé | Scanner un QR déjà approuvé avec le téléphone réel. | Le serveur renvoie une erreur (défi déjà consommé) ; l'accès n'est pas accordé. | [ ] | [ ] |
| 3.2 | QR expiré (> 60 s) | Attendre plus de 60 s après génération du défi QR, puis tenter l'approbation. | Le serveur renvoie EXPIRED ; un nouveau défi doit être généré. | [ ] | [ ] |
| 3.3 | Mauvais OTP x6 | Saisir 6 codes OTP erronés consécutivement à l'étape 2. | Le compte est verrouillé / l'API renvoie 429 (trop d'essais) ; nouvel essai bloqué temporairement. | [ ] | [ ] |
| 3.4 | Jeton expiré | Attendre l'expiration du `stepToken` ou du `accessToken`, puis tenter une action authentifiée. | L'API renvoie 401 ; le flux `onUnauthorized` est déclenché (déconnexion ou renouvellement). | [ ] | [ ] |
| 3.5 | Appareil non approuvé | Tenter d'accéder à une fonction nécessitant un appareil de confiance depuis un appareil non marqué de confiance. | L'API renvoie 403 ; l'action est refusée. | [ ] | [ ] |
| 3.6 | Retrait d'un appareil de confiance | Depuis l'écran Appareils (écran 8), cliquer « Retirer » sur un appareil marqué de confiance (non courant). | Une boîte de dialogue d'avertissement renforcé s'affiche. Après confirmation, l'appareil est retiré et disparaît de la liste. | [ ] | [ ] |
| 3.7 | Retrait de l'appareil courant impossible | Cliquer « Retirer » sur l'appareil courant (marqué « Courant »). | L'action est bloquée : « Vous ne pouvez pas retirer l'appareil courant ». | [ ] | [ ] |
| 3.8 | Aucune donnée sensible dans les logs | Vérifier les logs de l'application (aucun mot de passe ni token n'apparaît). | Aucun mot de passe en clair, aucun token dans les logs ni dans l'état de l'UI. | [ ] | [ ] |
| 3.9 | Champs vidés après changement de mot de passe | Depuis l'écran Mot de passe (écran 12), soumettre un changement valide. | Les champs actuel / nouveau / confirmation sont vidés après envoi. | [ ] | [ ] |

---

## 4. Tests d'intégration Flutter — Écrans 7 à 12 (mode Mock)

### 4.1 Fichier
`mobile/integration_test/screens_7_to_12_integration_test.dart`

### 4.2. Principe
Chaque écran est monté dans un `MaterialApp` avec son thème (clair et sombre) et le dépôt **Mock** (`AppConfig.useMock`, valeur par défaut `true`). Aucun appel réseau n'est effectué ; les données proviennent des repositories Mock (entrées réalistes en français, villes du Bénin).

### 4.3 Scénarios couverts

| Écrans | Test clair | Test sombre | Vérifications |
|--------|------------|-------------|---------------|
| 7 - Accueil | ✅ | ✅ | « Bienvenue », « Cet appareil », « Appareils/Connexions/Alertes » |
| 8 - Appareils | ✅ | ✅ | « Appareils », « Google Pixel 8 », « Confiance », « Courant » |
| 9 - Journal | ✅ | ✅ | « Journal », « Connexion réussie », filtres présents |
| 10 - Profil | ✅ | ✅ | « Pédro Responsable Mobile », email, « Compte vérifié » |
| 11 - Modifier infos | ✅ | ✅ | « Mes informations », « Prénom », « Enregistrer », « Annuler » |
| 12 - Mot de passe | ✅ | ✅ | « Mot de passe », 3 champs (actuel/nouveau/confirmation) |

### 4.4 Lancement

Depuis la racine du projet :

```bash
cd mobile
flutter test integration_test/screens_7_to_12_integration_test.dart
```

Tous les tests doivent passer en vert (0 échec).

---

## 5. Suivi de campagne

| Campagne | Date | Testeur | Résultat global | Commentaires |
|----------|------|---------|-----------------|--------------|
| Recette v1.0 | [À COMPLÉTER] | [À COMPLÉTER] | [À COMPLÉTER] | [À COMPLÉTER] |
| Recette v1.1 | [À COMPLÉTER] | [À COMPLÉTER] | [À COMPLÉTER] | [À COMPLÉTER] |

Tout test marqué KO doit faire l'objet d'une anomalie associée et d'une reprise avant fusion de la branche `feature/…`.
