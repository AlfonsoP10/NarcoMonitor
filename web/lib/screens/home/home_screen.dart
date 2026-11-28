import 'package:flutter/material.dart';
import '../../widgets/narco_components.dart';
import '../../models/estadisticas.dart';
import '../../services/estadisticas_service.dart';
class HomeScreen extends StatelessWidget {
 const HomeScreen({super.key, required this.user, required this.token, required this.onUnauthorized});
 final Map<String,dynamic> user;
 final String token;
 final VoidCallback onUnauthorized;
 @override
 Widget build(BuildContext context) => ListView(padding: const EdgeInsets.all(16), children: [
 SectionHeader(title: 'Bienvenido, ${user['nombre']}', detail: 'Consulta tu información de monitoreo ocular.'),
 const SizedBox(height: 16),
 const StatusCard(title: 'Monitoreo remoto', status: 'Estado en tiempo real no disponible', detail: 'Los indicadores corresponden a registros del servidor, no a una lectura actual.'),
 const SizedBox(height: 16),
 _ResumenInicio(key: ValueKey(token), token: token, onUnauthorized: onUnauthorized),
 const SizedBox(height: 16),
 const NarcoPanel(child: Text('Prototipo universitario de apoyo al monitoreo ocular. No es un sistema de diagnóstico médico.')),
 ]);
}
class _ResumenInicio extends StatefulWidget {
  const _ResumenInicio({
    super.key,
    required this.token,
    required this.onUnauthorized,
  });

  final String token;
  final VoidCallback onUnauthorized;

  @override
  State<_ResumenInicio> createState() => _ResumenInicioState();
}

class _ResumenInicioState extends State<_ResumenInicio> {
  final _service = EstadisticasService();
  ResumenEstadisticas? _resumen;
  bool _busy = true;
  bool _error = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _busy = true;
      _error = false;
      _resumen = null;
    });
    try {
      final data = await _service.consultar(widget.token);
      if (!mounted) return;
      setState(() => _resumen = data.resumen);
    } on SesionEstadisticasInvalida {
      if (mounted) widget.onUnauthorized();
    } catch (_) {
      if (mounted) setState(() => _error = true);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Widget _indicador(String label, String value, String detail, double width) => SizedBox(
    width: width,
    child: MetricCard(label: label, value: value, detail: detail),
  );

  @override
  Widget build(BuildContext context) {
    final resumen = _resumen;
    final detalle = _busy
        ? 'Consultando servidor…'
        : resumen == null ? 'No disponible' : 'Historial del servidor';
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (_busy) const LoadingState(label: 'Consultando estadísticas…'),
        if (_error)
          const AlertBanner(message: 'No fue posible consultar las estadísticas.'),
        LayoutBuilder(builder: (context, constraints) {
          final columns = constraints.maxWidth >= 900 ? 3 : constraints.maxWidth >= 460 ? 2 : 1;
          final width = (constraints.maxWidth - 12 * (columns - 1)) / columns;
          return Wrap(
          spacing: 12,
          runSpacing: 12,
          children: [
            _indicador('Eventos registrados',
                resumen?.total.toString() ?? '—', detalle, width),
            _indicador('Duración acumulada',
                resumen == null ? '—' : '${(resumen.duracionTotalMs / 1000).toStringAsFixed(2)} s',
                detalle, width),
            _indicador('Eventos con alarma', resumen?.conAlarma.toString() ?? '—', detalle, width),
            _indicador('Eventos finalizados', resumen?.finalizados.toString() ?? '—', detalle, width),
            _indicador('Sesiones de monitoreo', '—', 'Integración pendiente', width),
          ],
        ); }),
        const SizedBox(height: 12),
        OutlinedButton.icon(
          onPressed: _busy ? null : _load,
          icon: const Icon(Icons.refresh),
          label: Text(_error ? 'Reintentar' : 'Actualizar indicadores'),
        ),
      ],
    );
  }
}
