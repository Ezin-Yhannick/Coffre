class Profile {
  final String id;
  final String prenom;
  final String nom;
  final String email;
  final String? telephone;
  final bool emailVerifie;
  final String avatarInitials;

  const Profile({
    required this.id,
    required this.prenom,
    required this.nom,
    required this.email,
    this.telephone,
    required this.emailVerifie,
    required this.avatarInitials,
  });

  String get nomComplet => '$prenom $nom';

  factory Profile.fromJson(Map<String, dynamic> json) => Profile(
        id: json['id'] as String,
        prenom: json['prenom'] as String,
        nom: json['nom'] as String,
        email: json['email'] as String,
        telephone: json['telephone'] as String?,
        emailVerifie: json['email_verifie'] as bool? ?? false,
        avatarInitials: json['avatar_initials'] as String? ?? '',
      );
}
