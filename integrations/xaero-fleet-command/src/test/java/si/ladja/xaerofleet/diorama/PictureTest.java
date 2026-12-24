package si.ladja.xaerofleet.diorama;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import org.junit.Assume;
import org.junit.Test;

/**
 * Draws a real map to a picture, to look at. Off unless asked for:
 * {@code DIORAMA_REGIONS} (folder of .mca or of Xaero's zips), {@code DIORAMA_AT} ("x z level tiles"), {@code DIORAMA_OUT} (png).
 */
public class PictureTest {
    @Test public void draw() throws Exception {
        String from = System.getenv("DIORAMA_REGIONS");
        Assume.assumeTrue(from != null);
        String[] at = System.getenv("DIORAMA_AT").trim().split("\\s+");
        int x = Integer.parseInt(at[0]), z = Integer.parseInt(at[1]), level = Integer.parseInt(at[2]), n = Integer.parseInt(at[3]);
        File dir = new File(from);
        boolean save = dir.list((d, name) -> name.endsWith(".mca")).length > 0;
        MapSpace.Archive archive = save ? new SaveArchive(dir) : new XaeroArchive(dir);
        MapSpace space = new MapSpace(new File("build/diorama-picture"), archive, new PlainLooks(), 0, (s, e) -> { System.out.println(s); e.printStackTrace(System.out); });
        int size = Projection.blocks(level), tx = Math.floorDiv(x, size), tv = Math.floorDiv(z, size);
        BufferedImage image = new BufferedImage(n * 512, n * 512, BufferedImage.TYPE_INT_ARGB);
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            long t0 = System.nanoTime();
            Tile t = space.now(new TileKey(level, tx + i, tv + j));
            long t1 = System.nanoTime();
            t = space.now(t.key);
            System.out.println(t.key + " with loading " + (t1 - t0) / 1000000 + " ms, drawing " + (System.nanoTime() - t1) / 1000000 + " ms, gaps " + t.gaps);
            if (!t.empty()) image.setRGB(i * 512, j * 512, 512, 512, t.argb, 0, 512);
        }
        ImageIO.write(image, "png", new File(System.getenv("DIORAMA_OUT")));
    }
}
