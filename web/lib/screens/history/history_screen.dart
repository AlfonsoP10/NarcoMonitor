import '../../widgets/narco_components.dart';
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
    padding: const EdgeInsets.all(16),
    children: [
      const SectionHeader(title: 'Mis eventos'),
      const Text(
        'Registros de monitoreo ocular de tu cuenta. '
        'No constituyen un diagnóstico médico.',
      ),
      const SizedBox(height: 8),
      const Text(
        'Zona horaria: America/Mexico_City. '
        'El día final se incluye completo.',
      ),
      const SizedBox(height: 16),
      Wrap(
        spacing: 12,
        runSpacing: 8,
        crossAxisAlignment: WrapCrossAlignment.center,
        children: [
          OutlinedButton(
            onPressed: busy ? null : () => elegir(true),
            child: Text(
              'Desde: ${desde == null ? "Todas" : fmt.format(desde!)}',
            ),
          ),
          OutlinedButton(
            onPressed: busy ? null : () => elegir(false),
            child: Text(
              'Hasta: ${hasta == null ? "Todas" : fmt.format(hasta!)}',
            ),
          ),
          DropdownButton<String>(
            value: estado,
            items: [
              'Todos',
              'FINALIZADO',
              'EN_CURSO',
              'INTERRUMPIDO',
            ].map((s) => DropdownMenuItem(
              value: s,
              child: Text(s),
            )).toList(),
            onChanged: busy
                ? null
                : (s) {
                    if (s != null) {
                      setState(() => estado = s);
                      load();
                    }
                  },
          ),
          TextButton(
            onPressed: busy
                ? null
                : () {
                    setState(() {
                      desde = null;
                      hasta = null;
                      estado = 'Todos';
                    });
                    load();
                  },
            child: const Text('Limpiar filtros'),
          ),
          TextButton.icon(
            onPressed: busy
                ? null
                : () => load(pagina: offset),
            icon: const Icon(Icons.refresh),
            label: const Text('Actualizar'),
          ),
        ],
      ),
      const SizedBox(height: 16),
      if (busy) const LoadingState(label: 'Consultando registros…'),
      if (error != null)
        Text(
          error!,
          style: TextStyle(
            color: Theme.of(context).colorScheme.error,
          ),
        ),
      if (!busy && error == null) ...[
        Text('Eventos encontrados: $total'),
        if (eventos.isEmpty)
          const Padding(
            padding: EdgeInsets.all(20),
            child: Text('No hay eventos para estos filtros.'),
          ),
        for (final e in eventos)
          Card(
            child: Padding(
              padding: const EdgeInsets.all(12),
              child: Wrap(
                spacing: 18,
                runSpacing: 8,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  SizedBox(
                    width: 160,
                    child: Text(
                      DateFormat('dd/MM/yyyy HH:mm:ss').format(
                        ZonaHoraria.convertir(e.inicio),
                      ),
                    ),
                  ),
                  Text(
                    '${(e.duracion / 1000).toStringAsFixed(2)} s',
                  ),
                  Text('EAR: ${e.ear.toStringAsFixed(3)}'),
                  Chip(
                    label: Text(e.estado),
                    avatar: Icon(
                      e.estado == 'FINALIZADO'
                          ? Icons.check_circle_outline
                          : e.estado == 'EN_CURSO'
                          ? Icons.timelapse
                          : Icons.warning_amber,
                    ),
                  ),
                  TextButton(
                    onPressed: () => mostrarEvento(context, e),
                    child: const Text('Ver detalle'),
                  ),
                ],
              ),
            ),
          ),
        Wrap(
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
        ),
      ],
    ],
  );
}
