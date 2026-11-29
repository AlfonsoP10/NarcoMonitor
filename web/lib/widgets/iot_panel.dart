import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;
import '../services/auth_service.dart';
import '../core/theme/theme_preferences.dart';

class IotPanel extends StatefulWidget {
 const IotPanel({super.key, required this.kind, required this.token, required this.onUnauthorized});
 final String kind, token;
 final VoidCallback onUnauthorized;
 @override State<IotPanel> createState()=>_IotPanelState();
}
class _IotPanelState extends State<IotPanel> {
 final name=TextEditingController(), type=TextEditingController();
 final client=http.Client();
 bool busy=false;
 String status='Sin consulta';
 String? selected, remoteTheme;
 int offset=0;
 List<dynamic> rows=[], readings=[];
 @override void initState(){super.initState(); run();}
 @override void dispose(){client.close();name.dispose();type.dispose();super.dispose();}
 Future<Map<String,dynamic>> request(String path,{String method='GET',Map<String,dynamic>? body}) async {
  final req=http.Request(method,Uri.parse('${AuthService.base}/api/$path'));
  req.followRedirects=false;
  req.headers.addAll({'Authorization':'Bearer ${widget.token}','Content-Type':'application/json'});
  if(body!=null) req.body=jsonEncode(body);
  final r=await client.send(req).then(http.Response.fromStream).timeout(const Duration(seconds:15));
  if(r.statusCode==401){if(mounted) widget.onUnauthorized();throw Exception('Sesión no válida');}
  if(r.statusCode<200||r.statusCode>=300) throw Exception('Solicitud rechazada');
  return jsonDecode(r.body) as Map<String,dynamic>;
 }
 Future<void> run([String action='',String id='',int? page]) async {
  if(busy||!mounted)return;
  final target=page??offset;
  final limit=widget.kind=='alertas'?10:20;
  setState((){busy=true;status='Consultando…';});
  try {
   final kind=widget.kind;
   if(action=='register') await request('dispositivos/vincular',method:'POST',body:{'nombre':name.text.trim(),'tipo':type.text.trim()});
   if(action=='unlink') await request('dispositivos/$id/desvincular',method:'POST',body:{});
   if(action=='ack') await request('alertas/$id/reconocer',method:'POST',body:{});
   if(action=='save') await request('preferencias',method:'PATCH',body:{'tema':themePreference.value==ThemeMode.dark?'OSCURO':'CLARO'});
   final data=await request(kind=='preferencias'?kind:'$kind?limite=$limit&offset=$target');
   final detail=action=='read'?await request('dispositivos/$id/lecturas?limite=20'):null;
   if(!mounted)return;
   setState((){
    if(kind=='preferencias') {remoteTheme=data['preferencias']['tema'] as String; if(action=='apply'&&['CLARO','OSCURO'].contains(remoteTheme))setThemePreference(remoteTheme=='OSCURO');}
    else {rows=data[kind] as List;offset=target;}
    selected=detail==null?null:id; readings=detail==null?[]:detail['lecturas'] as List;
    if(action=='register'){name.clear();type.clear();}
    status='Consulta completada';
   });
  }catch(_){if(mounted)setState((){rows=[];readings=[];selected=null;remoteTheme=null;status='No se pudo confirmar la operación. Actualiza antes de reintentar.';});}
  finally{if(mounted)setState(()=>busy=false);}
 }
 @override Widget build(BuildContext context){
  final kind=widget.kind;
  if(kind=='alertas') return alertTable(context);
  if(kind=='dispositivos') return premium(context,kind);
  if(kind=='episodios') {
   final theme=Theme.of(context);
   return Card(child: Padding(padding: const EdgeInsets.all(24), child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
    Wrap(alignment: WrapAlignment.spaceBetween, crossAxisAlignment: WrapCrossAlignment.center, spacing: 16, children: [Text(status, style: theme.textTheme.titleMedium), OutlinedButton.icon(onPressed: busy?null:()=>run(), icon: const Icon(Icons.refresh), label: const Text('Actualizar'))]),
    const SizedBox(height: 20),
    if(busy) const LinearProgressIndicator() else if(status!='Consulta completada') Padding(padding: const EdgeInsets.all(24), child: Text(status, style: TextStyle(color: theme.colorScheme.error))) else if(rows.isEmpty) Padding(padding: const EdgeInsets.symmetric(vertical: 48), child: Column(children: [Icon(Icons.assignment_outlined, size: 72, color: theme.colorScheme.primary), const SizedBox(height: 20), Text(offset==0?'Aún no hay episodios registrados':'Sin registros en esta página', style: theme.textTheme.headlineSmall, textAlign: TextAlign.center), const SizedBox(height: 12), const Text('Los episodios aparecerán aquí cuando existan registros disponibles en el servidor.', textAlign: TextAlign.center)])) else for(final r in rows) Card(child: ListTile(leading: Icon(Icons.assignment_outlined, color: theme.colorScheme.primary), title: Text('${r["tipo"]}'), subtitle: Text('${r["fecha_inicio"]} — ${r["fecha_fin"]}'))),
    const SizedBox(height: 16), Wrap(spacing: 12, children: [OutlinedButton(onPressed:busy||offset==0?null:()=>run('','',offset-20),child:const Text('Anterior')), OutlinedButton(onPressed:busy||rows.length!=20||offset>=1000000?null:()=>run('','',offset+20),child:const Text('Siguiente'))]),
   ])));
  }
  return Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
   Wrap(alignment:WrapAlignment.spaceBetween,crossAxisAlignment:WrapCrossAlignment.center,spacing:12,runSpacing:8,children:[Text(status),OutlinedButton.icon(onPressed:busy?null:()=>run(),icon:const Icon(Icons.refresh),label:const Text('Actualizar'))]), if(busy) const LinearProgressIndicator(),
   if(kind=='preferencias') ...[
    const SizedBox(height:12), Container(padding:const EdgeInsets.all(16),decoration:BoxDecoration(color:Theme.of(context).colorScheme.surfaceContainerHighest,borderRadius:BorderRadius.circular(12)),child:Row(children:[const Icon(Icons.cloud_outlined),const SizedBox(width:12),Expanded(child:Text('Tema de la cuenta: ${remoteTheme??"No verificado"}',style:Theme.of(context).textTheme.titleMedium))])), const SizedBox(height:12),
    Wrap(spacing:8,runSpacing:8,children:[OutlinedButton(onPressed:busy?null:()=>run('apply'),child:const Text('Aplicar tema de la cuenta')),FilledButton(onPressed:busy?null:()=>run('save'),child:const Text('Guardar tema local en cuenta'))]),
   ] else ...[
    if(kind=='dispositivos') ...[
     const Text('Registro lógico; conexión física no verificada.'),
     TextField(controller:name,maxLength:80,decoration:const InputDecoration(labelText:'Nombre')),
     TextField(controller:type,maxLength:40,decoration:const InputDecoration(labelText:'Tipo')),
     FilledButton(onPressed:busy?null:(){if(name.text.trim().isNotEmpty&&type.text.trim().isNotEmpty)run('register','',0);},child:const Text('Registrar dispositivo')),
    ],
    if(rows.isEmpty&&status=='Consulta completada')const Text('Sin registros en esta página'),
    for(final r in rows) Card(child:Padding(padding:const EdgeInsets.all(12),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
     Text('${r[kind=="dispositivos"?"nombre":"tipo"]}',style:Theme.of(context).textTheme.titleMedium),
     if(kind=='dispositivos') ...[
      Text('Tipo: ${r["tipo"]}'),Text(r['fecha_desvinculacion']==null?'Registrado · conexión no verificada':'Desvinculado'),
      Wrap(spacing:8,children:[OutlinedButton(onPressed:busy?null:()=>run('read',r['id'] as String),child:const Text('Consultar lecturas')),if(r['fecha_desvinculacion']==null)OutlinedButton(onPressed:busy?null:()=>run('unlink',r['id'] as String),child:const Text('Desvincular registro'))]),
      if(selected==r['id']) ...[const Text('Últimas 20 lecturas almacenadas (no en vivo)'),if(readings.isEmpty)const Text('Sin lecturas'),for(final l in readings)Text('${l["magnitud"]}: ${l["valor"]} ${l["unidad"]} · ${l["fecha_medicion"]}')],
     ] else if(kind=='alertas') ...[
      Text('${r["fecha"]}'),Text(r['fecha_reconocimiento']==null?'Sin reconocer':'Reconocida'),if(r['fecha_reconocimiento']==null)OutlinedButton(onPressed:busy?null:()=>run('ack',r['id'] as String),child:const Text('Reconocer registro')),
     ] else Text('${r["fecha_inicio"]} — ${r["fecha_fin"]}'),
    ]))),
    Wrap(spacing:8,children:[OutlinedButton(onPressed:busy||offset==0?null:()=>run('','',offset-20),child:const Text('Anterior')),OutlinedButton(onPressed:busy||rows.length!=20||offset>=1000000?null:()=>run('','',offset+20),child:const Text('Siguiente'))]),
   ],
  ]);
 }
 String localDate(dynamic value, {bool timeOnly=false}) {
  final d=DateTime.tryParse(value?.toString()??'')?.toLocal();
  if(d==null)return 'No disponible';
  String two(int n)=>n.toString().padLeft(2,'0');
  final time='${two(d.hour)}:${two(d.minute)}:${two(d.second)}';
  return timeOnly?time:'${two(d.day)}/${two(d.month)}/${d.year}';
 }
 String alertName(dynamic value)=>value=='CIERRE_OCULAR_PROLONGADO'?'Cierre ocular prolongado':value?.toString()??'Tipo no disponible';
 Widget alertTable(BuildContext context){
  final t=Theme.of(context),c=t.colorScheme;
  final valid=!busy&&status=='Consulta completada';
  final pending=rows.where((r)=>r['fecha_reconocimiento']==null).length;
  Widget state(dynamic r){final p=r['fecha_reconocimiento']==null;final color=p?c.error:c.primary;return Chip(avatar:Icon(p?Icons.schedule:Icons.check_circle_outline,size:16,color:color),label:Text(p?'Pendiente':'Reconocida',style:TextStyle(color:color)),backgroundColor:color.withValues(alpha:.08));}
  Future<void> detail(dynamic r) async {
   final acknowledge=await showDialog<bool>(context:context,builder:(ctx)=>AlertDialog(
    backgroundColor:c.surface, surfaceTintColor:Colors.transparent, scrollable:true,
    title:Row(children:[Icon(Icons.notifications_outlined,color:c.primary,size:32),const SizedBox(width:12),const Expanded(child:Text('Detalle de alerta'))]),
    content:SizedBox(width:420,child:Column(mainAxisSize:MainAxisSize.min,crossAxisAlignment:CrossAxisAlignment.start,children:[Text(alertName(r['tipo']),style:t.textTheme.titleLarge),const SizedBox(height:16),state(r),const Divider(height:32),const Text('Fecha y hora local'),SelectableText('${localDate(r['fecha'])} · ${localDate(r['fecha'],timeOnly:true)}',style:t.textTheme.titleMedium),const SizedBox(height:16),const Text('Reconocimiento'),SelectableText(r['fecha_reconocimiento']==null?'Sin reconocer':'${localDate(r['fecha_reconocimiento'])} · ${localDate(r['fecha_reconocimiento'],timeOnly:true)}'),const SizedBox(height:16),const Text('Reconocer el registro no desactiva las alarmas de Android.')])),
    actions:[OutlinedButton(onPressed:()=>Navigator.pop(ctx,false),child:const Text('Cerrar')),if(r['fecha_reconocimiento']==null)FilledButton.icon(onPressed:()=>Navigator.pop(ctx,true),icon:const Icon(Icons.check),label:const Text('Reconocer'))]));
   if(mounted&&acknowledge==true)await run('ack',r['id'] as String);
  }
  Widget actions(dynamic r)=>Wrap(spacing:8,runSpacing:8,children:[OutlinedButton.icon(onPressed:busy?null:()=>detail(r),icon:const Icon(Icons.visibility_outlined,size:18),label:const Text('Detalle')),if(r['fecha_reconocimiento']==null)FilledButton.icon(onPressed:busy?null:()=>run('ack',r['id'] as String),icon:const Icon(Icons.check,size:18),label:const Text('Reconocer'))]);
  return Column(crossAxisAlignment:CrossAxisAlignment.stretch,children:[
   LayoutBuilder(builder:(context,b){final n=b.maxWidth>=720?3:1;return Wrap(spacing:16,runSpacing:16,children:[for(final m in [('Registros en esta página',rows.length,c.primary,Icons.notifications_outlined),('Pendientes en esta página',pending,c.error,Icons.schedule),('Reconocidas en esta página',rows.length-pending,c.primary,Icons.check_circle_outline)])SizedBox(width:(b.maxWidth-16*(n-1))/n,child:Card(color:Color.alphaBlend(m.$3.withValues(alpha:.08),c.surface),child:Padding(padding:const EdgeInsets.all(20),child:Row(children:[CircleAvatar(backgroundColor:m.$3.withValues(alpha:.12),child:Icon(m.$4,color:m.$3)),const SizedBox(width:16),Expanded(child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text(m.$1),Text(valid?'${m.$2}':'—',style:t.textTheme.headlineMedium?.copyWith(color:m.$3,fontWeight:FontWeight.bold))]))]))))]);}),
   const SizedBox(height:16),Card(child:Padding(padding:const EdgeInsets.all(20),child:Column(crossAxisAlignment:CrossAxisAlignment.stretch,children:[
    Wrap(alignment:WrapAlignment.spaceBetween,crossAxisAlignment:WrapCrossAlignment.center,spacing:12,children:[Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text('Historial de alertas',style:t.textTheme.titleLarge),Text('$status · Horario local del navegador'),const Text('Indicadores de la página actual · 10 registros por página')]),OutlinedButton.icon(onPressed:busy?null:()=>run(),icon:const Icon(Icons.refresh),label:const Text('Actualizar'))]),const SizedBox(height:16),
    if(busy)const LinearProgressIndicator() else if(!valid)Text(status,style:TextStyle(color:c.error)) else if(rows.isEmpty)const Padding(padding:EdgeInsets.all(32),child:Center(child:Text('Sin registros en esta página'))) else LayoutBuilder(builder:(context,b)=>b.maxWidth>=1000?Table(columnWidths:const {0:FlexColumnWidth(2.4),1:FlexColumnWidth(1.2),2:FlexColumnWidth(1),3:FlexColumnWidth(1.4),4:FlexColumnWidth(2.8)},defaultVerticalAlignment:TableCellVerticalAlignment.middle,border:TableBorder(horizontalInside:BorderSide(color:c.outlineVariant)),children:[TableRow(decoration:BoxDecoration(color:c.primary.withValues(alpha:.07)),children:[for(final h in ['Tipo de alerta','Fecha','Hora','Estado','Acciones'])Padding(padding:const EdgeInsets.all(12),child:Text(h,style:t.textTheme.titleSmall))]),for(final r in rows)TableRow(children:[Padding(padding:const EdgeInsets.all(12),child:Text(alertName(r['tipo']))),Text(localDate(r['fecha'])),Text(localDate(r['fecha'],timeOnly:true)),Align(alignment:Alignment.centerLeft,child:state(r)),Padding(padding:const EdgeInsets.symmetric(vertical:10,horizontal:4),child:actions(r))])]):Column(children:[for(final r in rows)Padding(padding:const EdgeInsets.symmetric(vertical:10),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text(alertName(r['tipo']),style:t.textTheme.titleMedium),Text('${localDate(r['fecha'])} · ${localDate(r['fecha'],timeOnly:true)}'),state(r),actions(r),const Divider()]))])),
    const SizedBox(height:16),Wrap(alignment:WrapAlignment.end,crossAxisAlignment:WrapCrossAlignment.center,spacing:12,children:[OutlinedButton(onPressed:busy||offset==0?null:()=>run('','',offset-10),child:const Text('Anterior')),Text('Página ${offset~/10+1}'),OutlinedButton(onPressed:busy||!valid||rows.length!=10||offset>=1000000?null:()=>run('','',offset+10),child:const Text('Siguiente'))])]))),
  ]);
 }
 Widget premium(BuildContext context,String kind){
  final t=Theme.of(context),c=t.colorScheme;
  final alerts=kind=='alertas', valid=!busy&&status=='Consulta completada';
  final pending=rows.where((r)=>r['fecha_reconocimiento']==null).length;
  return Column(crossAxisAlignment:CrossAxisAlignment.stretch,children:[
   if(alerts) LayoutBuilder(builder:(context,b){final n=b.maxWidth>=720?3:1;return Wrap(spacing:16,runSpacing:16,children:[for(final m in [('Registros en esta página',rows.length,c.primary,Icons.notifications_outlined),('Sin reconocer',pending,c.error,Icons.warning_amber_rounded),('Reconocidas',rows.length-pending,c.primary,Icons.check_circle_outline)])SizedBox(width:(b.maxWidth-16*(n-1))/n,child:Card(color:Color.alphaBlend(m.$3.withValues(alpha:.09),c.surface),child:Padding(padding:const EdgeInsets.all(20),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Icon(m.$4,color:m.$3,size:30),const SizedBox(height:12),Text(m.$1),Text(valid?'${m.$2}':'—',style:t.textTheme.headlineMedium?.copyWith(color:m.$3))]))))]);}),
   const SizedBox(height:12),Card(child:Padding(padding:const EdgeInsets.all(20),child:Column(crossAxisAlignment:CrossAxisAlignment.stretch,children:[
    Wrap(alignment:WrapAlignment.spaceBetween,crossAxisAlignment:WrapCrossAlignment.center,children:[Text(alerts?'Alertas registradas':'Dispositivos registrados',style:t.textTheme.titleLarge),OutlinedButton.icon(onPressed:busy?null:()=>run(),icon:const Icon(Icons.refresh),label:const Text('Actualizar'))]),Text(status),const SizedBox(height:12),
    if(!alerts) ...[const Text('Registro lógico; conexión física no verificada.'),const SizedBox(height:12),LayoutBuilder(builder:(context,b)=>Wrap(spacing:12,runSpacing:8,children:[SizedBox(width:b.maxWidth>=600?(b.maxWidth-12)/2:b.maxWidth,child:TextField(controller:name,maxLength:80,decoration:const InputDecoration(labelText:'Nombre'))),SizedBox(width:b.maxWidth>=600?(b.maxWidth-12)/2:b.maxWidth,child:TextField(controller:type,maxLength:40,decoration:const InputDecoration(labelText:'Tipo')))])),Align(alignment:Alignment.centerLeft,child:FilledButton.icon(onPressed:busy?null:(){if(name.text.trim().isNotEmpty&&type.text.trim().isNotEmpty)run('register','',0);},icon:const Icon(Icons.add),label:const Text('Registrar dispositivo'))),const Divider()],
    if(busy)const LinearProgressIndicator() else if(!valid)Text(status,style:TextStyle(color:c.error)) else if(rows.isEmpty)Padding(padding:const EdgeInsets.symmetric(vertical:40),child:Column(children:[Icon(alerts?Icons.notifications_none:Icons.memory,size:64,color:c.primary),const SizedBox(height:12),Text(offset==0?(alerts?'No hay alertas registradas':'No hay dispositivos registrados'):'Sin registros en esta página',style:t.textTheme.titleLarge,textAlign:TextAlign.center)])) else for(final r in rows) Padding(padding:const EdgeInsets.symmetric(vertical:8),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[
     ListTile(contentPadding:EdgeInsets.zero,leading:Icon(alerts?Icons.notifications_outlined:Icons.memory,color:c.primary),title:Text('${r[alerts?'tipo':'nombre']}'),subtitle:Text(alerts?'${r['fecha']} · ${r['fecha_reconocimiento']==null?'Sin reconocer':'Reconocida'}':'${r['tipo']} · ${r['fecha_desvinculacion']==null?'Registrado · conexión no verificada':'Desvinculado'}')),
     Wrap(spacing:8,runSpacing:8,children:[if(alerts) ...[OutlinedButton(onPressed:()=>showDialog<void>(context:context,builder:(ctx)=>AlertDialog(title:const Text('Detalle de alerta'),content:SelectableText('Tipo: ${r['tipo']}\nFecha: ${r['fecha']}\nReconocimiento: ${r['fecha_reconocimiento']??'Sin reconocer'}'),actions:[TextButton(onPressed:()=>Navigator.pop(ctx),child:const Text('Cerrar'))])),child:const Text('Ver detalle')),if(r['fecha_reconocimiento']==null)FilledButton(onPressed:()=>run('ack',r['id'] as String),child:const Text('Reconocer registro'))]else ...[OutlinedButton(onPressed:()=>run('read',r['id'] as String),child:const Text('Consultar lecturas')),if(r['fecha_desvinculacion']==null)OutlinedButton(onPressed:()=>run('unlink',r['id'] as String),child:const Text('Desvincular registro'))]]),
     if(!alerts&&selected==r['id']) ...[const Text('Últimas 20 lecturas almacenadas (no en vivo)'),if(readings.isEmpty)const Text('Sin lecturas'),for(final l in readings)Text('${l["magnitud"]}: ${l["valor"]} ${l["unidad"]} · ${l["fecha_medicion"]}')],const Divider()])),
    Wrap(spacing:12,children:[OutlinedButton(onPressed:busy||offset==0?null:()=>run('','',offset-20),child:const Text('Anterior')),Text('Página ${offset~/20+1}'),OutlinedButton(onPressed:busy||!valid||rows.length!=20||offset>=1000000?null:()=>run('','',offset+20),child:const Text('Siguiente'))]),
   ]))) ]);
 }

}
