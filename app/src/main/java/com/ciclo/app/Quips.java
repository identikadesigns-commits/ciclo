package com.ciclo.app;

import java.util.ArrayList;
import java.util.List;

/**
 * Bocadillos con gracia de las mascotas, según la hora (rutina), la fase del ciclo y el personaje.
 * Cortos a propósito (≤ 30 caracteres): en el widget caben en una línea.
 */
final class Quips {

    private static final String[] GENERAL = {"¿Ya tomaste agua hoy?", "Hoy brillas, en serio", "Te mando un abrazo de pixel",
            "Eres mi humana favorita", "Respira hondo… y suelta", "Hoy mereces algo rico", "Modo diva: activado",
            "Un día a la vez", "Aquí estoy contigo"};

    private static String[] own(String mascot) {
        if ("fresita".equals(mascot)) return new String[]{"Soy fresa, pero sin pena", "Hoy amanecí muy dulce",
                "Con crema soy aún mejor", "Fresa del día: yo"};
        if ("lunita".equals(mascot)) return new String[]{"Hoy estoy en fase linda", "Brillo aunque sea de día",
                "Te ilumino el día", "Luna llena de ganas"};
        if ("michi".equals(mascot)) return new String[]{"Miau = te quiero mucho", "Tiré algo. No preguntes",
                "Una siestita y vuelvo", "Ronroneo en tu honor"};
        return new String[0];
    }

    private static String[] phase(String ph) {
        switch (ph) {
            case Fertility.MENSTRUAL: return new String[]{"Bolsa calentita: aprobada", "Hoy el sofá es tu amigo",
                    "Chocolate = medicina oficial", "Hoy toca mimos y mantita"};
            case Fertility.FOLICULAR: return new String[]{"Energía en subida, ¡vamos!", "Hoy te sientes imparable",
                    "Fase de brillar un montón"};
            case Fertility.FERTIL: return new String[]{"Días fértiles: ojo ahí", "Alerta fértil, solo informo"};
            case Fertility.OVULACION: return new String[]{"Ovulación a la vista", "Hoy es el día estrella"};
            case Fertility.LUTEA: return new String[]{"¿Antojos? Yo no vi nada", "Si te molestan, los miro feo",
                    "Hoy se vale estar sensible"};
            case Fertility.RETRASO: return new String[]{"Tu cuerpo va a su ritmo", "Respira, a veces se atrasa"};
            default: return new String[0];
        }
    }

    private static String[] routine(Routine r) {
        switch (r) {
            case SLEEP: return new String[]{"Shhh… ya es hora de soñar", "Contando ovejitas: voy en 3",
                    "Ya me puse el gorro, ¿y tú?", "Zzz… apaga la pantalla"};
            case COFFEE: return new String[]{"¡Buenos días! ¿Cafecito?", "Sin café no funciono",
                    "Desayuna algo rico, ¿sí?"};
            case GYM: return new String[]{"¡Una sentadilla más!", "Cardio: de la cama al sofá",
                    "Mira estos musculitos"};
            case MUSIC: return new String[]{"Bailando sin que nadie vea", "Esta canción es para ti",
                    "Subí el volumen, perdón"};
            default: return new String[]{"Viendo mi novela, ¡shh!", "No me hagas spoilers", "Un capítulo más y ya"};
        }
    }

    /**
     * Una frase. Con seed fijo da siempre la misma (el widget la cambia cada hora);
     * de noche solo habla de dormir.
     */
    static String pick(Themes.Theme t, String ph, Routine r, long seed) {
        String[] rt = routine(r);
        int roll = (int) Math.floorMod(seed * 7919L, 100L);
        if (r == Routine.SLEEP || roll < 45) return rt[(int) Math.floorMod(seed, (long) rt.length)];
        String[] p = phase(ph);
        if (roll < 70 && p.length > 0) return p[(int) Math.floorMod(seed, (long) p.length)];
        List<String> all = new ArrayList<>();
        for (String s : GENERAL) all.add(s);
        for (String s : own(t.mascot)) all.add(s);
        return all.get((int) Math.floorMod(seed, (long) all.size()));
    }
}
