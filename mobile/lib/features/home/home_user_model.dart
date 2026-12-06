class HomeUser {
  final String id;
  final String prenom;
  final String nom;
  final String email;
  final String avatarInitials;

  const HomeUser({
    required this.id,
    required this.prenom,
    required this.nom,
    required this.email,
    required this.avatarInitials,
  });

  String get nomComplet => '$prenom $nom';

  factory HomeUser.fromJson(Map<String, dynamic> json) => HomeUser(
        id: json['id'] as String,
        prenom: json['prenom'] as String,
        nom: json['nom'] as String,
        email: json['email'] as String,
        avatarInitials: json['avatar_initials'] as String? ?? '',
      );
}

class CurrentDevice {
  final String name;
  final String os;
  final String ipMasked;
  final String connectedAt;

  const CurrentDevice({
    required this.name,
    required this.os,
    required this.ipMasked,
    required this.connectedAt,
  });

  factory CurrentDevice.fromJson(Map<String, dynamic> json) => CurrentDevice(
        name: json['name'] as String,
        os: json['os'] as String,
        ipMasked: json['ip_masked'] as String,
        connectedAt: json['connected_at'] as String,
      );
}

class HomeStats {
  final int appareils;
  final int connexions;
  final int alertes;

  const HomeStats({
    required this.appareils,
    required this.connexions,
    required this.alertes,
  });

  factory HomeStats.fromJson(Map<String, dynamic> json) => HomeStats(
        appareils: json['appareils'] as int,
        connexions: json['connexions'] as int,
        alertes: json['alertes'] as int,
      );
}
