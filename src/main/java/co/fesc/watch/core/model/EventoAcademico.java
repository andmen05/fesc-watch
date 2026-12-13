package co.fesc.watch.core.model;

import co.fesc.watch.core.Fechas;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Una fecha oficial del calendario academico de la FESC: matricula, previo,
 * tramite, periodo o actividad institucional.
 *
 * @param desde primer dia (inclusive)
 * @param hasta ultimo dia (inclusive)
 */
public record EventoAcademico(
        Categoria categoria,
        String titulo,
        String detalle,
        LocalDate desde,
        LocalDate hasta
) {

    public enum Categoria {
        MATRICULA("Matrícula", "Dinero"),
        EVALUACION("Evaluación", "Notas"),
        TRAMITE("Trámite", "Académico"),
        PERIODO("Periodo", "Semestre"),
        INSTITUCIONAL("Institucional", "Agenda");

        private final String label;
        private final String pista;

        Categoria(String label, String pista) {
            this.label = label;
            this.pista = pista;
        }

        public String label() {
            return label;
        }

        public String pista() {
            return pista;
        }
    }

    public long desdeEpoch() {
        return desde.atStartOfDay(Fechas.ZONA).toEpochSecond();
    }

    /** Ultimo segundo del ultimo dia, para poder comparar con epoch. */
    public long hastaEpoch() {
        return hasta.plusDays(1).atStartOfDay(Fechas.ZONA).toEpochSecond() - 1;
    }

    public String uid() {
        return "EVT:" + categoria.name() + ":" + desde + ":" + titulo.hashCode();
    }

    public long diasParaInicio(LocalDate hoy) {
        return ChronoUnit.DAYS.between(hoy, desde);
    }

    public long diasParaFin(LocalDate hoy) {
        return ChronoUnit.DAYS.between(hoy, hasta);
    }

    public boolean enCurso(LocalDate hoy) {
        return !hoy.isBefore(desde) && !hoy.isAfter(hasta);
    }

    public boolean terminado(LocalDate hoy) {
        return hoy.isAfter(hasta);
    }

    public boolean esRango() {
        return !desde.equals(hasta);
    }

    /** "15 – 31 dic 2026" o "24 feb 2027". */
    public String rangoBonito() {
        if (!esRango()) {
            return Fechas.fechaCorta(desdeEpoch());
        }
        int anioDesde = desde.getYear();
        int anioHasta = hasta.getYear();
        String inicioCorto = Fechas.fechaCorta(desdeEpoch());
        if (anioDesde == anioHasta) {
            String finCorto = hasta.format(java.time.format.DateTimeFormatter
                    .ofPattern("d MMM", java.util.Locale.forLanguageTag("es-CO")));
            return inicioCorto + " \u2013 " + finCorto + " " + anioDesde;
        }
        return inicioCorto + " " + anioDesde + " \u2013 " + Fechas.fechaCorta(hastaEpoch()) + " " + anioHasta;
    }
}
