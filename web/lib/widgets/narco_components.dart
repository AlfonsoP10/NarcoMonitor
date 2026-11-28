import 'package:flutter/material.dart';

enum NarcoTone { neutral, success, warning, critical }

class NarcoPanel extends StatelessWidget {
  const NarcoPanel({super.key, required this.child});
  final Widget child;
  @override
  Widget build(BuildContext context) => Card(child: Padding(padding: const EdgeInsets.all(16), child: child));
}
class SectionHeader extends StatelessWidget {
  const SectionHeader({super.key, required this.title, this.detail});
  final String title;
  final String? detail;
  @override
  Widget build(BuildContext context) => Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
    Semantics(header: true, child: Text(title, style: Theme.of(context).textTheme.titleLarge)),
    if (detail != null) Padding(padding: const EdgeInsets.only(top: 8), child: Text(detail!)),
  ]);
}
class ConnectionIndicator extends StatelessWidget {
  const ConnectionIndicator({super.key, required this.label, this.tone = NarcoTone.neutral});
  final String label;
  final NarcoTone tone;
  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final dark = theme.brightness == Brightness.dark;
    final color = switch (tone) {
      NarcoTone.neutral => theme.colorScheme.onSurfaceVariant,
      NarcoTone.success => dark ? const Color(0xFF86EFAC) : const Color(0xFF166534),
      NarcoTone.warning => dark ? const Color(0xFFFBBF24) : const Color(0xFF92400E),
      NarcoTone.critical => theme.colorScheme.error,
    };
    return Semantics(liveRegion: true, child: Text(label, style: theme.textTheme.titleMedium?.copyWith(color: color)));
  }
}
class StatusCard extends StatelessWidget {
  const StatusCard({super.key, required this.title, required this.status, this.detail, this.tone = NarcoTone.neutral});
  final String title, status;
  final String? detail;
  final NarcoTone tone;
  @override
  Widget build(BuildContext context) => NarcoPanel(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
    SectionHeader(title: title), const SizedBox(height: 8), ConnectionIndicator(label: status, tone: tone),
    if (detail != null) Padding(padding: const EdgeInsets.only(top: 8), child: Text(detail!)),
  ]));
}
class SensorCard extends StatelessWidget {
  const SensorCard({super.key, required this.title, required this.status, required this.detail});
  final String title, status, detail;
  @override
  Widget build(BuildContext context) => StatusCard(title: title, status: status, detail: detail);
}
class MetricCard extends StatelessWidget {
  const MetricCard({super.key, required this.label, required this.value, this.icon, this.detail});
  final String label, value;
  final String? detail;
  final IconData? icon;
  @override
  Widget build(BuildContext context) => NarcoPanel(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
    if (icon != null) ...[Icon(icon, color: Theme.of(context).colorScheme.primary), const SizedBox(height: 8)],
    Text(label), const SizedBox(height: 4), Text(value, style: Theme.of(context).textTheme.headlineSmall),
    if (detail != null) Text(detail!, style: Theme.of(context).textTheme.bodySmall),
  ]));
}
class AlertBanner extends StatelessWidget {
  const AlertBanner({super.key, required this.message, this.critical = false});
  final String message;
  final bool critical;
  @override
  Widget build(BuildContext context) {
    final c = Theme.of(context).colorScheme;
    return Semantics(liveRegion: true, child: Material(color: critical ? c.errorContainer : c.surfaceContainerHighest,
      borderRadius: BorderRadius.circular(12), child: Padding(padding: const EdgeInsets.all(12), child: Text(message,
      style: TextStyle(color: critical ? c.onErrorContainer : c.onSurfaceVariant)))));
  }
}
class EmptyState extends StatelessWidget {
  const EmptyState({super.key, required this.title, required this.detail});
  final String title, detail;
  @override
  Widget build(BuildContext context) => NarcoPanel(child: SectionHeader(title: title, detail: detail));
}
class LoadingState extends StatelessWidget {
  const LoadingState({super.key, required this.label});
  final String label;
  @override
  Widget build(BuildContext context) => Column(crossAxisAlignment: CrossAxisAlignment.start, children: [Text(label), const SizedBox(height: 8), LinearProgressIndicator(semanticsLabel: label)]);
}
class ErrorState extends StatelessWidget {
  const ErrorState({super.key, required this.message, required this.onRetry});
  final String message;
  final VoidCallback onRetry;
  @override
  Widget build(BuildContext context) => NarcoPanel(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [AlertBanner(message: message), const SizedBox(height: 8), OutlinedButton(onPressed: onRetry, child: const Text('Reintentar'))]));
}
class PrimaryActionButton extends StatelessWidget {
  const PrimaryActionButton({super.key, required this.label, required this.onPressed});
  final String label;
  final VoidCallback? onPressed;
  @override
  Widget build(BuildContext context) => FilledButton(onPressed: onPressed, child: Text(label));
}
