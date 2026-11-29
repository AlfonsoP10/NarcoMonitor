import 'package:flutter/material.dart';

class BrandIdentity extends StatelessWidget {
  final bool compact;
  const BrandIdentity({super.key, this.compact = false});
  @override Widget build(BuildContext context) => Column(mainAxisSize: MainAxisSize.min, children: [
    SizedBox(width: compact ? 100 : 260, height: compact ? 80 : 210, child: CustomPaint(painter: _BrandMark())),
    Text.rich(const TextSpan(text: 'Narco', children: [TextSpan(text: 'Alert', style: TextStyle(color: Color(0xFF14B8A6)))]), style: TextStyle(fontFamily: 'Montserrat', fontWeight: FontWeight.w700, fontSize: compact ? 30 : 58, color: compact ? Theme.of(context).colorScheme.onSurface : Colors.white)),
    Text('MONITOREO INTELIGENTE', textAlign: TextAlign.center, style: TextStyle(letterSpacing: 2, fontSize: 12, color: compact ? Theme.of(context).colorScheme.onSurfaceVariant : const Color(0xFFB4C8D7))),
  ]);
}
class BrandPanel extends StatelessWidget {
  const BrandPanel({super.key});
  @override Widget build(BuildContext context) => DecoratedBox(
    decoration: const BoxDecoration(gradient: LinearGradient(begin: Alignment.topLeft, end: Alignment.bottomRight, colors: [Color(0xFF081C29), Color(0xFF103D49), Color(0xFF081C29)])),
    child: Stack(children: [
      Positioned(left: 0, right: 0, bottom: 0, height: 160, child: IgnorePointer(child: CustomPaint(painter: _SidebarWaves()))),
      Center(child: SingleChildScrollView(padding: const EdgeInsets.fromLTRB(40, 24, 40, 110), child: ConstrainedBox(constraints: const BoxConstraints(maxWidth: 560), child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        const Center(child: BrandIdentity()),
        const SizedBox(height: 36),
        const Text('Monitoreo ocular para una conducción más segura', style: TextStyle(color: Colors.white, fontFamily: 'Montserrat', fontWeight: FontWeight.w700, fontSize: 32)),
        const SizedBox(height: 16),
        const Text('Análisis de eventos oculares y alertas de apoyo al conductor.', style: TextStyle(color: Color(0xFFB4C8D7), fontSize: 18)),
        const SizedBox(height: 28),
        for (final item in const [(Icons.visibility_outlined, 'Monitoreo ocular'), (Icons.bar_chart, 'Análisis de eventos'), (Icons.notifications_outlined, 'Consulta de alertas')]) Padding(padding: const EdgeInsets.only(bottom: 16), child: Row(children: [Container(padding: const EdgeInsets.all(12), decoration: BoxDecoration(color: const Color(0xFF164B50), borderRadius: BorderRadius.circular(14)), child: Icon(item.$1, color: const Color(0xFF5EEAD4), size: 28)), const SizedBox(width: 16), Expanded(child: Text(item.$2, style: const TextStyle(color: Colors.white, fontSize: 18)))])),
      ])))),
    ]),
  );
}
class _BrandMark extends CustomPainter {
 @override void paint(Canvas canvas, Size size) {
  canvas.save(); final scale = size.shortestSide / 66; canvas.translate(size.width/2, size.height/2); canvas.scale(scale); canvas.translate(-54,-54);
  final p=Paint()..color=const Color(0xFF18E3D7)..style=PaintingStyle.stroke..strokeWidth=2.8..strokeCap=StrokeCap.round..strokeJoin=StrokeJoin.round;
  canvas.drawPath(Path()..moveTo(29,54)..quadraticBezierTo(54,27,79,54)..quadraticBezierTo(54,81,29,54)..close(),p);
  canvas.drawPath(Path()..moveTo(37,54)..lineTo(45,54)..lineTo(49,48)..lineTo(53,62)..lineTo(57,41)..lineTo(62,64)..lineTo(66,51)..lineTo(69,54)..lineTo(72,54),p);
  canvas.drawPath(Path()..moveTo(28,39)..lineTo(28,30)..lineTo(37,30)..moveTo(71,30)..lineTo(80,30)..lineTo(80,39)..moveTo(28,69)..lineTo(28,78)..lineTo(37,78)..moveTo(71,78)..lineTo(80,78)..lineTo(80,69),p);
  canvas.restore();
 }
 @override bool shouldRepaint(covariant _BrandMark oldDelegate)=>false;
}

class _SidebarWaves extends CustomPainter {
 @override void paint(Canvas canvas, Size size) {
  final w=size.width,h=size.height;
  canvas.drawPath(Path()..moveTo(0,h*.35)..cubicTo(w*.4,0,w*.65,h*.8,w,h*.25)..lineTo(w,h)..lineTo(0,h)..close(),Paint()..color=const Color(0xFF103D49));
  canvas.drawPath(Path()..moveTo(0,h*.65)..cubicTo(w*.45,h*.15,w*.7,h,w,h*.52)..lineTo(w,h)..lineTo(0,h)..close(),Paint()..color=const Color(0xFF12666A));
 }
 @override bool shouldRepaint(covariant _SidebarWaves oldDelegate)=>false;
}
