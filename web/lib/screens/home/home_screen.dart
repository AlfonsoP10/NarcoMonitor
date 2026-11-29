import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'package:fl_chart/fl_chart.dart';
import 'package:intl/intl.dart';
import '../../models/estadisticas.dart';
import '../../services/estadisticas_service.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key, required this.user, required this.token, required this.onUnauthorized, this.onNavigate,required this.live,required this.liveStatus});
  final Map<String,dynamic>? live; final String liveStatus;
  final Map<String,dynamic> user;
  final String token;
  final VoidCallback onUnauthorized;
  final ValueChanged<int>? onNavigate;
  @override State<HomeScreen> createState()=>_HomeScreenState();
}
class _HomeScreenState extends State<HomeScreen> {
  final _service=EstadisticasService();
  Estadisticas? data;
  bool busy=true, failed=false;
  @override void initState(){super.initState();load();}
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
  Widget metric(String title,String value,IconData icon,Color accent){
    final t=Theme.of(context);
    return Card(color:Color.alphaBlend(accent.withValues(alpha:.09),t.colorScheme.surface),margin:EdgeInsets.zero,child:Padding(padding:const EdgeInsets.all(18),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
      Container(padding:const EdgeInsets.all(12),decoration:BoxDecoration(color:accent.withValues(alpha:.13),borderRadius:BorderRadius.circular(14)),child:Icon(icon,color:accent,size:28)),
      const SizedBox(height:14),Text(title,style:t.textTheme.bodyMedium),const SizedBox(height:6),Text(value,style:t.textTheme.headlineMedium?.copyWith(fontSize:38,color:accent)),const SizedBox(height:4),Text(busy?'Consultando…':data==null?'No disponible':'Historial del servidor',style:t.textTheme.bodySmall),
    ])));
  }
  @override Widget build(BuildContext context){
    final t=Theme.of(context), c=t.colorScheme;
    final dark=t.brightness==Brightness.dark;
    final r=data?.resumen;
    final blue=dark?const Color(0xFF93C5FD):const Color(0xFF1D4ED8);
    final amber=dark?const Color(0xFFFBBF24):const Color(0xFF92400E);
    final p=data?.serie;
    final chart=panel('Actividad reciente',Icons.bar_chart_rounded,Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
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
      Text(widget.live==null?widget.liveStatus:widget.live?['captura']==true?'Captura Android reportada':'Captura no confirmada',style:t.textTheme.titleLarge),const SizedBox(height:10),Text('EAR actual: ${widget.live?["ear"] is num?(widget.live!["ear"] as num).toStringAsFixed(3):"no disponible"}'),Text(widget.live?['alarma']==true?'Alarma local activa':widget.live==null?'Alarma local: no verificada':'Alarma local: no reportada',style:TextStyle(color:widget.live?['alarma']==true?c.error:c.onSurface)),const SizedBox(height:12),const Text('Los registros históricos no confirman una captura activa.',textAlign:TextAlign.center),TextButton(onPressed:widget.onNavigate==null?null:()=>widget.onNavigate!(2),child:const Text('Consultar monitoreo')),
    ])));
    final states=[('Finalizados',r?.finalizados,c.primary),('En curso',r?.enCurso,blue),('Interrumpidos',r?.interrumpidos,amber)];
    final distribution=panel('Distribución de eventos',Icons.donut_large,Column(children:[
      if(r!=null&&r.total>0) SizedBox(height:150,child:Stack(alignment:Alignment.center,children:[PieChart(PieChartData(centerSpaceRadius:42,sectionsSpace:3,sections:[for(final s in states)if(s.$2!>0)PieChartSectionData(value:s.$2!.toDouble(),color:s.$3,radius:28,showTitle:false)])),Column(mainAxisSize:MainAxisSize.min,children:[Text('${r.total}',style:t.textTheme.titleLarge),const Text('Eventos')])])) else const Padding(padding:EdgeInsets.all(20),child:Text('Sin distribución disponible')),
      for(final s in states) Padding(padding:const EdgeInsets.symmetric(vertical:5),child:Row(children:[Icon(Icons.circle,size:12,color:s.$3),const SizedBox(width:10),Expanded(child:Text(s.$1)),Text('${s.$2??'—'}')]))
    ]));
    final recent=panel('Últimos registros de la serie',Icons.history,Column(children:[
      if(p==null||p.isEmpty)const Text('Sin registros disponibles') else for(final e in p.reversed.take(4)) ListTile(contentPadding:EdgeInsets.zero,leading:Icon(Icons.visibility_outlined,color:c.primary),title:Text(DateFormat('dd/MM/yyyy HH:mm').format(e.inicio)),subtitle:Text('EAR mínimo: ${e.earMinimo.toStringAsFixed(3)} · ${(e.duracionMs/1000).toStringAsFixed(2)} s')),
      TextButton(onPressed:widget.onNavigate==null?null:()=>widget.onNavigate!(1),child:const Text('Ver actividad')),
    ]));
    final alarms=panel('Eventos con alarma',Icons.notifications_outlined,Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text('${r?.conAlarma??'—'}',style:t.textTheme.headlineMedium?.copyWith(color:c.error)),const Text('Eventos históricos con alarma; no equivale al total de alertas del servidor.'),const SizedBox(height:18),LinearProgressIndicator(value:r==null||r.total==0?0:r.conAlarma/r.total,color:c.error),const SizedBox(height:8),Text(r==null||r.total==0?'Sin proporción disponible':'${(100*r.conAlarma/r.total).toStringAsFixed(0)}% de eventos registrados'),const SizedBox(height:12),TextButton(onPressed:widget.onNavigate==null?null:()=>widget.onNavigate!(3),child:const Text('Consultar alertas registradas'))]));
    return LayoutBuilder(builder:(context,box){final pad=box.maxWidth>=800?28.0:16.0;return ListView(padding:EdgeInsets.all(pad),children:[
      Wrap(alignment:WrapAlignment.spaceBetween,crossAxisAlignment:WrapCrossAlignment.center,spacing:16,runSpacing:12,children:[Container(decoration:BoxDecoration(border:Border(left:BorderSide(color:c.primary,width:5))),padding:const EdgeInsets.only(left:16),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text('Bienvenido, ${widget.user['nombre']??''}',style:t.textTheme.headlineMedium),const Text('Resumen general del monitoreo ocular · historial completo')])),OutlinedButton.icon(onPressed:busy?null:load,icon:const Icon(Icons.refresh),label:const Text('Actualizar indicadores'))]),const SizedBox(height:24),
      if(busy)const LinearProgressIndicator(),if(failed)Text('No fue posible consultar las estadísticas.',style:TextStyle(color:c.error)),
      LayoutBuilder(builder:(context,b){final n=b.maxWidth>=1000?4:b.maxWidth>=500?2:1;final w=(b.maxWidth-16*(n-1))/n;return Wrap(spacing:16,runSpacing:16,children:[for(final m in [('Eventos registrados','${r?.total??'—'}',Icons.bar_chart,c.primary),('Duración acumulada',r==null?'—':'${(r.duracionTotalMs/1000).toStringAsFixed(2)} s',Icons.schedule,blue),('Eventos con alarma','${r?.conAlarma??'—'}',Icons.notifications_outlined,c.error),('Eventos finalizados','${r?.finalizados??'—'}',Icons.check_circle_outline,c.primary)]) SizedBox(width:w,child:ConstrainedBox(constraints:const BoxConstraints(minHeight:230),child:metric(m.$1,m.$2,m.$3,m.$4)))]);}),const SizedBox(height:20),
      _panels([chart,monitor],box.maxWidth>=950),const SizedBox(height:20),_panels([alarms,distribution,recent],box.maxWidth>=1100),const SizedBox(height:20),
      const Text('Sesiones de monitoreo: integración pendiente. Prototipo universitario de apoyo al monitoreo ocular; no es un sistema de diagnóstico médico.'),
    ]);});
  }
  Widget _panels(List<Widget> children,bool wide)=>wide?IntrinsicHeight(child:Row(crossAxisAlignment:CrossAxisAlignment.stretch,children:[for(var i=0;i<children.length;i++)... [if(i>0)const SizedBox(width:16),Expanded(flex:children.length==2&&i==0?3:2,child:children[i])]])):Column(crossAxisAlignment:CrossAxisAlignment.stretch,children:[for(var i=0;i<children.length;i++)...[if(i>0)const SizedBox(height:16),children[i]]]);
}
