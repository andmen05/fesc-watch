package co.fesc.watch.core;

import co.fesc.watch.core.model.Alerta;
import co.fesc.watch.core.model.EventoAcademico;
import co.fesc.watch.core.model.Item;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Compara la foto nueva del aula contra la memoria y decide que merece una alerta.
 */
public final class RuleEngine {

    /** Umbrales en minutos, de mas urgente a menos. */
    private record Umbral(long minutos, String etiqueta) {
    }

    private static final Umbral[] UMBRALES = {
            new Umbral(60, "1 h"),
            new Umbral(360, "6 h"),
            new Umbral(1440, "24 h"),
            new Umbral(2880, "48 h")
    };

    /** Solo avisa "plazo vencido" si el cierre fue en estos ultimos dias. */
    private static final long DIAS_AVISO_PERDIDA = 3;

    private RuleEngine() {
    }

    public static List<Alerta> diff(List<Item> items, StateStore state, long now) {
        List<Alerta> alertas = new ArrayList<>();
        boolean primeraVez = state.isEmpty();

        for (Item item : items) {
            String uid = item.uid();
            StateStore.ItemState previo = state.get(uid);
            boolean esNuevo = previo == null;

            if (esNuevo) {
                previo = new StateStore.ItemState();
                previo.firstSeen = now;
                state.put(uid, previo);
            }

            boolean esTarea = item.kind() == Item.Kind.TAREA || item.kind() == Item.Kind.EXAMEN;
            boolean pendiente = esTarea && !item.isDone();
            long due = item.due();

            // 1. elemento nuevo
            if (!primeraVez && esNuevo) {
                if (item.kind() == Item.Kind.MATERIAL) {
                    alertas.add(new Alerta(Alerta.Kind.ACTUALIZADO, item,
                            "Material nuevo",
                            item.courseName() + ": " + item.title(), now));
                } else if (item.kind() == Item.Kind.FORO) {
                    alertas.add(new Alerta(Alerta.Kind.ACTUALIZADO, item,
                            "Movimiento en el foro",
                            item.courseName() + ": " + item.title(), now));
                } else {
                    String cuerpo = item.courseName() + ": " + item.title()
                            + (due > 0 ? "  ·  vence " + Fechas.relativo(due, now) : "");
                    alertas.add(new Alerta(Alerta.Kind.NUEVO, item,
                            item.kind().label() + (item.kind() == Item.Kind.TAREA ? " nueva" : " nuevo"), cuerpo, now));
                }
            }

            // 2. contenido actualizado
            if (!primeraVez && !esNuevo && item.modified() > 0 && previo.modified > 0
                    && item.modified() > previo.modified) {
                alertas.add(new Alerta(Alerta.Kind.ACTUALIZADO, item,
                        "Contenido actualizado",
                        item.courseName() + ": " + item.title(), now));
            }

            // 3. cambio de fecha
            if (!primeraVez && !esNuevo && due > 0 && previo.due > 0 && due != previo.due) {
                alertas.add(new Alerta(Alerta.Kind.FECHA_CAMBIADA, item,
                        "Cambio de fecha",
                        item.courseName() + ": " + item.title()
                                + "  ·  " + Fechas.fechaCorta(previo.due) + " \u2192 " + Fechas.fechaCorta(due),
                        now));
                previo.notified.clear();
            }

            // 4. por vencer
            if (!primeraVez && !esNuevo) {
                porVencer(item, previo, now, alertas);
            }

            // 5. plazo perdido (solo si vencio hace poco, para no inundar con basura vieja)
            long limite = item.cutoff() > 0 ? item.cutoff() : due;
            if (!primeraVez && pendiente && limite > 0 && now > limite && !previo.missed) {
                previo.missed = true;
                if (now - limite <= DIAS_AVISO_PERDIDA * 86_400L) {
                    alertas.add(new Alerta(Alerta.Kind.PERDIDA, item,
                            "Plazo vencido",
                            item.courseName() + ": " + item.title()
                                    + "  ·  cerro el " + Fechas.fechaHora(limite), now));
                }
            }

            // 6. nota publicada
            if (item.isGraded() && !item.grade().equals(previo.grade)) {
                if (!primeraVez && !esNuevo) {
                    alertas.add(new Alerta(Alerta.Kind.NOTA, item,
                            "Nota publicada",
                            item.courseName() + ": " + item.title() + "  ·  " + item.grade(), now));
                }
                previo.grade = item.grade();
            }

            // persistir foto
            previo.modified = item.modified();
            previo.due = due;
            previo.submitted = item.isDone();
            if (item.grade() != null) {
                previo.grade = item.grade();
            }
        }

        if (primeraVez) {
            alertas.add(Alerta.info("Aula conectada",
                    "Se cargaron " + items.size() + " elementos. Desde ahora te aviso de lo nuevo."));
        }

        state.lastCheck(now);
        return alertas;
    }

    /** Solo los vencimientos de lo ya conocido: es lo unico fiable cuando no hay conexion. */
    public static List<Alerta> porVencer(List<Item> items, StateStore state, long now) {
        List<Alerta> alertas = new ArrayList<>();
        for (Item item : items) {
            StateStore.ItemState previo = state.get(item.uid());
            if (previo != null) {
                porVencer(item, previo, now, alertas);
            }
        }
        return alertas;
    }

    private static void porVencer(Item item, StateStore.ItemState previo, long now, List<Alerta> alertas) {
        if (!item.isPending() || item.due() <= now) {
            return;
        }
        long minutos = (item.due() - now) / 60;
        for (Umbral umbral : UMBRALES) {
            if (minutos <= umbral.minutos()) {
                if (!previo.notified.contains(umbral.etiqueta())) {
                    previo.notified.add(umbral.etiqueta());
                    alertas.add(new Alerta(Alerta.Kind.POR_VENCER, item,
                            "Vence " + Fechas.relativo(item.due(), now),
                            item.courseName() + ": " + item.title()
                                    + "  ·  " + Fechas.fechaHora(item.due()), now));
                }
                return;
            }
        }
    }

    // ---------------------------------------------------- fechas oficiales

    private static final int[] AVISO_MATRICULA = {1, 3, 7, 15, 30};
    private static final int[] AVISO_EVALUACION = {1, 3, 7};
    private static final int[] AVISO_TRAMITE = {1, 3};
    private static final int[] AVISO_PERIODO = {1};
    private static final int[] AVISO_INSTITUCIONAL = {1, 3, 7};

    /**
     * Avisos de las fechas oficiales del calendario FESC. Cada umbral se avisa
     * una sola vez; si la app arranca a 3 dias, no dispara 30, 15 y 7 de golpe.
     */
    public static List<Alerta> eventos(List<EventoAcademico> lista, StateStore state, long now) {
        List<Alerta> alertas = new ArrayList<>();
        if (lista == null || lista.isEmpty()) {
            return alertas;
        }
        LocalDate hoy = Fechas.zdt(now).toLocalDate();
        boolean primeraVez = state.eventosVacio();

        for (EventoAcademico evento : lista) {
            if (evento.terminado(hoy)) {
                continue;
            }
            StateStore.EventoState previo = state.evento(evento.uid());
            if (previo == null) {
                previo = state.eventoNuevo(evento.uid());
            }

            boolean dinero = evento.categoria() == EventoAcademico.Categoria.MATRICULA
                    || evento.categoria() == EventoAcademico.Categoria.TRAMITE;
            long diasParaInicio = evento.diasParaInicio(hoy);
            long diasParaFin = evento.diasParaFin(hoy);

            // 1. la fecha se acerca
            if (diasParaInicio > 0) {
                Integer umbral = umbral(evento.categoria(), diasParaInicio);
                if (umbral != null) {
                    String clave = "faltan-" + umbral;
                    if (!previo.notified.contains(clave)) {
                        previo.notified.add(clave);
                        if (!primeraVez || umbral <= 7) {
                            alertas.add(Alerta.academico(
                                    "En " + diasParaInicio + (diasParaInicio == 1 ? " día: " : " días: ")
                                            + evento.titulo(),
                                    cuerpo(evento), now));
                        }
                    }
                }
            } else if (diasParaInicio == 0 && !(dinero && diasParaFin == 0)) {
                if (!previo.notified.contains("inicio")) {
                    previo.notified.add("inicio");
                    alertas.add(Alerta.academico("Hoy: " + evento.titulo(), cuerpo(evento), now));
                }
            }

            // 2. la ventana se cierra (solo donde hay plata o un tramite de por medio)
            if (dinero) {
                String clave = null;
                String titulo = null;
                if (diasParaFin == 0) {
                    clave = "cierra-hoy";
                    titulo = "Último día: " + evento.titulo();
                } else if (diasParaFin == 1) {
                    clave = "cierra-manana";
                    titulo = "Cierra mañana: " + evento.titulo();
                } else if (diasParaFin <= 3) {
                    clave = "cierra-" + diasParaFin;
                    titulo = "Cierra en " + diasParaFin + " días: " + evento.titulo();
                }
                if (clave != null && !previo.notified.contains(clave)) {
                    previo.notified.add(clave);
                    if (!primeraVez || diasParaFin <= 3) {
                        alertas.add(Alerta.academico(titulo, cuerpo(evento), now));
                    }
                }
            }
        }
        return alertas;
    }

    private static Integer umbral(EventoAcademico.Categoria categoria, long dias) {
        int[] umbrales = switch (categoria) {
            case MATRICULA -> AVISO_MATRICULA;
            case EVALUACION -> AVISO_EVALUACION;
            case TRAMITE -> AVISO_TRAMITE;
            case PERIODO -> AVISO_PERIODO;
            case INSTITUCIONAL -> AVISO_INSTITUCIONAL;
        };
        for (int valor : umbrales) {
            if (dias <= valor) {
                return valor;
            }
        }
        return null;
    }

    private static String cuerpo(EventoAcademico evento) {
        StringBuilder texto = new StringBuilder();
        texto.append(evento.categoria().label()).append("  \u00B7  ").append(evento.rangoBonito());
        if (evento.detalle() != null && !evento.detalle().isBlank()) {
            texto.append("  \u00B7  ").append(evento.detalle());
        }
        return texto.toString();
    }
}
