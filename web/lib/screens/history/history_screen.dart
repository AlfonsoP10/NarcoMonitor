import '../../widgets/narco_components.dart';
import '../../widgets/filtros_eventos_panel.dart';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import '../../models/evento.dart';
import '../../services/eventos_service.dart';
import '../../utils/zona_horaria.dart';
import '../../widgets/evento_detalle_dialog.dart';

class HistoryScreen extends StatefulWidget {
  const HistoryScreen({
    super.key,
    required this.token,
    required this.onUnauthorized,
  });

  final String token;
  final VoidCallback onUnauthorized;

  @override
  State<HistoryScreen> createState() => _HistoryScreenState();
}

class _HistoryScreenState extends State<HistoryScreen> {
  final service = EventosService();

  List<Evento> eventos = [];
  int total = 0, offset = 0;
  bool busy = true;
  String? error;
  String estado = 'Todos';
  DateTime? desde, hasta;

  final fmt = DateFormat('dd/MM/yyyy');

  @override
  void initState() {
    super.initState();
    load();
  }

  Future<void> load({int pagina = 0}) async {
    setState(() {
      busy = true;
      error = null;
      eventos = [];
      total = 0;
      offset = pagina;
    });

    try {
      final inicio = desde;
      final fin = hasta;

      final result = await service.listar(
        widget.token,
        offset: pagina,
        estado: estado == 'Todos' ? null : estado,
        desde: inicio == null
            ? null
            : ZonaHoraria.inicioDiaUtc(inicio),
        hasta: fin == null
            ? null
            : ZonaHoraria.finDiaExclusivoUtc(fin),
      );

      if (!mounted) {
        return;
      }

      setState(() {
        eventos = result.eventos;
        total = result.total;
      });
    } on SesionEventosInvalida {
      if (mounted) {
        widget.onUnauthorized();
      }
    } catch (_) {
      if (mounted) {
        setState(
          () =>
              error = 'No se pudo consultar el historial. Intenta nuevamente.',
        );
      }
    } finally {
      if (mounted) {
        setState(() => busy = false);
      }
    }
  }

  Future<void> elegir(bool inicio) async {
    final ahora = ZonaHoraria.ahora();

    final hoyMexico = DateTime(
      ahora.year,
      ahora.month,
      ahora.day,
    );

    final fecha = await showDatePicker(
      context: context,
      initialDate: (inicio ? desde : hasta) ?? hoyMexico,
      currentDate: hoyMexico,
      firstDate: DateTime(2000),
      lastDate: DateTime(2100, 12, 31),
    );

    if (!mounted || fecha == null) {
      return;
    }

    setState(() {
      if (inicio) {
        desde = fecha;
      } else {
        hasta = fecha;
      }

      if (desde != null && hasta != null && desde!.isAfter(hasta!)) {
        if (inicio) {
          hasta = fecha;
        } else {
          desde = fecha;
        }
      }
    });

    await load();
  }

  @override
  Widget build(BuildContext context) => ListView(
    padding: const EdgeInsets.all(24),
    children: [
      Text('Historial de eventos', style: Theme.of(context).textTheme.headlineMedium),
      const Text(
        'Registros de monitoreo ocular de tu cuenta. '
        'No constituyen un diagnóstico médico.',
      ),
      const SizedBox(height: 16),
      FiltrosEventosPanel(
        titulo: 'Filtros del historial',
        desde: desde == null ? 'Sin límite' : fmt.format(desde!),
        hasta: hasta == null ? 'Sin límite' : fmt.format(hasta!),
        estado: estado == 'Todos' ? '' : estado, busy: busy,
        onDesde: () => elegir(true), onHasta: () => elegir(false),
        onEstado: (v) { setState(() => estado = v == '' ? 'Todos' : v); load(); },
        onActualizar: () => load(pagina: offset),
        onLimpiar: () { setState(() { desde = null; hasta = null; estado = 'Todos'; }); load(); },
        resumen: 'Los cambios se aplican automáticamente.',
      ),
      const SizedBox(height: 20),
      if (busy) const LoadingState(label: 'Consultando registros…'),
      if (error != null)
        Text(
          error!,
          style: TextStyle(
            color: Theme.of(context).colorScheme.error,
          ),
        ),
      if (!busy && error == null) ...[
        Text('Eventos encontrados: $total', style: Theme.of(context).textTheme.titleLarge), const SizedBox(height: 12),
        if (eventos.isEmpty)
          const Padding(
            padding: EdgeInsets.all(20),
            child: Text('No hay eventos para estos filtros.'),
          ),
        if (eventos.isNotEmpty) Card(child: Padding(padding: const EdgeInsets.all(16), child: LayoutBuilder(builder: (context, c) => SingleChildScrollView(scrollDirection: Axis.horizontal, child: ConstrainedBox(constraints: BoxConstraints(minWidth: c.maxWidth), child: DataTable(
          headingRowHeight: 56, dataRowMinHeight: 56, dataRowMaxHeight: 72, headingTextStyle: Theme.of(context).textTheme.titleSmall,
          headingRowColor: WidgetStatePropertyAll(Theme.of(context).colorScheme.primary.withValues(alpha: .08)),
          columns: const [DataColumn(label: Text('Fecha y hora')), DataColumn(label: Text('Duración')), DataColumn(label: Text('EAR mínimo')), DataColumn(label: Text('Estado')), DataColumn(label: Text('Detalle'))],
          rows: [for (final e in eventos) DataRow(cells: [
            DataCell(Text(DateFormat('dd/MM/yyyy HH:mm:ss').format(ZonaHoraria.convertir(e.inicio)))),
            DataCell(Text('${(e.duracion / 1000).toStringAsFixed(2)} s')),
            DataCell(Text(e.ear.toStringAsFixed(3))),
            DataCell(Chip(backgroundColor: (e.estado == 'INTERRUMPIDO' ? Theme.of(context).colorScheme.error : Theme.of(context).colorScheme.primary).withValues(alpha: .10), label: Text(e.estado), avatar: Icon(e.estado == 'FINALIZADO' ? Icons.check_circle_outline : e.estado == 'EN_CURSO' ? Icons.timelapse : Icons.warning_amber))),
            DataCell(TextButton.icon(icon: const Icon(Icons.visibility_outlined), label: const Text('Ver detalle'), onPressed: () => mostrarEvento(context, e))),
          ])],
        )))))),
        Card(child: Padding(padding: const EdgeInsets.all(16), child: Wrap(
          spacing: 12,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            OutlinedButton(
              onPressed: offset > 0
                  ? () => load(pagina: offset - 10)
                  : null,
              child: const Text('Anterior'),
            ),
            Text(
              eventos.isEmpty
                  ? '0 resultados en esta página'
                  : '${offset + 1}–${offset + eventos.length} de $total',
            ),
            OutlinedButton(
              onPressed: offset + 10 < total
                  ? () => load(pagina: offset + 10)
                  : null,
              child: const Text('Siguiente'),
            ),
          ],
        ))),
      ],
    ],
  );
}
