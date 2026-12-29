package com.cajarapida;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.WindowInsets;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int TAB_HOME = 0, TAB_ORDER = 1, TAB_CHARGE = 2, TAB_ACTIVITY = 3, TAB_CLIENTS = 4, TAB_MORE = 5;
    private static final int MODE_CASH = 0, MODE_TRANSFER = 1, MODE_MIXED = 2;
    private static final int REQ_EXPORT = 741;
    private static final int NAVY = Color.rgb(20, 34, 58);
    private static final int BLUE = Color.rgb(49, 91, 235);
    private static final int BG = Color.rgb(244, 247, 252);
    private static final int MUTED = Color.rgb(111, 124, 145);
    private static final int GREEN = Color.rgb(0, 143, 105);
    private static final int RED = Color.rgb(205, 67, 67);
    private static final int WHITE = Color.WHITE;

    private android.content.SharedPreferences prefs;
    private JSONArray history, notes, clients, expenses, handoffs, closures, orderDraft, frequentItems;
    private LinearLayout appRoot, page, navBar;
    private ScrollView pageScroll;
    private int currentTab = TAB_HOME;
    private int activityFilter = 0;
    private int paymentMode = MODE_CASH;
    private EditText dueInput, cashInput, transferInput, extraInput, targetChangeInput;
    private EditText activeAmountInput, orderNameInput, orderPriceInput, orderQtyInput, chargeNoteInput;
    private String pendingOrderTotal = "";
    private LinearLayout paymentFields;
    private TextView salePreview, clientPicker;
    private String selectedClient = "";
    private String pendingExport = "", pendingMime = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(WHITE);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        prefs = getSharedPreferences("caja_rapida", MODE_PRIVATE);
        history = readArray("history");
        notes = readArray("notes");
        clients = readArray("clients");
        expenses = readArray("expenses");
        handoffs = readArray("handoffs");
        closures = readArray("closures");
        orderDraft = readArray("orderDraft");
        frequentItems = readArray("frequentItems");
        if (!prefs.getString("pin_hash", "").isEmpty()) askForPin();
        else showTab(TAB_HOME);
    }

    private void askForPin() {
        EditText pin = new EditText(this);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setHint("PIN de la caja");
        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Caja Rápida protegida").setMessage("Ingresá tu PIN para entrar.")
            .setView(pin).setCancelable(false).setPositiveButton("Entrar", null).create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (hash(pin.getText().toString()).equals(prefs.getString("pin_hash", ""))) {
                dialog.dismiss(); showTab(TAB_HOME);
            } else { pin.setError("PIN incorrecto"); pin.setText(""); }
        }));
        dialog.show();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }

    private void showTab(int tab) {
        currentTab = tab;
        appRoot = new LinearLayout(this);
        appRoot.setOrientation(LinearLayout.VERTICAL);
        appRoot.setBackgroundColor(BG);
        appRoot.setOnApplyWindowInsetsListener((v, insets) -> {
            int topInset, bottomInset;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                topInset = bars.top;
                bottomInset = bars.bottom;
            } else {
                topInset = insets.getSystemWindowInsetTop();
                bottomInset = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(0, topInset, 0, bottomInset);
            return insets;
        });
        pageScroll = new ScrollView(this);
        pageScroll.setVerticalScrollBarEnabled(false);
        pageScroll.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(14), dp(10), dp(14), dp(12));
        pageScroll.addView(page);
        appRoot.addView(pageScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        navBar = buildNavigation();
        appRoot.addView(navBar, new LinearLayout.LayoutParams(-1, dp(59)));
        setContentView(appRoot);
        appRoot.requestApplyInsets();

        if (tab == TAB_HOME) buildHome();
        else if (tab == TAB_ORDER) buildOrder();
        else if (tab == TAB_CHARGE) buildCharge();
        else if (tab == TAB_ACTIVITY) buildActivity();
        else if (tab == TAB_CLIENTS) buildClients();
        else buildMore();
        updateNavigation();
        pageScroll.post(() -> pageScroll.scrollTo(0, 0));
    }

    private LinearLayout buildNavigation() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(dp(5), dp(5), dp(5), dp(5));
        bar.setBackgroundColor(WHITE);
        View line = new View(this);
        line.setBackgroundColor(Color.rgb(229, 234, 242));
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
        wrapper.addView(bar, new LinearLayout.LayoutParams(-1, dp(58)));
        String[] icons = {"⌂", "▤", "＋", "↔", "♙", "☰"};
        String[] names = {"Inicio", "Pedido", "Cobrar", "Mov.", "Clientes", "Más"};
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(2), dp(2), dp(2), dp(2));
            TextView icon = text(icons[i], 20, true, MUTED);
            icon.setGravity(Gravity.CENTER);
            TextView title = text(names[i], 9, true, MUTED);
            title.setGravity(Gravity.CENTER);
            item.addView(icon);
            item.addView(title);
            item.setTag(index);
            item.setOnClickListener(v -> showTab(index));
            bar.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
        }
        // The wrapper gives the navigation a subtle top separator.
        wrapper.setTag(bar);
        return wrapper;
    }

    private void updateNavigation() {
        if (navBar == null) return;
        LinearLayout bar = (LinearLayout) navBar.getTag();
        if (bar == null) return;
        for (int i = 0; i < bar.getChildCount(); i++) {
            LinearLayout item = (LinearLayout) bar.getChildAt(i);
            boolean selected = i == currentTab;
            item.setBackground(background(selected ? Color.rgb(235, 240, 255) : WHITE, 0, 15));
            TextView icon = (TextView) item.getChildAt(0);
            TextView title = (TextView) item.getChildAt(1);
            icon.setTextColor(selected ? BLUE : MUTED);
            title.setTextColor(selected ? BLUE : MUTED);
        }
    }

    // ---------- HOME ----------
    private void buildHome() {
        addTop("CAJA RÁPIDA", "Tu caja, clara y ordenada.");

        // Las tres tareas diarias quedan arriba para entrar con un solo toque.
        page.addView(text("EMPEZÁ POR ACÁ", 14, true, NAVY));
        LinearLayout primary = horizontal();
        primary.addView(actionTile("＋", "COBRAR", "Registrar un pago", GREEN, () -> showTab(TAB_CHARGE)),
            new LinearLayout.LayoutParams(0, dp(88), 1));
        primary.addView(actionTile("▤", "ARMAR PEDIDO", "Sumar productos", BLUE, () -> showTab(TAB_ORDER)),
            new LinearLayout.LayoutParams(0, dp(88), 1));
        page.addView(primary);

        LinearLayout secondary = horizontal();
        secondary.addView(actionTile("✎", "ANOTAR", "Tareas rápidas", Color.rgb(133, 83, 205), () -> showTab(TAB_MORE)),
            new LinearLayout.LayoutParams(0, dp(70), 1));
        secondary.addView(actionTile("♙", "CLIENTES", "Tu agenda", Color.rgb(220, 132, 36), () -> showTab(TAB_CLIENTS)),
            new LinearLayout.LayoutParams(0, dp(70), 1));
        page.addView(secondary);

        double[] s = todaySummary();
        LinearLayout hero = card(NAVY);
        hero.addView(text("EFECTIVO QUE DEBERÍA HABER", 11, true, Color.rgb(197, 210, 235)));
        hero.addView(text(money(s[8]), 30, true, WHITE));
        LinearLayout pair = horizontal();
        pair.addView(metricInside("VENTAS DE HOY", money(s[10]), Color.rgb(215, 227, 255)),
            new LinearLayout.LayoutParams(0, -2, 1));
        pair.addView(metricInside("TRANSFERENCIAS", money(s[9]), Color.rgb(215, 227, 255)),
            new LinearLayout.LayoutParams(0, -2, 1));
        hero.addView(pair);
        page.addView(hero);

        page.addView(text("RESUMEN DEL DÍA", 16, true, NAVY));
        LinearLayout stats = card(WHITE);
        addStat(stats, "Efectivo recibido", money(s[0]), BLUE);
        addStat(stats, "Vuelto entregado", money(s[1]), MUTED);
        addStat(stats, "Efectivo neto de cobros", money(s[2]), GREEN);
        addDivider(stats);
        addStat(stats, "Gastos en efectivo", money(s[4]), RED);
        addStat(stats, "Entregado a kiosquera", money(s[6]), RED);
        addDivider(stats);
        addStat(stats, "Saldo de transferencias", money(s[9]), BLUE);
        page.addView(stats);

        LinearLayout quick = card(WHITE);
        quick.addView(text("ACCESOS RÁPIDOS", 14, true, NAVY));
        addActionRow(quick, "＋", "Registrar un gasto", "Descontarlo de la caja", () -> { showTab(TAB_ACTIVITY); showExpenseDialog(); });
        addActionRow(quick, "⇢", "Registrar una entrega", "Dinero que entregás a la kiosquera", () -> { showTab(TAB_ACTIVITY); showHandoffDialog(); });
        addActionRow(quick, "▣", "Cerrar la caja", "Comparar efectivo esperado y contado", () -> showTab(TAB_MORE));
        page.addView(quick);

        page.addView(text("ÚLTIMOS COBROS", 16, true, NAVY));
        LinearLayout recent = card(WHITE);
        if (history.length() == 0) recent.addView(text("Todavía no hay cobros. Tocá COBRAR para registrar el primero.", 13, false, MUTED));
        else {
            int start = Math.max(0, history.length() - 4);
            for (int i = history.length() - 1; i >= start; i--) {
                JSONObject o = history.optJSONObject(i);
                if (o != null) addHistoryLine(recent, o, false);
            }
        }
        page.addView(recent);
    }

    private LinearLayout metricInside(String title, String value, int color) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(text(title, 10, true, color));
        box.addView(text(value, 18, true, WHITE));
        return box;
    }

    private LinearLayout actionTile(String icon, String title, String subtitle, int accent, Runnable action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(10), dp(7), dp(8), dp(7));
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setBackground(background(WHITE, Color.rgb(230, 235, 244), 18));
        tile.setElevation(dp(1));
        tile.addView(text(icon, 19, true, accent));
        tile.addView(text(title, 12, true, NAVY));
        tile.addView(text(subtitle, 10, false, MUTED));
        tile.setOnClickListener(v -> action.run());
        return tile;
    }

    // ---------- ORDER BUILDER ----------
    private void buildOrder() {
        addTop("Pedido del cliente", "Anotá lo que te pide y la cuenta se suma sola.");
        LinearLayout totalCard = card(NAVY);
        totalCard.addView(text("TOTAL DEL PEDIDO", 11, true, Color.rgb(197, 210, 235)));
        totalCard.addView(text(orderMoney(), 34, true, WHITE));
        totalCard.addView(text(orderDraft.length() + " productos en la cuenta", 11, false, Color.rgb(197, 210, 235)));
        page.addView(totalCard);

        LinearLayout addCard = card(WHITE);
        addCard.addView(text("AGREGAR LO QUE TE PIDE", 13, true, NAVY));
        orderNameInput = dialogStyleInput("Producto (ej. papas)", false);
        orderPriceInput = dialogStyleInput("Precio por kilo / unidad", true);
        orderQtyInput = dialogStyleInput("Cantidad (ej. 1 o 1,5)", false);
        orderQtyInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        orderQtyInput.setText("1");
        addCard.addView(orderNameInput);
        LinearLayout priceQty = horizontal();
        priceQty.addView(orderPriceInput, new LinearLayout.LayoutParams(0, dp(51), 2));
        priceQty.addView(orderQtyInput, new LinearLayout.LayoutParams(0, dp(51), 1));
        addCard.addView(priceQty);
        addButton(addCard, "＋  AGREGAR A LA CUENTA", true, () -> addOrderItem());
        page.addView(addCard);

        LinearLayout frequent = card(WHITE);
        frequent.addView(text("PRODUCTOS QUE USÁS SEGUIDO", 12, true, MUTED));
        LinearLayout chips = horizontal();
        int shown = Math.min(6, frequentItems.length());
        if (shown == 0) frequent.addView(text("Cuando agregues productos, aparecerán acá para cargarlos más rápido.", 11, false, MUTED));
        for (int i = 0; i < shown; i++) {
            JSONObject item = frequentItems.optJSONObject(i); if (item == null) continue;
            final String n = item.optString("name"); final double p = item.optDouble("price");
            TextView quick = chip(n, () -> {
                orderNameInput.setText(n); orderPriceInput.setText(String.valueOf((long)p)); orderQtyInput.setText("1");
            });
            chips.addView(quick);
        }
        frequent.addView(chips);
        page.addView(frequent);

        LinearLayout itemsCard = card(WHITE);
        itemsCard.addView(text("DETALLE DEL PEDIDO", 14, true, NAVY));
        if (orderDraft.length() == 0) itemsCard.addView(text("Todavía no agregaste productos.\nEscribí el primero arriba.", 13, false, MUTED));
        for (int i = 0; i < orderDraft.length(); i++) {
            JSONObject item = orderDraft.optJSONObject(i); if (item == null) continue;
            final int index = i;
            LinearLayout line = new LinearLayout(this); line.setOrientation(LinearLayout.VERTICAL);
            LinearLayout top = horizontal();
            LinearLayout desc = new LinearLayout(this); desc.setOrientation(LinearLayout.VERTICAL);
            desc.addView(text(item.optString("name"), 15, true, NAVY));
            desc.addView(text(quantityText(item.optDouble("qty")) + " × " + money(item.optDouble("price")) + " c/u", 11, false, MUTED));
            top.addView(desc, new LinearLayout.LayoutParams(0, -2, 1));
            top.addView(text(money(item.optDouble("qty") * item.optDouble("price")), 15, true, GREEN));
            line.addView(top);
            LinearLayout controls = horizontal();
            controls.addView(smallAction("−", () -> changeOrderQty(index, -1)), new LinearLayout.LayoutParams(dp(48), dp(37)));
            TextView qty = text("Cantidad: " + quantityText(item.optDouble("qty")), 12, true, NAVY);
            qty.setGravity(Gravity.CENTER); controls.addView(qty, new LinearLayout.LayoutParams(0, dp(37), 1));
            controls.addView(smallAction("+", () -> changeOrderQty(index, 1)), new LinearLayout.LayoutParams(dp(48), dp(37)));
            TextView remove = text("Quitar", 11, true, RED);
            remove.setGravity(Gravity.CENTER); remove.setPadding(dp(8), 0, dp(8), 0);
            remove.setOnClickListener(v -> removeOrderItem(index)); controls.addView(remove);
            line.addView(controls);
            top.setOnClickListener(v -> editOrderItem(index));
            itemsCard.addView(line); addDivider(itemsCard);
        }
        page.addView(itemsCard);

        LinearLayout footer = card(Color.rgb(235, 241, 255));
        footer.addView(text("TOTAL A COBRAR", 11, true, BLUE));
        footer.addView(text(orderMoney(), 29, true, NAVY));
        addButton(footer, "PASAR TOTAL A COBRAR", true, () -> sendOrderToCharge());
        addButton(footer, "VACIAR PEDIDO", false, () -> clearOrder());
        page.addView(footer);
        addButton(page, "VOLVER AL INICIO", false, () -> showTab(TAB_HOME));
    }

    private void addOrderItem() {
        String name = orderNameInput.getText().toString().trim();
        double price = value(orderPriceInput);
        double qty;
        try { qty = Double.parseDouble(orderQtyInput.getText().toString().trim().replace(",", ".")); }
        catch (Exception e) { qty = 0; }
        if (name.isEmpty() || price <= 0 || qty <= 0) { toast("Completá producto, precio y cantidad."); return; }
        try {
            JSONObject line = new JSONObject(); line.put("name", name); line.put("price", price); line.put("qty", qty);
            orderDraft.put(line); store("orderDraft", orderDraft); rememberFrequentItem(name, price);
            orderNameInput.setText(""); orderPriceInput.setText(""); orderQtyInput.setText("1");
            showTab(TAB_ORDER); toast(name + " agregado.");
        } catch (Exception e) { toast("No se pudo agregar el producto."); }
    }

    private void rememberFrequentItem(String name, double price) {
        JSONArray updated = new JSONArray();
        try { JSONObject latest = new JSONObject(); latest.put("name", name); latest.put("price", price); updated.put(latest); }
        catch (Exception ignored) {}
        for (int i = 0; i < frequentItems.length(); i++) {
            JSONObject old = frequentItems.optJSONObject(i); if (old == null) continue;
            if (!old.optString("name").equalsIgnoreCase(name)) updated.put(old);
        }
        JSONArray limited = new JSONArray();
        for (int i = 0; i < Math.min(8, updated.length()); i++) limited.put(updated.opt(i));
        frequentItems = limited; store("frequentItems", frequentItems);
    }

    private void editOrderItem(int index) {
        JSONObject item = orderDraft.optJSONObject(index);
        if (item == null) return;
        LinearLayout form = dialogForm();
        EditText name = dialogInput("Producto", false);
        EditText price = dialogInput("Precio por kilo / unidad", true);
        EditText qty = dialogInput("Cantidad (puede ser decimal)", false);
        qty.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        name.setText(item.optString("name"));
        price.setText(String.valueOf((long)item.optDouble("price")));
        qty.setText(quantityText(item.optDouble("qty")));
        form.addView(name); form.addView(price); form.addView(qty);
        new AlertDialog.Builder(this).setTitle("Editar producto").setView(form)
            .setNegativeButton("Cancelar", null).setPositiveButton("Guardar cambios", (d,w) -> {
                String n = name.getText().toString().trim();
                double p = value(price), q;
                try { q = Double.parseDouble(qty.getText().toString().trim().replace(",", ".")); }
                catch (Exception e) { q = 0; }
                if (n.isEmpty() || p <= 0 || q <= 0) { toast("Revisá nombre, precio y cantidad."); return; }
                try {
                    item.put("name", n); item.put("price", p); item.put("qty", q);
                    store("orderDraft", orderDraft); rememberFrequentItem(n, p); showTab(TAB_ORDER);
                } catch (Exception e) { toast("No se pudo actualizar."); }
            }).show();
    }

    private void changeOrderQty(int index, double delta) {
        JSONObject item = orderDraft.optJSONObject(index); if (item == null) return;
        double qty = item.optDouble("qty") + delta;
        if (qty <= 0) { removeOrderItem(index); return; }
        try { item.put("qty", qty); store("orderDraft", orderDraft); showTab(TAB_ORDER); }
        catch (Exception ignored) {}
    }

    private void removeOrderItem(int index) {
        orderDraft = removeAt(orderDraft, index); store("orderDraft", orderDraft); showTab(TAB_ORDER);
    }

    private void clearOrder() {
        if (orderDraft.length() == 0) return;
        new AlertDialog.Builder(this).setMessage("¿Vaciar todos los productos del pedido?")
            .setNegativeButton("Cancelar", null).setPositiveButton("Vaciar", (d,w) -> {
                orderDraft = new JSONArray(); store("orderDraft", orderDraft); showTab(TAB_ORDER);
            }).show();
    }

    private double orderTotal() {
        double total = 0;
        for (int i = 0; i < orderDraft.length(); i++) {
            JSONObject item = orderDraft.optJSONObject(i);
            if (item != null) total += item.optDouble("price") * item.optDouble("qty");
        }
        return total;
    }

    private String orderMoney() { return money(orderTotal()); }
    private String quantityText(double value) {
        return String.format(Locale.getDefault(), value == Math.rint(value) ? "%.0f" : "%.2f", value);
    }

    private void sendOrderToCharge() {
        if (orderDraft.length() == 0 || orderTotal() <= 0) { toast("Primero agregá productos al pedido."); return; }
        pendingOrderTotal = String.valueOf(Math.round(orderTotal()));
        showTab(TAB_CHARGE); toast("Total del pedido pasado al cobro.");
    }

    // ---------- CHARGE CALCULATOR ----------
    private void buildCharge() {
        addTop("Cobrar", "Importe, vuelto y guardado en un solo lugar.");

        LinearLayout amountCard = card(WHITE);
        amountCard.addView(text("1. ¿CUÁNTO TENÉS QUE COBRAR?", 12, true, MUTED));
        dueInput = amountField("Ej. 7.000");
        if (!pendingOrderTotal.isEmpty()) { dueInput.setText(pendingOrderTotal); pendingOrderTotal = ""; }
        amountCard.addView(dueInput);
        page.addView(amountCard);

        // Resultado y botón principal inmediatamente debajo del importe.
        LinearLayout smartCard = card(Color.rgb(235, 241, 255));
        smartCard.addView(text("VUELTO O FALTANTE", 12, true, BLUE));
        salePreview = text("Ingresá el importe y lo recibido para ver el resultado.", 18, true, NAVY);
        salePreview.setPadding(0, dp(5), 0, dp(7));
        smartCard.addView(salePreview);
        LinearLayout smartButtons = horizontal();
        smartButtons.addView(smallAction("Completar lo que falta", () -> completeShortage()),
            new LinearLayout.LayoutParams(0, dp(39), 1));
        smartButtons.addView(smallAction("Borrar", () -> clearCharge()),
            new LinearLayout.LayoutParams(0, dp(39), 1));
        smartCard.addView(smartButtons);
        addButton(smartCard, "GUARDAR COBRO", true, () -> saveSale());
        page.addView(smartCard);

        LinearLayout methodCard = card(WHITE);
        methodCard.addView(text("2. ¿CÓMO TE PAGAN?", 12, true, MUTED));
        LinearLayout modes = horizontal();
        modes.addView(modeChip("Efectivo", MODE_CASH), new LinearLayout.LayoutParams(0, dp(42), 1));
        modes.addView(modeChip("Transferencia", MODE_TRANSFER), new LinearLayout.LayoutParams(0, dp(42), 1));
        modes.addView(modeChip("Mixto", MODE_MIXED), new LinearLayout.LayoutParams(0, dp(42), 1));
        methodCard.addView(modes);
        paymentFields = new LinearLayout(this);
        paymentFields.setOrientation(LinearLayout.VERTICAL);
        paymentFields.setPadding(0, dp(5), 0, 0);
        methodCard.addView(paymentFields);
        cashInput = amountField("Efectivo que te entregan");
        transferInput = amountField("Transferencia recibida");
        extraInput = amountField("Adicional en efectivo (opcional)");
        renderPaymentFields();
        page.addView(methodCard);

        LinearLayout clientCard = card(WHITE);
        clientCard.addView(text("CLIENTE (OPCIONAL)", 11, true, MUTED));
        clientPicker = text("＋  Asociar cliente", 14, true, BLUE);
        clientPicker.setPadding(0, dp(7), 0, dp(3));
        clientPicker.setOnClickListener(v -> chooseClient());
        clientCard.addView(clientPicker);
        page.addView(clientCard);

        LinearLayout noteCard = card(WHITE);
        noteCard.addView(text("NOTA DEL COBRO (OPCIONAL)", 11, true, MUTED));
        chargeNoteInput = new EditText(this);
        chargeNoteInput.setSingleLine(false);
        chargeNoteInput.setMinLines(2);
        chargeNoteInput.setMaxLines(3);
        chargeNoteInput.setTextSize(14);
        chargeNoteInput.setTextColor(NAVY);
        chargeNoteInput.setHintTextColor(Color.rgb(160, 170, 186));
        chargeNoteInput.setHint("Ej. papas, pedido de la tarde, fiado...");
        chargeNoteInput.setGravity(Gravity.TOP | Gravity.START);
        chargeNoteInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        chargeNoteInput.setPadding(dp(12), dp(9), dp(12), dp(9));
        chargeNoteInput.setBackground(background(Color.rgb(247, 249, 252), Color.rgb(227, 233, 242), 12));
        noteCard.addView(chargeNoteInput, new LinearLayout.LayoutParams(-1, dp(68)));
        page.addView(noteCard);

        LinearLayout exactCard = card(WHITE);
        exactCard.addView(text("¿QUERÉS DEVOLVER UN VUELTO EXACTO?", 12, true, MUTED));
        exactCard.addView(text("Calculá cuánto adicional pedir para entregar el vuelto que necesitás.", 12, false, MUTED));
        targetChangeInput = amountField("Vuelto que querés entregar (ej. 5.000)");
        exactCard.addView(targetChangeInput);
        LinearLayout targets = horizontal();
        String[] presets = {"1.000", "2.000", "5.000", "10.000"};
        for (String p : presets) {
            TextView preset = chip(p, () -> { targetChangeInput.setText(p.replace(".", "")); calculateExtraForTarget(); });
            targets.addView(preset, new LinearLayout.LayoutParams(0, dp(34), 1));
        }
        exactCard.addView(targets);
        addButton(exactCard, "CALCULAR ADICIONAL", true, () -> calculateExtraForTarget());
        page.addView(exactCard);
        addButton(page, "VOLVER AL INICIO", false, () -> showTab(TAB_HOME));

        activeAmountInput = dueInput;
        dueInput.setBackground(background(Color.rgb(247, 249, 255), BLUE, 13));
        watchAmounts();
        updateSalePreview();
    }

    private TextView modeChip(String title, int mode) {
        TextView t = chip(title, () -> {
            paymentMode = mode;
            renderPaymentFields();
            updateSalePreview();
        });
        t.setTag(mode);
        t.setBackground(background(paymentMode == mode ? BLUE : Color.rgb(245, 247, 251),
            paymentMode == mode ? BLUE : Color.rgb(229, 234, 242), 12));
        t.setTextColor(paymentMode == mode ? WHITE : NAVY);
        return t;
    }

    private void renderPaymentFields() {
        if (paymentFields == null) return;
        paymentFields.removeAllViews();
        if (paymentMode != MODE_TRANSFER) {
            addFieldLabel(paymentFields, "EFECTIVO ENTREGADO");
            paymentFields.addView(cashInput);
            cashInput.setVisibility(View.VISIBLE);
        } else cashInput.setVisibility(View.GONE);
        if (paymentMode != MODE_CASH) {
            addFieldLabel(paymentFields, "TRANSFERENCIA RECIBIDA");
            paymentFields.addView(transferInput);
            transferInput.setVisibility(View.VISIBLE);
        } else transferInput.setVisibility(View.GONE);
        if (paymentMode != MODE_TRANSFER) {
            addFieldLabel(paymentFields, "ADICIONAL EN EFECTIVO (OPCIONAL)");
            paymentFields.addView(extraInput);
            extraInput.setVisibility(View.VISIBLE);
        } else extraInput.setVisibility(View.GONE);
        // Refresh mode buttons in place.
        if (paymentFields.getParent() != null) {
            View parent = (View) paymentFields.getParent();
            if (parent instanceof LinearLayout) {
                LinearLayout card = (LinearLayout) parent;
                if (card.getChildCount() > 1 && card.getChildAt(1) instanceof LinearLayout) {
                    LinearLayout row = (LinearLayout) card.getChildAt(1);
                    for (int i = 0; i < row.getChildCount(); i++) {
                        TextView t = (TextView) row.getChildAt(i);
                        int m = (Integer) t.getTag();
                        boolean selected = m == paymentMode;
                        t.setBackground(background(selected ? BLUE : Color.rgb(245, 247, 251),
                            selected ? BLUE : Color.rgb(229, 234, 242), 12));
                        t.setTextColor(selected ? WHITE : NAVY);
                    }
                }
            }
        }
    }

    private void addFieldLabel(LinearLayout parent, String label) {
        TextView t = text(label, 10, true, MUTED);
        t.setPadding(0, dp(6), 0, dp(2));
        parent.addView(t);
    }

    private EditText amountField(String hint) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(19);
        e.setTextColor(NAVY);
        e.setHintTextColor(Color.rgb(160, 170, 186));
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setPadding(dp(14), dp(11), dp(14), dp(11));
        e.setBackground(background(Color.rgb(247, 249, 252), Color.rgb(227, 233, 242), 13));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(54));
        p.bottomMargin = dp(7);
        e.setLayoutParams(p);
        e.setOnClickListener(v -> setActiveField(e));
        e.setOnFocusChangeListener((v, focused) -> { if (focused) setActiveField(e); });
        return e;
    }

    private void setActiveField(EditText e) {
        activeAmountInput = e;
        EditText[] all = {dueInput, cashInput, transferInput, extraInput, targetChangeInput};
        for (EditText item : all) {
            if (item != null) item.setBackground(background(Color.rgb(247, 249, 252),
                item == e ? BLUE : Color.rgb(227, 233, 242), 13));
        }
    }

    private void watchAmounts() {
        EditText[] all = {dueInput, cashInput, transferInput, extraInput};
        for (EditText e : all) {
            if (e == null || e.getTag() != null) continue;
            e.setTag("watched");
            e.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                public void onTextChanged(CharSequence s, int start, int before, int count) { updateSalePreview(); }
                public void afterTextChanged(Editable s) {}
            });
        }
    }

    private void addKeypad(LinearLayout parent) {
        String[][] keys = {{"1","2","3"},{"4","5","6"},{"7","8","9"},{"⌫","0","00"}};
        for (String[] rowKeys : keys) {
            LinearLayout row = horizontal();
            for (String key : rowKeys) {
                TextView b = text(key, 22, true, key.equals("⌫") ? RED : NAVY);
                b.setGravity(Gravity.CENTER);
                b.setBackground(background(Color.rgb(246, 248, 252), Color.rgb(231, 235, 243), 12));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(49), 1);
                p.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(b, p);
                b.setOnClickListener(v -> pressKey(key));
            }
            parent.addView(row);
        }
    }

    private void pressKey(String key) {
        if (activeAmountInput == null) activeAmountInput = dueInput;
        if (activeAmountInput == null) return;
        String current = activeAmountInput.getText().toString();
        if (key.equals("⌫")) {
            if (!current.isEmpty()) current = current.substring(0, current.length() - 1);
        } else if (key.equals("00")) {
            if (current.length() < 10) current += "00";
        } else if (current.length() < 10) current += key;
        activeAmountInput.setText(current);
        activeAmountInput.setSelection(current.length());
        activeAmountInput.requestFocus();
    }

    private void updateSalePreview() {
        if (salePreview == null || dueInput == null) return;
        double due = value(dueInput);
        double cash = paymentMode == MODE_TRANSFER ? 0 : value(cashInput);
        double transfer = paymentMode == MODE_CASH ? 0 : value(transferInput);
        double extra = paymentMode == MODE_TRANSFER ? 0 : value(extraInput);
        if (due <= 0) { salePreview.setText("Ingresá el importe que tenés que cobrar."); return; }
        if (transfer > due) { salePreview.setText("La transferencia supera el importe a cobrar."); salePreview.setTextColor(RED); return; }
        double cashNeeded = due - transfer;
        double receivedCash = cash + extra;
        double shortBy = cashNeeded - receivedCash;
        if (shortBy > 0.0001) {
            salePreview.setText("FALTAN " + money(shortBy) + "\nRecibido en total: " + money(cash + transfer + extra));
            salePreview.setTextColor(RED);
        } else {
            double change = receivedCash - cashNeeded;
            salePreview.setText("VUELTO PARA ENTREGAR\n" + money(change) +
                "\nEfectivo neto: " + money(cashNeeded) + "  ·  Transferencia: " + money(transfer));
            salePreview.setTextColor(GREEN);
        }
    }

    private void completeShortage() {
        double due = value(dueInput);
        if (due <= 0) { toast("Primero ingresá cuánto tenés que cobrar."); return; }
        if (paymentMode == MODE_TRANSFER) { paymentMode = MODE_MIXED; renderPaymentFields(); }
        double shortage = due - value(transferInput) - value(cashInput) - value(extraInput);
        if (shortage <= 0) { toast("No falta dinero. Ya podés guardar el cobro."); return; }
        extraInput.setText(String.valueOf((long)Math.ceil(shortage)));
        setActiveField(extraInput);
        updateSalePreview();
        toast("Pedile " + money(shortage) + " adicional.");
    }

    private void calculateExtraForTarget() {
        if (dueInput == null || targetChangeInput == null) return;
        double due = value(dueInput);
        double wanted = value(targetChangeInput);
        if (due <= 0 || targetChangeInput.getText().toString().trim().isEmpty()) {
            toast("Ingresá primero el importe y el vuelto que querés entregar."); return;
        }
        if (paymentMode == MODE_TRANSFER) { paymentMode = MODE_MIXED; renderPaymentFields(); }
        double transfer = paymentMode == MODE_CASH ? 0 : value(transferInput);
        double cash = paymentMode == MODE_TRANSFER ? 0 : value(cashInput);
        double baseChange = cash - (due - transfer);
        double extraNeeded = wanted - baseChange;
        if (extraNeeded < -0.0001) {
            toast("Con lo que te entregaron, el vuelto ya supera ese importe. Elegí un vuelto mayor.");
            return;
        }
        extraInput.setText(String.valueOf((long)Math.ceil(extraNeeded)));
        setActiveField(extraInput);
        updateSalePreview();
        toast("Pedile " + money(extraNeeded) + " adicional y devolvé " + money(wanted) + ".");
    }

    private void clearCharge() {
        if (dueInput != null) dueInput.setText("");
        if (cashInput != null) cashInput.setText("");
        if (transferInput != null) transferInput.setText("");
        if (extraInput != null) extraInput.setText("");
        if (targetChangeInput != null) targetChangeInput.setText("");
        if (chargeNoteInput != null) chargeNoteInput.setText("");
        selectedClient = "";
        if (clientPicker != null) clientPicker.setText("＋  Asociar cliente");
        setActiveField(dueInput);
        updateSalePreview();
    }

    private void saveSale() {
        double due = value(dueInput);
        double cash = paymentMode == MODE_TRANSFER ? 0 : value(cashInput);
        double transfer = paymentMode == MODE_CASH ? 0 : value(transferInput);
        double extra = paymentMode == MODE_TRANSFER ? 0 : value(extraInput);
        if (due <= 0) { toast("Ingresá un importe válido."); return; }
        if (transfer > due) { toast("La transferencia no puede superar el total."); return; }
        double cashNeeded = due - transfer;
        double change = cash + extra - cashNeeded;
        if (change < -0.0001) { toast("Todavía falta " + money(-change) + "."); return; }
        try {
            JSONObject o = newRecord();
            o.put("due", due); o.put("cash", cash); o.put("extra", extra);
            o.put("transfer", transfer); o.put("change", Math.max(0, change));
            o.put("cashNet", cashNeeded); o.put("client", selectedClient);
            if (chargeNoteInput != null) o.put("note", chargeNoteInput.getText().toString().trim());
            o.put("method", paymentMode == MODE_CASH ? "Efectivo" : paymentMode == MODE_TRANSFER ? "Transferencia" : "Mixto");
            if (orderDraft.length() > 0) o.put("items", orderDraft.toString());
            history.put(o); store("history", history);
            if (orderDraft.length() > 0) { orderDraft = new JSONArray(); store("orderDraft", orderDraft); }
            String receipt = "Cobro guardado\nTotal: " + money(due) + "\nVuelto: " + money(Math.max(0, change));
            clearCharge();
            new AlertDialog.Builder(this).setTitle("¡Cobro registrado!").setMessage(receipt)
                .setPositiveButton("Listo", (d,w) -> showTab(TAB_HOME)).setNeutralButton("Otro cobro", (d,w) -> showTab(TAB_CHARGE)).show();
        } catch (Exception e) { toast("No se pudo guardar el cobro."); }
    }

    private void chooseClient() {
        ArrayList<String> names = new ArrayList<>();
        names.add("Sin cliente");
        for (int i = 0; i < clients.length(); i++) {
            JSONObject c = clients.optJSONObject(i);
            if (c != null) names.add(c.optString("name"));
        }
        new AlertDialog.Builder(this).setTitle("Asociar cliente")
            .setItems(names.toArray(new String[0]), (d, which) -> {
                selectedClient = which == 0 ? "" : names.get(which);
                clientPicker.setText(selectedClient.isEmpty() ? "＋  Asociar cliente" : "♙  " + selectedClient);
            }).show();
    }

    // ---------- ACTIVITY / MOVEMENTS ----------
    private void buildActivity() {
        addTop("Actividad", "Todo lo que entra y sale de tu caja.");
        double[] s = todaySummary();
        LinearLayout summary = card(NAVY);
        summary.addView(text("MOVIMIENTOS DE HOY", 11, true, Color.rgb(195, 210, 236)));
        summary.addView(text("Efectivo esperado  " + money(s[8]), 22, true, WHITE));
        summary.addView(text("Transferencias netas  " + money(s[9]), 14, true, Color.rgb(195, 210, 236)));
        page.addView(summary);
        addSpace(page, 12);
        LinearLayout actions = horizontal();
        actions.addView(smallAction("＋  Nuevo gasto", () -> showExpenseDialog()), new LinearLayout.LayoutParams(0, dp(43), 1));
        actions.addView(smallAction("⇢  Nueva entrega", () -> showHandoffDialog()), new LinearLayout.LayoutParams(0, dp(43), 1));
        page.addView(actions);
        addSpace(page, 12);

        LinearLayout filters = horizontal();
        String[] names = {"Cobros", "Gastos", "Entregas", "Cierres"};
        for (int i = 0; i < names.length; i++) {
            final int f = i;
            TextView b = chip(names[i], () -> { activityFilter = f; showTab(TAB_ACTIVITY); });
            boolean active = activityFilter == i;
            b.setBackground(background(active ? BLUE : WHITE, active ? BLUE : Color.rgb(228, 233, 242), 12));
            b.setTextColor(active ? WHITE : NAVY);
            filters.addView(b, new LinearLayout.LayoutParams(0, dp(40), 1));
        }
        page.addView(filters);
        addSpace(page, 8);
        LinearLayout list = card(WHITE);
        if (activityFilter == 0) {
            list.addView(text("Historial de cobros", 15, true, NAVY));
            if (history.length() == 0) list.addView(text("Todavía no registraste cobros.", 13, false, MUTED));
            for (int i = history.length() - 1; i >= 0; i--) {
                JSONObject o = history.optJSONObject(i);
                if (o != null) addHistoryLine(list, o, true);
            }
        } else if (activityFilter == 1) {
            list.addView(text("Gastos registrados", 15, true, NAVY));
            if (expenses.length() == 0) list.addView(text("Todavía no registraste gastos.", 13, false, MUTED));
            for (int i = expenses.length() - 1; i >= 0; i--) {
                JSONObject o = expenses.optJSONObject(i);
                if (o != null) { final int index = i; addDeletableLine(list, o.optString("date") + "\n" + o.optString("desc") + " · " + money(o.optDouble("amount")) + " · " + o.optString("method"), () -> {
                    expenses = removeAt(expenses, index); store("expenses", expenses); showTab(TAB_ACTIVITY);
                }); }
            }
        } else if (activityFilter == 2) {
            list.addView(text("Entregas a kiosquera", 15, true, NAVY));
            if (handoffs.length() == 0) list.addView(text("Todavía no registraste entregas.", 13, false, MUTED));
            for (int i = handoffs.length() - 1; i >= 0; i--) {
                JSONObject o = handoffs.optJSONObject(i);
                if (o != null) { final int index = i; addDeletableLine(list, o.optString("date") + "\n" + money(o.optDouble("amount")) + " · " + o.optString("method", "Efectivo") + " · " + o.optString("note"), () -> {
                    handoffs = removeAt(handoffs, index); store("handoffs", handoffs); showTab(TAB_ACTIVITY);
                }); }
            }
        } else {
            list.addView(text("Cierres de caja", 15, true, NAVY));
            if (closures.length() == 0) list.addView(text("Todavía no hay cierres.", 13, false, MUTED));
            for (int i = closures.length() - 1; i >= 0; i--) {
                JSONObject o = closures.optJSONObject(i);
                if (o != null) list.addView(text(o.optString("date") + "\nEsperado: " + money(o.optDouble("expected")) +
                    " · Contado: " + money(o.optDouble("counted")) + " · Diferencia: " + money(o.optDouble("difference")), 13, false, NAVY));
            }
        }
        page.addView(list);
    }

    private void showExpenseDialog() {
        LinearLayout form = dialogForm();
        EditText desc = dialogInput("¿En qué gastaste?", false);
        EditText amount = dialogInput("Importe", true);
        Spinner method = dialogSpinner(new String[]{"Efectivo", "Transferencia"});
        form.addView(desc); form.addView(amount); form.addView(method);
        new AlertDialog.Builder(this).setTitle("Registrar gasto").setView(form)
            .setNegativeButton("Cancelar", null).setPositiveButton("Guardar gasto", (d,w) -> {
                String detail = desc.getText().toString().trim();
                double value = value(amount);
                if (detail.isEmpty() || value <= 0) { toast("Completá descripción e importe."); return; }
                try {
                    JSONObject o = newRecord(); o.put("desc", detail); o.put("amount", value);
                    o.put("method", String.valueOf(method.getSelectedItem()));
                    expenses.put(o); store("expenses", expenses); showTab(TAB_ACTIVITY);
                    toast("Gasto registrado.");
                } catch (Exception e) { toast("No se pudo guardar."); }
            }).show();
    }

    private void showHandoffDialog() {
        LinearLayout form = dialogForm();
        EditText amount = dialogInput("Importe que entregás", true);
        EditText note = dialogInput("Detalle o motivo (opcional)", false);
        Spinner method = dialogSpinner(new String[]{"Efectivo", "Transferencia"});
        form.addView(amount); form.addView(note); form.addView(method);
        new AlertDialog.Builder(this).setTitle("Registrar entrega").setView(form)
            .setNegativeButton("Cancelar", null).setPositiveButton("Guardar entrega", (d,w) -> {
                double value = value(amount);
                if (value <= 0) { toast("Ingresá un importe válido."); return; }
                try {
                    JSONObject o = newRecord(); o.put("amount", value); o.put("note", note.getText().toString().trim());
                    o.put("method", String.valueOf(method.getSelectedItem()));
                    handoffs.put(o); store("handoffs", handoffs); showTab(TAB_ACTIVITY);
                    toast("Entrega registrada.");
                } catch (Exception e) { toast("No se pudo guardar."); }
            }).show();
    }

    private void addHistoryLine(LinearLayout parent, JSONObject o, boolean deletable) {
        String line = o.optString("date") + "\n" + money(o.optDouble("due")) +
            "  ·  Efectivo " + money(o.optDouble("cashNet")) +
            "  ·  Transf. " + money(o.optDouble("transfer")) +
            "  ·  Vuelto " + money(o.optDouble("change"));
        if (!o.optString("client").isEmpty()) line += "\nCliente: " + o.optString("client");
        if (!o.optString("note").isEmpty()) line += "\nNota: " + o.optString("note");
        String storedItems = o.optString("items", "");
        if (!storedItems.isEmpty()) {
            try {
                JSONArray saleItems = new JSONArray(storedItems);
                StringBuilder detail = new StringBuilder("\nPedido: ");
                for (int i = 0; i < saleItems.length(); i++) {
                    JSONObject product = saleItems.optJSONObject(i);
                    if (product == null) continue;
                    if (detail.length() > 8) detail.append(", ");
                    detail.append(product.optString("name")).append(" × ").append(quantityText(product.optDouble("qty")));
                }
                line += detail.toString();
            } catch (Exception ignored) {}
        }
        if (deletable) addDeletableLine(parent, line, () -> {
            int index = historyIndex(o);
            if (index >= 0) { history = removeAt(history, index); store("history", history); showTab(TAB_ACTIVITY); }
        });
        else parent.addView(text(line, 13, false, NAVY));
        addDivider(parent);
    }

    private int historyIndex(JSONObject target) {
        for (int i = 0; i < history.length(); i++) if (history.opt(i) == target) return i;
        return -1;
    }

    private void addDeletableLine(LinearLayout parent, String content, Runnable delete) {
        LinearLayout row = horizontal();
        TextView t = text(content, 13, false, NAVY);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView del = text("Borrar", 11, true, RED);
        del.setGravity(Gravity.CENTER);
        del.setPadding(dp(8), dp(7), dp(8), dp(7));
        del.setBackground(background(Color.rgb(255, 242, 242), 0, 9));
        del.setOnClickListener(v -> new AlertDialog.Builder(this).setMessage("¿Querés borrar este movimiento?")
            .setNegativeButton("Cancelar", null).setPositiveButton("Borrar", (d,w) -> delete.run()).show());
        row.addView(del);
        parent.addView(row);
        addDivider(parent);
    }

    // ---------- CLIENTS ----------
    private void buildClients() {
        addTop("Clientes", "Una agenda simple para tus cobros.");
        addButton(page, "＋  AGREGAR CLIENTE", true, () -> showClientDialog());
        addSpace(page, 10);
        if (clients.length() == 0) {
            LinearLayout empty = card(WHITE);
            empty.addView(text("Todavía no hay clientes.", 16, true, NAVY));
            empty.addView(text("Agregá un nombre y, si querés, un teléfono. Después podés asociarlo al cobrar.", 13, false, MUTED));
            page.addView(empty);
            return;
        }
        for (int i = 0; i < clients.length(); i++) {
            JSONObject c = clients.optJSONObject(i);
            if (c == null) continue;
            final int index = i;
            LinearLayout box = card(WHITE);
            LinearLayout row = horizontal();
            LinearLayout details = new LinearLayout(this);
            details.setOrientation(LinearLayout.VERTICAL);
            details.addView(text(c.optString("name"), 16, true, NAVY));
            if (!c.optString("phone").isEmpty()) details.addView(text(c.optString("phone"), 12, false, MUTED));
            int count = 0; double total = 0;
            for (int j = 0; j < history.length(); j++) {
                JSONObject sale = history.optJSONObject(j);
                if (sale != null && c.optString("name").equals(sale.optString("client"))) {
                    count++; total += sale.optDouble("due");
                }
            }
            details.addView(text(count + " cobros · Total " + money(total), 11, false, GREEN));
            row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
            TextView del = text("Eliminar", 11, true, RED);
            del.setGravity(Gravity.CENTER);
            del.setPadding(dp(8), dp(6), dp(8), dp(6));
            del.setBackground(background(Color.rgb(255, 243, 243), 0, 9));
            del.setOnClickListener(v -> new AlertDialog.Builder(this).setMessage("¿Eliminar este cliente? Los cobros anteriores se conservan.")
                .setNegativeButton("Cancelar", null).setPositiveButton("Eliminar", (d,w) -> {
                    clients = removeAt(clients, index); store("clients", clients); showTab(TAB_CLIENTS);
                }).show());
            row.addView(del);
            box.addView(row);
            page.addView(box);
        }
    }

    private void showClientDialog() {
        LinearLayout form = dialogForm();
        EditText name = dialogInput("Nombre del cliente", false);
        EditText phone = dialogInput("Teléfono (opcional)", true);
        form.addView(name); form.addView(phone);
        new AlertDialog.Builder(this).setTitle("Nuevo cliente").setView(form)
            .setNegativeButton("Cancelar", null).setPositiveButton("Guardar", (d,w) -> {
                String n = name.getText().toString().trim();
                if (n.isEmpty()) { toast("Ingresá un nombre."); return; }
                try {
                    JSONObject c = newRecord(); c.put("name", n); c.put("phone", phone.getText().toString().trim());
                    clients.put(c); store("clients", clients); showTab(TAB_CLIENTS); toast("Cliente agregado.");
                } catch (Exception e) { toast("No se pudo guardar."); }
            }).show();
    }

    // ---------- MORE: NOTES, CASH CLOSE, EXPORT, PIN ----------
    private void buildMore() {
        addTop("Herramientas", "Notas, cierre, informes y seguridad.");
        LinearLayout notesCard = card(WHITE);
        notesCard.addView(text("ANOTAR FÁCIL", 14, true, NAVY));
        notesCard.addView(text("Una nota rápida, sin vueltas.", 12, false, MUTED));
        EditText note = dialogStyleInput("Escribí una nota…", false);
        notesCard.addView(note);
        addButton(notesCard, "＋  GUARDAR NOTA", true, () -> {
            String value = note.getText().toString().trim();
            if (value.isEmpty()) { note.setError("Escribí una nota"); return; }
            try {
                JSONObject o = newRecord(); o.put("text", value); o.put("done", false);
                notes.put(o); store("notes", notes); note.setText(""); showTab(TAB_MORE); toast("Nota guardada.");
            } catch (Exception e) { toast("No se pudo guardar."); }
        });
        if (notes.length() == 0) notesCard.addView(text("No tenés notas guardadas.", 12, false, MUTED));
        for (int i = 0; i < notes.length(); i++) {
            JSONObject o = notes.optJSONObject(i); if (o == null) continue;
            final int index = i;
            LinearLayout row = horizontal();
            CheckBox cb = new CheckBox(this);
            cb.setText(o.optString("text") + "\n" + o.optString("date"));
            cb.setTextColor(NAVY); cb.setTextSize(12); cb.setChecked(o.optBoolean("done"));
            cb.setOnCheckedChangeListener((v, checked) -> {
                try { notes.optJSONObject(index).put("done", checked); store("notes", notes); } catch (Exception ignored) {}
            });
            row.addView(cb, new LinearLayout.LayoutParams(0, -2, 1));
            TextView edit = text("Editar", 11, true, BLUE);
            edit.setPadding(dp(7), dp(8), dp(7), dp(8));
            edit.setOnClickListener(v -> editNote(index));
            row.addView(edit);
            TextView del = text("×", 18, true, RED);
            del.setPadding(dp(10), dp(5), dp(10), dp(5));
            del.setOnClickListener(v -> new AlertDialog.Builder(this).setMessage("¿Borrar esta nota?")
                .setNegativeButton("Cancelar", null).setPositiveButton("Borrar", (d,w) -> {
                    notes = removeAt(notes, index); store("notes", notes); showTab(TAB_MORE);
                }).show());
            row.addView(del);
            notesCard.addView(row);
            addDivider(notesCard);
        }
        page.addView(notesCard);

        addSpace(page, 10);
        LinearLayout clientsCard = card(WHITE);
        clientsCard.addView(text("AGENDA DE CLIENTES", 14, true, NAVY));
        clientsCard.addView(text(clients.length() + " clientes guardados", 12, false, MUTED));
        addButton(clientsCard, "ABRIR CLIENTES", false, () -> showTab(TAB_CLIENTS));
        page.addView(clientsCard);

        addSpace(page, 10);
        LinearLayout cashCard = card(WHITE);
        cashCard.addView(text("CIERRE DE CAJA", 14, true, NAVY));
        double[] s = todaySummary();
        cashCard.addView(text("Efectivo esperado: " + money(s[8]), 20, true, GREEN));
        cashCard.addView(text("Transferencias netas: " + money(s[9]), 13, false, MUTED));
        EditText opening = dialogStyleInput("Efectivo inicial del día", true);
        opening.setText(String.valueOf(openingCash()));
        cashCard.addView(opening);
        addButton(cashCard, "GUARDAR EFECTIVO INICIAL", false, () -> {
            prefs.edit().putString("opening_cash_day", today()).putString("opening_cash", String.valueOf(value(opening))).apply();
            toast("Efectivo inicial guardado."); showTab(TAB_MORE);
        });
        EditText counted = dialogStyleInput("Efectivo contado al final del día", true);
        cashCard.addView(counted);
        addButton(cashCard, "CERRAR CAJA DEL DÍA", true, () -> closeCash(counted));
        page.addView(cashCard);

        addSpace(page, 10);
        LinearLayout exportCard = card(WHITE);
        exportCard.addView(text("INFORMES Y EXPORTACIÓN", 14, true, NAVY));
        exportCard.addView(text("Guardá tus movimientos para abrirlos en Excel o compartir el cierre en PDF.", 12, false, MUTED));
        addButton(exportCard, "EXPORTAR TODO A EXCEL (CSV)", false, () -> exportCsv());
        addButton(exportCard, "EXPORTAR RESUMEN A PDF", false, () -> exportPdf());
        page.addView(exportCard);

        addSpace(page, 10);
        LinearLayout security = card(WHITE);
        security.addView(text("SEGURIDAD", 14, true, NAVY));
        security.addView(text(prefs.getString("pin_hash", "").isEmpty() ? "No tenés PIN configurado." : "La app está protegida con PIN.", 12, false, MUTED));
        EditText pin = dialogStyleInput("PIN numérico de 4 a 8 dígitos", true);
        security.addView(pin);
        addButton(security, "GUARDAR / CAMBIAR PIN", true, () -> {
            String value = pin.getText().toString().trim();
            if (!value.matches("[0-9]{4,8}")) { pin.setError("Usá entre 4 y 8 números."); return; }
            prefs.edit().putString("pin_hash", hash(value)).apply(); pin.setText("");
            toast("PIN configurado."); showTab(TAB_MORE);
        });
        addButton(security, "QUITAR PIN", false, () -> new AlertDialog.Builder(this)
            .setMessage("La aplicación dejará de pedir PIN al abrir.")
            .setNegativeButton("Cancelar", null).setPositiveButton("Quitar", (d,w) -> {
                prefs.edit().remove("pin_hash").apply(); showTab(TAB_MORE); toast("PIN quitado.");
            }).show());
        page.addView(security);

        addSpace(page, 10);
        page.addView(text("Tus datos se guardan en este celular y la aplicación funciona sin internet.", 11, false, MUTED));
    }

    private void editNote(int index) {
        JSONObject item = notes.optJSONObject(index);
        if (item == null) return;
        EditText input = dialogInput("Texto de la nota", false);
        input.setText(item.optString("text"));
        new AlertDialog.Builder(this).setTitle("Editar nota").setView(input)
            .setNegativeButton("Cancelar", null).setPositiveButton("Guardar", (d,w) -> {
                String value = input.getText().toString().trim();
                if (value.isEmpty()) { toast("La nota no puede quedar vacía."); return; }
                try { item.put("text", value); item.put("edited", now()); store("notes", notes); showTab(TAB_MORE); }
                catch (Exception e) { toast("No se pudo editar."); }
            }).show();
    }

    private void closeCash(EditText countedInput) {
        if (countedInput.getText().toString().trim().isEmpty()) {
            countedInput.setError("Ingresá cuánto efectivo contaste."); return;
        }
        double[] s = todaySummary();
        double counted = value(countedInput), expected = s[8];
        try {
            JSONObject o = newRecord(); o.put("expected", expected); o.put("counted", counted);
            o.put("difference", counted - expected);
            closures.put(o); store("closures", closures);
            new AlertDialog.Builder(this).setTitle("Cierre guardado")
                .setMessage("Esperado: " + money(expected) + "\nContado: " + money(counted) +
                    "\nDiferencia: " + money(counted - expected))
                .setPositiveButton("Listo", (d,w) -> showTab(TAB_HOME)).show();
        } catch (Exception e) { toast("No se pudo guardar el cierre."); }
    }

    // ---------- DAILY TOTALS ----------
    // [cashGross, change, cashNet, transferSales, cashExpenses, transferExpenses,
    //  cashHandoffs, transferHandoffs, expectedCash, transferBalance, totalSales]
    private double[] todaySummary() {
        double[] s = new double[11];
        String day = today();
        for (int i = 0; i < history.length(); i++) {
            JSONObject o = history.optJSONObject(i);
            if (o != null && day.equals(o.optString("day"))) {
                s[0] += o.optDouble("cash") + o.optDouble("extra");
                s[1] += o.optDouble("change");
                s[2] += o.optDouble("cashNet", o.optDouble("cash") + o.optDouble("extra") - o.optDouble("change"));
                s[3] += o.optDouble("transfer");
                s[10] += o.optDouble("due");
            }
        }
        for (int i = 0; i < expenses.length(); i++) {
            JSONObject o = expenses.optJSONObject(i);
            if (o != null && day.equals(o.optString("day"))) {
                if ("Transferencia".equals(o.optString("method"))) s[5] += o.optDouble("amount");
                else s[4] += o.optDouble("amount");
            }
        }
        for (int i = 0; i < handoffs.length(); i++) {
            JSONObject o = handoffs.optJSONObject(i);
            if (o != null && day.equals(o.optString("day"))) {
                if ("Transferencia".equals(o.optString("method"))) s[7] += o.optDouble("amount");
                else s[6] += o.optDouble("amount");
            }
        }
        s[8] = openingCash() + s[2] - s[4] - s[6];
        s[9] = s[3] - s[5] - s[7];
        return s;
    }

    private double openingCash() {
        if (!today().equals(prefs.getString("opening_cash_day", ""))) return 0;
        try { return Double.parseDouble(prefs.getString("opening_cash", "0")); }
        catch (Exception e) { return 0; }
    }

    private void addStat(LinearLayout parent, String title, String value, int color) {
        LinearLayout row = horizontal();
        row.setPadding(0, dp(7), 0, dp(7));
        row.addView(text(title, 13, false, MUTED), new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(text(value, 14, true, color));
        parent.addView(row);
    }

    // ---------- EXPORTS ----------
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
                .append(o.optDouble("amount")).append(";").append(csv(o.optString("method"))).append(";;;;\n");
        }
        for (int i = 0; i < handoffs.length(); i++) {
            JSONObject o = handoffs.optJSONObject(i); if (o == null) continue;
            b.append("Entrega;").append(csv(o.optString("date"))).append(";").append(csv(o.optString("note"))).append(";")
                .append(o.optDouble("amount")).append(";").append(csv(o.optString("method", "Efectivo"))).append(";;;;\n");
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
        double[] s = todaySummary();
        StringBuilder b = new StringBuilder();
        b.append("CAJA RAPIDA - RESUMEN DIARIO\nFecha: ").append(today()).append("\n\n");
        b.append("Ventas: ").append(money(s[10])).append("\n");
        b.append("Efectivo neto de cobros: ").append(money(s[2])).append("\n");
        b.append("Vuelto entregado: ").append(money(s[1])).append("\n");
        b.append("Transferencias: ").append(money(s[3])).append("\n");
        b.append("Gastos en efectivo: ").append(money(s[4])).append("\n");
        b.append("Gastos por transferencia: ").append(money(s[5])).append("\n");
        b.append("Entregas en efectivo: ").append(money(s[6])).append("\n");
        b.append("Entregas por transferencia: ").append(money(s[7])).append("\n");
        b.append("Efectivo esperado: ").append(money(s[8])).append("\n");
        b.append("Transferencias netas: ").append(money(s[9])).append("\n\nDETALLE DE COBROS\n");
        for (int i = 0; i < history.length(); i++) {
            JSONObject o = history.optJSONObject(i);
            if (o != null && today().equals(o.optString("day")))
                b.append(o.optString("date")).append("  ").append(money(o.optDouble("due")))
                    .append("  Efectivo ").append(money(o.optDouble("cashNet")))
                    .append("  Transf. ").append(money(o.optDouble("transfer"))).append("\n");
        }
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
        Uri uri = data.getData(); if (uri == null) return;
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new Exception("No se pudo abrir el archivo");
            if ("application/pdf".equals(pendingMime)) out.write(makePdf(pendingExport));
            else out.write(("\uFEFF" + pendingExport).getBytes("UTF-8"));
            toast("Informe exportado.");
        } catch (Exception e) { toast("No se pudo exportar el informe."); }
    }

    private byte[] makePdf(String source) throws Exception {
        android.graphics.pdf.PdfDocument doc = new android.graphics.pdf.PdfDocument();
        Paint paint = new Paint(); paint.setColor(Color.BLACK); paint.setTextSize(11);
        Paint bold = new Paint(paint); bold.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD)); bold.setTextSize(15);
        String[] lines = source.split("\n");
        int pageNo = 1, y = 48;
        android.graphics.pdf.PdfDocument.Page pagePdf =
            doc.startPage(new android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNo).create());
        Canvas canvas = pagePdf.getCanvas();
        for (String line : lines) {
            if (y > 800) {
                doc.finishPage(pagePdf); pageNo++;
                pagePdf = doc.startPage(new android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNo).create());
                canvas = pagePdf.getCanvas(); y = 48;
            }
            String shown = line.length() > 90 ? line.substring(0, 90) : line;
            canvas.drawText(shown, 35, y, y == 48 ? bold : paint);
            y += 19;
        }
        doc.finishPage(pagePdf);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        doc.writeTo(out); doc.close(); return out.toByteArray();
    }

    // ---------- GENERAL UI / DATA HELPERS ----------
    private void addTop(String title, String subtitle) {
        page.addView(text("CAJA RÁPIDA  ·  " + today(), 10, true, BLUE));
        page.addView(text(title, 23, true, NAVY));
        page.addView(text(subtitle, 12, false, MUTED));
        addSpace(page, 7);
    }

    private LinearLayout card(int color) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(10), dp(12), dp(10));
        box.setBackground(background(color, color == WHITE ? Color.rgb(231, 236, 244) : color, 16));
        box.setElevation(dp(1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(5);
        box.setLayoutParams(p);
        return box;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private TextView text(String value, int size, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(0, dp(3), 0, dp(3));
        return t;
    }

    private TextView chip(String value, Runnable action) {
        TextView t = text(value, 12, true, NAVY);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(8), dp(8), dp(8));
        t.setBackground(background(Color.rgb(245, 247, 251), Color.rgb(229, 234, 242), 12));
        t.setOnClickListener(v -> action.run());
        return t;
    }

    private TextView smallAction(String value, Runnable action) {
        TextView t = text(value, 12, true, BLUE);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(9), dp(8), dp(9));
        t.setBackground(background(Color.rgb(237, 242, 255), 0, 11));
        t.setOnClickListener(v -> action.run());
        return t;
    }

    private void addButton(LinearLayout parent, String value, boolean primary, Runnable action) {
        TextView b = text(value, 14, true, primary ? WHITE : NAVY);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(13), dp(13), dp(13), dp(13));
        b.setBackground(background(primary ? BLUE : Color.rgb(244, 247, 252),
            primary ? BLUE : Color.rgb(228, 234, 243), 13));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(6); p.bottomMargin = dp(4);
        parent.addView(b, p);
        b.setOnClickListener(v -> action.run());
    }

    private void addActionRow(LinearLayout parent, String icon, String title, String subtitle, Runnable action) {
        LinearLayout row = horizontal();
        TextView glyph = text(icon, 20, true, BLUE);
        glyph.setGravity(Gravity.CENTER);
        glyph.setBackground(background(Color.rgb(238, 243, 255), 0, 12));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(40), dp(40));
        gp.rightMargin = dp(10); row.addView(glyph, gp);
        LinearLayout words = new LinearLayout(this); words.setOrientation(LinearLayout.VERTICAL);
        words.addView(text(title, 13, true, NAVY)); words.addView(text(subtitle, 11, false, MUTED));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(text("›", 22, true, MUTED));
        row.setPadding(0, dp(9), 0, dp(9));
        row.setOnClickListener(v -> action.run());
        parent.addView(row); addDivider(parent);
    }

    private void addDivider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(Color.rgb(236, 239, 245));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(1));
        p.topMargin = dp(3); p.bottomMargin = dp(3);
        parent.addView(line, p);
    }

    private void addSpace(LinearLayout parent, int size) {
        View v = new View(this);
        parent.addView(v, new LinearLayout.LayoutParams(1, dp(size)));
    }

    private GradientDrawable background(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private LinearLayout dialogForm() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(3));
        return box;
    }

    private EditText dialogInput(String hint, boolean numeric) {
        EditText e = new EditText(this);
        e.setSingleLine(true); e.setTextSize(16); e.setHint(hint);
        e.setPadding(dp(13), dp(8), dp(13), dp(8));
        if (numeric) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        return e;
    }

    private EditText dialogStyleInput(String hint, boolean numeric) {
        EditText e = dialogInput(hint, numeric);
        e.setBackground(background(Color.rgb(247, 249, 252), Color.rgb(227, 233, 242), 12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(51));
        p.bottomMargin = dp(7); e.setLayoutParams(p);
        return e;
    }

    private Spinner dialogSpinner(String[] choices) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, choices);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        return s;
    }

    private JSONObject newRecord() throws Exception {
        JSONObject o = new JSONObject();
        o.put("date", now()); o.put("day", today());
        return o;
    }

    private JSONArray readArray(String key) {
        try { return new JSONArray(prefs.getString(key, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private void store(String key, JSONArray data) {
        prefs.edit().putString(key, data.toString()).apply();
    }

    private JSONArray removeAt(JSONArray source, int index) {
        JSONArray result = new JSONArray();
        for (int i = 0; i < source.length(); i++) if (i != index) result.put(source.opt(i));
        return result;
    }

    private double value(EditText e) {
        if (e == null) return 0;
        try {
            String raw = e.getText().toString().trim().replace("$", "").replace(" ", "");
            raw = raw.replace(".", "").replace(",", ".");
            return raw.isEmpty() ? 0 : Double.parseDouble(raw);
        } catch (Exception ex) { return 0; }
    }

    private String money(double amount) {
        NumberFormat f = NumberFormat.getIntegerInstance(new Locale("es", "AR"));
        f.setMaximumFractionDigits(0);
        return "$" + f.format(Math.round(amount));
    }

    private String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private String now() {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", new Locale("es", "AR")).format(new Date());
    }

    private String hash(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes("UTF-8"));
            StringBuilder b = new StringBuilder();
            for (byte x : bytes) b.append(String.format(Locale.US, "%02x", x));
            return b.toString();
        } catch (Exception e) { return value; }
    }

    private int dp(int value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void toast(String value) {
        Toast.makeText(this, value, Toast.LENGTH_SHORT).show();
    }
}
