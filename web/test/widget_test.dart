import 'package:flutter_test/flutter_test.dart';
import 'package:narcomonitor_web/main.dart';

void main() {
  testWidgets('Inicio y validación de formulario', (tester) async {
    await tester.pumpWidget(const NarcoMonitorApp());
    expect(find.text('Bienvenido'), findsOneWidget);
    await tester.ensureVisible(find.text('Iniciar sesión'));
    await tester.tap(find.text('Iniciar sesión'));
    await tester.pumpAndSettle();
    expect(find.text('Ingresa un correo válido'), findsOneWidget);
  });
}
