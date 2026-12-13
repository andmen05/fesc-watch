package co.fesc.watch.ui;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BaseMultiResolutionImage;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.ImageIcon;

/** Logo de la app. Los PNG salen de logo/fw.png. */
public final class Marca {

    /** Un tamaño por uso de Windows: barra de título, barra de tareas y Alt+Tab. */
    public static final List<Image> ICONOS = Stream.of(16, 32, 48, 64, 256)
            .map(lado -> new ImageIcon(Marca.class.getResource("/icono/" + lado + ".png")).getImage())
            .toList();

    private static final Image LOGO = new BaseMultiResolutionImage(ICONOS.toArray(Image[]::new));

    private Marca() {
    }

    /** Dibuja el logo eligiendo el PNG más cercano al tamaño real en pantalla. */
    public static void pintar(Graphics2D g, int x, int y, int lado) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(LOGO, x, y, lado, lado, null);
    }
}
