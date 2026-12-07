import 'package:mfa_app/core/api/coffre_api_client.dart';

class DeviceItem {
  final String id;
  final String brand;
  final String model;
  final String ipMasked;
  final bool trusted;
  final bool current;
  final String lastAccess;
  final String ville;

  const DeviceItem({
    required this.id,
    required this.brand,
    required this.model,
    required this.ipMasked,
    required this.trusted,
    required this.current,
    required this.lastAccess,
    required this.ville,
  });

  /// Crée un DeviceItem depuis la réponse JSON du contrat API (DeviceResponse).
  /// Le contrat utilise : lastIp, lastSeenAt (pas ip_masked / last_access / ville).
  factory DeviceItem.fromApiDevice(Map<String, dynamic> json) {
    return DeviceItem(
      id: json['id'] as String? ?? '',
      brand: json['brand'] as String? ?? '',
      model: json['model'] as String? ?? '',
      ipMasked: _maskIp(json['lastIp'] as String?),
      trusted: json['trusted'] as bool? ?? false,
      current: json['current'] as bool? ?? false,
      lastAccess: json['lastSeenAt'] != null
          ? _relativeDate(DateTime.parse(json['lastSeenAt'] as String))
          : 'à l\'instant',
      ville: '',
    );
  }

  /// Compatibilité avec l'ancien format mock (ip_masked, last_access, ville).
  factory DeviceItem.fromJson(Map<String, dynamic> json) => DeviceItem(
        id: json['id'] as String,
        brand: json['brand'] as String,
        model: json['model'] as String,
        ipMasked: json['ip_masked'] as String,
        trusted: json['trusted'] as bool? ?? false,
        current: json['current'] as bool? ?? false,
        lastAccess: json['last_access'] as String,
        ville: json['ville'] as String? ?? '',
      );

  static String _maskIp(String? ip) {
    if (ip == null || ip.isEmpty) return '•••.•••.•••.•••';
    final parts = ip.split('.');
    if (parts.length == 4) {
      return '${parts[0]}.•••.•••.${parts[3]}';
    }
    return '•••.•••.•••.•••';
  }

  static String _relativeDate(DateTime date) {
    final now = DateTime.now();
    final diff = now.difference(date);
    if (diff.inDays >= 1) return 'il y a ${diff.inDays}j';
    if (diff.inHours >= 1) return 'il y a ${diff.inHours}h';
    if (diff.inMinutes >= 1) return 'il y a ${diff.inMinutes}min';
    return 'à l\'instant';
  }
}

abstract class DeviceRepository {
  Future<List<DeviceItem>> getDevices();
  Future<void> removeDevice(String id);
}

class DeviceMockRepository implements DeviceRepository {
  @override
  Future<List<DeviceItem>> getDevices() async {
    await Future.delayed(const Duration(milliseconds: 400));
    return [
      const DeviceItem(
        id: 'd_1',
        brand: 'Google',
        model: 'Pixel 8',
        ipMasked: '197.•••.•••.14',
        trusted: true,
        current: true,
        lastAccess: 'à l\'instant',
        ville: 'Cotonou',
      ),
      const DeviceItem(
        id: 'd_2',
        brand: 'Samsung',
        model: 'Galaxy S24',
        ipMasked: '41.•••.•••.88',
        trusted: true,
        current: false,
        lastAccess: 'il y a 3h',
        ville: 'Porto-Novo',
      ),
      const DeviceItem(
        id: 'd_3',
        brand: 'Xiaomi',
        model: 'Redmi Note 13',
        ipMasked: '105.•••.•••.33',
        trusted: false,
        current: false,
        lastAccess: 'il y a 2j',
        ville: 'Parakou',
      ),
      const DeviceItem(
        id: 'd_4',
        brand: 'Apple',
        model: 'iPhone 15',
        ipMasked: '213.•••.•••.77',
        trusted: false,
        current: false,
        lastAccess: 'il y a 5j',
        ville: 'Djougou',
      ),
    ];
  }

  @override
  Future<void> removeDevice(String id) async {
    await Future.delayed(const Duration(milliseconds: 400));
    // Simulation : suppression réussie. L'écran gère l'affichage.
  }
}

class DeviceApiRepository implements DeviceRepository {
  final CoffreApiClient api;

  DeviceApiRepository({CoffreApiClient? api}) : api = api ?? CoffreApiClient();

  @override
  Future<List<DeviceItem>> getDevices() async {
    final data = await api.get('/me/devices');
    final items = (data?['items'] as List?) ?? const [];
    return items
        .map((item) => DeviceItem.fromApiDevice(item as Map<String, dynamic>))
        .toList();
  }

  @override
  Future<void> removeDevice(String id) async {
    await api.delete('/me/devices/$id');
  }
}
