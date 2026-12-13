package co.fesc.watch.ui;

/** Self-check de ItemCard.nota: correr con java -ea. */
public final class NotaCheck {
    public static void main(String[] args) {
        assert ItemCard.nota("45.00000").equals("45");
        assert ItemCard.nota("4,50").equals("4.5");
        assert ItemCard.nota("100").equals("100");
        assert ItemCard.nota("Aprobado").equals("Aprobado");
        System.out.println("NotaCheck OK");
    }
}
