package com.ciclo.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Dibuja la mascota en pixel art desde Sprites, con expresión, parpadeo y (opcional) su rutina del momento. */
class MascotView extends View {

    private final Paint paint = new Paint();
    private String key;
    private String mood = "feliz";
    private boolean blink;
    private Routine routine;
    private int frame;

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

    /** Con rutina se dibuja en el lienzo de 16×16 con su accesorio; sin ella, solo la mascota (12 de ancho). */
    void setRoutine(Routine r) {
        routine = r;
        invalidate();
    }

    Routine routine() {
        return routine;
    }

    void nextFrame() {
        frame ^= 1;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (routine != null) {
            float cell = Math.min(getWidth(), getHeight()) / (float) MascotArt.N;
            float ox = (getWidth() - cell * MascotArt.N) / 2f;
            float oy = getHeight() - cell * MascotArt.N;
            MascotArt.draw(canvas, ox, oy, cell, key, mood, blink, routine, frame, paint);
            return;
        }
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
