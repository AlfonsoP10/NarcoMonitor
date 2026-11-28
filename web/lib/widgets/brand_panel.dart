import 'package:flutter/material.dart';

import '../core/theme/app_theme.dart';

class BrandPanel extends StatelessWidget {
  const BrandPanel({super.key});
  @override
  Widget build(BuildContext context) => Container(
    color: Theme.of(context).colorScheme.surface,
    padding: const EdgeInsets.all(32),
    child: Column(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        Icon(Icons.remove_red_eye_outlined, color: Theme.of(context).colorScheme.primary, size: 76),
        SizedBox(height: 20),
        Text(
          'NarcoAlert IoT',
          textAlign: TextAlign.center,
          style: TextStyle(
            color: Theme.of(context).colorScheme.onSurface,
            fontSize: 32,
            fontWeight: FontWeight.bold,
          ),
        ),
        SizedBox(height: 12),
        Text(
          'Monitoreo de somnolencia',
          textAlign: TextAlign.center,
          style: TextStyle(color: Theme.of(context).colorScheme.onSurface, fontSize: 20),
        ),
        SizedBox(height: 16),
        Text(
          'Prototipo universitario de apoyo al monitoreo ocular. No es una herramienta de diagnóstico médico.',
          textAlign: TextAlign.center,
          style: TextStyle(color: Theme.of(context).colorScheme.onSurfaceVariant, fontSize: 14),
        ),
      ],
    ),
  );
}
