package com.ciclo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Corazoncito o estrellita en pixel art para la celebración. */
class ParticleView extends View {

    static final String[] HEART = {".x.x.", "xxxxx", "xxxxx", ".xxx.", "..x.."};
    static final String[] STAR = {"..x..", ".xxx.", "xxxxx", ".xxx.", ".x.x."};

    private final Paint paint = new Paint();
    private final String[] shape;

    ParticleView(Context c, boolean star, int color) {
        super(c);
        shape = star ? STAR : HEART;
        paint.setColor(color);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cell = Math.min(getWidth(), getHeight()) / 5f;
        for (int y = 0; y < 5; y++) {
            for (int x = 0; x < 5; x++) {
                if (shape[y].charAt(x) == 'x') {
                    canvas.drawRect(x * cell, y * cell, (x + 1) * cell + 0.5f, (y + 1) * cell + 0.5f, paint);
                }
            }
        }
    }
}
