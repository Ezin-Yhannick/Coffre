import 'package:flutter/material.dart';
import 'package:mfa_app/core/theme/app_theme.dart';

/// Pédro : barre de navigation de 4 onglets (Accueil, Appareils, Journal, Profil).
/// Onglet actif en primary, fond nav depuis AppColors.
class BottomNav extends StatelessWidget {
  const BottomNav({
    super.key,
    required this.currentIndex,
    required this.onTap,
  });

  final int currentIndex;
  final ValueChanged<int> onTap;

  static const _tabs = [
    'Accueil',
    'Appareils',
    'Journal',
    'Profil',
  ];

  @override
  Widget build(BuildContext context) {
    final colors = context.colors;

    return Container(
      height: 64,
      color: colors.nav,
      child: Row(
        children: List.generate(_tabs.length, (index) {
          final active = index == currentIndex;
          return Expanded(
            child: InkWell(
              onTap: () => onTap(index),
              child: Column(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  Icon(
                    _icon(index),
                    color: active ? colors.primary : colors.muted,
                    size: 22,
                  ),
                  const SizedBox(height: 4),
                  Text(
                    _tabs[index],
                    style: TextStyle(
                      color: active ? colors.primary : colors.muted,
                      fontSize: 12,
                      fontWeight: active ? FontWeight.w600 : FontWeight.w400,
                    ),
                  ),
                ],
              ),
            ),
          );
        }),
      ),
    );
  }

  IconData _icon(int index) {
    switch (index) {
      case 0:
        return Icons.home;
      case 1:
        return Icons.devices;
      case 2:
        return Icons.insert_chart;
      case 3:
        return Icons.person;
      default:
        return Icons.home;
    }
  }
}
