package com.ciclo.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * Mascota en pixel art con el accesorio de su rutina (gorro y «zzz», taza, pesas, auriculares, palomitas),
 * en un lienzo de 16×16 celdas. La usan la app (MascotView) y el widget (dos bitmaps que alterna un ViewFlipper).
 */
final class MascotArt {

    static final int N = 16;

    private static int prop(char c) {
        switch (c) {
            case 'c': return 0xFF4F6BD8; // gorro
            case 'w': return 0xFFFFFFFF; // borde y pompón del gorro, taza
            case 'z': return 0xFFFFF4C2; // zzz (sobre el cielo nocturno)
            case 'k': return 0xFF4A3238; // contorno de la taza
            case 'd': return 0xFF8B5A3C; // café
            case 'v': return 0xFFB9A9AE; // vapor
            case 'h': return 0xFF2F9BD6; // cinta del pelo
            case 'g': return 0xFF3E3E4A; // discos de la pesa
            case 'G': return 0xFF9C9CAB; // barra de la pesa
            case 'p': return 0xFF3A3A4A; // diadema de los auriculares
            case 'q': return 0xFF6C5CE0; // almohadillas
            case 'n': return 0xFF6C5CE0; // notas
            case 'y': return 0xFFFFF1C1; // palomitas
            case 'r': return 0xFFE53950; // cubo de palomitas
            default: return 0;
        }
    }

    private static final String[] CAP = {".......ww.", "......cww.", ".....cc...", "...ccccc..", ".cccccccc.", "wwwwwwwwww"};
    private static final String[] ZZ = {"zzzz", "..z.", ".z..", "zzzz"};
    private static final String[] MUG = {"kkkk.", "kddkk", "kwwkk", "kkkk."};
    private static final String[] BELL = {"g..g", "gGGg", "g..g"};
    private static final String[] NOTE = {".nn", ".n.", "nn."};
    private static final String[] POP = {".y.y.", "yyyyy", "rwrwr", "rwrwr", ".rwr."};

    /** Fila del sprite donde va la cinta del pelo (la primera fila ancha de la cabeza). */
    private static int bandRow(String key) {
        return "lunita".equals(key) ? 2 : 3;
    }

    /** Fila sobre la que se apoya el borde del gorro. */
    private static int brimRow(String key) {
        return "michi".equals(key) ? 2 : 1;
    }

    /** Pinta en (ox, oy) con celdas de `cell` px. routine null = solo la mascota, sin accesorios. */
    static void draw(Canvas cv, float ox, float oy, float cell, String key, String mood, boolean blink,
                     Routine r, int frame, Paint p) {
        String face = mood;
        boolean closed = blink;
        if (r == Routine.SLEEP) {
            face = "mimos".equals(mood) ? "mimos" : "feliz";
            closed = true;
        } else if (r == Routine.TV && "feliz".equals(mood)) {
            face = "sorpresa"; // la novela está buenísima
        }
        String[] g = Sprites.grid(key, face, closed);
        if (g == null) return;
        int mx = 2;
        int my = N - g.length - 1 + (frame & 1);

        for (int y = 0; y < g.length; y++) {
            for (int x = 0; x < g[y].length(); x++) {
                char ch = g[y].charAt(x);
                if (ch == '.') continue;
                int col = Sprites.color(key, ch);
                if (r == Routine.GYM && y == bandRow(key)) col = prop('h');
                cell(cv, ox, oy, cell, mx + x, my + y, col, p);
            }
        }
        if (r == null) return;
        switch (r) {
            case SLEEP:
                stamp(cv, ox, oy, cell, CAP, mx + 1, my + brimRow(key) - (CAP.length - 1), p);
                if (frame == 0) stamp(cv, ox, oy, cell, ZZ, 12, 3, p);
                else stamp(cv, ox, oy, cell, ZZ, 12, 0, p);
                break;
            case COFFEE:
                stamp(cv, ox, oy, cell, MUG, 11, 11, p);
                cell(cv, ox, oy, cell, frame == 0 ? 12 : 13, 9, prop('v'), p);
                cell(cv, ox, oy, cell, frame == 0 ? 13 : 12, 8, prop('v'), p);
                break;
            case GYM: {
                int by = frame == 0 ? my + 1 : my + 5;
                stamp(cv, ox, oy, cell, BELL, 0, by, p);
                stamp(cv, ox, oy, cell, BELL, 12, by, p);
                break;
            }
            case MUSIC: {
                int top = my - 1;
                for (int x = mx + 1; x <= mx + 10; x++) cell(cv, ox, oy, cell, x, top, prop('p'), p);
                for (int y = top; y <= my + 4; y++) {
                    cell(cv, ox, oy, cell, mx, y, prop('p'), p);
                    cell(cv, ox, oy, cell, mx + 11, y, prop('p'), p);
                }
                for (int y = my + 4; y <= my + 6; y++) {
                    for (int x : new int[]{mx - 1, mx, mx + 11, mx + 12}) cell(cv, ox, oy, cell, x, y, prop('q'), p);
                }
                if (frame == 0) stamp(cv, ox, oy, cell, NOTE, 13, 0, p);
                else stamp(cv, ox, oy, cell, NOTE, 0, 1, p);
                break;
            }
            case TV:
                stamp(cv, ox, oy, cell, POP, 0, 10, p);
                cell(cv, ox, oy, cell, frame == 0 ? 2 : 3, frame == 0 ? 8 : 6, prop('y'), p);
                break;
        }
    }

    /** Bitmap de lado `px` (para el widget), con celdas enteras para que el pixel art no se emborrone. */
    static Bitmap bitmap(String key, String mood, Routine r, int frame, int px) {
        int cell = Math.max(1, (px + N - 1) / N);
        Bitmap b = Bitmap.createBitmap(cell * N, cell * N, Bitmap.Config.ARGB_8888);
        Paint p = new Paint();
        p.setAntiAlias(false);
        draw(new Canvas(b), 0, 0, cell, key, mood, false, r, frame, p);
        return b;
    }

    private static void stamp(Canvas cv, float ox, float oy, float cell, String[] pat, int x0, int y0, Paint p) {
        for (int y = 0; y < pat.length; y++) {
            for (int x = 0; x < pat[y].length(); x++) {
                char ch = pat[y].charAt(x);
                if (ch != '.') cell(cv, ox, oy, cell, x0 + x, y0 + y, prop(ch), p);
            }
        }
    }

    private static void cell(Canvas cv, float ox, float oy, float cell, int x, int y, int color, Paint p) {
        if (x < 0 || y < 0 || x >= N || y >= N || color == 0) return;
        p.setColor(color);
        float l = ox + x * cell, t = oy + y * cell;
        cv.drawRect(l, t, l + cell + 0.5f, t + cell + 0.5f, p);
    }
}
