import 'dart:html' as html;
String? readTheme() => html.window.localStorage['narco.theme'];
void writeTheme(String value) { html.window.localStorage['narco.theme'] = value; }
