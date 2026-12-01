import 'dart:async';
import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;
import '../services/auth_service.dart';
class PhysicalIotPanel extends StatefulWidget {
  const PhysicalIotPanel({super.key,required this.token,required this.onUnauthorized});
  final String token;
  final VoidCallback onUnauthorized;
  @override State<PhysicalIotPanel> createState()=>_PhysicalIotPanelState();
}
class _PhysicalIotPanelState extends State<PhysicalIotPanel>{
  final client=http.Client();
  Timer? timer;
  bool busy=false;
  Map<String,dynamic>? data;
  String status='Esperando telemetría';
  @override void initState(){super.initState();refresh();timer=Timer.periodic(const Duration(seconds:2),(_)=>refresh());}
  @override void dispose(){timer?.cancel();client.close();super.dispose();}
  Future<void> refresh() async {
    if(busy||!mounted)return;busy=true;
    try {
      final r=await client.get(Uri.parse('${AuthService.base}/api/iot/vivo'),headers:{'Authorization':'Bearer ${widget.token}'}).timeout(const Duration(seconds:5));
      if(!mounted)return;
      if(r.statusCode==401){widget.onUnauthorized();return;}
      if(r.statusCode!=200)throw Exception('HTTP');
      final v=jsonDecode(r.body) as Map<String,dynamic>;
      setState((){data=v['estado']=='ACTIVO'?v:null;status=data!=null?'Telemetría recibida':v['estado']=='MULTIPLES_CAPTURAS'?'Múltiples capturas':'Sin conexión verificada';});
    }catch(_){if(mounted)setState((){data=null;status='Sin conexión verificada';});}finally{busy=false;}
  }
  String metric(String k,String unit){final v=data?[k];return v is num?'${v.toStringAsFixed(k=='roll'||k=='pitch'||k=='hz'?1:0)} $unit':'—';}
  @override Widget build(BuildContext context){final t=Theme.of(context);return Card(child:Padding(padding:const EdgeInsets.all(22),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text('NARCOALERT IoT',style:t.textTheme.titleLarge),Text(status),const SizedBox(height:16),Wrap(spacing:12,runSpacing:12,children:[for(final m in [('Roll','roll','°'),('Pitch','pitch','°'),('Frecuencia MPU','hz','Hz'),('Errores','errores',''),('Pulso LH719','bpm','BPM'),('SpO2 LH719','spo2','%'),('Abajo','abajo',''),('Arriba','arriba',''),('Izquierda','izq',''),('Derecha','der','')]) SizedBox(width:150,child:Card(color:t.colorScheme.surfaceContainerHighest,child:Padding(padding:const EdgeInsets.all(12),child:Column(crossAxisAlignment:CrossAxisAlignment.start,children:[Text(m.$1),Text(metric(m.$2,m.$3),style:t.textTheme.titleLarge)]))))]),if(data?['cardio_edad_ms'] is num)Text('Última medición del reloj: ${(data!['cardio_edad_ms'] as num)~/1000} s antes del envío.'),const Text('Prototipo experimental. No constituye diagnóstico ni confirma somnolencia.')])));}
}
