package com.cajarapida;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Typeface;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.text.InputType;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private LinearLayout root, historyBox, notesBox;
    private EditText dueInput, cashInput, extraInput, noteInput;
    private TextView result;
    private android.content.SharedPreferences prefs;
    private JSONArray history, notes;

    public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("caja_rapida", MODE_PRIVATE);
        history = readArray("history"); notes = readArray("notes");
        ScrollView scroll = new ScrollView(this);
        root = new LinearLayout(this); root.setOrientation(1); root.setPadding(24,24,24,32);
        root.setBackgroundColor(Color.rgb(246,248,251)); scroll.addView(root); setContentView(scroll);
        TextView title = text("CAJA RÁPIDA", 27, true); root.addView(title);
        root.addView(text("Cobrá rápido y controlá tu caja", 14, false));
        section("NUEVO COBRO");
        dueInput = field("Importe que tenés que cobrar", true); root.addView(dueInput);
        cashInput = field("Efectivo recibido", true); root.addView(cashInput);
        extraInput = field("Adicional recibido (opcional)", true); root.addView(extraInput);
        result = text("Completá los importes para calcular.", 18, true); result.setPadding(0,18,0,18); root.addView(result);
        Button calc = button("CALCULAR VUELTO"); root.addView(calc);
        calc.setOnClickListener(v -> calculate(false));
        Button save = button("GUARDAR COBRO"); root.addView(save);
        save.setOnClickListener(v -> calculate(true));
        section("HISTORIAL DE COBROS");
        historyBox = new LinearLayout(this); historyBox.setOrientation(1); root.addView(historyBox); renderHistory();
        section("ANOTAR FÁCIL");
        noteInput = field("Escribí una nota…", false); root.addView(noteInput);
        Button addNote = button("+ ANOTAR"); root.addView(addNote);
        addNote.setOnClickListener(v -> addNote());
        notesBox = new LinearLayout(this); notesBox.setOrientation(1); root.addView(notesBox); renderNotes();
        section("CAJA DEL DÍA");
        root.addView(text("Los cobros quedan guardados en este celular. Efectivo y transferencias se pueden separar en próximas versiones.", 14, false));
    }

    private TextView text(String s, int size, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(Color.rgb(28,38,52));
        if (bold) t.setTypeface(null, Typeface.BOLD); t.setPadding(0,8,0,8); return t;
    }
    private void section(String s) { TextView t=text(s,16,true); t.setPadding(0,24,0,10); root.addView(t); }
    private EditText field(String hint, boolean number) {
        EditText e=new EditText(this); e.setSingleLine(true); e.setTextSize(16); e.setHint(hint);
        e.setPadding(16,12,16,12); e.setBackgroundColor(Color.WHITE);
        if(number) e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=10; e.setLayoutParams(p); return e;
    }
    private Button button(String s) {
        Button b=new Button(this); b.setText(s); b.setTextSize(15); b.setAllCaps(false);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=8; b.setLayoutParams(p); return b;
    }
    private double val(EditText e) {
        try { return Double.parseDouble(e.getText().toString().trim().replace(",", ".")); } catch(Exception ex) { return 0; }
    }
    private String money(double n) { return "$" + String.format(Locale.getDefault(),"%.2f",n); }
    private String now() { return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date()); }
    private void calculate(boolean save) {
        double due=val(dueInput), cash=val(cashInput), extra=val(extraInput), received=cash+extra;
        if(due<=0) { result.setText("Ingresá un importe válido para cobrar."); return; }
        if(received<due) { result.setText("FALTAN " + money(due-received) + "\nRecibido: "+money(received)); return; }
        double change=received-due;
        result.setText("VUELTO: "+money(change)+"\nTotal recibido: "+money(received));
        if(save) {
            try {
                JSONObject o=new JSONObject(); o.put("date",now()); o.put("due",due); o.put("cash",cash); o.put("extra",extra); o.put("change",change);
                history.put(o); store("history",history); renderHistory();
                dueInput.setText(""); cashInput.setText(""); extraInput.setText("");
                result.setText("Cobro guardado. Vuelto: "+money(change));
            } catch(Exception ignored) {}
        }
    }
    private JSONArray readArray(String key) {
        try { return new JSONArray(prefs.getString(key,"[]")); } catch(Exception e) { return new JSONArray(); }
    }
    private void store(String key, JSONArray a) { prefs.edit().putString(key,a.toString()).apply(); }
    private void renderHistory() {
        if(historyBox==null) return; historyBox.removeAllViews();
        if(history.length()==0) { historyBox.addView(text("Todavía no hay cobros.",14,false)); return; }
        for(int i=history.length()-1;i>=0;i--) {
            JSONObject o=history.optJSONObject(i); if(o==null) continue;
            historyBox.addView(text(o.optString("date")+" · Cobro "+money(o.optDouble("due"))+" · Vuelto "+money(o.optDouble("change")),14,false));
        }
    }
    private void addNote() {
        String s=noteInput.getText().toString().trim(); if(s.isEmpty()) { noteInput.setError("Escribí una nota"); return; }
        try { JSONObject o=new JSONObject(); o.put("text",s); o.put("date",now()); o.put("done",false); notes.put(o); store("notes",notes); noteInput.setText(""); renderNotes(); }
        catch(Exception ignored) {}
    }
    private void renderNotes() {
        if(notesBox==null) return; notesBox.removeAllViews();
        for(int i=0;i<notes.length();i++) {
            final int index=i; JSONObject o=notes.optJSONObject(i); if(o==null) continue;
            LinearLayout line=new LinearLayout(this); line.setOrientation(0); line.setGravity(Gravity.CENTER_VERTICAL);
            CheckBox cb=new CheckBox(this); cb.setText(o.optString("text")+"\n"+o.optString("date")); cb.setChecked(o.optBoolean("done"));
            cb.setOnCheckedChangeListener((v,checked)->{ try { notes.optJSONObject(index).put("done",checked); store("notes",notes); } catch(Exception ignored){} });
            line.addView(cb,new LinearLayout.LayoutParams(0,-2,1));
            Button del=new Button(this); del.setText("Borrar"); del.setOnClickListener(v->{ JSONArray n=new JSONArray(); for(int j=0;j<notes.length();j++) if(j!=index) n.put(notes.opt(j)); notes=n; store("notes",notes); renderNotes(); });
            line.addView(del); notesBox.addView(line);
        }
    }
}
