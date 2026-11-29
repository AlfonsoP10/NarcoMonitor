import '../../widgets/narco_components.dart';
import '../../widgets/filtros_eventos_panel.dart';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import '../../models/estadisticas.dart';
import '../../utils/zona_horaria.dart';
import '../../services/estadisticas_service.dart';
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
    return FiltrosEventosPanel(
      titulo: 'Filtros de análisis',
      desde: _desde == null ? 'Sin límite' : formato.format(_desde!),
      hasta: _hasta == null ? 'Sin límite' : formato.format(_hasta!),
      estado: _estado ?? '', busy: _busy,
      onDesde: () => _elegirFecha(true), onHasta: () => _elegirFecha(false),
      onEstado: (v) => setState(() => _estado = v == '' ? null : v),
      onActualizar: _load, onLimpiar: _limpiar, onAplicar: _aplicar,
      error: _errorFiltro,
      resumen: _filtrado ? 'Mostrando resultados de los filtros aplicados.' : 'Mostrando todos los registros.',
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

  Widget _metricGrid(List<(String,String,IconData,int)> items, int maxColumns, bool primary) {
    final theme = Theme.of(context);
    final dark = theme.brightness == Brightness.dark;
    final colors = [theme.colorScheme.primary, dark ? const Color(0xFF93C5FD) : const Color(0xFF1D4ED8), theme.colorScheme.error];
    return LayoutBuilder(builder: (context, c) {
      final columns = c.maxWidth >= maxColumns * 210 ? maxColumns : c.maxWidth >= 460 ? 2 : 1;
      final width = (c.maxWidth - 12 * (columns - 1)) / columns;
      return Wrap(spacing: 12, runSpacing: 12, children: [for (final item in items) SizedBox(width: width, child: Card(margin: EdgeInsets.zero, color: Color.alphaBlend(colors[item.$4].withValues(alpha: primary ? .09 : .03), theme.colorScheme.surface), child: Padding(padding: EdgeInsets.all(primary ? 20 : 14), child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Container(padding: const EdgeInsets.all(10), decoration: BoxDecoration(color: colors[item.$4].withValues(alpha: .12), borderRadius: BorderRadius.circular(12)), child: Icon(item.$3, color: colors[item.$4])),
        const SizedBox(height: 12), Text(item.$1), const SizedBox(height: 6), Text(item.$2, style: (primary ? theme.textTheme.headlineMedium : theme.textTheme.titleLarge)?.copyWith(color: colors[item.$4])),
      ]))))]);
    });
  }

  @override
  Widget build(BuildContext context) {
    final r = _data?.resumen;
    return ListView(
      padding: const EdgeInsets.all(24),
      children: [
        Text('Actividad y estadísticas', style: Theme.of(context).textTheme.headlineMedium),
        const Text(
          'Indicadores de monitoreo ocular de tu cuenta. No constituyen un diagnóstico médico.',
        ),
        const SizedBox(height: 16),
        _filtros(),
        const SizedBox(height: 20),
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
          _metricGrid([
            ('Total de eventos', '${r.total}', Icons.monitor_heart_outlined, 0),
            ('Duración acumulada', _seconds(r.duracionTotalMs), Icons.schedule, 1),
            ('Eventos con alarma', '${r.conAlarma}', Icons.notifications_active_outlined, 2),
            ('Duración promedio', _seconds(r.duracionPromedioMs), Icons.timer_outlined, 0),
          ], 4, true),
          const SizedBox(height: 20),
          Text('Indicadores complementarios', style: Theme.of(context).textTheme.titleLarge),
          const SizedBox(height: 8),
          _metricGrid([
            ('Duración máxima', _seconds(r.duracionMaximaMs), Icons.hourglass_top, 1),
            ('Duración mínima', _seconds(r.duracionMinimaMs), Icons.timer_outlined, 1),
            ('EAR mínimo global', _ear(r.earMinimoGlobal, 3), Icons.visibility_outlined, 0),
            ('Promedio de EAR mínimos', _ear(r.earMinimoPromedio, 4), Icons.visibility_outlined, 0),
            ('Porcentaje con alarma', r.total == 0 ? 'Sin datos' : '${r.porcentajeConAlarma.toStringAsFixed(2)} %', Icons.percent, 2),
          ], 5, false),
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
