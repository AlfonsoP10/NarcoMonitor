import 'package:flutter/material.dart';
import '../../widgets/iot_panel.dart';
import '../../widgets/narco_components.dart';
class SensorsScreen extends StatelessWidget {
 const SensorsScreen({super.key, required this.token, required this.onUnauthorized});
 final String token;
 final VoidCallback onUnauthorized;
 @override
 Widget build(BuildContext context) => ListView(padding: const EdgeInsets.all(16), children: [
 SectionHeader(title: 'Sensores', detail: 'Fuentes de información del sistema.'), SizedBox(height: 16),
 SensorCard(title: 'Cámara Android', status: 'Estado remoto no disponible', detail: 'La captura y calibración se administran en Android.'),
 SizedBox(height: 12), IotPanel(key: ValueKey(token),kind: 'dispositivos',token:token,onUnauthorized:onUnauthorized),
 SizedBox(height: 16),
 NarcoPanel(child: SectionHeader(title: 'Disponibilidad de lecturas', detail: 'Las lecturas almacenadas no prueban conexión actual ni batería. La web no controla la cámara Android.')),
 SizedBox(height: 12), AlertBanner(message: 'La ausencia de lecturas no confirma desconexión.'),
 ]);
}
