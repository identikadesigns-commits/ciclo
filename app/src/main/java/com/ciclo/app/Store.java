package com.ciclo.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Datos guardados solo en el teléfono (SharedPreferences privadas de la app). */
public class Store {

    public static class Period {
        public LocalDate start;
        public LocalDate end; // null = en curso

        Period(LocalDate start, LocalDate end) {
            this.start = start;
            this.end = end;
        }

        /** Último día que ocupa; si sigue en curso, hasta hoy. */
        LocalDate lastDay() {
            return end != null ? end : LocalDate.now();
        }
    }

    private final SharedPreferences prefs;

    public Store(Context c) {
        prefs = c.getSharedPreferences("ciclo", Context.MODE_PRIVATE);
    }

    public List<Period> periods() {
        List<Period> list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString("periods", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                LocalDate s = LocalDate.parse(o.getString("s"));
                LocalDate e = o.isNull("e") ? null : LocalDate.parse(o.getString("e"));
                list.add(new Period(s, e));
            }
        } catch (Exception ignored) {
        }
        list.sort((x, y) -> x.start.compareTo(y.start));
        return list;
    }

    private void save(List<Period> list) {
        JSONArray a = new JSONArray();
        try {
            for (Period p : list) {
                JSONObject o = new JSONObject();
                o.put("s", p.start.toString());
                o.put("e", p.end == null ? JSONObject.NULL : p.end.toString());
                a.put(o);
            }
        } catch (JSONException ignored) {
        }
        prefs.edit().putString("periods", a.toString()).putBoolean("dirty", true).apply();
    }

    private static Period last(List<Period> l) {
        return l.isEmpty() ? null : l.get(l.size() - 1);
    }

    public Period current() {
        Period p = last(periods());
        return p != null && p.end == null ? p : null;
    }

    /** Empieza un periodo. Falla si ya hay uno en curso o la fecha cae dentro del último. */
    public boolean startPeriod(LocalDate d) {
        List<Period> l = periods();
        Period p = last(l);
        if (p != null && (p.end == null || !d.isAfter(p.end))) return false;
        l.add(new Period(d, null));
        save(l);
        return true;
    }

    public boolean endPeriod(LocalDate d) {
        List<Period> l = periods();
        Period p = last(l);
        if (p == null || p.end != null) return false;
        p.end = d.isBefore(p.start) ? p.start : d;
        save(l);
        return true;
    }

    /** Añade un periodo ya terminado (para cargar historial). Falla si se solapa. */
    public boolean addPast(LocalDate s, LocalDate e) {
        if (e.isBefore(s)) return false;
        List<Period> l = periods();
        for (Period p : l) {
            if (!(e.isBefore(p.start) || s.isAfter(p.lastDay()))) return false;
        }
        l.add(new Period(s, e));
        save(l);
        return true;
    }

    public void delete(LocalDate start) {
        List<Period> l = periods();
        l.removeIf(p -> p.start.equals(start));
        save(l);
    }

    /** ¿Hubo un toque hoy que se pueda deshacer? */
    public boolean canUndoToday() {
        Period p = last(periods());
        LocalDate t = LocalDate.now();
        return p != null && (t.equals(p.end) || (p.end == null && t.equals(p.start)));
    }

    public void undoToday() {
        List<Period> l = periods();
        Period p = last(l);
        LocalDate t = LocalDate.now();
        if (p == null) return;
        if (t.equals(p.end)) p.end = null;
        else if (p.end == null && t.equals(p.start)) l.remove(p);
        save(l);
    }

    // ---- Registro diario: {"f": flujo, "sy": [síntomas], "m": ánimo} ----

    public JSONObject allLogs() {
        try {
            return new JSONObject(prefs.getString("logs", "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    public JSONObject log(LocalDate d) {
        JSONObject o = allLogs().optJSONObject(d.toString());
        return o == null ? new JSONObject() : o;
    }

    public void saveLog(LocalDate d, JSONObject o) {
        JSONObject all = allLogs();
        try {
            if (o.length() == 0) all.remove(d.toString());
            else all.put(d.toString(), o);
        } catch (JSONException ignored) {
        }
        prefs.edit().putString("logs", all.toString()).putBoolean("dirty", true).apply();
    }

    // ---- Preferencias de diseño
    public int theme() {
        return prefs.getInt("theme", 0);
    }

    public void setTheme(int i) {
        prefs.edit().putInt("theme", i).putBoolean("dirty", true).apply();
    }

    public String name() {
        return prefs.getString("name", "");
    }

    public void setName(String n) {
        prefs.edit().putString("name", n == null ? "" : n.trim()).putBoolean("dirty", true).apply();
    }

    // ---- Sincronización con la cuenta
    public boolean dirty() {
        return prefs.getBoolean("dirty", false);
    }

    public void markDirty() {
        prefs.edit().putBoolean("dirty", true).apply();
    }

    public long syncedAt() {
        return prefs.getLong("syncedAt", 0);
    }

    public void setSynced(long t) {
        prefs.edit().putLong("syncedAt", t).putBoolean("dirty", false).apply();
    }

    public JSONObject exportAll() throws JSONException {
        return new JSONObject()
                .put("v", 1)
                .put("periods", new JSONArray(prefs.getString("periods", "[]")))
                .put("logs", allLogs())
                .put("theme", theme())
                .put("name", name());
    }

    public void importAll(JSONObject o) {
        prefs.edit()
                .putString("periods", o.optJSONArray("periods") == null ? "[]" : o.optJSONArray("periods").toString())
                .putString("logs", o.optJSONObject("logs") == null ? "{}" : o.optJSONObject("logs").toString())
                .putInt("theme", o.optInt("theme", 0))
                .putString("name", o.optString("name", ""))
                .apply();
    }

    /** Borra los datos personales de este teléfono (al cerrar sesión o borrar la cuenta). */
    public void clearPersonalData() {
        prefs.edit().remove("periods").remove("logs").remove("theme").remove("name")
                .remove("dirty").remove("syncedAt").apply();
    }
}
