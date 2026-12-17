package com.ciclo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Dibuja la mascota en pixel art desde Sprites, con expresión y parpadeo. */
class MascotView extends View {

    private final Paint paint = new Paint();
    private String key;
    private String mood = "feliz";
    private boolean blink;

    MascotView(Context c, String key) {
        super(c);
        this.key = key;
        paint.setAntiAlias(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    void setMood(String mood) {
        this.mood = mood;
        invalidate();
    }

    void setBlink(boolean b) {
        if (blink != b) {
            blink = b;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        String[] g = Sprites.grid(key, mood, blink);
        if (g == null) return;
        float cell = Math.min(getWidth() / 12f, getHeight() / 12f);
        float ox = (getWidth() - cell * 12) / 2f;
        float oy = getHeight() - cell * g.length;
        for (int y = 0; y < g.length; y++) {
            for (int x = 0; x < g[y].length(); x++) {
                char ch = g[y].charAt(x);
                if (ch == '.') continue;
                paint.setColor(Sprites.color(key, ch));
                float l = ox + x * cell, t = oy + y * cell;
                canvas.drawRect(l, t, l + cell + 0.5f, t + cell + 0.5f, paint);
            }
        }
    }
}
