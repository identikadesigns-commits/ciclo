package com.ciclo.app;

/** Temas: colores de la app, layout del widget y mascota (null = sin mascota). */
final class Themes {

    static final class Theme {
        final String name, label, mascot;
        final int widgetLayout;
        final int bg, card, ink, muted, line, accent, accentSoft, onAccent;
        final String[] feliz, mimos, sorpresa;

        Theme(String name, String label, String mascot, int widgetLayout, int bg, int card, int ink, int muted,
              int line, int accent, int accentSoft, int onAccent, String[] feliz, String[] mimos, String[] sorpresa) {
            this.name = name;
            this.label = label;
            this.mascot = mascot;
            this.widgetLayout = widgetLayout;
            this.bg = bg;
            this.card = card;
            this.ink = ink;
            this.muted = muted;
            this.line = line;
            this.accent = accent;
            this.accentSoft = accentSoft;
            this.onAccent = onAccent;
            this.feliz = feliz;
            this.mimos = mimos;
            this.sorpresa = sorpresa;
        }

        String[] phrases(String mood) {
            return "mimos".equals(mood) ? mimos : "sorpresa".equals(mood) ? sorpresa : feliz;
        }
    }

    private static final String[] FELIZ = {"Un día a la vez", "Aquí estoy contigo", "Vas muy bien", "Hoy también cuenta"};
    private static final String[] MIMOS = {"Hoy toca mimos y agua calentita", "Descansa, te lo mereces",
            "Chocolate permitido", "Tómatelo con calma"};
    private static final String[] SORPRESA = {"Tu cuerpo va a su ritmo", "Aquí sigo esperando contigo",
            "Si te preocupa, coméntalo con tu médica"};

    static final Theme[] ALL = {
            new Theme("Estándar", "CICLO", null, R.layout.widget_std,
                    0xFFF6F1EC, 0xFFFFFFFF, 0xFF2B2024, 0xFF7F6F73, 0xFFE8DFD8, 0xFFB5485A, 0xFFF7E3E6, 0xFFFFFFFF,
                    FELIZ, MIMOS, SORPRESA),
            new Theme("Fresita", "FRESITA", "fresita", R.layout.widget_fresita,
                    0xFFFFF3F6, 0xFFFFFFFF, 0xFF5A1F33, 0xFF9A5A6E, 0xFFFAD3DD, 0xFFE02762, 0xFFFFE3EA, 0xFFFFFFFF,
                    FELIZ, MIMOS, SORPRESA),
            new Theme("Lunita", "LUNITA", "lunita", R.layout.widget_lunita,
                    0xFFF3F0FF, 0xFFFFFFFF, 0xFF2B2756, 0xFF6B63AE, 0xFFE1DBFA, 0xFF6C5CE0, 0xFFECE8FF, 0xFFFFFFFF,
                    FELIZ, MIMOS, SORPRESA),
            new Theme("Michi", "MICHI", "michi", R.layout.widget_michi,
                    0xFFFFF8EE, 0xFFFFFFFF, 0xFF5B3A29, 0xFF94705A, 0xFFF3E2CB, 0xFFAE621B, 0xFFFDEBD3, 0xFFFFFFFF,
                    FELIZ, MIMOS, SORPRESA),
    };

    static Theme get(int i) {
        return ALL[Math.max(0, Math.min(ALL.length - 1, i))];
    }
}
