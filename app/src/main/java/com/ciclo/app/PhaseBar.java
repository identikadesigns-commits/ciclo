package com.ciclo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Línea del ciclo: una franja de color por etapa (ancho = días) y una flecha «Hoy» encima.
 * Responde de un vistazo a «¿en qué etapa estoy y cuánto falta para la siguiente?».
 */
class PhaseBar extends View {

    private final List<Fertility.Seg> segs;
    private final int[] colors;
    private final LocalDate today;
    private final int ink;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path tri = new Path();

    PhaseBar(Context c, List<Fertility.Seg> segs, int[] colors, LocalDate today, int ink) {
        super(c);
        this.segs = segs;
        this.colors = colors;
        this.today = today;
        this.ink = ink;
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(dp(46)));
    }

    @Override
    protected void onDraw(Canvas cv) {
        if (segs.isEmpty()) return;
        LocalDate first = segs.get(0).a, last = segs.get(segs.size() - 1).b;
        float total = ChronoUnit.DAYS.between(first, last) + 1;
        float w = getWidth(), gap = dp(3), barTop = dp(26), barH = dp(14);
        float perDay = w / total;
        for (int i = 0; i < segs.size(); i++) {
            Fertility.Seg s = segs.get(i);
            float x0 = ChronoUnit.DAYS.between(first, s.a) * perDay;
            float x1 = (ChronoUnit.DAYS.between(first, s.b) + 1) * perDay;
            r.set(x0 + (i == 0 ? 0 : gap / 2), barTop, x1 - (i == segs.size() - 1 ? 0 : gap / 2), barTop + barH);
            paint.setColor(colors[i]);
            cv.drawRoundRect(r, barH / 2, barH / 2, paint);
        }
        // Flecha y rótulo «Hoy» (si ya pasó el ciclo estimado, se queda al final).
        long d = ChronoUnit.DAYS.between(first, today);
        float x = Math.max(0, Math.min(total - 0.5f, d + 0.5f)) * perDay;
        float tw = dp(7);
        tri.reset();
        tri.moveTo(x - tw, barTop - dp(8));
        tri.lineTo(x + tw, barTop - dp(8));
        tri.lineTo(x, barTop - dp(1));
        tri.close();
        paint.setColor(ink);
        cv.drawPath(tri, paint);
        paint.setTextSize(dp(12));
        paint.setFakeBoldText(true);
        String t = "Hoy";
        float tx = Math.max(0, Math.min(w - paint.measureText(t), x - paint.measureText(t) / 2));
        cv.drawText(t, tx, barTop - dp(11), paint);
    }
}
