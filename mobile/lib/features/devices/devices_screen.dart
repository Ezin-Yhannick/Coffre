import 'package:flutter/material.dart';
import 'package:mfa_app/core/config/app_config.dart';
import 'package:mfa_app/core/theme/app_theme.dart';
import 'package:mfa_app/widgets/primary_button.dart';
import 'package:mfa_app/widgets/bottom_nav.dart';
import 'device_model.dart';

typedef OnAddTrustedDevice = void Function();

class DevicesScreen extends StatefulWidget {
  final OnAddTrustedDevice? onAddTrustedDevice;

  const DevicesScreen({super.key, this.onAddTrustedDevice});

  @override
  State<DevicesScreen> createState() => _DevicesScreenState();
}

class _DevicesScreenState extends State<DevicesScreen> {
  late final DeviceRepository _repository;
  List<DeviceItem> _devices = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _repository =
        AppConfig.useMock ? DeviceMockRepository() : DeviceApiRepository();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final devices = await _repository.getDevices();
      if (!mounted) return;
      setState(() {
        _devices = devices;
        _loading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _error = 'Impossible de charger les appareils';
        _loading = false;
      });
    }
  }

  Future<void> _remove(DeviceItem d) async {
    if (d.current) {
      _showAlerte(context, 'Impossible',
          'Vous ne pouvez pas retirer l\'appareil courant.');
      return;
    }
    final confirmed = await _confirmerRetrait(d);
    if (!confirmed || !mounted) return;
    try {
      await _repository.removeDevice(d.id);
      if (!mounted) return;
      setState(() => _devices.removeWhere((x) => x.id == d.id));
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('${d.brand} ${d.model} retiré')),
      );
    } catch (_) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Échec du retrait')),
      );
    }
  }

  Future<bool> _confirmerRetrait(DeviceItem d) async {
    final trusted = d.trusted;
    return await showDialog<bool>(
          context: context,
          builder: (ctx) => AlertDialog(
            title: Text(trusted
                ? 'Retrait d\'un appareil de confiance'
                : 'Retirer cet appareil ?'),
            content: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('${d.brand} ${d.model} (${d.ville})'),
                if (trusted) ...[
                  const SizedBox(height: 8),
                  Text(
                    'Cet appareil est marqué de confiance. Son retrait '
                    'révoquera ses accès permanents.',
                    style: const TextStyle(fontWeight: FontWeight.w500),
                  ),
                ],
              ],
            ),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(ctx, false),
                child: const Text('Annuler'),
              ),
              PrimaryButton(
                label: 'Retirer',
                onPressed: () => Navigator.pop(ctx, true),
                variant: PrimaryButtonVariant.outlined,
              ),
            ],
          ),
        ) ??
        false;
  }

  void _showAlerte(BuildContext ctx, String titre, String message) {
    showDialog(
      context: ctx,
      builder: (c) => AlertDialog(
        title: Text(titre),
        content: Text(message),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(c),
            child: const Text('OK'),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colors;

    return Scaffold(
      backgroundColor: colors.bg,
      appBar: AppBar(
        title: const Text('Appareils'),
        backgroundColor: colors.surface,
        foregroundColor: colors.text,
        elevation: 0,
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : _error != null
              ? _errorView(colors)
              : CustomScrollView(
                  slivers: [
                    SliverPadding(
                      padding: const EdgeInsets.all(16),
                      sliver: SliverList(
                        delegate: SliverChildBuilderDelegate(
                          (_, i) => _carte(colors, _devices[i]),
                          childCount: _devices.length,
                        ),
                      ),
                    ),
                  ],
                ),
      bottomNavigationBar: Builder(
        builder: (_) => BottomNav(currentIndex: 1, onTap: (_) {}),
      ),
      floatingActionButton: FloatingActionButton(
        onPressed: widget.onAddTrustedDevice != null
            ? () => widget.onAddTrustedDevice!()
            : null,
        backgroundColor: colors.primary,
        child: const Icon(Icons.add, color: Colors.white),
      ),
    );
  }

  Widget _errorView(AppColors colors) => Center(
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Icon(Icons.error_outline, color: colors.danger, size: 48),
            const SizedBox(height: 12),
            Text(_error!, style: TextStyle(color: colors.text)),
            const SizedBox(height: 16),
            PrimaryButton(
              label: 'Réessayer',
              onPressed: _load,
              variant: PrimaryButtonVariant.outlined,
            ),
          ],
        ),
      );

  Widget _carte(AppColors colors, DeviceItem d) {
    return Container(
      margin: const EdgeInsets.only(bottom: 12),
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: colors.surface,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: colors.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text('${d.brand} ${d.model}',
                        style: TextStyle(
                          color: colors.text,
                          fontWeight: FontWeight.w600,
                          fontSize: 16,
                        )),
                    const SizedBox(height: 4),
                    Row(
                      children: [
                        Icon(Icons.wifi, size: 14, color: colors.muted),
                        const SizedBox(width: 4),
                        Text(d.ipMasked,
                            style:
                                TextStyle(color: colors.muted, fontSize: 13)),
                      ],
                    ),
                  ],
                ),
              ),
              if (d.current)
                Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
                  decoration: BoxDecoration(
                    color: colors.primary.withOpacity(0.15),
                    borderRadius: BorderRadius.circular(8),
                    border: Border.all(color: colors.primary),
                  ),
                  child: Text('Courant',
                      style: TextStyle(
                        color: colors.primary,
                        fontSize: 11,
                        fontWeight: FontWeight.bold,
                      )),
                ),
              if (d.trusted && !d.current)
                Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
                  decoration: BoxDecoration(
                    color: colors.success.withOpacity(0.15),
                    borderRadius: BorderRadius.circular(8),
                    border: Border.all(color: colors.success),
                  ),
                  child: Text('Confiance',
                      style: TextStyle(
                        color: colors.success,
                        fontSize: 11,
                        fontWeight: FontWeight.bold,
                      )),
                ),
            ],
          ),
          const SizedBox(height: 12),
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(d.lastAccess,
                  style: TextStyle(color: colors.muted, fontSize: 13)),
              PrimaryButton(
                label: 'Retirer',
                onPressed: d.current ? null : () => _remove(d),
                variant: PrimaryButtonVariant.outlined,
                disabled: d.current,
              ),
            ],
          ),
        ],
      ),
    );
  }
}
