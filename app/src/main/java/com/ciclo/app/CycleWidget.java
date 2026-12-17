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

    static void update(Context c, AppWidgetManager m, int id) {
        Store store = new Store(c);
        Themes.Theme t = Themes.get(store.theme());
        Cycles cy = new Cycles(store.periods(), LocalDate.now());
        RemoteViews v = new RemoteViews(c.getPackageName(), t.widgetLayout);
        String name = store.name();
        v.setTextViewText(R.id.label, name.isEmpty() ? t.label : name.toUpperCase());
        v.setTextViewText(R.id.title, cy.title());
        v.setTextViewText(R.id.sub, cy.subtitle());
        v.setProgressBar(R.id.bar, 100, cy.progress(), false);

        // Mascota: dos fotogramas que el ViewFlipper alterna (balanceo de 1 píxel).
        if (t.mascot != null) {
            String base = "mz_" + t.mascot + "_" + cy.mood() + "_";
            v.setImageViewResource(R.id.m0, c.getResources().getIdentifier(base + "0", "drawable", c.getPackageName()));
            v.setImageViewResource(R.id.m1, c.getResources().getIdentifier(base + "1", "drawable", c.getPackageName()));
        }

        // Si hoy ya se tocó (empezó y terminó hoy), el botón principal abre la app para no duplicar.
        boolean doneToday = !cy.ongoing && cy.last != null && LocalDate.now().equals(cy.last.end);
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
        v.setOnClickPendingIntent(R.id.btn_open, open);
        v.setOnClickPendingIntent(R.id.title, open);
        m.updateAppWidget(id, v);
    }
}
