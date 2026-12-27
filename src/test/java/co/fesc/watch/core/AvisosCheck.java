package co.fesc.watch.core;

import co.fesc.watch.core.model.Alerta;
import co.fesc.watch.core.model.Item;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;

/** Self-check: lo urgente sale antes que el material y también sin conexión. Correr con java -ea. */
public final class AvisosCheck {

    public static void main(String[] args) {
        long ahora = 1_800_000_000L;
        long h = 3_600L;
        // Memoria vacía sin leer ni escribir la carpeta de datos real.
        StateStore memoria = new Gson().fromJson("{\"historial\":[\"aviso viejo\"]}", StateStore.class);

        Item en5 = item(Item.Kind.TAREA, 1, ahora + 5 * h);
        Item en40 = item(Item.Kind.TAREA, 2, ahora + 40 * h);
        RuleEngine.diff(List.of(en5, en40), memoria, ahora - 100 * h);

        List<Item> todo = new ArrayList<>();
        for (int i = 10; i < 16; i++) {
            todo.add(item(Item.Kind.MATERIAL, i, 0));
        }
        todo.add(en40);
        todo.add(en5);
        List<Alerta> alertas = RuleEngine.diff(todo, memoria, ahora);
        alertas.sort(Alerta.POR_URGENCIA);
        assert alertas.size() == 8 : alertas;
        assert alertas.get(0).item() == en5 && alertas.get(0).esUrgente();
        assert alertas.get(0).title().equals("Vence en 5 h") : alertas.get(0).title();
        assert alertas.get(1).item() == en40 && !alertas.get(1).esUrgente();

        // El mismo umbral no se repite; el siguiente sí avisa, aunque no haya red.
        assert RuleEngine.porVencer(List.of(en5), memoria, ahora + h).isEmpty();
        assert RuleEngine.porVencer(List.of(en5), memoria, ahora + 4 * h + 60).size() == 1;
        System.out.println("AvisosCheck OK");
    }

    private static Item item(Item.Kind kind, long id, long due) {
        return new Item(kind, 1, "Curso", "", id, id, "Item " + id, "", due, 0, 0, 0,
                kind == Item.Kind.TAREA ? Boolean.FALSE : null, null, null, 0);
    }
}
