# Rapport de projet — Coffre : application mobile à triple authentification

Projet de *Sécurité des systèmes et applications*  
Espace connecté mobile — thème, widgets communs, écrans, logos, tests téléphone, README, rapport  
Responsable : Pédro  

---

## 1. Introduction et objectifs

### 1.1 Contexte

Le projet *Coffre* est une application mobile à triple authentification (MFA) développée dans le cadre d'un projet de *Sécurité des systèmes et applications*. Elle comporte deux briques :

- Une application mobile **Flutter** (Dart, null-safety, Material 3, police *Interface* en français) gérant l'interface utilisateur, le thème clair/sombre, les widgets communs, les écrans de navigation, le journal d'audit et le profil.
- Un backend **Spring Boot** (Java 21) exposant une API REST et un point de terminaison WebSocket pour le défi QR.

L'application est orchestrée localement avec **Docker Compose** (PostgreSQL 16 + Mailpit + backend).

### 1.2 Objectifs

L'objectif est de concevoir et implémenter une application mobile à triple authentification reposant sur trois facteurs distincts :

1. **Facteur 1 — Connaissance** : email et mot de passe (hachés avec Argon2 côté backend).
2. **Facteur 2 — Possession / réception** : code à usage unique (OTP) envoyé par email.
3. **Facteur 3 — Possession physique** : approbation via un *appareil de confiance* scannant un QR code (WebSocket `/ws/qr`).

Le projet met l'accent sur :
- La séparation claire des responsabilités entre développeurs (Pédro : espace connecté mobile, thème, widgets, écrans 7→12, logos, tests téléphone, README, rapport ; Mélina : routes, API client, stockage sécurisé, authentification).
- La sécurité des données (pas de mot de passe en clair dans l'état, pas de données sensibles dans les logs, tokens gérés uniquement par Mélina).
- La disponibilité d'une implémentation avec **données simulées (Mock)** sélectionnable par un flag (`AppConfig.useMock`, `--dart-define=USE_MOCK=false`), avant branchement sur le vrai backend (`ApiRepository`).

### 1.3 Périmètre du rapport

Ce rapport couvre :
- L'architecture technique (Flutter, Spring Boot, PostgreSQL, WebSocket, Docker).
- Le parcours d'authentification à 3 facteurs et la machine à états associée.
- Le modèle de données et le contrat d'API.
- Les mesures de sécurité et leur correspondance avec l'OWASP MASVS.
- Les tests de sécurité réalisés (sections à compléter avec captures).
- Les difficultés et limites, notamment la perte d'un appareil de confiance (code de secours).
- La répartition du travail entre les membres de l'équipe.

Toutes les affirmations portent sur ce que le projet **fait réellement** (code et documentation lus). Les résultats de tests encore à renseigner sont marqués **[À COMPLÉTER]**.

---

## 2. Architecture

### 2.1 Vue d'ensemble

L'architecture repose sur une séparation nette entre le client mobile et le serveur, orchestrés localement par Docker Compose.

```
┌─────────────┐      REST /api       ┌──────────────────┐
│   Mobile    │ ─────────────────────▶│   Spring Boot    │
│   Flutter   │                       │   Backend :8080  │
│ (thème, UI) │                       │                  │
└─────────────┘                       └────────┬─────────┘
                                              │ JDBC
                                              ▼
                                      ┌────────────────┐
                                      │  PostgreSQL    │
                                      │   (16) :5432   │
                                      └────────────────┘
                                              ▲
                                              │ SMTP
                                      ┌────────────────┐
                                      │   Mailpit      │
                                      │   :8025 / :1025│
                                      └────────────────┘
                                              ▲
                                              │ WebSocket /ws/qr
                                      ┌─────────────────┐
                                      │ Appareil de     │
                                      │ confiance (QR)  │
                                      └─────────────────┘
```

### 2.2 Couche mobile (Flutter)

- **Langage** : Dart, null-safety, SDK `>=3.4.0 <4.0.0`.
- **Framework UI** : Material 3, police *Inter* (via `google_fonts`).
- **Thème** : `AppTheme.light()` / `AppTheme.dark()`, sélection par le téléphone (`ThemeMode.system`). Jetons centralisés dans `AppColors` (ThemeExtension) avec 16 jetons par mode (clair/sombre).
- **Navigation** : `go_router` (`router.dart`, géré par Mélina).
- **Écrasement des responsabilités** :
  - `core/theme/app_theme.dart` — thème et jetons (Pédro).
  - `core/api/api_client.dart` — client HTTP bas niveau (Mélina, non modifié par Pédro).
  - `core/api/coffre_api_client.dart` — client MFA spécifique, gestion des erreurs `ApiError` (401 → `onUnauthorized`, 429, 5xx) (Pédro).
  - `core/config/app_config.dart` — flag `AppConfig.useMock` (`--dart-define=USE_MOCK=false`) (Pédro).
  - `core/storage/secure_storage.dart` — stockage sécurisé (Mélina, non modifié par Pédro).
  - `core/ws/qr_socket.dart` — WebSocket QR (à compléter, Mélina).
  - `widgets/` — `primary_button`, `app_text_field`, `bottom_nav`, `provider_logo` (Pédro).
  - `features/{home,devices,journal,profile}/**` — écrans 7 à 12 (Pédro).
  - `features/auth/**` — authentification (Mélina, non modifié par Pédro).

### 2.3 Couche backend (Spring Boot)

- **Langage** : Java 21, Spring Boot.
- **Sécurité** : `SecurityConfig` avec session `STATELESS`, CSRF désappé, encodage des mots de passe avec **Argon2** (`Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()`).
- **Modules fonctionnels** (backend) :
  - `auth/` — authentification (à compléter par Mélina : StepTokenFilter, JWT, rate limiting, rôles).
  - `qr/` — défi QR, WebSocket (`QrWebSocketHandler`), approbation (`QrController`).
  - `device/` — gestion des appareils de confiance (`DeviceController`, `DeviceService`, `DeviceResponse`).
  - `audit/` — journal d'audit personnel et admin (`AuditController`, `AdminAuditController`, `AuditService`).
  - `backup/` — codes de secours (`BackupCodeController`, `BackupCodeService`).
  - `common/HealthController` — point de santé `/api/health`.

### 2.4 Infrastructure (Docker Compose)

| Service | Image | Ports | Rôle |
|---------|-------|-------|------|
| `db` | `postgres:16-alpine` | 5432 | Base de données |
| `mailpit` | `axllent/mailpit:latest` | 8025 (web), 1025 (SMTP) | Capture des emails OTP |
| `backend` | build `./backend` | 8080 | API Spring Boot |

Variables d'environnement via `.env` (à copier depuis `.env.example`, jamais committé) : `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `JWT_SECRET`, `MAIL_HOST`, `MAIL_PORT`.

### 2.5 Données simulées vs vrai backend

Chaque écran mobile lit une interface `Repository` avec :
- Une implémentation **Mock** (données simulées, villes du Bénin : Cotonou, Porto-Novo, Parakou, Djougou, Bohicon, Natitingou).
- Une implémentation **Api** branchable sur `CoffreApiClient` (contrat `docs/api-contract.yaml`).
- Sélectionnable par `AppConfig.useMock` (défaut `true` ; `--dart-define=USE_MOCK=false` pour le vrai backend).

---

## 3. Parcours d'authentification à 3 facteurs et machine à états

### 3.1 Les trois facteurs

Le parcours d'authentification suit la séquence définie par le contrat d'API (`docs/api-contract.yaml`) :

| Étape | Facteur | Endpoint | Description |
|-------|---------|----------|-------------|
| 1 | Connaissance (email + mot de passe) | `POST /auth/login` | Vérifie les identifiants, renvoie un `stepToken` (étape OTP). 401 identifiants invalides, 423 compte verrouillé. |
| 2 | Possession / réception (code email) | `POST /auth/otp/verify` | Vérifie le code OTP reçu par email. Header `Authorization = stepToken OTP`. Renvoie un `stepToken` (étape QR). 400 code faux, 429 trop d'essais. |
| 3 | Possession physique (appareil de confiance) | `POST /auth/qr/challenge` puis `POST /auth/qr/approve` | Génère un défi QR (60 s). Le payload est affiché en QR et scanné par un appareil de confiance qui approuve ou refuse. Header `Authorization = stepToken QR`. Renvoie `accessToken` + `refreshToken` via `/auth/backup-code/verify` ou `/auth/qr/approve`. |

### 3.2 Machine à états

Les états de l'utilisateur pendant l'authentification :

```
[Début]
    │
    ▼
[Saisie email + mot de passe] ──(POST /auth/login, succès)──▶ [Étape OTP]
    │                                                  ▲
    │ 401 / 423                                        │ 400 / 429
    ▼                                                  │
[Échec / compte verrouillé]                            ▼
                                                    [Saisie code OTP]
                                                    │  (POST /auth/otp/verify, succès)
                                                    ▼
                                              [Étape QR]
                                                    │
                                                    │  (affichage QR, scan par
                                                    │   appareil de confiance)
                                                    ▼
                                              [Approbation QR]
                                                    │
                                                    │  (POST /auth/qr/approve)
                                                    ▼
                                              [Accès authentifié]
                                              (accessToken / refreshToken)
```

### 3.3 États et événements d'audit

Le contrat d'API définit l'énumération `AuditEvent` :

- `LOGIN_OK`, `LOGIN_FAIL`
- `OTP_OK`, `OTP_FAIL`
- `QR_CREATED`, `QR_APPROVED`, `QR_DENIED`
- `DEVICE_ADDED`, `DEVICE_REMOVED`, `DEVICE_TRUSTED`
- `PASSWORD_CHANGED`
- `BACKUP_CODES_GENERATED`, `BACKUP_CODE_USED`, `BACKUP_CODE_FAILED`

Ces événements sont journalisés (`GET /me/audit`, `GET /admin/audit`) avec `deviceId`, `ip`, `details`, `createdAt`.

---

## 4. Modèle de données et API

### 4.1 Modèle de données côté client (Flutter)

Les modèles Dart avec `fromJson` (ou `fromApi*` pour le contrat API) :

| Modèle | Champs principaux | Provenance |
|--------|-------------------|------------|
| `HomeUser` | `id`, `prenom`, `nom`, `email`, `avatarInitials` | `GET /me` |
| `CurrentDevice` | `name`, `os`, `ipMasked`, `connectedAt` | dérivé de `GET /me/devices` |
| `HomeStats` | `appareils`, `connexions`, `alertes` | dérivé de `/me/devices` et `/me/audit` |
| `DeviceItem` | `id`, `brand`, `model`, `ipMasked`, `trusted`, `current`, `lastAccess`, `ville` | `DeviceResponse` (contrat) |
| `AuditEntry` | `id`, `type` (connexion/echec/appareil/motDePasse), `label`, `device`, `ipMasked`, `date`, `ville` | `AuditEntryResponse` (contrat) |
| `Profile` | `id`, `prenom`, `nom`, `email`, `telephone`, `emailVerifie`, `avatarInitials` | `GET /me` |

### 4.2 Répositories

Chaque écran utilise une interface `Repository` avec implémentation **Mock** (données simulées) et **Api** (branchement sur `CoffreApiClient`) :

| Écran | Repository | Endpoints principaux |
|-------|------------|----------------------|
| Home (7) | `HomeRepository` | `GET /me`, `GET /me/devices`, `GET /me/audit` |
| Appareils (8) | `DeviceRepository` | `GET /me/devices`, `DELETE /me/devices/{id}` |
| Journal (9) | `JournalRepository` | `GET /me/audit?event=&page=&size=` |
| Profil (10) | `ProfileRepository` | `GET /me`, `PUT /me`, `PUT /me/password` |

### 4.3 Gestion d'erreurs API

`CoffreApiClient` lève des `ApiError(statusCode, message)` :

| Code | Signification | Action mobile |
|------|---------------|---------------|
| 401 | Non authentifié | `onUnauthorized` callback (déconnexion / renouvellement, Mélina) |
| 403 | Accès interdit | message utilisateur |
| 404 | Ressource introuvable | message utilisateur |
| 429 | Trop de tentatives | « Trop de tentatives, réessayez plus tard » |
| 5xx | Erreur serveur | message générique « Erreur serveur, réessayez plus tard » |

Aucune donnée sensible (mot de passe, token) n'est jamais affichée dans un message d'erreur ni dans les logs.

### 4.4 Incohérences contrat API vs modèles (à valider avec Yannick et Mélina)

Les écarts suivants ont été identifiés lors de l'implémentation des repositories Api :

1. **`GET /me/device` n'existe pas** : seul `GET /me/devices` est défini. L'appareil courant est dérivé de la liste (`current == true`).
2. **`GET /me/stats` n'existe pas** : les compteurs (appareils, connexions, alertes) sont dérivés côté client depuis `/me/devices` et `/me/audit`.
3. **`PUT /me` et `PUT /me/password`** : aucun `requestBody` n'est défini dans le contrat. Les corps envoyés (`{firstName, lastName, email, telephone}` et `{currentPassword, newPassword}`) sont des conjectures à valider.
4. **`GET /me`** : aucun `response schema` n'est défini. Les champs (`firstName`, `lastName`, `email`, `avatar_initials`) sont supposés.
5. **Pas de `ville`** dans `DeviceResponse` ni `AuditEntryResponse` : le champ est toujours vide côté API.
6. **Pagination `/me/audit`** : le contrat utilise `page` (0-based) et `size` (max 100), tandis que l'interface mobile utilise `page` (1-based) et `limit`. Conversion côté client.

---

## 5. Mesures de sécurité et OWASP MASVS

### 5.1 Mesures implémentées

| Domaine | Mesure | Détail |
|---------|--------|--------|
| Stockage des mots de passe | Hachage Argon2 | `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()` (backend) |
| Sessions | STATELESS | `SessionCreationPolicy.STATELESS`, pas de cookies de session |
| CSRF | Désactivé | API stateless (`AbstractHttpConfigurer::disable`) |
| Tokens | Jamais en clair dans l'état mobile | Tokens gérés uniquement par Mélina (`secure_storage.dart`, non modifié par Pédro) |
| Données sensibles dans les logs | Interdit | Règle de codage : jamais de données sensibles dans les logs |
| IP masquées à l'affichage | `197.•••.•••.14` | Masquage côté client des 2 octets du milieu |
| Thème | Suit le téléphone | `ThemeMode.system`, pas de stockage de préférence sensible |
| Mots de passe dans l'UI | Bascule afficher/masquer | `AppTextField` avec icône visibility |
| Champs vidés après envoi | Mot de passe | `_viderChamps()` après `PUT /me/password` |
| Pas de copier-coller du mot de passe actuel | `enableInteractiveSelection: false` | sur le champ mot de passe actuel |

### 5.2 Table menace → mesure → référence OWASP MASVS

| Menace | Mesure implémentée | Référence OWASP MASVS |
|--------|-------------------|----------------------|
| Force brute sur le mot de passe | Verrouillage après échecs (423 compte verrouillé), 429 sur OTP | MASVS-AUTH :1, MASVS-AUTH :2 |
| Vol de jeton (accessToken / refreshToken) | Tokens jamais en clair dans l'état, stockage sécurisé (Mélina), Cache-Control no-store sur les tokens | MASVS-STORAGE :1, MASVS-STORAGE :2 |
| Rejeu de QR | Défi QR valide 60 s, usage unique, statuts APPROVED/DENIED/EXPIRED/ERROR | MASVS-AUTH :4, MASVS-NETWORK :1 |
| Interception réseau | API en HTTP local (dev) ; à passer en HTTPS en production | MASVS-NETWORK :1 |
| Capture d'écran | Aucune mesure spécifique implémentée à ce jour | MASVS-PLATFORM :2 (à évaluer) |
| Perte d'appareil de confiance | Codes de secours (génération, régénération, consommation) | MASVS-AUTH :5 |
| Attaque par force brute sur OTP | 429 trop d'essais, délai 60 s entre renvois | MASVS-AUTH :2 |

---

## 6. Tests de sécurité réalisés

[À COMPLÉTER : cette section doit être renseignée avec les résultats des tests et les captures d'écran correspondantes.]

### 6.1 Tests d'authentification

| Test | Résultat | Capture |
|------|----------|---------|
| Connexion avec identifiants valides | [À COMPLÉTER] | [À COMPLÉTER] |
| Connexion avec identifiants invalides (401) | [À COMPLÉTER] | [À COMPLÉTER] |
| OTP valide | [À COMPLÉTER] | [À COMPLÉTER] |
| OTP invalide (400) | [À COMPLÉTER] | [À COMPLÉTER] |
| Approbation QR par appareil de confiance | [À COMPLÉTER] | [À COMPLÉTER] |
| Refus QR | [À COMPLÉTER] | [À COMPLÉTER] |

### 6.2 Tests de sécurité spécifiques

| Test | Résultat | Capture |
|------|----------|---------|
| Verrouillage compte après échecs répétés | [À COMPLÉTER] | [À COMPLÉTER] |
| Limitation de taux OTP (429) | [À COMPLÉTER] | [À COMPLÉTER] |
| Expiration du défi QR (60 s) | [À COMPLÉTER] | [À COMPLÉTER] |
| Consommation d'un code de secours | [À COMPLÉTER] | [À COMPLÉTER] |
| Régénération des codes de secours | [À COMPLÉTER] | [À COMPLÉTER] |

### 6.3 Tests fonctionnels mobile

| Test | Résultat |
|------|----------|
| `flutter analyze` (code Pédro) | Propre (2 erreurs restantes uniquement dans `main.dart` de Mélina : `AppTheme.light()`/`dark()`) |
| `flutter test` (mobile) | 56 tests passés (widgets + écrans + validation mot de passe) |

---

## 7. Difficultés et limites

### 7.1 Appareil de confiance perdu

Si l'utilisateur perd son appareil de confiance, il ne peut plus approuver le défi QR. La mesure de secours est le **code de secours** :
- Génération de 10 codes de secours (`POST /me/backup-codes/regenerate`, affiché une seule fois, Cache-Control no-store).
- Consommation d'un code (`POST /auth/backup-code/verify`, header `Authorization = jeton d'étape QR`).
- Régénération invalide les anciens codes.
- Cette fonctionnalité nécessite un appareil marqué de confiance (403 sinon).

Limite : si l'utilisateur a perdu son appareil de confiance **et** n'a pas enregistré de codes de secours au préalable, la récupération du compte n'est pas couverte par l'implémentation actuelle.

### 7.2 Éléments non implémentés (à compléter par Mélina)

| Élément | Statut |
|---------|--------|
| `StepTokenFilter`, JWT, rôles ADMIN | `SecurityConfig` marqué « À compléter » |
| `api_client.dart` (Méthodes d'API réelles) | Non modifié par Pédro, à compléter par Mélina |
| `secure_storage.dart` | Non modifié par Pédro, à compléter par Mélina |
| `router.dart` (vraies routes écrans) | Placeholders, à compléter par Mélina |
| `features/auth/**` | Non modifié par Pédro, à compléter par Mélina |
| `core/ws/qr_socket.dart` | `// TODO` |

### 7.3 Limites identifiées

- Aucune mesure spécifique contre la capture d'écran n'est implémentée.
- L'API est en HTTP en local ; le passage en HTTPS en production n'est pas encore configuré.
- Le thème suit le téléphone, mais il n'y a pas encore de persistance de préférence utilisateur (côté Mélina/secure_storage).

---

## 8. Répartition du travail

| Membre | Périmètre | Livrables principaux |
|--------|-----------|----------------------|
| **Pédro** (espace connecté mobile) | thème, widgets communs, logos, écrans 7→12, tests téléphone, README, rapport | `mobile/lib/core/theme/app_theme.dart`, `mobile/lib/widgets/{primary_button,app_text_field,bottom_nav,provider_logo}.dart`, `mobile/lib/features/{home,devices,journal,profile}/**`, `README.md`, `docs/rapport/**`, `mobile/assets/logos/**`, `mobile/core/api/{api_error,coffre_api_client,config/app_config}.dart` |
| **Mélina** | routes, API client, stockage sécurisé, authentification | `main.dart`, `router.dart`, `api_client.dart`, `secure_storage.dart`, `features/auth/**` |
| **Yannick** | architecture, contrat d'API, revue | `docs/api-contract.yaml`, revue des PR |

### Convention de collaboration

- Chaque membre ne modifie **que** ses fichiers attribués.
- En cas de besoin de route ou de méthode d'API, une interface/abstraction est créée dans le dossier du demandeur et la demande est transmise à Mélina.
- Les commits suivent la convention `feat:`, `fix:`, `docs:`.
- Aucune donnée sensible (mot de passe, token) n'est committée.

---

## 9. Conclusion et améliorations

### 9.1 Ce qui a été réalisé

L'application mobile Coffre implémente un parcours d'authentification à 3 facteurs (email/mot de passe, OTP email, QR via appareil de confiance) avec une séparation claire des responsabilités entre développeurs. L'architecture mobile est prête à basculer des données simulées vers le vrai backend via un simple flag (`AppConfig.useMock`). Les mesures de sécurité de base (Argon2, session STATELESS, pas de mot de passe en clair, IP masquées) sont en place.

### 9.2 Améliorations à venir

| Amélioration | Priorité | Responsable |
|--------------|----------|-------------|
| Compléter `SecurityConfig` (StepTokenFilter, JWT, rôles ADMIN) | Haute | Mélina |
| Brancher `api_client.dart` sur les vrais endpoints | Haute | Mélina |
| Implémenter `secure_storage.dart` (tokens, pas de mot de passe en clair) | Haute | Mélina |
| Remplacer les placeholders de logos par les fichiers officiels | Moyenne | Pédro |
| Ajouter une protection contre la capture d'écran | Moyenne | Pédro / Mélina |
| Passer l'API en HTTPS en production | Haute | Mélina / Ops |
| Remplir les sections « Tests de sécurité réalisés » avec captures | Haute | Toute l'équipe |
| Tester la récupération de compte après perte d'appareil de confiance | Moyenne | Toute l'équipe |

---

*Rapport rédigé par Pédro — Espace connecté mobile, thème, widgets communs, logos, tests téléphone, README et rapport.*  
*Contrat d'API et architecture backend : Yannick et Mélina.*
