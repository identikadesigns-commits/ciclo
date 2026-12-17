package com.ciclo.app;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Fase del ciclo, ovulación y ventana fértil ESTIMADAS. Solo informativo: no sirve como anticonceptivo.
 *
 * La ovulación se estima contando hacia atrás desde la próxima regla (fase lútea de 13–15 días),
 * usando la duración mínima y máxima de sus últimos ciclos. En ciclos irregulares el rango es ancho a propósito.
 *
 * Los niveles de probabilidad siguen la forma de Wilcox et al. (NEJM 1995): la concepción solo es
 * posible en los ~5 días previos a la ovulación y ese día, con el máximo en los 2 días anteriores.
 */
public class Fertility {

    public static final String SIN_DATOS = "sin_datos", MENSTRUAL = "menstrual", FOLICULAR = "folicular",
            FERTIL = "fertil", OVULACION = "ovulacion", LUTEA = "lutea", RETRASO = "retraso";

    public final Cycles cy;
    public final LocalDate today;
    public LocalDate ovStart, ovEnd;        // ovulación probable
    public LocalDate fertStart, fertEnd;    // ventana fértil
    public LocalDate nextStart, nextEnd;    // próxima regla
    public String phase = SIN_DATOS;
    public long lateDays;
    public boolean unprotectedInWindow, anyRelation;

    public Fertility(Cycles cy, List<LocalDate> relations, List<LocalDate> unprotected, LocalDate today) {
        this.cy = cy;
        this.today = today;
        if (cy.last == null) return;
        LocalDate start = cy.last.start;

        if (cy.hasRange()) {
            nextStart = cy.winStart;
            nextEnd = cy.winEnd;
            // Con la duración real de sus ciclos (no el rango con margen de la próxima regla) y una fase
            // lútea de 13–15 días: un ciclo regular de 28 da ovulación entre los días 14 y 16.
            ovStart = max(start.plusDays(7), start.plusDays(cy.min - 15));
            ovEnd = start.plusDays(cy.max - 13);
            if (ovEnd.isBefore(ovStart)) ovEnd = ovStart;
            fertStart = max(start.plusDays(4), ovStart.minusDays(5));
            fertEnd = ovEnd.plusDays(1);
        }

        if (fertStart != null) {
            for (LocalDate d : unprotected) {
                if (!d.isBefore(fertStart) && !d.isAfter(fertEnd)) unprotectedInWindow = true;
            }
        }
        for (LocalDate d : relations) if (!d.isBefore(start) && !d.isAfter(today)) anyRelation = true;

        if (cy.ongoing) phase = MENSTRUAL;
        else if (nextEnd != null && today.isAfter(nextEnd)) {
            phase = RETRASO;
            lateDays = ChronoUnit.DAYS.between(nextEnd, today);
        } else if (fertStart == null) phase = SIN_DATOS;
        else if (today.isBefore(fertStart)) phase = FOLICULAR;
        else if (!today.isBefore(ovStart) && !today.isAfter(ovEnd)) phase = OVULACION;
        else if (!today.isAfter(fertEnd)) phase = FERTIL;
        else phase = LUTEA;
    }

    public boolean hasEstimate() {
        return fertStart != null;
    }

    /** Probabilidad de embarazo de un día, como nivel: "Alta", "Media", "Baja", o null si no hay estimación. */
    public String chance(LocalDate d) {
        if (!hasEstimate()) return null;
        if (cy.ongoing && !d.isAfter(today)) return "Baja";
        // Con ciclos muy variables no se puede afirmar «Alta» en ningún día concreto.
        if (!d.isBefore(ovStart.minusDays(2)) && !d.isAfter(ovEnd)) return lowConfidence() ? "Media" : "Alta";
        if (!d.isBefore(fertStart) && !d.isAfter(fertEnd)) return "Media";
        return "Baja";
    }

    /** Para la tira de días: "regla", "regla?" (prevista), "ovulacion", "fertil" o "". */
    public String kind(LocalDate d) {
        if (cy.ongoing) {
            double dur = Math.max(cy.avgDuration(), 5);
            if (!d.isBefore(cy.last.start) && d.isBefore(cy.last.start.plusDays(Math.round(dur)))) return "regla";
        }
        if (nextStart != null && !d.isBefore(nextStart) && !d.isAfter(nextEnd)) return "regla?";
        if (ovStart != null && !d.isBefore(ovStart) && !d.isAfter(ovEnd)) return "ovulacion";
        if (fertStart != null && !d.isBefore(fertStart) && !d.isAfter(fertEnd)) return "fertil";
        return "";
    }

    /** La estimación es poco fiable: pocos ciclos o muy variables. */
    public boolean lowConfidence() {
        return cy.recent.size() < 3 || cy.irregularFlag();
    }

    public boolean suggestTest() {
        return RETRASO.equals(phase) && (anyRelation || lateDays >= 7);
    }

    public String title() {
        // Con ciclos muy variables la "ovulación" abarca muchos días: no la llamamos así.
        if (lowConfidence() && (FERTIL.equals(phase) || OVULACION.equals(phase))) return "Posible ventana fértil";
        switch (phase) {
            case MENSTRUAL: return "Fase menstrual";
            case FOLICULAR: return "Fase folicular";
            case FERTIL: return "Ventana fértil";
            case OVULACION: return "Ovulación probable";
            case LUTEA: return "Fase lútea";
            case RETRASO: return "Regla retrasada";
            default: return "Aún estoy aprendiendo";
        }
    }

    public String explain() {
        switch (phase) {
            case MENSTRUAL:
                return "El útero desprende su capa interna. El estrógeno y la progesterona están en su punto más bajo, "
                        + "por eso es normal sentir cansancio o cólicos. Calor, agua y descanso ayudan.";
            case FOLICULAR:
                return "El estrógeno va subiendo mientras un folículo madura en el ovario. "
                        + "Mucha gente nota más energía y mejor ánimo estos días.";
            case FERTIL:
                return "En estos días un embarazo es posible: los espermatozoides pueden sobrevivir hasta 5 días esperando "
                        + "a la ovulación. El flujo suele volverse más transparente y elástico.";
            case OVULACION:
                return "Un pico de la hormona LH hace que el ovario libere un óvulo, que vive unas 12 a 24 horas. "
                        + "Algunas personas notan una molestia leve en un costado o más flujo.";
            case LUTEA:
                return "Después de la ovulación sube la progesterona. En los días previos a la regla pueden aparecer "
                        + "hinchazón, pechos sensibles, antojos o cambios de ánimo (síndrome premenstrual).";
            case RETRASO:
                // Sin cifra: el titular ya dice cuántos días (una sola cifra para el mismo dato).
                return "Ya pasó tu rango habitual. En ciclos irregulares pasa a menudo "
                        + "(estrés, viajes, cambios de sueño o de peso).";
            default:
                if (cy.last == null) return "Registra el día en que te venga la regla para empezar.";
                return "Con un inicio de regla más podré estimar tu ovulación y tus días fértiles. "
                        + "Si recuerdas fechas anteriores, añádelas en el historial.";
        }
    }

    /** Una etapa del ciclo actual, de a a b (ambos incluidos). */
    public static final class Seg {
        public final String phase;
        public final LocalDate a, b;

        Seg(String phase, LocalDate a, LocalDate b) {
            this.phase = phase;
            this.a = a;
            this.b = b;
        }

        public boolean has(LocalDate d) {
            return !d.isBefore(a) && !d.isAfter(b);
        }
    }

    /** Nombre corto de cada etapa, para la línea del ciclo. */
    public static String name(String phase) {
        switch (phase) {
            case MENSTRUAL: return "Regla";
            case FOLICULAR: return "Folicular";
            case FERTIL: return "Fértil";
            case OVULACION: return "Ovulación";
            case LUTEA: return "Lútea";
            default: return "";
        }
    }

    /**
     * Las etapas del ciclo actual en orden, sin huecos ni solapes: regla → folicular → fértil → ovulación
     * → (fértil) → lútea hasta el final del ciclo promedio. Vacío si aún no hay estimación.
     */
    public List<Seg> segments() {
        List<Seg> l = new java.util.ArrayList<>();
        if (!hasEstimate()) return l;
        LocalDate s = cy.last.start;
        LocalDate mEnd = cy.last.end != null ? cy.last.end
                : s.plusDays(Math.round(Math.max(cy.avgDuration(), 5)) - 1);
        if (cy.ongoing && today.isAfter(mEnd)) mEnd = today;
        LocalDate cycleEnd = s.plusDays(Math.round(cy.avg) - 1);
        if (!cycleEnd.isAfter(fertEnd)) cycleEnd = fertEnd.plusDays(1);
        add(l, MENSTRUAL, s, mEnd);
        add(l, FOLICULAR, mEnd.plusDays(1), fertStart.minusDays(1));
        add(l, FERTIL, fertStart, ovStart.minusDays(1));
        add(l, OVULACION, ovStart, ovEnd);
        add(l, FERTIL, ovEnd.plusDays(1), fertEnd);
        add(l, LUTEA, fertEnd.plusDays(1), cycleEnd);
        return l;
    }

    private static void add(List<Seg> l, String phase, LocalDate a, LocalDate b) {
        if (!l.isEmpty()) {
            LocalDate after = l.get(l.size() - 1).b.plusDays(1);
            if (a.isBefore(after)) a = after;
        }
        if (!b.isBefore(a)) l.add(new Seg(phase, a, b));
    }

    private static LocalDate max(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }
}
