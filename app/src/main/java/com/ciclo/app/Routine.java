package com.ciclo.app;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Lo que hace la mascota según la hora: le da vida al widget a lo largo del día. */
enum Routine {
    SLEEP("Durmiendo"), COFFEE("Desayunando"), GYM("Haciendo ejercicio"), MUSIC("Escuchando música"), TV("Viendo la tele");

    final String label;

    Routine(String label) {
        this.label = label;
    }

    /** Horas en que cambia la rutina. */
    private static final int[] CHANGES = {7, 10, 13, 17, 22};

    static Routine at(int hour) {
        if (hour >= 22 || hour < 7) return SLEEP;
        if (hour < 10) return COFFEE;
        if (hour < 13) return GYM;
        if (hour < 17) return MUSIC;
        return TV;
    }

    static Routine now() {
        return at(LocalDateTime.now().getHour());
    }

    /** Milisegundos del próximo cambio de rutina (para refrescar el widget justo entonces). */
    static long nextChangeMillis() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate d = now.toLocalDate();
        for (int h : CHANGES) {
            LocalDateTime t = d.atTime(h, 0);
            if (t.isAfter(now)) return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        }
        return d.plusDays(1).atTime(CHANGES[0], 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /** Intervalo entre los dos fotogramas: dormir respira lento, el ejercicio va rápido. */
    int frameMillis() {
        switch (this) {
            case SLEEP: return 1500;
            case GYM: return 550;
            case MUSIC: return 650;
            default: return 900;
        }
    }
}
