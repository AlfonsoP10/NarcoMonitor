import 'package:flutter/material.dart';

class FiltrosEventosPanel extends StatelessWidget {
  const FiltrosEventosPanel({super.key, required this.titulo,
    required this.desde, required this.hasta, required this.estado,
    required this.busy, required this.onDesde, required this.onHasta,
    required this.onEstado, required this.onActualizar, required this.onLimpiar,
    required this.resumen, this.onAplicar, this.error});
  final String titulo, desde, hasta, estado, resumen;
  final String? error;
  final bool busy;
  final VoidCallback onDesde, onHasta, onActualizar, onLimpiar;
  final VoidCallback? onAplicar;
  final ValueChanged<String> onEstado;

  Widget _campo(BuildContext context, String label, Widget child) => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Text(label, style: Theme.of(context).textTheme.labelLarge),
      const SizedBox(height: 8), child,
    ]);

  Widget _fecha(BuildContext context, String label, String value, VoidCallback action) =>
    _campo(context, label, OutlinedButton(
      onPressed: busy ? null : action,
      style: OutlinedButton.styleFrom(minimumSize: const Size(0, 52), padding: const EdgeInsets.symmetric(horizontal: 14), shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12))),
      child: Row(children: [const Icon(Icons.calendar_today_outlined, size: 19), const SizedBox(width: 10), Expanded(child: Text(value)), const Icon(Icons.expand_more, size: 18)]),
    ));

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final colors = theme.colorScheme;
    return Card(margin: EdgeInsets.zero, child: Padding(
      padding: const EdgeInsets.all(20), child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Wrap(alignment: WrapAlignment.spaceBetween, crossAxisAlignment: WrapCrossAlignment.center, spacing: 12, runSpacing: 12, children: [
            Row(mainAxisSize: MainAxisSize.min, children: [Icon(Icons.tune, color: colors.primary), const SizedBox(width: 10), Text(titulo, style: theme.textTheme.titleMedium)]),
            OutlinedButton.icon(onPressed: busy ? null : onActualizar, icon: const Icon(Icons.refresh), label: const Text('Actualizar')),
          ]),
          const SizedBox(height: 8),
          Text('Selecciona el periodo y el estado de los eventos.', style: theme.textTheme.bodySmall),
          const SizedBox(height: 20),
          LayoutBuilder(builder: (context, c) {
            final columns = c.maxWidth >= 720 ? 3 : 1;
            final width = (c.maxWidth - 16 * (columns - 1)) / columns;
            return Wrap(spacing: 16, runSpacing: 16, children: [
              SizedBox(width: width, child: _fecha(context, 'Fecha inicial', desde, onDesde)),
              SizedBox(width: width, child: _fecha(context, 'Fecha final', hasta, onHasta)),
              SizedBox(width: width, child: _campo(context, 'Estado', InputDecorator(
                decoration: InputDecoration(contentPadding: const EdgeInsets.symmetric(horizontal: 14, vertical: 2), enabled: !busy, border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)), prefixIcon: const Icon(Icons.filter_list)),
                child: DropdownButtonHideUnderline(child: DropdownButton<String>(
                  value: estado, isExpanded: true, borderRadius: BorderRadius.circular(12),
                  onChanged: busy ? null : (v) { if (v != null) onEstado(v); },
                  items: const [DropdownMenuItem(value: '', child: Text('Todos los estados')), DropdownMenuItem(value: 'FINALIZADO', child: Text('Finalizado')), DropdownMenuItem(value: 'EN_CURSO', child: Text('En curso')), DropdownMenuItem(value: 'INTERRUMPIDO', child: Text('Interrumpido'))],
                )),
              ))),
            ]);
          }),
          if (error != null) ...[const SizedBox(height: 12), Text(error!, style: TextStyle(color: colors.error))],
          const SizedBox(height: 16), const Divider(), const SizedBox(height: 8),
          Wrap(alignment: WrapAlignment.spaceBetween, crossAxisAlignment: WrapCrossAlignment.center, spacing: 16, runSpacing: 12, children: [
            Text(resumen, style: theme.textTheme.bodySmall),
            Wrap(spacing: 10, runSpacing: 10, children: [
              OutlinedButton.icon(onPressed: busy ? null : onLimpiar, icon: const Icon(Icons.restart_alt), label: const Text('Limpiar filtros')),
              if (onAplicar != null) FilledButton.icon(onPressed: busy ? null : onAplicar, icon: const Icon(Icons.filter_alt_outlined), label: const Text('Aplicar filtros')),
            ]),
          ]),
          const SizedBox(height: 12),
          Text('Zona horaria: America/Mexico_City. El día final se incluye completo.', style: theme.textTheme.bodySmall),
        ],
      ),
    ));
  }
}
