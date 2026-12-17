package com.ciclo.app;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Cálculos del ciclo. Para ciclos irregulares no damos una fecha exacta:
 * damos un rango basado en los últimos 6 ciclos, nunca más estrecho que ±3 días.
 */
public class Cycles {

    private static final String[] MONTHS =
            {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sept", "oct", "nov", "dic"};

    public final List<Store.Period> periods;
    public final LocalDate today;
    public final List<Integer> lengths = new ArrayList<>();   // todos, en orden
    public final List<Integer> recent = new ArrayList<>();    // últimos 6
    public final List<Integer> durations = new ArrayList<>(); // periodos terminados
    public Store.Period last;
    public boolean ongoing;
    public int dayOfCycle;
    public int min, max;
    public double avg;
    public LocalDate winStart, winEnd;

    public Cycles(List<Store.Period> ps, LocalDate today) {
        this.periods = ps;
        this.today = today;
        for (int i = 1; i < ps.size(); i++) {
            lengths.add((int) ChronoUnit.DAYS.between(ps.get(i - 1).start, ps.get(i).start));
        }
        for (int i = Math.max(0, lengths.size() - 6); i < lengths.size(); i++) recent.add(lengths.get(i));
        for (Store.Period p : ps) {
            if (p.end != null) durations.add((int) ChronoUnit.DAYS.between(p.start, p.end) + 1);
        }
        if (!ps.isEmpty()) {
            last = ps.get(ps.size() - 1);
            ongoing = last.end == null;
            dayOfCycle = (int) ChronoUnit.DAYS.between(last.start, today) + 1;
        }
        if (!recent.isEmpty()) {
            int sum = 0;
            min = Integer.MAX_VALUE;
            max = 0;
            for (int l : recent) {
                sum += l;
                min = Math.min(min, l);
                max = Math.max(max, l);
            }
            avg = sum / (double) recent.size();
            int a = (int) Math.round(avg);
            winStart = last.start.plusDays(Math.min(min, a - 3));
            winEnd = last.start.plusDays(Math.max(max, a + 3));
        }
    }

    public boolean hasRange() {
        return winStart != null;
    }

    public double avgDuration() {
        if (durations.isEmpty()) return 0;
        int s = 0;
        for (int d : durations) s += d;
        return s / (double) durations.size();
    }

    /** Ciclos fuera de 21–35 días o con más de 9 días de diferencia entre sí. */
    public boolean irregularFlag() {
        if (recent.isEmpty()) return false;
        for (int l : recent) if (l < 21 || l > 35) return true;
        return max - min > 9;
    }

    public boolean longPeriodFlag() {
        for (int d : durations) if (d > 8) return true;
        return false;
    }

    public String title() {
        if (last == null) return "Sin registros aún";
        if (ongoing) return "Día " + dayOfCycle + " del periodo";
        return "Día " + dayOfCycle + " del ciclo";
    }

    public String subtitle() {
        if (last == null) return "Toca «Me vino hoy» el día que empiece";
        if (ongoing) {
            return dayOfCycle > 10 ? "¿Sigue? Si ya terminó, márcalo en la app"
                    : "Toca «Terminó» cuando acabe";
        }
        if (!hasRange()) return "Con un inicio más podré estimar el rango";
        if (today.isBefore(winStart)) return "Próximo: entre el " + fmt(winStart) + " y el " + fmt(winEnd);
        if (!today.isAfter(winEnd)) return "Dentro de tu rango habitual · hasta el " + fmt(winEnd);
        return "Más largo que tu rango (+" + ChronoUnit.DAYS.between(winEnd, today) + " días)";
    }

    /** 0–100 para la barra. */
    public int progress() {
        if (last == null) return 0;
        if (ongoing) {
            double ref = durations.isEmpty() ? 6 : Math.max(avgDuration(), dayOfCycle);
            return (int) Math.min(100, dayOfCycle * 100 / Math.max(ref, dayOfCycle));
        }
        long end = hasRange() ? ChronoUnit.DAYS.between(last.start, winEnd) + 1 : 35;
        return (int) Math.min(100, dayOfCycle * 100 / Math.max(end, dayOfCycle));
    }

    /** Expresión de la mascota: feliz, mimos (con el periodo) o sorpresa (fuera del rango). */
    public String mood() {
        if (last == null) return "feliz";
        if (ongoing) return "mimos";
        if (hasRange() && today.isAfter(winEnd)) return "sorpresa";
        return "feliz";
    }

    public static String fmt(LocalDate d) {
        return d.getDayOfMonth() + " " + MONTHS[d.getMonthValue() - 1];
    }

    public static String fmtY(LocalDate d) {
        return fmt(d) + " " + d.getYear();
    }
}
