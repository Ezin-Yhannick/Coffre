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
  // Contrat : GET /me/devices, DELETE /me/devices/{id}
  // À brancher par Mélina sur api_client.dart / docs/api-contract.yaml.
  @override
  Future<List<DeviceItem>> getDevices() async {
    throw UnimplementedError('GET /me/devices — à implémenter par Mélina');
  }

  @override
  Future<void> removeDevice(String id) async {
    throw UnimplementedError('DELETE /me/devices/{id} — à implémenter par Mélina');
  }
}
