package com.ciclo.app;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * La respuesta principal, igual en la app y en el widget: «¿cuándo me viene?».
 * num + what para el widget («6 días» / «para tu regla»), sentence para la app («Regla en ~6 días»),
 * detail con el rango real porque en ciclos irregulares un solo número engaña.
 */
public final class Summary {

    public final String num, what, sentence, detail;

    public Summary(Cycles cy) {
        LocalDate today = cy.today;
        if (cy.last == null) {
            num = "¡Hola!";
            what = "Toca «Me vino hoy» cuando empiece";
            sentence = "Empecemos";
            detail = "Registra el primer día de tu regla y aprenderé tu ciclo.";
        } else if (cy.ongoing) {
            num = "Día " + cy.dayOfCycle;
            what = "de regla";
            sentence = "Día " + cy.dayOfCycle + " de regla";
            detail = "Toca «Terminó» el día que acabe.";
        } else if (!cy.hasRange()) {
            num = "Día " + cy.dayOfCycle;
            what = "de tu ciclo";
            sentence = "Día " + cy.dayOfCycle + " del ciclo";
            detail = "Con un inicio de regla más podré predecir la siguiente.";
        } else {
            LocalDate exp = cy.last.start.plusDays(Math.round(cy.avg));
            long days = ChronoUnit.DAYS.between(today, exp);
            String range = "Entre el " + Cycles.fmt(cy.winStart) + " y el " + Cycles.fmt(cy.winEnd);
            if (today.isAfter(cy.winEnd)) {
                long late = ChronoUnit.DAYS.between(exp, today);
                num = "+" + late + (late == 1 ? " día" : " días");
                what = "de retraso";
                sentence = "Retraso de " + late + (late == 1 ? " día" : " días");
                detail = "Más tarde que tu ciclo más largo (" + cy.max + " días).";
            } else if (days > 1) {
                num = days + " días";
                what = "para tu regla";
                sentence = "Regla en ~" + days + " días";
                detail = range + ".";
            } else if (days == 1) {
                num = "Mañana";
                what = "podría venir tu regla";
                sentence = "Regla mañana, aprox.";
                detail = range + ".";
            } else {
                num = "Hoy";
                what = "puede venir tu regla";
                sentence = "Puede venir cualquier día";
                detail = "Estás dentro de tu rango habitual, hasta el " + Cycles.fmt(cy.winEnd) + ".";
            }
        }
    }
}
