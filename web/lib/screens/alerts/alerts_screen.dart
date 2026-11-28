import 'package:flutter/material.dart';
import '../../widgets/iot_panel.dart';
import '../../widgets/narco_components.dart';
class AlertsScreen extends StatelessWidget {
 const AlertsScreen({super.key, required this.token, required this.onUnauthorized});
 final String token;
 final VoidCallback onUnauthorized;
 @override
 Widget build(BuildContext context) => ListView(padding: const EdgeInsets.all(16), children: [
 SectionHeader(title: 'Centro de alertas'), SizedBox(height: 16),
 IotPanel(key: ValueKey(token),kind:'alertas',token:token,onUnauthorized:onUnauthorized), SizedBox(height: 12),
 AlertBanner(message: 'La ausencia de información no indica ausencia de riesgo. Consulta los avisos locales en Android.'),
 SizedBox(height: 16),
 StatusCard(title: 'Aviso sonoro', status: 'Estado remoto desconocido', detail: 'Se configura en Android.'),
 SizedBox(height: 12), StatusCard(title: 'Vibración', status: 'Estado remoto desconocido', detail: 'Se configura en Android.'),
 SizedBox(height: 12), NarcoPanel(child: SectionHeader(title: 'Eventos registrados', detail: 'Consulta Historial y Métricas. Los eventos registrados no equivalen a alertas activas.')),
 ]);
}
