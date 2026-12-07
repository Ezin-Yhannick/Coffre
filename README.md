# Coffre : application mobile à triple authentification

Projet de *Sécurité des systèmes et applications* : application mobile Flutter avec **triple authentification** (email + mot de passe, OTP email, QR code scanné par un appareil de confiance) et backend Spring Boot.

---

## Démarrage rapide

### 1. Prérequis

| Outil | Version minimale | Usage |
|-------|------------------|-------|
| Flutter | 3.24+ (Dart 3.4+) | Application mobile |
| Java (JDK) | 21 | Backend Spring Boot |
| Docker + Compose | - | Base de données PostgreSQL + Mailpit |
| Android Studio / Xcode | - | Émulateur ou vrai téléphone |

### 2. Lancer le backend, la base de données et Mailpit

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

> ⚠️ Le fichier `.env` ne doit **jamais** être committé.

### 3. Lancer l'application mobile

Flutter n'a pas encore généré les dossiers Android et iOS. Une seule fois, dans `mobile/` :

```bash
cd mobile
flutter create . --project-name mfa_app --org com.example --platforms android,ios
flutter pub get
```

Puis, pour l'émulateur Android Studio :

```bash
flutter run --dart-define=API_URL=http://10.0.2.2:8080/api
```

Pour un vrai téléphone, remplacer `10.0.2.2` par l'adresse IP de l'ordinateur sur le réseau local.

Le thème (clair/sombre) suit le réglage du téléphone (`ThemeMode.system`).

### 4. Comptes de test

Les comptes de test sont à créer via l'écran d'inscription de l'application. Aucun compte n'est pré-rempli dans le dépôt.

| Élément | Valeur |
|---------|--------|
| Email OTP | lu dans Mailpit : http://localhost:8025 |
| Codes de secours | affichés une seule fois à la génération (régénération possible dans le profil) |

---

## Schéma d'architecture (Mermaid)

```mermaid
flowchart TD
    subgraph Mobile [Application mobile Flutter]
        UI[Écran UI / Thème clair-sombre]
        Auth[Authentification : email, mot de passe, OTP, QR]
        Dev[Appareils de confiance]
        J[Journal d'audit]
        P[Profil / mot de passe / biométrie]
        WC[WebSocket QR /ws/qr]
    end

    subgraph Infra [Infrastructure locale (Docker Compose)]
        API[API Spring Boot :8080/api]
        DB[(PostgreSQL 16 :5432)]
        MP[Mailpit :8025 (SMTP 1025, Web 8025)]
    end

    UI -->|REST| API
    Auth -->|REST| API
    WC -->|WebSocket| API
    API -->|JDBC| DB
    API -->|SMTP| MP
    MP -.->|OTP par email| Mobile

    style Mobile fill:#f9f,stroke:#333
    style Infra fill:#bbf,stroke:#333
```

---

## Structure du dépôt

```
coffre-app/
├── README.md                      # ce document
├── .env.example                   # variables d'environnement (à copier en .env)
├── docker-compose.yml             # PostgreSQL + Mailpit + backend
├── backend/                       # API Spring Boot (Yannick / Mélina)
│   ├── src/main/java/com/example/mfa/
│   │   ├── auth/                  # authentification (à compléter par Mélina)
│   │   ├── qr/                    # défi QR, WebSocket, approbation
│   │   ├── device/                # gestion des appareils de confiance
│   │   ├── audit/                 # journal d'audit personnel et admin
│   │   ├── backup/                # codes de secours
│   │   └── config/                # sécurité (Argon2, session STATELESS)
│   └── src/test/                  # tests unitaires backend
├── mobile/                        # application Flutter (Pédro / Mélina)
│   ├── lib/
│   │   ├── main.dart              # point d'entrée (Mélina)
│   │   ├── router.dart            # navigation GoRouter (Mélina)
│   │   ├── core/
│   │   │   ├── theme/app_theme.dart       # thème clair/sombre (Pédro)
│   │   │   ├── api/api_client.dart        # client HTTP (Mélina)
│   │   │   ├── api/coffre_api_client.dart # client MFA (Pédro)
│   │   │   ├── api/api_error.dart         # gestion d'erreurs (Pédro)
│   │   │   ├── config/app_config.dart     # flag Mock/Api (Pédro)
│   │   │   ├── storage/secure_storage.dart# stockage sécurisé (Mélina)
│   │   │   └── ws/qr_socket.dart          # WebSocket QR (à compléter)
│   │   ├── widgets/
│   │   │   ├── primary_button.dart        (Pédro)
│   │   │   ├── app_text_field.dart        (Pédro)
│   │   │   ├── bottom_nav.dart            (Pédro)
│   │   │   └── provider_logo.dart         (Pédro)
│   │   ├── features/
│   │   │   ├── auth/                      # inscription, connexion, OTP, QR (Mélina)
│   │   │   ├── home/                      # écran d'accueil (Pédro)
│   │   │   ├── devices/                   # appareils de confiance (Pédro)
│   │   │   ├── journal/                   # journal d'audit (Pédro)
│   │   │   └── profile/                   # profil, mot de passe (Pédro)
│   │   └── test/                          # tests unitaires et widget
│   ├── assets/logos/                    # emplacements des logos (Pédro)
│   └── pubspec.yaml
├── docs/
│   ├── api-contract.yaml            # contrat d'API figé (Yannick / Mélina)
│   ├── logos.md                     # règles d'usage des logos (Pédro)
│   └── rapport/                     # rapport de projet (Pédro)
└── Projet MFA mobile architecture, écrans et répartition.pdf
```

---

## Répartition des responsabilités

| Membre | Périmètre | Fichiers modifiables |
|--------|-----------|----------------------|
| **Pédro** (espace connecté mobile) | thème, widgets communs, logos, écrans 7→12, tests téléphone, README, rapport | `mobile/lib/core/theme/app_theme.dart`, `mobile/lib/widgets/{primary_button,app_text_field,bottom_nav,provider_logo}.dart`, `mobile/lib/features/{home,devices,journal,profile}/**`, `README.md`, `docs/rapport/**`, `mobile/assets/logos/**` |
| **Mélina** | routes, API client, stockage sécurisé, authentification | `main.dart`, `router.dart`, `api_client.dart`, `secure_storage.dart`, `features/auth/**` |

> Aucun fichier n'est modifié en dehors de son périmètre. En cas de besoin de route ou de méthode d'API, une interface/abstraction est créée dans le dossier de Pédro et la demande est transmise à Mélina.

---

## Workflow Git

- Branches : `feature/<nom>-<sujet>`
- Chaque fonctionnalité fait l'objet d'une **pull request relue par un autre membre**
- `docker compose up` doit fonctionner avant toute fusion
- Convention de commit : `feat:`, `fix:`, `docs:`
- Ne jamais committer `.env` ni les secrets

---

## Sécurité

- Les mots de passe sont hachés avec **Argon2** (côté backend)
- Les tokens ne sont jamais stockés en clair dans l'état de l'application mobile
- Aucune donnée sensible n'est affichée dans les logs
- Les IP sont masquées à l'affichage (`197.•••.•••.14`)
