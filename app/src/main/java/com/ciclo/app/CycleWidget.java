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
        }
    }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, CycleWidget.class))) update(c, m, id);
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

    static void update(Context c, AppWidgetManager m, int id) {
        Store store = new Store(c);
        int ti = Math.max(0, Math.min(Themes.ALL.length - 1, store.theme()));
        Themes.Theme t = Themes.get(ti);
        LocalDate today = LocalDate.now();
        Cycles cy = new Cycles(store.periods(), today);
        Fertility fx = new Fertility(cy, java.util.Collections.emptyList(), java.util.Collections.emptyList(), today);
        Summary sm = new Summary(cy);
        RemoteViews v = new RemoteViews(c.getPackageName(), t.widgetLayout);

        v.setTextViewText(R.id.title, sm.num);
        // El subtítulo siempre explica el número grande; la fertilidad se añade detrás, nunca lo sustituye.
        String sub = sm.what;
        if (fx.hasEstimate() && (Fertility.FERTIL.equals(fx.phase) || Fertility.OVULACION.equals(fx.phase))) {
            sub += fx.lowConfidence() ? " · quizá fértil" : " · fértil";
        }
        v.setTextViewText(R.id.sub, sub);

        // Frase de la mascota: cambia cada día (como un personaje que te habla), con tu nombre si lo pusiste.
        String[] ph = t.phrases(cy.mood());
        String phrase = ph[(int) Math.floorMod(today.toEpochDay(), (long) ph.length)];
        String name = store.name();
        if (!name.isEmpty()) phrase = name + ", " + Character.toLowerCase(phrase.charAt(0)) + phrase.substring(1);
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
                v.setViewLayoutWidth(R.id.flip, ringDp * 0.58f, u);
                v.setViewLayoutHeight(R.id.flip, ringDp * 0.62f, u);
            }
        }
        // Anillo: bitmap pequeño (cabe de sobra en el límite de RemoteViews).
        int px = Math.round(ringDp * c.getResources().getDisplayMetrics().density);
        px = Math.min(px, 320);
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.ARGB_8888);
        int[] col = RING[ti];
        RingArt.draw(new android.graphics.Canvas(bmp), px, cy, fx, col[0], col[1], col[2], col[3], col[4]);
        v.setImageViewBitmap(R.id.ring, bmp);

        // Centro del anillo: la mascota (dos fotogramas que el ViewFlipper alterna) o el día del ciclo.
        if (t.mascot != null) {
            String base = "mz_" + t.mascot + "_" + cy.mood() + "_";
            v.setImageViewResource(R.id.m0, c.getResources().getIdentifier(base + "0", "drawable", c.getPackageName()));
            v.setImageViewResource(R.id.m1, c.getResources().getIdentifier(base + "1", "drawable", c.getPackageName()));
        } else {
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
        v.setContentDescription(R.id.root, sm.sentence + ". " + fx.title());
        m.updateAppWidget(id, v);
    }
}
