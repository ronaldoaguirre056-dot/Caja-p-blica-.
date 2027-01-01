from pathlib import Path

def replace_once(path, old, new, label):
    path = Path(path)
    source = path.read_text(encoding="utf-8")
    count = source.count(old)
    if count != 1:
        raise RuntimeError(f"{label}: se esperaba 1 coincidencia y hay {count}")
    path.write_text(source.replace(old, new, 1), encoding="utf-8")

def replace_regex_once(path, pattern, new, label):
    import re
    path = Path(path)
    source = path.read_text(encoding="utf-8")
    source, count = re.subn(pattern, lambda _m: new, source, count=1, flags=re.MULTILINE)
    if count != 1:
        raise RuntimeError(f"{label}: se esperaba 1 coincidencia y hay {count}")
    path.write_text(source, encoding="utf-8")

# 1) La venta por voz debe admitir una frase completa ("Coca-Cola, 2.250")
# y varios productos unidos por "y". El precio dictado es precio unitario.
replace_once(
    "app/src/main/java/com/cajarapida/Rapido.java",
    r'''        String[] parts = transcript.split("(?i)\\s*(?:,|;|\\by\\b)\\s*");''',
    r'''        String[] parts = transcript.split("(?i)\\s*(?:;|\\by\\b)\\s*");''',
    "Separación de frases del dictado"
)

replace_regex_once(
    "app/src/main/java/com/cajarapida/Rapido.java",
    r'''            long linePrice\s*=\s*spokenNumber\(phrase\.substring\(Math\.min\(phrase\.length\(\),\s*at\s*\+\s*matchedName\.length\(\)\)\)\);\s*
            if\s*\(\s*linePrice\s*<=\s*0\s*\)\s*linePrice\s*=\s*Math\.round\(matched\.optLong\("price"\)\s*\*\s*quantity\);''',
    r'''            String priceSpeech = phrase.substring(Math.min(phrase.length(), at + matchedName.length()));
            long unitPrice = spokenNumber(priceSpeech);
            if (unitPrice <= 0) unitPrice = matched.optLong("price");
            long linePrice = Math.round(unitPrice * quantity);''',
    "Cálculo de cantidad y precio del dictado"
)

# 2) Registrar entradas, salidas, ventas y anulaciones en el historial de stock.
replace_once(
    "app/src/main/java/com/cajarapida/Rapido.java",
    r'''                    p.put("falta", remaining <= minimum);''',
    r'''                    p.put("falta", remaining <= minimum);
                    a.precios.recordStockMovement(p, -sign * quantity, remaining,
                        sign > 0 ? "Venta" : "Anulación de venta");''',
    "Registro del stock vendido o repuesto"
)

# 3) Conectar el reconocimiento de voz existente con una acción distinta para precios.
replace_once(
    "app/src/main/java/com/cajarapida/MainActivity.java",
    r'''    void dictateSale() {
        try {
            Intent intent = new Intent("android.speech.action.RECOGNIZE_SPEECH");
            intent.putExtra("android.speech.extra.LANGUAGE_MODEL", "free_form");
            intent.putExtra("android.speech.extra.LANGUAGE", "es-AR");
            intent.putExtra("android.speech.extra.PROMPT", "Decí productos guardados y sus importes");
            startActivityForResult(intent, 744);
        } catch (Exception e) { toast("No hay dictado por voz disponible en este celular."); }
    }

    @Override // android.app.Activity''',
    r'''    void dictateSale() {
        try {
            Intent intent = new Intent("android.speech.action.RECOGNIZE_SPEECH");
            intent.putExtra("android.speech.extra.LANGUAGE_MODEL", "free_form");
            intent.putExtra("android.speech.extra.LANGUAGE", "es-AR");
            intent.putExtra("android.speech.extra.PROMPT", "Decí productos guardados y sus importes");
            startActivityForResult(intent, 744);
        } catch (Exception e) { toast("No hay dictado por voz disponible en este celular."); }
    }

    void dictatePrices() {
        try {
            Intent intent = new Intent("android.speech.action.RECOGNIZE_SPEECH");
            intent.putExtra("android.speech.extra.LANGUAGE_MODEL", "free_form");
            intent.putExtra("android.speech.extra.LANGUAGE", "es-AR");
            intent.putExtra("android.speech.extra.PROMPT", "Decí el nombre de cada producto y su nuevo precio");
            startActivityForResult(intent, 745);
        } catch (Exception e) { toast("No hay dictado por voz disponible en este celular."); }
    }

    @Override // android.app.Activity''',
    "Acción para dictar precios"
)

replace_once(
    "app/src/main/java/com/cajarapida/MainActivity.java",
    r'''        if (requestCode == 744) {
            if (resultCode == -1 && data != null) {
                ArrayList<String> heard = data.getStringArrayListExtra("android.speech.extra.RESULTS");
                if (heard != null && !heard.isEmpty()) this.rapido.addVoiceTranscript(heard.get(0));
            }
            return;
        }''',
    r'''        if (requestCode == 744) {
            if (resultCode == -1 && data != null) {
                ArrayList<String> heard = data.getStringArrayListExtra("android.speech.extra.RESULTS");
                if (heard != null && !heard.isEmpty()) this.rapido.addVoiceTranscript(heard.get(0));
            }
            return;
        }
        if (requestCode == 745) {
            if (resultCode == -1 && data != null) {
                ArrayList<String> heard = data.getStringArrayListExtra("android.speech.extra.RESULTS");
                if (heard != null && !heard.isEmpty()) this.precios.addPriceTranscript(heard.get(0));
            }
            return;
        }''',
    "Resultado del dictado de precios"
)

# 4) Mejoras del catálogo: dictar precios, revisar antes de guardar y llevar historial.
replace_once(
    "app/src/main/java/com/cajarapida/Precios.java",
    r'''        button(r, "📈 Subir %", Rapido.ORANGE, new Runnable() { public void run() { raise(); } });
        button(r, "🛒 Faltantes", Rapido.RED, new Runnable() { public void run() { missing(); } });
        EditText search = a.dialogStyleInput("🔍 Buscar precio…", false);''',
    r'''        button(r, "📈 Subir %", Rapido.ORANGE, new Runnable() { public void run() { raise(); } });
        button(r, "🛒 Faltantes", Rapido.RED, new Runnable() { public void run() { missing(); } });
        r = a.rapido.row();
        button(r, "🎙️ Dictar precios", Rapido.BLUE, new Runnable() { public void run() { a.dictatePrices(); } });
        button(r, "📜 Mov. stock", Rapido.NAVY, new Runnable() { public void run() { stockHistory(); } });
        EditText search = a.dialogStyleInput("🔍 Buscar precio…", false);''',
    "Botones de dictado de precios e historial"
)

# Marcar productos agotados sin depender del formato exacto de los saltos de línea.
replace_regex_once(
    "app/src/main/java/com/cajarapida/Precios.java",
    r'''(?m)^\s*String tags = [^\n]*;$''',
    r'''            String stockState = p.has("stock") ? (p.optDouble("stock") <= 0d ? "  ⚠️ AGOTADO" : (p.optBoolean("falta") ? "  🛒 STOCK BAJO" : "")) : "";
            String tags = (p.optBoolean("fav", true) ? "  ⭐" : "") + stockState + (expiring(p) ? "\\n⚠️ Vence " + p.optString("vence") : "") + (p.has("stock") ? "\\n📦 Stock: " + stockLabel(p) : "\\n📦 Sin control de stock");''',
    "Indicador de stock agotado"
)

# Inserta el registro de movimientos y la vista del historial antes de updateStock.
replace_once(
    "app/src/main/java/com/cajarapida/Precios.java",
    r'''    void updateStock(JSONObject p, double delta) {''',
    r'''    void recordStockMovement(JSONObject p, double delta, double stockAfter, String reason) {
        if (p == null || Math.abs(delta) < 0.000001d) return;
        try {
            JSONArray history = a.readArray("stock_movements");
            JSONObject item = new JSONObject();
            item.put("product", p.optString("name"));
            item.put("delta", delta);
            item.put("stock_after", stockAfter);
            item.put("unit", p.optString("stockUnit", "unidad"));
            item.put("reason", reason == null ? "Movimiento" : reason);
            item.put("date", a.now());
            history.put(item);
            if (history.length() > 500) {
                JSONArray recent = new JSONArray();
                for (int i = history.length() - 500; i < history.length(); i++) recent.put(history.opt(i));
                history = recent;
            }
            a.store("stock_movements", history);
        } catch (Exception ignored) { }
    }

    void stockHistory() {
        JSONArray history = a.readArray("stock_movements");
        if (history.length() == 0) {
            new android.app.AlertDialog.Builder(a).setTitle("Movimientos de stock")
                .setMessage("Todavía no hay entradas, salidas ni ventas con control de stock.")
                .setPositiveButton("Entendido", null).show();
            return;
        }
        StringBuilder text = new StringBuilder();
        int first = Math.max(0, history.length() - 40);
        for (int i = history.length() - 1; i >= first; i--) {
            JSONObject item = history.optJSONObject(i);
            if (item == null) continue;
            double delta = item.optDouble("delta");
            String unit = "kg".equals(item.optString("unit")) ? " kg" : " unid.";
            text.append(item.optString("date")).append(" · ").append(item.optString("product")).append("\\n");
            text.append(item.optString("reason")).append(": ")
                .append(delta > 0 ? "+" : "").append(number(delta)).append(unit)
                .append(" → quedan ").append(number(item.optDouble("stock_after"))).append(unit).append("\\n\\n");
        }
        TextView view = a.text(text.toString(), 13, false, Rapido.NAVY);
        view.setPadding(a.dp(12), a.dp(8), a.dp(12), a.dp(8));
        ScrollView scroll = new ScrollView(a);
        scroll.addView(view);
        new android.app.AlertDialog.Builder(a).setTitle("Últimos movimientos de stock")
            .setView(scroll).setPositiveButton("Cerrar", null).show();
    }

    void updateStock(JSONObject p, double delta) {''',
    "Historial local de movimientos de stock"
)

replace_once(
    "app/src/main/java/com/cajarapida/Precios.java",
    r'''            p.put("falta", next <= minimumStock(p));
            save(); fill();''',
    r'''            p.put("falta", next <= minimumStock(p));
            recordStockMovement(p, delta, next, delta >= 0d ? "Entrada manual" : "Salida manual");
            save(); fill();''',
    "Registrar entradas y salidas manuales"
)

# 5) Dictado de precios. Busca nombres guardados sin importar mayúsculas, acentos o guiones.
replace_once(
    "app/src/main/java/com/cajarapida/Precios.java",
    r'''    void bulk() {''',
    r'''    static class VoiceMatch {
        final JSONObject product;
        final int start;
        final int end;
        VoiceMatch(JSONObject product, int start, int end) {
            this.product = product; this.start = start; this.end = end;
        }
    }

    static class VoicePriceChange {
        final JSONObject product;
        final String name;
        final long price;
        final boolean fresh;
        VoicePriceChange(JSONObject product, String name, long price, boolean fresh) {
            this.product = product; this.name = name; this.price = price; this.fresh = fresh;
        }
    }

    void addPriceTranscript(final String transcript) {
        final String normalized = Rapido.normalizeVoice(transcript);
        final JSONArray catalog = items == null ? a.readArray("products") : items;
        items = catalog;
        final java.util.List<VoiceMatch> matches = new java.util.ArrayList<VoiceMatch>();
        for (int i = 0; i < catalog.length(); i++) {
            JSONObject p = catalog.optJSONObject(i);
            if (p == null) continue;
            String productName = Rapido.normalizeVoice(p.optString("name"));
            if (productName.isEmpty()) continue;
            int from = 0;
            int at;
            while ((at = normalized.indexOf(productName, from)) >= 0) {
                matches.add(new VoiceMatch(p, at, at + productName.length()));
                from = at + productName.length();
            }
        }
        java.util.Collections.sort(matches, new java.util.Comparator<VoiceMatch>() {
            public int compare(VoiceMatch x, VoiceMatch y) {
                if (x.start != y.start) return x.start - y.start;
                return y.end - x.end;
            }
        });
        final java.util.List<VoicePriceChange> changes = new java.util.ArrayList<VoicePriceChange>();
        int occupied = -1;
        java.util.List<VoiceMatch> clean = new java.util.ArrayList<VoiceMatch>();
        for (VoiceMatch match : matches) {
            if (match.start < occupied) continue;
            clean.add(match);
            occupied = match.end;
        }
        for (int i = 0; i < clean.size(); i++) {
            VoiceMatch match = clean.get(i);
            int end = i + 1 < clean.size() ? clean.get(i + 1).start : normalized.length();
            String tail = normalized.substring(Math.min(match.end, end), end);
            tail = tail.replaceFirst("(?i)\\s+y\\s+(?:un|una|uno|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez)\\s*$", "");
            long price = Rapido.spokenNumber(tail);
            if (price > 0) changes.add(new VoicePriceChange(match.product, match.product.optString("name"), price, false));
        }

        // Si el nombre todavía no está en Precios, admite el formato "Papas, tres mil cien".
        if (changes.isEmpty()) {
            String[] segments = transcript.split("(?i)\\s*(?:;|\\by\\b)\\s*");
            for (String segment : segments) {
                java.util.regex.Matcher pair = java.util.regex.Pattern.compile("(?i)^\\s*(.+?)\\s*[, :]\\s*(.+?)\\s*$").matcher(segment);
                if (!pair.matches()) continue;
                String name = pair.group(1).trim();
                long price = Rapido.spokenNumber(pair.group(2));
                if (name.isEmpty() || price <= 0) continue;
                JSONObject existing = null;
                for (int i = 0; i < catalog.length(); i++) {
                    JSONObject p = catalog.optJSONObject(i);
                    if (p != null && Rapido.normalizeVoice(p.optString("name")).equals(Rapido.normalizeVoice(name))) {
                        existing = p; break;
                    }
                }
                if (existing == null) {
                    try { existing = new JSONObject().put("name", name).put("price", price).put("fav", true); }
                    catch (JSONException ignored) { }
                    if (existing != null) changes.add(new VoicePriceChange(existing, name, price, true));
                } else changes.add(new VoicePriceChange(existing, name, price, false));
            }
        }

        if (changes.isEmpty()) {
            new android.app.AlertDialog.Builder(a).setTitle("No pude reconocer el precio")
                .setMessage("Probá diciendo: Coca-Cola, dos mil doscientos cincuenta.\nTambién podés decir: Papas, tres mil cien.")
                .setPositiveButton("Entendido", null).show();
            return;
        }
        final java.util.List<EditText> priceInputs = new java.util.ArrayList<EditText>();
        LinearLayout form = a.dialogForm();
        for (VoicePriceChange change : changes) {
            form.addView(a.text(change.name + (change.fresh ? " · PRODUCTO NUEVO" : " · " + a.money(change.product.optDouble("price"))), 13, true, Rapido.NAVY));
            EditText priceInput = a.dialogInput("Precio nuevo de " + change.name, true);
            priceInput.setText(String.valueOf(change.price));
            form.addView(priceInput);
            priceInputs.add(priceInput);
        }
        ScrollView scroll = new ScrollView(a);
        scroll.addView(form);
        new android.app.AlertDialog.Builder(a).setTitle("Revisá y corregí los precios")
            .setMessage("Podés cambiar cada importe antes de guardarlo.")
            .setView(scroll)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Guardar precios", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int which) {
                    try {
                        for (int i = 0; i < changes.size(); i++) {
                            VoicePriceChange change = changes.get(i);
                            long finalPrice = Math.round(a.value(priceInputs.get(i)));
                            if (finalPrice <= 0) { a.toast("El precio de " + change.name + " no es válido."); return; }
                            change.product.put("name", change.name).put("price", finalPrice);
                            if (change.fresh) change.product.put("fav", true).put("vendidos", 0);
                            boolean alreadyPresent = false;
                            for (int j = 0; j < items.length(); j++) {
                                if (items.optJSONObject(j) == change.product) { alreadyPresent = true; break; }
                            }
                            if (!alreadyPresent) items.put(change.product);
                        }
                        save();
                        a.showTab(1);
                        a.toast(changes.size() + " precio(s) guardado(s).");
                    } catch (Exception e) { a.toast("No se pudieron guardar los precios."); }
                }
            }).show();
    }

    void bulk() {''',
    "Método para dictar y guardar precios"
)

# 6) Asegurar la versión 9.2 sin depender del número exacto de la fuente comprimida.
import re
gradle = Path("app/build.gradle")
build = gradle.read_text(encoding="utf-8")
code_match = re.search(r"versionCode\\s+(\\d+)", build)
name_match = re.search(r"versionName\\s+['\\\"]([^'\\\"]+)['\\\"]", build)
if not code_match or not name_match:
    raise RuntimeError("No se encontraron versionCode y versionName en app/build.gradle")
current_code = int(code_match.group(1))
if current_code < 16:
    build = re.sub(r"versionCode\\s+\\d+", "versionCode 16", build, count=1)
build = re.sub(r"versionName\\s+['\\\"][^'\\\"]+['\\\"]", "versionName '9.2'", build, count=1)
gradle.write_text(build, encoding="utf-8")

print("Aplicadas mejoras: dictado de precios, interpretación de cantidades, historial de stock y versión 9.2.")
