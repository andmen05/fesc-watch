package co.fesc.watch.ui;

/** Self-check sin dependencias: java -ea -cp target/classes;target/test-classes co.fesc.watch.ui.CalculadoraCheck */
public class CalculadoraCheck {
    public static void main(String[] args) {
        caso(CalculadoraDialog.evaluar(null, null, null, null, 3.0), "Escribe las notas");
        caso(CalculadoraDialog.evaluar(5.0, 5.0, 5.0, 4.0, 3.0), "Nota final estimada: 4.7");
        caso(CalculadoraDialog.evaluar(1.0, 1.0, 1.0, 1.0, 3.0), "Nota final estimada: 1.0");
        caso(CalculadoraDialog.evaluar(3.0, 2.5, null, null, 3.0), "necesitas 3.3 de promedio entre 3ra nota y examen final");
        caso(CalculadoraDialog.evaluar(5.0, 5.0, 5.0, null, 3.0), "Ya aseguraste la materia");
        caso(CalculadoraDialog.evaluar(0.0, 0.0, null, null, 3.0), "Ni con 5.0");
        System.out.println("CalculadoraCheck OK");
    }

    private static void caso(CalculadoraDialog.Resultado r, String esperado) {
        if (!r.texto().contains(esperado)) {
            throw new AssertionError("Esperaba '" + esperado + "' en: " + r.texto());
        }
    }
}
