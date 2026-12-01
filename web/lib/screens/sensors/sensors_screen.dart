import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'package:fl_chart/fl_chart.dart';
import 'package:intl/intl.dart';
import '../../models/estadisticas.dart';
import '../../services/estadisticas_service.dart';

import '../../widgets/iot_panel.dart';
import '../../widgets/physical_iot_panel.dart';
class SensorsScreen extends StatefulWidget {
 const SensorsScreen({super.key,required this.token,required this.onUnauthorized,required this.live,required this.liveStatus});
 final Map<String,dynamic>? live; final String liveStatus;
 final String token; final VoidCallback onUnauthorized;
 @override State<SensorsScreen> createState()=>_SensorsScreenState();
}
class _SensorsScreenState extends State<SensorsScreen>{
  final _service=EstadisticasService();
  Estadisticas? data;
  bool busy=true, failed=false;
  Map<String,dynamic>? get live=>widget.live;
  String get liveStatus=>widget.liveStatus;
  @override void initState(){super.initState();load();}
  String metric(String key,{int decimals=3}) {final v=live?[key];return v is num?v.toStringAsFixed(decimals):'No disponible';}
  Widget livePanel(){
    final c=Theme.of(context).colorScheme;
    final v=live;
    final samples=(v?['serie'] as List?)??[];
    final last=samples.isEmpty?0:(samples.last['t'] as num).toInt();
    final spots=<FlSpot>[for(final s in samples) if(s['ear'] is num) FlSpot(((s['t'] as num).toInt()-last)/1000,(s['ear'] as num).toDouble()) else FlSpot.nullSpot];
    final threshold=v?['umbral'];
    return panel('Supervisión en directo',Icons.monitor_heart_outlined,Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
      Text(v==null?liveStatus:v['captura']==true?'Captura Android reportada':'Monitoreo solicitado · captura no confirmada'),
      if(v!=null)...[
        if(v['alarma']==true) Text('Alarma local activa',style:TextStyle(color:c.error,fontWeight:FontWeight.bold)),
        const SizedBox(height:12),LayoutBuilder(builder:(context,b){final n=b.maxWidth>=850?5:b.maxWidth>=420?2:1;return Wrap(spacing:12,runSpacing:12,children:[for(final item in [('EAR',metric('ear')),('Umbral',metric('umbral')),('Tiempo activo',"${metric('segundos',decimals:0)} s"),('Cierre ocular',"${metric('cierre_ms',decimals:0)} ms"),('Contador',metric('contador',decimals:0))]) SizedBox(width:(b.maxWidth-12*(n-1))/n,child:DecoratedBox(decoration:BoxDecoration(color:c.surfaceContainerHighest,borderRadius:BorderRadius.circular(12)),child:Padding(padding:const EdgeInsets.all(12),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text(item.$1),Text(item.$2,style:Theme.of(context).textTheme.titleLarge)]))))]);}),
        const SizedBox(height:16),const Text('Muestras recibidas · últimos 12 segundos'),
        if(spots.any((s)=>s.x.isFinite && s.y.isFinite)) SizedBox(height:220,child:LineChart(LineChartData(minX:-12,maxX:0,minY:0,maxY:math.max(.1,math.max(threshold is num?threshold.toDouble():0.0,spots.where((s)=>s.x.isFinite && s.y.isFinite).fold<double>(0,(m,s)=>math.max(m,s.y))))*1.2,lineBarsData:[LineChartBarData(spots:spots,color:c.primary,barWidth:2,dotData:const FlDotData(show:true))],extraLinesData:ExtraLinesData(horizontalLines:[if(threshold is num)HorizontalLine(y:threshold.toDouble(),color:Colors.orange,dashArray:[5,4])]),borderData:FlBorderData(show:false),gridData:const FlGridData(verticalInterval:2),titlesData:FlTitlesData(topTitles:const AxisTitles(sideTitles:SideTitles(showTitles:false)),rightTitles:const AxisTitles(sideTitles:SideTitles(showTitles:false)),bottomTitles:AxisTitles(sideTitles:SideTitles(showTitles:true,interval:2,reservedSize:30,getTitlesWidget:(v,m)=>Text("${v.toInt()} s",style:const TextStyle(fontSize:11)))),leftTitles:AxisTitles(sideTitles:SideTitles(showTitles:true,reservedSize:48,getTitlesWidget:(v,m)=>Text(v.toStringAsFixed(2),style:const TextStyle(fontSize:11)))))))) else const Text('Sin mediciones válidas recibidas.'),
      ],const SizedBox(height:8),const Text('Datos reportados por Android; no sustituyen las alarmas locales. Sin transmisión de video.')
    ]));
  }
  Future<void> load() async {
    setState((){busy=true;failed=false;data=null;});
    try {final result=await _service.consultar(widget.token); if(mounted)setState(()=>data=result);}
    on SesionEstadisticasInvalida {if(mounted)widget.onUnauthorized();}
    catch(_){if(mounted)setState(()=>failed=true);}
    finally{if(mounted)setState(()=>busy=false);}
  }
  Widget panel(String title, IconData icon, Widget child, {Widget? action}) {
    final theme=Theme.of(context);
    return Card(margin: EdgeInsets.zero, child: Padding(padding: const EdgeInsets.all(22),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
      Row(children:[Icon(icon,color:theme.colorScheme.primary,size:26),const SizedBox(width:12),Expanded(child:Text(title,style:theme.textTheme.titleLarge)),if(action!=null)action]),
      const SizedBox(height:20),child,
    ])));
  }
 @override Widget build(BuildContext context){
 final t=Theme.of(context), c=t.colorScheme;
 final r=data?.resumen; final p=data?.serie;
    final chart=panel('Actividad ocular reciente',Icons.bar_chart_rounded,Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
      const Text('EAR mínimo registrado por evento · no es una señal en vivo'),const SizedBox(height:18),
      if(p==null||p.isEmpty) SizedBox(height:220,child:Center(child:Text(busy?'Consultando eventos…':'Sin serie disponible')))
      else SizedBox(height:220,child:LineChart(LineChartData(minX:0,maxX:math.max(1,p.length-1).toDouble(),minY:0,maxY:p.fold<double>(.1,(m,e)=>math.max(m,e.earMinimo.toDouble()))*1.2,
        borderData:FlBorderData(show:false),titlesData:FlTitlesData(topTitles:const AxisTitles(sideTitles:SideTitles(showTitles:false)),rightTitles:const AxisTitles(sideTitles:SideTitles(showTitles:false)),bottomTitles:AxisTitles(sideTitles:SideTitles(showTitles:true,interval:math.max(1,(p.length/5).ceil()).toDouble(),getTitlesWidget:(v,m)=>v==v.roundToDouble()&&v>=0&&v<p.length?Text('${v.toInt()+1}'):const SizedBox.shrink())),leftTitles:const AxisTitles(sideTitles:SideTitles(showTitles:true,reservedSize:48))),
        lineBarsData:[LineChartBarData(spots:[for(var i=0;i<p.length;i++)FlSpot(i.toDouble(),p[i].earMinimo.toDouble())],color:c.primary,barWidth:3,dotData:const FlDotData(show:true),belowBarData:BarAreaData(show:true,color:c.primary.withValues(alpha:.12)))],
        lineTouchData:LineTouchData(touchTooltipData:LineTouchTooltipData(getTooltipColor:(_)=>const Color(0xFF081C29),getTooltipItems:(spots)=>spots.map((s)=>LineTooltipItem('Evento ${s.x.toInt()+1}\nEAR: ${s.y.toStringAsFixed(3)}',const TextStyle(color:Colors.white))).toList()))))),
      if(data?.serieTruncada==true) Text('Serie parcial: ${p!.length} de ${r!.total} eventos.'),
      const Text('Eje horizontal: número de evento.'),
    ]));
    final monitor=panel('Monitoreo remoto',Icons.visibility_outlined,Center(child:Column(children:[
      Container(width:142,height:142,decoration:BoxDecoration(shape:BoxShape.circle,color:c.primary.withValues(alpha:.10),border:Border.all(color:c.primary.withValues(alpha:.45),width:10)),child:Icon(Icons.visibility_outlined,size:58,color:c.primary)),const SizedBox(height:20),
      Text(live==null?liveStatus:live!['captura']==true?'Captura reportada':'Captura no confirmada',style:t.textTheme.titleLarge),const SizedBox(height:10),Text(live?['alarma']==true?'Alarma local activa':live==null?'Alarma no verificada':'Alarma local no reportada',style:TextStyle(color:live?['alarma']==true?c.error:c.onSurfaceVariant)),const Text('Riesgo actual: no disponible'),const SizedBox(height:12),const Text('Los registros históricos no confirman una captura activa.',textAlign:TextAlign.center),const Text('Captura y calibración desde Android.'),
    ])));
 return LayoutBuilder(builder:(context,b)=>ListView(padding:EdgeInsets.all(b.maxWidth>=800?28:16),children:[
 Wrap(alignment:WrapAlignment.spaceBetween,crossAxisAlignment:WrapCrossAlignment.center,children:[Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text('Monitoreo ocular',style:t.textTheme.headlineMedium),const Text('Supervisión remota y registros históricos')]),OutlinedButton.icon(onPressed:busy?null:load,icon:const Icon(Icons.refresh),label:const Text('Actualizar indicadores'))]),
 const SizedBox(height:20),if(busy)const LinearProgressIndicator(),if(failed)Text('No fue posible consultar los registros.',style:TextStyle(color:c.error)),
 LayoutBuilder(builder:(context,w){final n=w.maxWidth>=720?3:1;return Wrap(spacing:16,runSpacing:16,children:[for(final m in [('Estado ocular',live?['ear']==null?'No verificado':live?['cerrados']==true?'Cierre detectado':'Sin cierre',Icons.visibility_outlined),('EAR actual',metric('ear'),Icons.monitor_heart_outlined),('Captura Android',live?['captura']==true?'Reportada':'No verificada',Icons.videocam_outlined)])SizedBox(width:(w.maxWidth-16*(n-1))/n,child:panel(m.$1,m.$3,Text(m.$2,style:t.textTheme.headlineSmall))) ]);}),
 const SizedBox(height:20),livePanel(),const SizedBox(height:20),if(b.maxWidth>=900)Row(crossAxisAlignment:CrossAxisAlignment.start,children:[Expanded(flex:3,child:chart),const SizedBox(width:16),Expanded(flex:2,child:monitor)])else ...[monitor,const SizedBox(height:16),chart],
 const SizedBox(height:20),PhysicalIotPanel(key:ValueKey(widget.token),token:widget.token,onUnauthorized:widget.onUnauthorized),
 const SizedBox(height:20),Card(child:ExpansionTile(maintainState:true,leading:Icon(Icons.memory,color:c.primary),title:const Text('Dispositivos y sensores IoT'),subtitle:const Text('Registro lógico y lecturas almacenadas'),childrenPadding:const EdgeInsets.all(20),children:[IotPanel(key:ValueKey(widget.token),kind:'dispositivos',token:widget.token,onUnauthorized:widget.onUnauthorized),const SizedBox(height:12),const Text('Las lecturas almacenadas no prueban conexión actual ni batería. La ausencia de lecturas no confirma desconexión.')])),
 const SizedBox(height:16),const Text('La web no controla la cámara Android. No es un sistema de diagnóstico médico.'),
 ]));
 }
}
