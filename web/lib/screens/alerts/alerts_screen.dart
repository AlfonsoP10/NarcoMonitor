import 'package:flutter/material.dart';
import '../../widgets/iot_panel.dart';
class AlertsScreen extends StatelessWidget {
 const AlertsScreen({super.key,required this.token,required this.onUnauthorized,required this.live,required this.liveStatus});
 final Map<String,dynamic>? live; final String liveStatus;
 final String token; final VoidCallback onUnauthorized;
 @override Widget build(BuildContext context){
 final t=Theme.of(context),c=t.colorScheme;
 return ListView(padding:const EdgeInsets.all(24),children:[
 Text('Centro de alertas',style:t.textTheme.headlineMedium),const Text('Consulta y reconocimiento de registros del servidor'),const SizedBox(height:20),
 Card(color:Color.alphaBlend((live?['alarma']==true?c.error:live==null?c.onSurfaceVariant:c.primary).withValues(alpha:.07),c.surface),child:Padding(padding:const EdgeInsets.all(24),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Row(children:[Icon(live?['alarma']==true?Icons.warning_amber_rounded:Icons.notifications_outlined,color:live?['alarma']==true?c.error:live==null?c.onSurfaceVariant:c.primary,size:32),const SizedBox(width:12),Expanded(child:Text('Alarma local en directo',style:t.textTheme.titleLarge))]),const SizedBox(height:16),Text(live==null?liveStatus:live?['alarma']==true?'Alarma local activa':'Sin alarma activa reportada',style:t.textTheme.headlineSmall?.copyWith(color:live?['alarma']==true?c.error:c.onSurface)),const SizedBox(height:8),const Text('Estado temporal comunicado por Android. No equivale a una evaluación de riesgo ni a un registro histórico.')]))),const SizedBox(height:20),Text('Alertas registradas',style:t.textTheme.titleLarge),const SizedBox(height:12),
 IotPanel(key:ValueKey(token),kind:'alertas',token:token,onUnauthorized:onUnauthorized),const SizedBox(height:20),
 Text('Canales de aviso en Android',style:t.textTheme.titleLarge),const SizedBox(height:12),
 LayoutBuilder(builder:(context,b)=>Wrap(spacing:16,runSpacing:16,children:[for(final m in [('Aviso sonoro',Icons.volume_up_outlined),('Vibración',Icons.vibration)])SizedBox(width:b.maxWidth>=600?(b.maxWidth-16)/2:b.maxWidth,child:Card(child:Padding(padding:const EdgeInsets.all(20),child:ListTile(contentPadding:EdgeInsets.zero,leading:Icon(m.$2,color:c.primary,size:32),title:Text(m.$1),subtitle:const Text('Estado remoto desconocido · se configura en Android.')))))])),
 const SizedBox(height:16),Card(child:Padding(padding:const EdgeInsets.all(20),child:Row(children:[Icon(Icons.info_outline,color:c.primary),const SizedBox(width:12),const Expanded(child:Text('La ausencia de información no indica ausencia de riesgo. Consulta los avisos locales en Android. Los eventos históricos no equivalen a alertas activas.'))]))),
 ]);
 }
}
