package com.ciclo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** Anillo del ciclo en la app; el dibujo lo hace RingArt (el mismo que el widget). */
class RingView extends View {

    private final Cycles cy;
    private final Fertility fx;
    private final int track, period, marker, markerFill;

    RingView(Context c, Cycles cy, Fertility fx, int track, int period, int marker, int markerFill) {
        super(c);
        this.cy = cy;
        this.fx = fx;
        this.track = track;
        this.period = period;
        this.marker = marker;
        this.markerFill = markerFill;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float size = Math.min(getWidth(), getHeight());
        canvas.save();
        canvas.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
        RingArt.draw(canvas, size, cy, fx, track, period, RingArt.FERTILE, marker, markerFill);
        canvas.restore();
    }
}
