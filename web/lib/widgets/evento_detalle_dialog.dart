import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import '../models/evento.dart';

Future<void> mostrarEvento(BuildContext context, Evento e) async {
  final fmt = DateFormat('dd/MM/yyyy HH:mm:ss.SSS');
  await showDialog<void>(
    context: context,
    builder: (context) => AlertDialog(
      title: const Text('Detalle del evento'),
      content: SingleChildScrollView(
        child: SelectableText(
          [
            'UUID: ${e.id}',
            'Inicio: ${fmt.format(e.inicio)}',
            'Fin: ${e.fin == null ? "—" : fmt.format(e.fin!)}',
            'Duración: ${(e.duracion / 1000).toStringAsFixed(2)} s',
            'EAR mínimo: ${e.ear.toStringAsFixed(3)}',
            'Umbral: ${e.umbral.toStringAsFixed(3)}',
            'Alarma: ${e.alarma ? "Sí" : "No"}',
            'Estado: ${e.estado}',
            'Motivo: ${e.motivo ?? "—"}',
          ].join('\n'),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: const Text('Cerrar'),
        ),
      ],
    ),
  );
}
