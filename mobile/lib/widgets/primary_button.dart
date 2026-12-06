import 'package:flutter/material.dart';
import 'package:mfa_app/core/theme/app_theme.dart';

enum PrimaryButtonVariant { primary, outlined }

/// Pédro : bouton plein, hauteur 54, rayon 16, variante primary/outlined,
/// états loading et disabled. Couleurs depuis AppColors.
class PrimaryButton extends StatelessWidget {
  const PrimaryButton({
    super.key,
    required this.label,
    this.onPressed,
    this.variant = PrimaryButtonVariant.primary,
    this.loading = false,
    this.disabled = false,
  });

  final String label;
  final VoidCallback? onPressed;
  final PrimaryButtonVariant variant;
  final bool loading;
  final bool disabled;

  @override
  Widget build(BuildContext context) {
    final colors = context.colors;
    final enabled = onPressed != null && !disabled && !loading;

    Widget child;
    if (loading) {
      child = SizedBox(
        height: 20,
        width: 20,
        child: CircularProgressIndicator(
          strokeWidth: 2,
          valueColor: AlwaysStoppedAnimation<Color>(
            variant == PrimaryButtonVariant.primary
                ? colors.onPrimary
                : colors.primary,
          ),
        ),
      );
    } else {
      child = Text(
        label,
        style: const TextStyle(
          fontSize: 16,
          fontWeight: FontWeight.w600,
        ),
      );
    }

    Color background;
    Color foreground;
    BorderSide side;

    if (variant == PrimaryButtonVariant.primary) {
      background = enabled ? colors.primary : colors.muted;
      foreground = colors.onPrimary;
      side = BorderSide.none;
    } else {
      background = enabled ? Colors.transparent : colors.surface2;
      foreground = enabled ? colors.primary : colors.muted;
      side = BorderSide(
        color: enabled ? colors.primary : colors.muted,
        width: 1,
      );
    }

    return SizedBox(
      height: 54,
      child: ElevatedButton(
        onPressed: enabled ? onPressed : null,
        style: ElevatedButton.styleFrom(
          backgroundColor: background,
          foregroundColor: foreground,
          side: side,
          elevation: 0,
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(16),
          ),
          padding: EdgeInsets.zero,
        ),
        child: child,
      ),
    );
  }
}
