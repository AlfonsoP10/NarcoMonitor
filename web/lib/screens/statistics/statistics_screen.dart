import '../../widgets/narco_components.dart';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import '../../models/estadisticas.dart';
import '../../utils/zona_horaria.dart';
import '../../services/estadisticas_service.dart';
import '../../widgets/estadisticas/indicador_card.dart';
import '../../widgets/estadisticas/graficas_estadisticas.dart';

class StatisticsScreen extends StatefulWidget {
  const StatisticsScreen({
    super.key,
    required this.token,
    required this.onUnauthorized,
  });
  final String token;
  final VoidCallback onUnauthorized;

  @override
  State<StatisticsScreen> createState() => _StatisticsScreenState();
}

class _StatisticsScreenState extends State<StatisticsScreen> {
  final _service = EstadisticasService();
  Estadisticas? _data;
  bool _busy = true;
  String? _error;
  DateTime? _desde, _hasta;
  String? _estado;
  FiltrosEstadisticas _aplicados = const FiltrosEstadisticas();
  String? _errorFiltro;

  bool get _filtrado =>
      _aplicados.desde != null ||
      _aplicados.hasta != null ||
      _aplicados.estado != null;

  Future<void> _elegirFecha(bool inicio) async {
    final actual = inicio ? _desde : _hasta;
    final hoy = ZonaHoraria.ahora();
    final fecha = await showDatePicker(
      context: context,
      initialDate: actual ?? DateTime(hoy.year, hoy.month, hoy.day),
      currentDate: DateTime(hoy.year, hoy.month, hoy.day),
      firstDate: DateTime(1900),
      lastDate: DateTime(2100, 12, 31),
    );
    if (!mounted || fecha == null) return;
    setState(() {
      if (inicio) {
        _desde = fecha;
      } else {
        _hasta = fecha;
      }
      _errorFiltro = null;
    });
  }

  void _aplicar() {
    final desde = _desde;
    final hasta = _hasta;
    if (desde != null && hasta != null && desde.isAfter(hasta)) {
      setState(
        () => _errorFiltro =
            'La fecha inicial no puede ser posterior a la final.',
      );
      return;
    }
    _errorFiltro = null;
    _aplicados = FiltrosEstadisticas(
      desde: desde == null ? null : ZonaHoraria.inicioDiaUtc(desde),
      hasta: hasta == null
          ? null
          : ZonaHoraria.finDiaExclusivoUtc(hasta),
      estado: _estado,
    );
    _load();
  }

  void _limpiar() {
    _desde = null;
    _hasta = null;
    _estado = null;
    _aplicar();
  }

  Widget _filtros() {
    final formato = DateFormat('dd/MM/yyyy');
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              'Filtros de análisis',
              style: Theme.of(context).textTheme.titleMedium,
            ),
            const Text('Zona horaria: America/Mexico_City; el día final se incluye completo.'),
            const SizedBox(height: 12),
            Wrap(
              spacing: 12,
              runSpacing: 8,
              children: [
                OutlinedButton.icon(
                  onPressed: _busy ? null : () => _elegirFecha(true),
                  icon: const Icon(Icons.calendar_today),
                  label: Text(
                    'Desde: ${_desde == null ? "Todas" : formato.format(_desde!)}',
                  ),
                ),
                OutlinedButton.icon(
                  onPressed: _busy ? null : () => _elegirFecha(false),
                  icon: const Icon(Icons.calendar_today),
                  label: Text(
                    'Hasta: ${_hasta == null ? "Todas" : formato.format(_hasta!)}',
                  ),
                ),
                DropdownButton<String>(
                  value: _estado ?? '',
                  onChanged: _busy
                      ? null
                      : (v) => setState(() => _estado = v == '' ? null : v),
                  items: const [
                    DropdownMenuItem(
                      value: '',
                      child: Text('Todos los estados'),
                    ),
                    DropdownMenuItem(
                      value: 'FINALIZADO',
                      child: Text('Finalizado'),
                    ),
                    DropdownMenuItem(
                      value: 'EN_CURSO',
                      child: Text('En curso'),
                    ),
                    DropdownMenuItem(
                      value: 'INTERRUMPIDO',
                      child: Text('Interrumpido'),
                    ),
                  ],
                ),
              ],
            ),
            if (_errorFiltro != null)
              Text(
                _errorFiltro!,
                style: TextStyle(color: Theme.of(context).colorScheme.error),
              ),
            Wrap(
              spacing: 12,
              runSpacing: 8,
              children: [
                FilledButton(
                  onPressed: _busy ? null : _aplicar,
                  child: const Text('Aplicar filtros'),
                ),
                TextButton(
                  onPressed: _busy ? null : _limpiar,
                  child: const Text('Limpiar filtros'),
                ),
              ],
            ),
            Text(
              _filtrado
                  ? 'Mostrando resultados de los filtros aplicados.'
                  : 'Mostrando todos los registros.',
            ),
          ],
        ),
      ),
    );
  }

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _busy = true;
      _error = null;
      _data = null;
    });
    try {
      final data = await _service.consultar(widget.token, filtros: _aplicados);
      if (mounted) {
        setState(() => _data = data);
      }
    } on SesionEstadisticasInvalida {
      if (mounted) {
        widget.onUnauthorized();
      }
    } catch (_) {
      if (mounted) {
        setState(
          () => _error =
              'No se pudieron consultar las estadísticas. Intenta nuevamente.',
        );
      }
    } finally {
      if (mounted) {
        setState(() => _busy = false);
      }
    }
  }

  String _seconds(num? value) =>
      value == null ? 'Sin datos' : '${(value / 1000).toStringAsFixed(2)} s';
  String _ear(num? value, int digits) =>
      value?.toStringAsFixed(digits) ?? 'Sin datos';

  @override
  Widget build(BuildContext context) {
    final r = _data?.resumen;
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        const SectionHeader(title: 'Estadísticas'),
        const Text(
          'Indicadores de monitoreo ocular de tu cuenta. No constituyen un diagnóstico médico.',
        ),
        Align(
          alignment: Alignment.centerLeft,
          child: TextButton.icon(
            onPressed: _busy ? null : _load,
            icon: const Icon(Icons.refresh),
            label: const Text('Actualizar'),
          ),
        ),
        _filtros(),
        if (_busy) const LoadingState(label: 'Consultando registros…'),
        if (_error != null)
          Text(
            _error!,
            style: TextStyle(color: Theme.of(context).colorScheme.error),
          ),
        if (!_busy && r != null) ...[
          if (r.total == 0)
            Text(
              _filtrado
                  ? 'No hay eventos para los filtros seleccionados.'
                  : 'No hay eventos registrados.',
            ),
          LayoutBuilder(
            builder: (context, constraints) {
              final columns = constraints.maxWidth >= 900
                  ? 4
                  : constraints.maxWidth >= 480
                  ? 2
                  : 1;
              const gap = 12.0;
              final width =
                  (constraints.maxWidth - gap * (columns - 1)) / columns;
              return Wrap(
                spacing: gap,
                runSpacing: gap,
                children: [
                  for (final item in <(String, String, IconData)>[
                    (
                      'Total de eventos',
                      '${r.total}',
                      Icons.monitor_heart_outlined,
                    ),
                    (
                      'Duración acumulada',
                      _seconds(r.duracionTotalMs),
                      Icons.schedule,
                    ),
                    (
                      'Duración promedio',
                      _seconds(r.duracionPromedioMs),
                      Icons.timer_outlined,
                    ),
                    (
                      'Duración máxima',
                      _seconds(r.duracionMaximaMs),
                      Icons.hourglass_top,
                    ),
                    (
                      'Duración mínima',
                      _seconds(r.duracionMinimaMs),
                      Icons.timer_outlined,
                    ),
                    (
                      'EAR mínimo global',
                      _ear(r.earMinimoGlobal, 3),
                      Icons.remove_red_eye_outlined,
                    ),
                    (
                      'Promedio de EAR mínimos',
                      _ear(r.earMinimoPromedio, 4),
                      Icons.visibility_outlined,
                    ),
                    (
                      'Eventos con alarma',
                      '${r.conAlarma}',
                      Icons.notifications_active_outlined,
                    ),
                    (
                      'Porcentaje con alarma',
                      r.total == 0
                          ? 'Sin datos'
                          : '${r.porcentajeConAlarma.toStringAsFixed(2)} %',
                      Icons.percent,
                    ),
                  ])
                    SizedBox(
                      width: width,
                      child: IndicadorCard(
                        label: item.$1,
                        value: item.$2,
                        icon: item.$3,
                      ),
                    ),
                ],
              );
            },
          ),
          const SizedBox(height: 16),
          GraficasEstadisticas(data: _data!),
          const SizedBox(height: 16),
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'Distribución por estado',
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                  for (final item in [
                    ('Finalizados', r.finalizados),
                    ('En curso', r.enCurso),
                    ('Interrumpidos', r.interrumpidos),
                  ]) ...[
                    const SizedBox(height: 12),
                    Text('${item.$1}: ${item.$2}'),
                    LinearProgressIndicator(
                      value: r.total == 0 ? 0.0 : item.$2 / r.total,
                    ),
                  ],
                ],
              ),
            ),
          ),
        ],
      ],
    );
  }
}
