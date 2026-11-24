import 'package:flutter/material.dart';

import '../core/theme/app_theme.dart';

class BrandPanel extends StatelessWidget {
  const BrandPanel({super.key});
  @override
  Widget build(BuildContext context) => Container(
    color: AppTheme.navy,
    padding: const EdgeInsets.all(32),
    child: const Column(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        Icon(Icons.remove_red_eye_outlined, color: Color(0xFF5EEAD4), size: 76),
        SizedBox(height: 20),
        Text(
          'NarcoMonitor',
          textAlign: TextAlign.center,
          style: TextStyle(
            color: Colors.white,
            fontSize: 32,
            fontWeight: FontWeight.bold,
          ),
        ),
        SizedBox(height: 12),
        Text(
          'Monitoreo de somnolencia',
          textAlign: TextAlign.center,
          style: TextStyle(color: Colors.white, fontSize: 20),
        ),
        SizedBox(height: 16),
        Text(
          'Prototipo universitario de apoyo al monitoreo ocular. No es una herramienta de diagnóstico médico.',
          textAlign: TextAlign.center,
          style: TextStyle(color: Color(0xFFCBD5E1), fontSize: 14),
        ),
      ],
    ),
  );
}
