package com.ciclo.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import java.time.LocalDate;

public class CycleWidget extends AppWidgetProvider {

    static final String ACTION_TOGGLE = "com.ciclo.app.TOGGLE";
    static final String ACTION_TICK = "com.ciclo.app.TICK";

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) update(c, m, id);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        super.onReceive(c, intent);
        if (ACTION_TOGGLE.equals(intent.getAction())) {
            Store s = new Store(c);
            if (s.current() != null) s.endPeriod(LocalDate.now());
            else s.startPeriod(LocalDate.now());
            refreshAll(c);
            Account.syncLater(c);
        } else if (ACTION_TICK.equals(intent.getAction())) {
            refreshAll(c);
        }
    }

    @Override
    public void onDisabled(Context c) {
        c.getSystemService(android.app.AlarmManager.class).cancel(tickIntent(c));
    }

    private static PendingIntent tickIntent(Context c) {
        Intent i = new Intent(c, CycleWidget.class).setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(c, 2, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Despierta el widget cuando cambia la rutina (p. ej. a las 22:00 se pone el gorro). Sin alarmas exactas. */
    static void scheduleTick(Context c) {
        android.app.AlarmManager am = c.getSystemService(android.app.AlarmManager.class);
        if (am == null) return;
        am.setWindow(android.app.AlarmManager.RTC, Routine.nextChangeMillis(), 5 * 60 * 1000L, tickIntent(c));
    }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, CycleWidget.class));
        for (int id : ids) update(c, m, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle opts) {
        update(c, m, id);
    }

    // Colores del anillo por tema (mismo orden que Themes.ALL): pista, regla, fértil, tinta, fondo.
    // Contraste gráfico medido ≥3:1 de regla y fértil contra la pista en los cuatro.
    private static final int[][] RING = {
            {0xFF44364A, 0xFFE58A9A, 0xFF3DB89F, 0xFFF6EDEE, 0xFF2A1F2B},
            {0xFFFFC9D6, 0xFFE02762, 0xFF278474, 0xFF7A2440, 0xFFFFE3EA},
            {0xFF423D7A, 0xFFB9A7FF, 0xFF3DB89F, 0xFFF4F0FF, 0xFF2B2756},
            {0xFFF6DDBD, 0xFFAE621B, 0xFF278474, 0xFF5B3A29, 0xFFFFF4E4},
    };

    // Textos de día por tema (como en tools/gen.py): título, subtítulo.
    private static final int[][] TXT = {
            {0xFFF6EDEE, 0xFFCDB9BE}, {0xFF7A2440, 0xFF9E5168}, {0xFFF4F0FF, 0xFFBDB4EC}, {0xFF5B3A29, 0xFF8A6954},
    };
    // De noche (22–7 h): cielo con estrellas, pista del anillo azul noche, textos claros.
    private static final int NIGHT_TRACK = 0xFF3A3570, NIGHT_BG = 0xFF1E1A45, NIGHT_INK = 0xFFF4F0FF,
            NIGHT_SUB = 0xFFC9C2F0;

    static void update(Context c, AppWidgetManager m, int id) {
        Store store = new Store(c);
        int ti = Math.max(0, Math.min(Themes.ALL.length - 1, store.theme()));
        Themes.Theme t = Themes.get(ti);
        LocalDate today = LocalDate.now();
        Cycles cy = new Cycles(store.periods(), today);
        Fertility fx = new Fertility(cy, java.util.Collections.emptyList(), java.util.Collections.emptyList(), today);
        Summary sm = new Summary(cy);
        RemoteViews v = new RemoteViews(c.getPackageName(), t.widgetLayout);
        Routine rt = Routine.now();
        boolean night = rt == Routine.SLEEP;
        String key = t.mascot != null ? t.mascot : "std";
        android.content.res.Resources res = c.getResources();
        String pkg = c.getPackageName();
        // Todo se fija explícitamente (día y noche): el lanzador reaplica sobre las vistas que ya existen.
        v.setInt(R.id.root, "setBackgroundResource", night ? R.drawable.wbg_night
                : res.getIdentifier("wbg_" + key, "drawable", pkg));
        v.setInt(R.id.bubble, "setBackgroundResource", night ? R.drawable.wbubble_night
                : res.getIdentifier("wbubble_" + key, "drawable", pkg));
        v.setTextColor(R.id.title, night ? NIGHT_INK : TXT[ti][0]);
        v.setTextColor(R.id.sub, night ? NIGHT_SUB : TXT[ti][1]);
        v.setTextColor(R.id.bubble, night ? NIGHT_INK : TXT[ti][0]);

        v.setTextViewText(R.id.title, sm.num);
        // El subtítulo siempre explica el número grande; la fertilidad se añade detrás, nunca lo sustituye.
        String sub = sm.what;
        if (fx.hasEstimate() && (Fertility.FERTIL.equals(fx.phase) || Fertility.OVULACION.equals(fx.phase))) {
            sub += fx.lowConfidence() ? " · quizá fértil" : " · fértil";
        }
        v.setTextViewText(R.id.sub, sub);

        // Bocadillo de la mascota: cambia cada hora, según lo que esté haciendo y la etapa del ciclo.
        long seed = today.toEpochDay() * 24 + java.time.LocalTime.now().getHour();
        String phrase = Quips.pick(t, fx.phase, rt, seed);
        String name = store.name();
        if (!name.isEmpty() && name.length() + phrase.length() <= 30) {
            phrase = name + ", " + Character.toLowerCase(phrase.charAt(0)) + phrase.substring(1);
        }
        v.setTextViewText(R.id.bubble, phrase);
        android.os.Bundle opts = m.getAppWidgetOptions(id);
        int minH = opts == null ? 0 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
        v.setViewVisibility(R.id.bubble, minH > 0 && minH < 130 ? android.view.View.GONE : android.view.View.VISIBLE);

        // El anillo (y la mascota dentro) crece con el alto real del widget: la mascota es la protagonista.
        int ringDp = 96;
        if (android.os.Build.VERSION.SDK_INT >= 31 && minH > 0) {
            ringDp = Math.max(84, Math.min(128, minH - 24));
            int u = android.util.TypedValue.COMPLEX_UNIT_DIP;
            v.setViewLayoutWidth(R.id.ringbox, ringDp, u);
            v.setViewLayoutHeight(R.id.ringbox, ringDp, u);
            if (t.mascot != null) {
                v.setViewLayoutWidth(R.id.flip, ringDp * 0.72f, u);
                v.setViewLayoutHeight(R.id.flip, ringDp * 0.72f, u);
            }
        }
        // Anillo: bitmap pequeño (cabe de sobra en el límite de RemoteViews).
        int px = Math.round(ringDp * c.getResources().getDisplayMetrics().density);
        px = Math.min(px, 320);
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.ARGB_8888);
        int[] col = RING[ti];
        if (night) RingArt.draw(new android.graphics.Canvas(bmp), px, cy, fx, NIGHT_TRACK, col[1], col[2], NIGHT_INK, NIGHT_BG);
        else RingArt.draw(new android.graphics.Canvas(bmp), px, cy, fx, col[0], col[1], col[2], col[3], col[4]);
        v.setImageViewBitmap(R.id.ring, bmp);

        // Centro del anillo: la mascota (dos fotogramas que el ViewFlipper alterna) o el día del ciclo.
        if (t.mascot != null) {
            // Dos fotogramas de la rutina (gorro y zzz, taza, pesas…), que el ViewFlipper alterna.
            int mpx = Math.min(256, Math.round(ringDp * 0.72f * c.getResources().getDisplayMetrics().density));
            v.setImageViewBitmap(R.id.m0, MascotArt.bitmap(t.mascot, cy.mood(), rt, 0, mpx));
            v.setImageViewBitmap(R.id.m1, MascotArt.bitmap(t.mascot, cy.mood(), rt, 1, mpx));
            v.setInt(R.id.flip, "setFlipInterval", rt.frameMillis());
        } else {
            v.setTextColor(R.id.center, night ? NIGHT_INK : TXT[ti][0]);
            if (cy.last == null) v.setTextViewText(R.id.center, "–");
            else {
                // «13» grande y «día» pequeño debajo: sin rótulo, el número competiría con el de la derecha.
                String n = String.valueOf(cy.dayOfCycle);
                android.text.SpannableString sp = new android.text.SpannableString(n + "\ndía");
                sp.setSpan(new android.text.style.RelativeSizeSpan(0.4f), n.length(), sp.length(), 0);
                v.setTextViewText(R.id.center, sp);
            }
        }

        // Si hoy ya se tocó (empezó y terminó hoy), el botón abre la app para no duplicar.
        boolean doneToday = !cy.ongoing && cy.last != null && today.equals(cy.last.end);
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent open = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class), flags);
        if (doneToday) {
            v.setTextViewText(R.id.btn_main, "Terminó hoy ✓");
            v.setOnClickPendingIntent(R.id.btn_main, open);
        } else {
            v.setTextViewText(R.id.btn_main, cy.ongoing ? "Terminó" : "Me vino hoy");
            Intent tg = new Intent(c, CycleWidget.class).setAction(ACTION_TOGGLE);
            v.setOnClickPendingIntent(R.id.btn_main, PendingIntent.getBroadcast(c, 0, tg, flags));
        }
        v.setOnClickPendingIntent(R.id.root, open);
        v.setContentDescription(R.id.root, sm.sentence + ". " + fx.title()
                + (t.mascot != null ? ". " + t.name + " está " + rt.label.toLowerCase() : ""));
        m.updateAppWidget(id, v);
        scheduleTick(c);
    }
}
