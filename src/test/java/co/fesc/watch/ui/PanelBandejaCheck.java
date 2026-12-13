package co.fesc.watch.ui;

import co.fesc.watch.core.Fechas;
import co.fesc.watch.core.model.EventoAcademico;
import co.fesc.watch.core.model.EventoAcademico.Categoria;
import co.fesc.watch.core.model.Item;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/** Self-check del panel de la bandeja: correr con java -ea. */
public final class PanelBandejaCheck {
    public static void main(String[] args) {
        LocalDate hoy = LocalDate.of(2026, 12, 13);
        long ahora = hoy.atTime(22, 0).atZone(Fechas.ZONA).toEpochSecond();
        long h = 3_600L;

        // vencida hoy, hoy 23:00, mañana 01:00, dentro de 6 dias, dentro de 7 y una ya entregada
        List<Item> items = List.of(tarea(ahora + 6 * 24 * h, false), tarea(ahora - h, false), tarea(ahora + 3 * h, false),
                tarea(ahora + h, false), tarea(ahora + 7 * 24 * h, false), tarea(ahora + h, true));
        assert PanelBandeja.proximas(items, ahora).get(0).due() == ahora + h;
        assert Arrays.equals(PanelBandeja.cargaSemanal(items, ahora), new int[]{1, 1, 0, 0, 0, 0, 1});

        EventoAcademico enCurso = evento(Categoria.MATRICULA, hoy.minusDays(5), hoy.plusDays(9));
        EventoAcademico previo = evento(Categoria.EVALUACION, hoy.plusDays(1), hoy.plusDays(4));
        EventoAcademico periodo = evento(Categoria.PERIODO, hoy, hoy);
        EventoAcademico pasado = evento(Categoria.TRAMITE, hoy.minusDays(3), hoy.minusDays(1));
        assert PanelBandeja.proximaFecha(List.of(enCurso, periodo, pasado, previo), hoy) == previo;
        assert PanelBandeja.proximaFecha(List.of(pasado), hoy) == null;
        assert PanelBandeja.cuenta(enCurso, hoy).equals("cierra en 9 d");
        assert PanelBandeja.cuenta(previo, hoy).equals("mañana");
        assert PanelBandeja.cuenta(periodo, hoy).equals("hoy");
        System.out.println("PanelBandejaCheck OK");
    }

    private static Item tarea(long due, boolean entregada) {
        return new Item(Item.Kind.TAREA, 1, "Curso", "", due, due, "Taller", "", due, 0, 0, 0, entregada, null, null, 0);
    }

    private static EventoAcademico evento(Categoria categoria, LocalDate desde, LocalDate hasta) {
        return new EventoAcademico(categoria, "Evento", "", desde, hasta);
    }
}
