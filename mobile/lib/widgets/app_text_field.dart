import 'package:flutter/material.dart';
import 'package:mfa_app/core/theme/app_theme.dart';

/// Pédro : champ de texte avec label, icône optionnelle, bascule
/// afficher/masquer pour les mots de passe et message d'erreur.
/// Couleurs depuis AppColors.
class AppTextField extends StatefulWidget {
  const AppTextField({
    super.key,
    this.label,
    this.hint,
    this.icon,
    this.controller,
    this.obscureText = false,
    this.errorText,
    this.enabled = true,
    this.keyboardType,
    this.onChanged,
    this.validator,
    this.autovalidateMode = AutovalidateMode.disabled,
    this.enableSuggestions,
    this.autocorrect,
    this.enableInteractiveSelection,
  });

  final String? label;
  final String? hint;
  final IconData? icon;
  final TextEditingController? controller;
  final bool obscureText;
  final String? errorText;
  final bool enabled;
  final TextInputType? keyboardType;
  final ValueChanged<String>? onChanged;
  final String? Function(String?)? validator;
  final AutovalidateMode autovalidateMode;
  final bool? enableSuggestions;
  final bool? autocorrect;
  final bool? enableInteractiveSelection;

  @override
  State<AppTextField> createState() => _AppTextFieldState();
}

class _AppTextFieldState extends State<AppTextField> {
  bool _obscure = false;
  String? _validationError;

  @override
  void initState() {
    super.initState();
    _obscure = widget.obscureText;
  }

  String? _runValidator(String? value) {
    if (widget.validator != null) {
      return widget.validator!(value);
    }
    return null;
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.colors;
    final error = widget.errorText ?? _validationError;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (widget.label != null) ...[
          Text(
            widget.label!,
            style: TextStyle(
              color: widget.enabled ? colors.text : colors.muted,
              fontSize: 14,
              fontWeight: FontWeight.w500,
            ),
          ),
          const SizedBox(height: 8),
        ],
        TextField(
          controller: widget.controller,
          obscureText: _obscure,
          enabled: widget.enabled,
          keyboardType: widget.keyboardType,
          onChanged: (value) {
            setState(() => _validationError = _runValidator(value));
            widget.onChanged?.call(value);
          },
          onSubmitted: (value) {
            setState(() => _validationError = _runValidator(value));
          },
          enableSuggestions: widget.enableSuggestions ?? true,
          autocorrect: widget.autocorrect ?? true,
          enableInteractiveSelection: widget.enableInteractiveSelection ?? true,
          style: TextStyle(color: colors.text),
          decoration: InputDecoration(
            hintText: widget.hint,
            hintStyle: TextStyle(color: colors.muted),
            errorText: error,
            errorStyle: TextStyle(color: colors.danger, fontSize: 12),
            filled: true,
            fillColor: widget.enabled ? colors.surface2 : colors.surface,
            prefixIcon: widget.icon != null
                ? Icon(widget.icon, color: colors.muted)
                : null,
            suffixIcon: widget.icon != null && widget.obscureText
                ? IconButton(
                    icon: Icon(
                      _obscure ? Icons.visibility_off : Icons.visibility,
                      color: colors.muted,
                    ),
                    onPressed: () => setState(() => _obscure = !_obscure),
                  )
                : null,
            border: OutlineInputBorder(
              borderRadius: BorderRadius.circular(16),
              borderSide: BorderSide(color: colors.border),
            ),
            enabledBorder: OutlineInputBorder(
              borderRadius: BorderRadius.circular(16),
              borderSide: BorderSide(color: colors.border),
            ),
            focusedBorder: OutlineInputBorder(
              borderRadius: BorderRadius.circular(16),
              borderSide: BorderSide(color: colors.primary, width: 2),
            ),
            errorBorder: OutlineInputBorder(
              borderRadius: BorderRadius.circular(16),
              borderSide: BorderSide(color: colors.danger),
            ),
            focusedErrorBorder: OutlineInputBorder(
              borderRadius: BorderRadius.circular(16),
              borderSide: BorderSide(color: colors.danger, width: 2),
            ),
            contentPadding:
                const EdgeInsets.symmetric(horizontal: 16, vertical: 16),
          ),
        ),
      ],
    );
  }
}
