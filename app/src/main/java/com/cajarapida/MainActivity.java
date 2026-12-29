package com.cajarapida;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.Color;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import android.text.InputType;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQ_EXPORT = 741;
    private android.content.SharedPreferences prefs;
    private LinearLayout root, historyBox, notesBox, clientsBox, expensesBox, handoffsBox, summaryBox, closuresBox;
    private EditText dueInput, cashInput, extraInput, transferInput, noteInput, clientNameInput, clientPhoneInput;
    private EditText expenseDescInput, expenseAmountInput, handoffAmountInput, handoffNoteInput;
    private EditText openingInput, actualCashInput, pinInput;
    private Spinner clientSpinner, expenseMethodSpinner, roundSpinner;
    private TextView saleResult;
    private JSONArray history, notes, clients, expenses, handoffs, closures;
    private String pendingExport = "";
    private String pendingMime = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("caja_rapida", MODE_PRIVATE);
        history = readArray("history");
        notes = readArray("notes");
        clients = readArray("clients");
        expenses = readArray("expenses");
        handoffs = readArray("handoffs");
        closures = readArray("closures");
        if (!prefs.getString("pin_hash", "").isEmpty()) askForPin();
        else buildScreen();
    }

    private void askForPin() {
        final EditText pin = new EditText(this);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setHint("PIN de la caja");
        pin.setPadding(28, 18, 28, 18);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Caja Rápida protegida")
            .setMessage("Ingresá tu PIN para entrar.").setView(pin)
            .setCancelable(false).setPositiveButton("Entrar", null).create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (hash(pin.getText().toString()).equals(prefs.getString("pin_hash", ""))) {
                dialog.dismiss(); buildScreen();
            } else {
                pin.setError("PIN incorrecto");
                pin.setText("");
            }
        }));
        dialog.show();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(22, 20, 22, 36);
        root.setBackgroundColor(Color.rgb(246, 248, 251));
        scroll.addView(root);
        setContentView(scroll);

        root.addView(text("CAJA RÁPIDA", 28, true));
        root.addView(text("Cobros, movimientos y anotaciones en un solo lugar", 14, false));

        section("NUEVO COBRO");
        dueInput = field("Importe que tenés que cobrar", true); root.addView(dueInput);
        cashInput = field("Efectivo entregado por el cliente", true); root.addView(cashInput);
        extraInput = field("Adicional solicitado / recibido", true); root.addView(extraInput);
        transferInput = field("Transferencia recibida (opcional)", true); root.addView(transferInput);
        clientSpinner = new Spinner(this); root.addView(clientSpinner); renderClientSpinner();
        roundSpinner = spinner(new String[]{"100", "500", "1.000", "2.000", "5.000"});
        root.addView(label("Redondear vuelto al próximo billete/importe:")); root.addView(roundSpinner);
        Button smart = button("CALCULAR ADICIONAL PARA VUELTO REDONDO"); root.addView(smart);
        smart.setOnClickListener(v -> suggestExtra());
        saleResult = text("Completá el importe y lo recibido.", 18, true);
        saleResult.setPadding(0, 12, 0, 12); root.addView(saleResult);
        Button calc = button("CALCULAR VUELTO"); root.addView(calc);
        calc.setOnClickListener(v -> calculateSale(false));
        Button save = button("GUARDAR COBRO"); root.addView(save);
        save.setOnClickListener(v -> calculateSale(true));

        section("HISTORIAL DE COBROS");
        historyBox = new LinearLayout(this); historyBox.setOrientation(1); root.addView(historyBox); renderHistory();

        section("CLIENTES");
        clientNameInput = field("Nombre del cliente", false); root.addView(clientNameInput);
        clientPhoneInput = field("Teléfono (opcional)", true); root.addView(clientPhoneInput);
        Button addClient = button("+ AGREGAR CLIENTE"); root.addView(addClient);
        addClient.setOnClickListener(v -> addClient());
        clientsBox = new LinearLayout(this); clientsBox.setOrientation(1); root.addView(clientsBox); renderClients();

        section("GASTOS Y MOVIMIENTOS");
        expenseDescInput = field("Descripción del gasto", false); root.addView(expenseDescInput);
        expenseAmountInput = field("Importe del gasto", true); root.addView(expenseAmountInput);
        expenseMethodSpinner = spinner(new String[]{"Efectivo", "Transferencia"}); root.addView(expenseMethodSpinner);
        Button addExpense = button("+ REGISTRAR GASTO"); root.addView(addExpense);
        addExpense.setOnClickListener(v -> addExpense());
        expensesBox = new LinearLayout(this); expensesBox.setOrientation(1); root.addView(expensesBox); renderExpenses();

        section("DINERO A ENTREGAR A LA KIOSQUERA");
        handoffAmountInput = field("Importe que entregás", true); root.addView(handoffAmountInput);
        handoffNoteInput = field("Detalle / motivo (opcional)", false); root.addView(handoffNoteInput);
        Button addHandoff = button("REGISTRAR ENTREGA"); root.addView(addHandoff);
        addHandoff.setOnClickListener(v -> addHandoff());
        handoffsBox = new LinearLayout(this); handoffsBox.setOrientation(1); root.addView(handoffsBox); renderHandoffs();

        section("ANOTAR FÁCIL");
        noteInput = field("Escribí una nota en una línea…", false); root.addView(noteInput);
        Button addNote = button("+ ANOTAR"); root.addView(addNote);
        addNote.setOnClickListener(v -> addNote());
        notesBox = new LinearLayout(this); notesBox.setOrientation(1); root.addView(notesBox); renderNotes();

        section("CAJA DEL DÍA Y CIERRE");
        openingInput = field("Efectivo inicial de la caja (opcional)", true);
        openingInput.setText(prefs.getString("opening_cash", "0")); root.addView(openingInput);
        Button saveOpening = button("GUARDAR EFECTIVO INICIAL"); root.addView(saveOpening);
        saveOpening.setOnClickListener(v -> {
            prefs.edit().putString("opening_cash", String.valueOf(number(openingInput))).apply();
            refreshSummary(); toast("Efectivo inicial guardado");
        });
        summaryBox = new LinearLayout(this); summaryBox.setOrientation(1); root.addView(summaryBox); refreshSummary();
        actualCashInput = field("Efectivo contado al cerrar", true); root.addView(actualCashInput);
        Button close = button("CERRAR CAJA DEL DÍA"); root.addView(close);
        close.setOnClickListener(v -> closeCash());
        closuresBox = new LinearLayout(this); closuresBox.setOrientation(1); root.addView(closuresBox); renderClosures();

        section("EXPORTAR INFORMES");
        Button csv = button("EXPORTAR TODO A CSV (EXCEL)"); root.addView(csv);
        csv.setOnClickListener(v -> exportCsv());
        Button pdf = button("EXPORTAR RESUMEN DEL DÍA A PDF"); root.addView(pdf);
        pdf.setOnClickListener(v -> exportPdf());

        section("SEGURIDAD");
        pinInput = field("PIN numérico de 4 a 8 dígitos", true); root.addView(pinInput);
        Button setPin = button("GUARDAR / CAMBIAR PIN"); root.addView(setPin);
        setPin.setOnClickListener(v -> setPin());
        Button removePin = button("QUITAR PIN"); root.addView(removePin);
        removePin.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle("Quitar protección").setMessage("La aplicación dejará de pedir PIN al abrir.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Quitar", (d, w) -> { prefs.edit().remove("pin_hash").apply(); pinInput.setText(""); toast("PIN quitado"); }).show());

        root.addView(text("Los datos se guardan en este celular y funcionan sin internet.", 13, false));
    }

    private TextView text(String s, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(Color.rgb(28, 38, 52));
        if (bold) t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, 7, 0, 7);
        return t;
    }
    private TextView label(String s) { return text(s, 13, false); }
    private void section(String s) {
        TextView t = text(s, 17, true);
        t.setPadding(0, 25, 0, 10);
        root.addView(t);
    }
    private EditText field(String hint, boolean numeric) {
        EditText e = new EditText(this);
        e.setSingleLine(true); e.setTextSize(16); e.setHint(hint);
        e.setPadding(16, 11, 16, 11); e.setBackgroundColor(Color.WHITE);
        if (numeric) e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = 9; e.setLayoutParams(p);
        return e;
    }
    private Button button(String s) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(14); b.setAllCaps(false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = 7; b.setLayoutParams(p);
        return b;
    }
    private Spinner spinner(String[] values) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, values);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        return s;
    }
    private double number(EditText e) {
        try { return Double.parseDouble(e.getText().toString().trim().replace(",", ".")); }
        catch (Exception ex) { return 0; }
    }
    private String money(double n) { return "$" + String.format(Locale.getDefault(), "%.2f", n); }
    private String now() { return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date()); }
    private String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private JSONArray readArray(String key) {
        try { return new JSONArray(prefs.getString(key, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }
    private void store(String key, JSONArray a) { prefs.edit().putString(key, a.toString()).apply(); }
    private JSONObject record(String date) throws Exception {
        JSONObject o = new JSONObject(); o.put("date", now()); o.put("day", today()); return o;
    }

    private void suggestExtra() {
        double due = number(dueInput), cash = number(cashInput), transfer = number(transferInput);
        if (due <= 0 || transfer > due) { toast("Revisá el importe y la transferencia"); return; }
        String selected = String.valueOf(roundSpinner.getSelectedItem()).replace(".", "");
        double step = Double.parseDouble(selected);
        double baseChange = cash - (due - transfer);
        double extra = baseChange < 0 ? -baseChange : Math.ceil((baseChange - 0.00001) / step) * step - baseChange;
        if (extra < 0) extra = 0;
        extraInput.setText(String.format(Locale.US, "%.2f", extra));
        saleResult.setText("Pedile " + money(extra) + " adicional. Así el vuelto queda en un múltiplo de " + money(step) + ".");
    }

    private void calculateSale(boolean save) {
        double due = number(dueInput), cash = number(cashInput), extra = number(extraInput), transfer = number(transferInput);
        if (due <= 0 || cash < 0 || extra < 0 || transfer < 0 || transfer > due) {
            saleResult.setText("Revisá los importes ingresados."); return;
        }
        double cashNeeded = due - transfer;
        double cashTotal = cash + extra;
        if (cashTotal + 0.0001 < cashNeeded) {
            saleResult.setText("FALTAN " + money(cashNeeded - cashTotal) + "\nEfectivo + transferencia: " + money(cashTotal + transfer));
            return;
        }
        double change = cashTotal - cashNeeded;
        double cashNet = cashTotal - change;
        saleResult.setText("VUELTO: " + money(change) + "\nEfectivo neto en caja: " + money(cashNet) + "\nTransferencia: " + money(transfer));
        if (!save) return;
        try {
            JSONObject o = record(now());
            o.put("due", due); o.put("cash", cash); o.put("extra", extra);
            o.put("transfer", transfer); o.put("change", change);
            o.put("cashNet", cashNet);
            String client = clientSpinner == null || clientSpinner.getSelectedItem() == null ? "" : String.valueOf(clientSpinner.getSelectedItem());
            o.put("client", client.equals("Sin cliente") ? "" : client);
            history.put(o); store("history", history);
            dueInput.setText(""); cashInput.setText(""); extraInput.setText(""); transferInput.setText("");
            renderHistory(); refreshSummary();
            saleResult.setText("Cobro guardado. Vuelto: " + money(change));
            toast("Cobro guardado");
        } catch (Exception e) { toast("No se pudo guardar el cobro"); }
    }

    private void renderHistory() {
        if (historyBox == null) return;
        historyBox.removeAllViews();
        if (history.length() == 0) { historyBox.addView(label("Todavía no hay cobros.")); return; }
        for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject o = history.optJSONObject(i); if (o == null) continue;
            final int index = i;
            String line = o.optString("date") + " · Cobro " + money(o.optDouble("due")) +
                " · Efectivo " + money(o.optDouble("cashNet")) +
                " · Transfer. " + money(o.optDouble("transfer")) +
                " · Vuelto " + money(o.optDouble("change"));
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
            TextView t = text(line, 13, false); row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            Button del = new Button(this); del.setText("Borrar"); del.setOnClickListener(v -> confirmDelete("¿Borrar este cobro del historial?", () -> {
                history = removeAt(history, index); store("history", history); renderHistory(); refreshSummary();
            }));
            row.addView(del); historyBox.addView(row);
        }
    }

    private void renderClientSpinner() {
        if (clientSpinner == null) return;
        ArrayList<String> names = new ArrayList<>(); names.add("Sin cliente");
        for (int i = 0; i < clients.length(); i++) {
            JSONObject c = clients.optJSONObject(i);
            if (c != null) names.add(c.optString("name"));
        }
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        clientSpinner.setAdapter(a);
    }
    private void addClient() {
        String name = clientNameInput.getText().toString().trim();
        if (name.isEmpty()) { clientNameInput.setError("Ingresá un nombre"); return; }
        try {
            JSONObject c = record(now()); c.put("name", name); c.put("phone", clientPhoneInput.getText().toString().trim());
            clients.put(c); store("clients", clients);
            clientNameInput.setText(""); clientPhoneInput.setText("");
            renderClients(); renderClientSpinner(); toast("Cliente agregado");
        } catch (Exception e) { toast("No se pudo agregar"); }
    }
    private void renderClients() {
        if (clientsBox == null) return;
        clientsBox.removeAllViews();
        if (clients.length() == 0) { clientsBox.addView(label("Todavía no hay clientes.")); return; }
        for (int i = 0; i < clients.length(); i++) {
            JSONObject c = clients.optJSONObject(i); if (c == null) continue;
            final int index = i;
            LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            TextView t = text(c.optString("name") + (c.optString("phone").isEmpty() ? "" : " · " + c.optString("phone")), 14, false);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            Button del = new Button(this); del.setText("Borrar");
            del.setOnClickListener(v -> confirmDelete("¿Borrar este cliente? Los cobros guardados no se modifican.", () -> {
                clients = removeAt(clients, index); store("clients", clients); renderClients(); renderClientSpinner();
            }));
            row.addView(del); clientsBox.addView(row);
        }
    }

    private void addExpense() {
        String desc = expenseDescInput.getText().toString().trim();
        double amount = number(expenseAmountInput);
        if (desc.isEmpty() || amount <= 0) { toast("Completá descripción e importe del gasto"); return; }
        try {
            JSONObject o = record(now()); o.put("desc", desc); o.put("amount", amount);
            o.put("method", String.valueOf(expenseMethodSpinner.getSelectedItem()));
            expenses.put(o); store("expenses", expenses);
            expenseDescInput.setText(""); expenseAmountInput.setText("");
            renderExpenses(); refreshSummary(); toast("Gasto registrado");
        } catch (Exception e) { toast("No se pudo guardar el gasto"); }
    }
    private void renderExpenses() {
        if (expensesBox == null) return;
        expensesBox.removeAllViews();
        if (expenses.length() == 0) { expensesBox.addView(label("Todavía no hay gastos registrados.")); return; }
        for (int i = expenses.length() - 1; i >= 0; i--) {
            JSONObject o = expenses.optJSONObject(i); if (o == null) continue;
            final int index = i;
            LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            TextView t = text(o.optString("date") + " · " + o.optString("desc") + " · " + money(o.optDouble("amount")) + " (" + o.optString("method") + ")", 13, false);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            Button del = new Button(this); del.setText("Borrar");
            del.setOnClickListener(v -> confirmDelete("¿Borrar este gasto?", () -> {
                expenses = removeAt(expenses, index); store("expenses", expenses); renderExpenses(); refreshSummary();
            }));
            row.addView(del); expensesBox.addView(row);
        }
    }

    private void addHandoff() {
        double amount = number(handoffAmountInput);
        if (amount <= 0) { toast("Ingresá un importe válido"); return; }
        try {
            JSONObject o = record(now()); o.put("amount", amount); o.put("note", handoffNoteInput.getText().toString().trim());
            handoffs.put(o); store("handoffs", handoffs);
            handoffAmountInput.setText(""); handoffNoteInput.setText("");
            renderHandoffs(); refreshSummary(); toast("Entrega registrada");
        } catch (Exception e) { toast("No se pudo registrar la entrega"); }
    }
    private void renderHandoffs() {
        if (handoffsBox == null) return;
        handoffsBox.removeAllViews();
        if (handoffs.length() == 0) { handoffsBox.addView(label("Todavía no hay entregas registradas.")); return; }
        for (int i = handoffs.length() - 1; i >= 0; i--) {
            JSONObject o = handoffs.optJSONObject(i); if (o == null) continue;
            final int index = i;
            LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            TextView t = text(o.optString("date") + " · " + money(o.optDouble("amount")) + " · " + o.optString("note"), 13, false);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            Button del = new Button(this); del.setText("Borrar");
            del.setOnClickListener(v -> confirmDelete("¿Anular esta entrega registrada?", () -> {
                handoffs = removeAt(handoffs, index); store("handoffs", handoffs); renderHandoffs(); refreshSummary();
            }));
            row.addView(del); handoffsBox.addView(row);
        }
    }

    private void addNote() {
        String s = noteInput.getText().toString().trim();
        if (s.isEmpty()) { noteInput.setError("Escribí una nota"); return; }
        try {
            JSONObject o = record(now()); o.put("text", s); o.put("done", false);
            notes.put(o); store("notes", notes); noteInput.setText(""); renderNotes(); toast("Nota guardada");
        } catch (Exception e) { toast("No se pudo guardar la nota"); }
    }
    private void renderNotes() {
        if (notesBox == null) return;
        notesBox.removeAllViews();
        if (notes.length() == 0) { notesBox.addView(label("No hay notas pendientes.")); return; }
        for (int i = 0; i < notes.length(); i++) {
            JSONObject o = notes.optJSONObject(i); if (o == null) continue;
            final int index = i;
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
            CheckBox cb = new CheckBox(this);
            cb.setText(o.optString("text") + "\n" + o.optString("date"));
            cb.setTextSize(14); cb.setChecked(o.optBoolean("done"));
            cb.setOnCheckedChangeListener((v, checked) -> {
                try { notes.optJSONObject(index).put("done", checked); store("notes", notes); } catch (Exception ignored) {}
            });
            row.addView(cb, new LinearLayout.LayoutParams(0, -2, 1));
            Button edit = new Button(this); edit.setText("Editar");
            edit.setOnClickListener(v -> editNote(index));
            row.addView(edit);
            Button del = new Button(this); del.setText("Borrar");
            del.setOnClickListener(v -> confirmDelete("¿Borrar esta nota?", () -> {
                notes = removeAt(notes, index); store("notes", notes); renderNotes();
            }));
            row.addView(del); notesBox.addView(row);
        }
    }
    private void editNote(int index) {
        JSONObject item = notes.optJSONObject(index); if (item == null) return;
        EditText input = new EditText(this); input.setText(item.optString("text"));
        new AlertDialog.Builder(this).setTitle("Editar nota").setView(input)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Guardar", (d, w) -> {
                String updated = input.getText().toString().trim();
                if (updated.isEmpty()) { toast("La nota no puede quedar vacía"); return; }
                try { item.put("text", updated); item.put("edited", now()); store("notes", notes); renderNotes(); }
                catch (Exception e) { toast("No se pudo editar"); }
            }).show();
    }

    private void refreshSummary() {
        if (summaryBox == null) return;
        summaryBox.removeAllViews();
        double cashGross = 0, cashChange = 0, cashNet = 0, transferSales = 0;
        double expenseCash = 0, expenseTransfer = 0, delivered = 0;
        String day = today();
        for (int i = 0; i < history.length(); i++) {
            JSONObject o = history.optJSONObject(i);
            if (o != null && day.equals(o.optString("day"))) {
                cashGross += o.optDouble("cash") + o.optDouble("extra");
                cashChange += o.optDouble("change");
                cashNet += o.optDouble("cashNet");
                transferSales += o.optDouble("transfer");
            }
        }
        for (int i = 0; i < expenses.length(); i++) {
            JSONObject o = expenses.optJSONObject(i);
            if (o != null && day.equals(o.optString("day"))) {
                if (o.optString("method").equals("Transferencia")) expenseTransfer += o.optDouble("amount");
                else expenseCash += o.optDouble("amount");
            }
        }
        for (int i = 0; i < handoffs.length(); i++) {
            JSONObject o = handoffs.optJSONObject(i);
            if (o != null && day.equals(o.optString("day"))) delivered += o.optDouble("amount");
        }
        double opening = 0;
        try { opening = Double.parseDouble(prefs.getString("opening_cash", "0")); } catch (Exception ignored) {}
        double expectedCash = opening + cashNet - expenseCash - delivered;
        double transferBalance = transferSales - expenseTransfer;
        summaryBox.addView(text("RESUMEN DE HOY (" + day + ")", 16, true));
        summaryBox.addView(text("Efectivo recibido: " + money(cashGross), 14, false));
        summaryBox.addView(text("Vuelto entregado: " + money(cashChange), 14, false));
        summaryBox.addView(text("Efectivo neto de cobros: " + money(cashNet), 14, false));
        summaryBox.addView(text("Transferencias recibidas: " + money(transferSales), 14, false));
        summaryBox.addView(text("Gastos en efectivo: " + money(expenseCash) + " · Gastos por transferencia: " + money(expenseTransfer), 14, false));
        summaryBox.addView(text("Dinero entregado a kiosquera: " + money(delivered), 14, false));
        summaryBox.addView(text("EFECTIVO ESPERADO EN CAJA: " + money(expectedCash), 18, true));
        summaryBox.addView(text("Saldo neto de transferencias: " + money(transferBalance), 14, true));
        summaryBox.setTag(expectedCash);
    }
    private void closeCash() {
        refreshSummary();
        double counted = number(actualCashInput);
        if (actualCashInput.getText().toString().trim().isEmpty()) {
            actualCashInput.setError("Ingresá cuánto efectivo contaste"); return;
        }
        double expected = summaryBox.getTag() instanceof Double ? (Double) summaryBox.getTag() : 0;
        try {
            JSONObject o = record(now()); o.put("expected", expected); o.put("counted", counted); o.put("difference", counted - expected);
            closures.put(o); store("closures", closures);
            actualCashInput.setText(""); renderClosures();
            toast("Cierre guardado. Diferencia: " + money(counted - expected));
        } catch (Exception e) { toast("No se pudo guardar el cierre"); }
    }
    private void renderClosures() {
        if (closuresBox == null) return;
        closuresBox.removeAllViews();
        if (closures.length() == 0) { closuresBox.addView(label("Todavía no hay cierres guardados.")); return; }
        for (int i = closures.length() - 1; i >= 0; i--) {
            JSONObject o = closures.optJSONObject(i); if (o == null) continue;
            closuresBox.addView(text(o.optString("date") + " · Esperado " + money(o.optDouble("expected")) +
                " · Contado " + money(o.optDouble("counted")) + " · Diferencia " + money(o.optDouble("difference")), 13, false));
        }
    }

    private void exportCsv() {
        StringBuilder b = new StringBuilder();
        b.append("Tipo;Fecha;Detalle;Importe;Efectivo;Transferencia;Vuelto;Estado\n");
        for (int i = 0; i < history.length(); i++) {
            JSONObject o = history.optJSONObject(i); if (o == null) continue;
            b.append("Cobro;").append(csv(o.optString("date"))).append(";").append(csv(o.optString("client"))).append(";")
                .append(o.optDouble("due")).append(";").append(o.optDouble("cashNet")).append(";")
                .append(o.optDouble("transfer")).append(";").append(o.optDouble("change")).append(";Guardado\n");
        }
        for (int i = 0; i < expenses.length(); i++) {
            JSONObject o = expenses.optJSONObject(i); if (o == null) continue;
            b.append("Gasto;").append(csv(o.optString("date"))).append(";").append(csv(o.optString("desc"))).append(";")
                .append(o.optDouble("amount")).append(";").append(o.optString("method")).append(";;;;\n");
        }
        for (int i = 0; i < handoffs.length(); i++) {
            JSONObject o = handoffs.optJSONObject(i); if (o == null) continue;
            b.append("Entrega;").append(csv(o.optString("date"))).append(";").append(csv(o.optString("note"))).append(";")
                .append(o.optDouble("amount")).append(";;;;;\n");
        }
        for (int i = 0; i < clients.length(); i++) {
            JSONObject o = clients.optJSONObject(i); if (o == null) continue;
            b.append("Cliente;;").append(csv(o.optString("name") + " " + o.optString("phone"))).append(";;;;;\n");
        }
        for (int i = 0; i < notes.length(); i++) {
            JSONObject o = notes.optJSONObject(i); if (o == null) continue;
            b.append("Nota;").append(csv(o.optString("date"))).append(";").append(csv(o.optString("text"))).append(";;;;;")
                .append(o.optBoolean("done") ? "Terminada" : "Pendiente").append("\n");
        }
        for (int i = 0; i < closures.length(); i++) {
            JSONObject o = closures.optJSONObject(i); if (o == null) continue;
            b.append("Cierre;").append(csv(o.optString("date"))).append(";Esperado/contado/diferencia;")
                .append(o.optDouble("expected")).append(";").append(o.optDouble("counted")).append(";;")
                .append(o.optDouble("difference")).append(";Cerrado\n");
        }
        beginExport("text/csv", "Caja-Rapida.csv", b.toString());
    }
    private String csv(String s) { return "\"" + s.replace("\"", "\"\"").replace("\n", " ") + "\""; }

    private void exportPdf() {
        refreshSummary();
        double expected = summaryBox.getTag() instanceof Double ? (Double) summaryBox.getTag() : 0;
        ArrayList<String> lines = new ArrayList<>();
        lines.add("CAJA RAPIDA - RESUMEN DIARIO");
        lines.add("Fecha: " + today());
        lines.add("");
        lines.add("Efectivo esperado en caja: " + money(expected));
        lines.add("Detalle de cobros:");
        for (int i = 0; i < history.length(); i++) {
            JSONObject o = history.optJSONObject(i);
            if (o != null && today().equals(o.optString("day")))
                lines.add(o.optString("date") + " Cobro " + money(o.optDouble("due")) + " Efectivo " + money(o.optDouble("cashNet")) + " Transf. " + money(o.optDouble("transfer")));
        }
        lines.add("Gastos:");
        for (int i = 0; i < expenses.length(); i++) {
            JSONObject o = expenses.optJSONObject(i);
            if (o != null && today().equals(o.optString("day"))) lines.add(o.optString("date") + " " + o.optString("desc") + " " + money(o.optDouble("amount")));
        }
        lines.add("Entregas a kiosquera:");
        for (int i = 0; i < handoffs.length(); i++) {
            JSONObject o = handoffs.optJSONObject(i);
            if (o != null && today().equals(o.optString("day"))) lines.add(o.optString("date") + " " + money(o.optDouble("amount")) + " " + o.optString("note"));
        }
        StringBuilder b = new StringBuilder(); for (String line : lines) b.append(line).append("\n");
        beginExport("application/pdf", "Caja-Rapida-Resumen.pdf", b.toString());
    }
    private void beginExport(String mime, String filename, String data) {
        pendingMime = mime; pendingExport = data;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(mime);
        intent.putExtra(Intent.EXTRA_TITLE, filename);
        startActivityForResult(intent, REQ_EXPORT);
    }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_EXPORT || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new Exception("No se pudo abrir el archivo");
            if ("application/pdf".equals(pendingMime)) out.write(makePdf(pendingExport));
            else out.write(("\uFEFF" + pendingExport).getBytes("UTF-8"));
            toast("Informe exportado");
        } catch (Exception e) { toast("No se pudo exportar el informe"); }
    }
    private byte[] makePdf(String source) throws Exception {
        PdfDocument doc = new PdfDocument();
        Paint paint = new Paint(); paint.setColor(Color.BLACK); paint.setTextSize(11);
        Paint bold = new Paint(paint); bold.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD)); bold.setTextSize(15);
        String[] lines = source.split("\n");
        int pageNo = 1, y = 48;
        PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(595, 842, pageNo).create());
        Canvas canvas = page.getCanvas();
        for (String line : lines) {
            if (y > 800) {
                doc.finishPage(page); pageNo++; page = doc.startPage(new PdfDocument.PageInfo.Builder(595, 842, pageNo).create());
                canvas = page.getCanvas(); y = 48;
            }
            canvas.drawText(line.length() > 90 ? line.substring(0, 90) : line, 35, y, y == 48 ? bold : paint);
            y += 19;
        }
        doc.finishPage(page);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        doc.writeTo(out); doc.close(); return out.toByteArray();
    }

    private void setPin() {
        String pin = pinInput.getText().toString().trim();
        if (!pin.matches("[0-9]{4,8}")) { pinInput.setError("Usá entre 4 y 8 números"); return; }
        prefs.edit().putString("pin_hash", hash(pin)).apply();
        pinInput.setText("");
        toast("PIN guardado. Se pedirá al abrir la app.");
    }
    private String hash(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (byte x : bytes) b.append(String.format(Locale.US, "%02x", x));
            return b.toString();
        } catch (Exception e) { return value; }
    }
    private JSONArray removeAt(JSONArray source, int index) {
        JSONArray result = new JSONArray();
        for (int i = 0; i < source.length(); i++) if (i != index) result.put(source.opt(i));
        return result;
    }
    private void confirmDelete(String message, Runnable action) {
        new AlertDialog.Builder(this).setMessage(message).setNegativeButton("Cancelar", null)
            .setPositiveButton("Borrar", (d, w) -> action.run()).show();
    }
}
