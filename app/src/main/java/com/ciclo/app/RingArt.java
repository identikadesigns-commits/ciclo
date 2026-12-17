package com.ciclo.app;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.time.temporal.ChronoUnit;

/**
 * El anillo del ciclo, compartido por la app (RingView) y el widget (bitmap).
 * Una vuelta = un ciclo estimado. Color del tema = regla · verde azulado delgado = fértil, grueso = ovulación
 * · punto con aro = hoy. Sin datos solo se dibuja la pista.
 */
final class RingArt {

    /** Verde de fertilidad sobre fondos claros (≥4,5:1 con blanco, ≥3:1 con las pistas claras). */
    static final int FERTILE = 0xFF278474;

    static void draw(Canvas c, float size, Cycles cy, Fertility fx, int track, int period, int fertile, int marker,
                     int markerFill) {
        float stroke = size * 0.09f;
        float r = size / 2f - stroke * 0.95f;
        float cx = size / 2f, cyy = size / 2f;
        RectF box = new RectF(cx - r, cyy - r, cx + r, cyy + r);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(track);
        c.drawCircle(cx, cyy, r, p);
        if (cy.last == null) return;

        int len = cy.hasRange() ? Math.max((int) Math.round(cy.avg), cy.dayOfCycle) : Math.max(28, cy.dayOfCycle);
        float deg = 360f / len;
        // Los extremos redondos invaden ~media línea: se compensa para que las franjas no se toquen.
        float capDeg = (float) Math.toDegrees(stroke / 2f / r);

        int dur = (int) Math.round(cy.avgDuration() > 0 ? cy.avgDuration() : 5);
        if (cy.ongoing) dur = Math.max(dur, cy.dayOfCycle);
        arc(c, p, box, period, 1, Math.min(dur, len), deg, capDeg);

        if (fx != null && fx.hasEstimate()) {
            int fs = day(cy, fx.fertStart), fe = day(cy, fx.fertEnd);
            int os = day(cy, fx.ovStart), oe = day(cy, fx.ovEnd);
            // Fértil = línea delgada; ovulación = línea gruesa. Mismo verde: la forma distingue, no la opacidad.
            if (fs <= len) {
                p.setStrokeWidth(stroke * 0.42f);
                arc(c, p, box, fertile, Math.max(fs, dur + 1), Math.min(fe, len), deg, capDeg * 0.42f);
                p.setStrokeWidth(stroke);
            }
            if (os <= len) arc(c, p, box, fertile, Math.max(os, dur + 1), Math.min(oe, len), deg, capDeg);
        }

        int today = Math.max(1, Math.min(cy.dayOfCycle, len));
        double a = Math.toRadians(-90 + (today - 0.5) * deg);
        float mx = cx + (float) (r * Math.cos(a)), my = cyy + (float) (r * Math.sin(a));
        Paint m = new Paint(Paint.ANTI_ALIAS_FLAG);
        m.setColor(markerFill);
        c.drawCircle(mx, my, stroke * 0.82f, m);
        m.setStyle(Paint.Style.STROKE);
        m.setStrokeWidth(stroke * 0.32f);
        m.setColor(marker);
        c.drawCircle(mx, my, stroke * 0.82f, m);
    }

    private static int day(Cycles cy, java.time.LocalDate d) {
        return (int) ChronoUnit.DAYS.between(cy.last.start, d) + 1;
    }

    /** Franja de los días a..b (1 = primer día del ciclo). */
    private static void arc(Canvas c, Paint p, RectF box, int color, int a, int b, float deg, float capDeg) {
        if (b < a) return;
        float start = -90 + (a - 1) * deg + capDeg + 1f;
        float sweep = (b - a + 1) * deg - 2 * capDeg - 2f;
        if (sweep < 0.5f) {               // franja de 1 día en ciclos largos: un punto
            start = -90 + (a - 0.5f) * deg;
            sweep = 0.5f;
        }
        p.setColor(color);
        c.drawArc(box, start, sweep, false, p);
    }
}
