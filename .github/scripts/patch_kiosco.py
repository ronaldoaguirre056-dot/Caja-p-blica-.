from pathlib import Path
p = Path("app/src/main/java/com/cajarapida/Rapido.java")
s = p.read_text(encoding="utf-8")
old = '''        String[][] keys = {{"7","8","9","⌫"},{"4","5","6","×"},{"1","2","3","+"},{"C","0","00","000"}};
'''
new = '''        a.page.addView(a.text("TECLADO NUMÉRICO · TOCÁ LOS NÚMEROS GRANDES", 11, true, BLUE));
        String[][] keys = {{"7","8","9","⌫"},{"4","5","6","×"},{"1","2","3","+"},{"C","0","00","000"}};
'''
assert old in s, "No se encontró el teclado numérico original"
s = s.replace(old, new, 1)
old = '''                int bg = digit ? KEY : Color.rgb(237, 242, 255);
                int fg = digit ? NAVY : BLUE;
                int size = 24;
                if (k.equals("00") || k.equals("000")) { bg = Color.rgb(222, 232, 255); fg = BLUE; size = 20; }
'''
new = '''                int bg = digit ? Color.rgb(255, 255, 255) : Color.rgb(232, 238, 255);
                int fg = digit ? NAVY : BLUE;
                int size = 26;
                if (k.equals("00") || k.equals("000")) { bg = Color.rgb(205, 220, 255); fg = Color.rgb(35, 82, 210); size = 21; }
'''
assert old in s, "No se encontró el estilo de las teclas"
s = s.replace(old, new, 1)
old = '''                keyButton.setBackground(a.background(bg, Color.rgb(218, 225, 239), 13));
                LinearLayout.LayoutParams kp = (LinearLayout.LayoutParams) keyButton.getLayoutParams();
                kp.height = a.dp(56); keyButton.setLayoutParams(kp);
            }
        }

        btn(row(), held.isEmpty() ? "⏸ Dejar esta venta en espera" : "⇄ Cambiar a la venta en espera", Color.WHITE, ORANGE, 13, new Tap() { public void on(String k) {
'''
new = '''                keyButton.setBackground(a.background(bg, digit ? Color.rgb(195, 205, 224) : Color.rgb(170, 190, 242), 13));
                LinearLayout.LayoutParams kp = (LinearLayout.LayoutParams) keyButton.getLayoutParams();
                kp.height = a.dp(60); keyButton.setLayoutParams(kp);
            }
        }

        a.page.addView(a.text("SUMAR RÁPIDO", 11, true, BLUE));
        r = row();
        String[] shortcuts = {"+1", "+10", "+100", "+1.000"};
        final long[] shortcutValues = {1, 10, 100, 1000};
        for (int i = 0; i < shortcuts.length; i++) {
            final long amount = shortcutValues[i];
            btn(r, shortcuts[i], Color.rgb(226, 234, 255), BLUE, 16, new Tap() { public void on(String k) { addQuickAmount(amount); } });
        }

        btn(row(), held.isEmpty() ? "⏸ Dejar esta venta en espera" : "⇄ Cambiar a la venta en espera", Color.WHITE, ORANGE, 13, new Tap() { public void on(String k) {
'''
assert old in s, "No se encontró el final del teclado para agregar atajos"
s = s.replace(old, new, 1)
old = '''    String expressionDisplay(String raw) {
'''
new = '''    void addQuickAmount(long amount) {
        if (!expr.isEmpty() && !expr.endsWith("+") && !expr.endsWith("×")) expr += "+";
        expr += String.valueOf(amount);
        refresh();
    }

    String expressionDisplay(String raw) {
'''
assert old in s, "No se encontró el lugar para el método de atajos"
s = s.replace(old, new, 1)
old = '''    void refresh() {
        detail();
        long total = eval(expr) - off;
        totalView.setText((expr.contains("+") || expr.contains("×") ? expr + "\\n" : "") + "Total " + a.money(total));
'''
new = '''    void refresh() {
        detail();
        long total = eval(expr) - off;
        exprView.setText(expr.isEmpty() ? "Ingresá los importes" : expressionDisplay(expr));
        totalView.setText(a.money(total));
'''
assert old in s, "No se encontró el bloque de actualización de la calculadora"
s = s.replace(old, new, 1)
p.write_text(s, encoding="utf-8")
print("Pantalla numérica y atajos actualizados")
