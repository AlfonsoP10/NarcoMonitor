import 'dart:math' as math;

import 'package:fl_chart/fl_chart.dart';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import '../../models/estadisticas.dart';

class GraficasEstadisticas extends StatelessWidget {
  const GraficasEstadisticas({super.key, required this.data});
  final Estadisticas data;


  Widget panel(String title, Widget child) => Card(
    child: Padding(
      padding: const EdgeInsets.all(16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(title, style: const TextStyle(fontWeight: FontWeight.bold)),
          const SizedBox(height: 16),
          child,
        ],
      ),
    ),
  );

  FlTitlesData titles(int count) => FlTitlesData(
    topTitles: const AxisTitles(sideTitles: SideTitles(showTitles: false)),
    rightTitles: const AxisTitles(sideTitles: SideTitles(showTitles: false)),
    leftTitles: const AxisTitles(
      sideTitles: SideTitles(showTitles: true, reservedSize: 56, maxIncluded: false),
    ),
    bottomTitles: AxisTitles(
      sideTitles: SideTitles(
        showTitles: true,
        interval: math.max(1, (count / 5).ceil()).toDouble(),
        reservedSize: 30,
        getTitlesWidget: (value, meta) =>
            value == value.roundToDouble() && value >= 0 && value < count
            ? Text('${value.toInt() + 1}', style: const TextStyle(fontSize: 12))
            : const SizedBox.shrink(),
      ),
    ),
  );

  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    final teal = Theme.of(context).colorScheme.primary;
    final amber = dark ? const Color(0xFFFBBF24) : const Color(0xFF92400E);
    final blue = dark ? const Color(0xFF93C5FD) : const Color(0xFF1D4ED8);
    final p = data.serie;
    final r = data.resumen;
    if (r.total == 0) return const Text('Sin eventos para generar gráficas.');
    final maxSeconds = p.fold<double>(
      1,
      (m, e) => math.max(m, e.duracionMs / 1000),
    );
    final maxEar = p.fold<double>(
      0.1,
      (m, e) =>
          math.max(m, math.max(e.earMinimo.toDouble(), e.umbralEar.toDouble())),
    );
    final states = [
      ('Finalizados', r.finalizados, teal),
      ('En curso', r.enCurso, blue),
      ('Interrumpidos', r.interrumpidos, amber),
    ];
    final date = DateFormat('dd/MM/yyyy HH:mm:ss');
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const Text('Fechas: America/Mexico_City.'),
        const Text('Cada número del eje horizontal identifica un evento de la serie mostrada.'),
        if (data.serieTruncada)
          Text(
            'Gráficas individuales: ${p.length} eventos más recientes de ${r.total}. Los indicadores y la distribución incluyen todos los registros.',
          ),
        if (p.isNotEmpty) LayoutBuilder(builder: (context, c) {
          final sideBySide = c.maxWidth >= 900 * MediaQuery.textScalerOf(context).scale(1).clamp(1.0, 3.0);
          final duration = panel(
            'Duración por evento (s)',
            Column(
              children: [
                SizedBox(
                  height: 240,
                  child: BarChart(
                BarChartData(
                  minY: 0,
                  maxY: maxSeconds * 1.2,
                  titlesData: titles(p.length),
                  borderData: FlBorderData(show: false),
                  barGroups: [
                    for (var i = 0; i < p.length; i++)
                      BarChartGroupData(
                        x: i,
                        barRods: [
                          BarChartRodData(
                            toY: p[i].duracionMs / 1000,
                            color: teal,
                            width: math.min(24.0, 240.0 / p.length),
                          ),
                        ],
                      ),
                  ],
                  barTouchData: BarTouchData(
                    touchTooltipData: BarTouchTooltipData(
                      getTooltipColor: (_) => const Color(0xFF101827),
                      getTooltipItem: (group, groupIndex, rod, rodIndex) =>
                          BarTooltipItem(
                            '${date.format(p[group.x].inicio)}\n${rod.toY.toStringAsFixed(2)} s',
                            const TextStyle(color: Colors.white),
                          ),
                    ),
                  ),
                ),
              ),
                ),
                const Text('Duración en segundos de cada evento.', textAlign: TextAlign.center),
              ],
            ),
          );
          final ear = panel(
            'EAR mínimo y umbral por evento',
            Column(
              children: [
                SizedBox(
                  height: 240,
                  child: LineChart(
                    LineChartData(
                      minX: 0,
                      maxX: math.max(1, p.length - 1).toDouble(),
                      minY: 0,
                      maxY: maxEar * 1.2,
                      titlesData: titles(p.length),
                      borderData: FlBorderData(show: false),
                      lineBarsData: [
                        LineChartBarData(
                          spots: [
                            for (var i = 0; i < p.length; i++)
                              FlSpot(i.toDouble(), p[i].earMinimo.toDouble()),
                          ],
                          color: teal,
                          barWidth: 2,
                          dotData: const FlDotData(show: true),
                        ),
                        LineChartBarData(
                          spots: [
                            for (var i = 0; i < p.length; i++)
                              FlSpot(i.toDouble(), p[i].umbralEar.toDouble()),
                          ],
                          color: amber,
                          barWidth: 2,
                          dashArray: [5, 4],
                          dotData: const FlDotData(show: true),
                        ),
                      ],
                      lineTouchData: LineTouchData(
                        touchTooltipData: LineTouchTooltipData(
                          getTooltipColor: (_) => const Color(0xFF101827),
                          getTooltipItems: (spots) => spots
                              .map(
                                (spot) => LineTooltipItem(
                                  '${date.format(p[spot.x.toInt()].inicio)}\n${spot.barIndex == 0 ? 'EAR mínimo' : 'Umbral'}: ${spot.y.toStringAsFixed(3)}',
                                  const TextStyle(color: Colors.white),
                                ),
                              )
                              .toList(),
                        ),
                      ),
                    ),
                  ),
                ),
                Wrap(
                  spacing: 16,
                  children: [
                    Text('● EAR mínimo', style: TextStyle(color: teal)),
                    Text('● Umbral EAR', style: TextStyle(color: amber)),
                  ],
                ),
                const Text('Mínimos por evento; no es una señal continua.'),
              ],
            ),
          );
          if (!sideBySide) {
            return Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [duration, const SizedBox(height: 12), ear],
            );
          }
          return IntrinsicHeight(
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Expanded(child: duration),
                const SizedBox(width: 12),
                Expanded(child: ear),
              ],
            ),
          );
        }),
        const SizedBox(height: 12),
        panel(
          'Distribución por estado (todos los eventos)',
          Column(
            children: [
              SizedBox(
                height: 200,
                child: PieChart(
                  PieChartData(
                    centerSpaceRadius: 45,
                    sectionsSpace: 2,
                    sections: [
                      for (final state in states)
                        if (state.$2 > 0)
                          PieChartSectionData(
                            value: state.$2.toDouble(),
                            color: state.$3,
                            radius: 45,
                            title:
                                '${(100 * state.$2 / r.total).toStringAsFixed(0)}%',
                            titleStyle: const TextStyle(
                              color: Color(0xFF101827),
                              fontWeight: FontWeight.bold,
                            ),
                          ),
                    ],
                  ),
                ),
              ),
              for (final state in states)
                Text(
                  '${state.$1}: ${state.$2} (${(100 * state.$2 / r.total).toStringAsFixed(1)} %)',
                  style: TextStyle(color: state.$3),
                ),
            ],
          ),
        ),
      ],
    );
  }
}
