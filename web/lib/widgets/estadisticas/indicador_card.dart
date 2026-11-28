import 'package:flutter/material.dart';
import '../narco_components.dart';

class IndicadorCard extends StatelessWidget {
  const IndicadorCard({
    super.key,
    required this.label,
    required this.value,
    required this.icon,
  });
  final String label, value;
  final IconData icon;

  @override
  Widget build(BuildContext context) => MetricCard(label: label, value: value, icon: icon);
}
