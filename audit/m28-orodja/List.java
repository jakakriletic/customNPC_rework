import java.awt.Graphics2D; import java.awt.RenderingHints; import java.awt.image.BufferedImage; import java.io.File; import javax.imageio.ImageIO;
/** List <out.png> <columns> <width of one> <pictures...>: pictures side by side. */
public class List { public static void main(String[] a) throws Exception {
  int c = Integer.parseInt(a[1]), w = Integer.parseInt(a[2]), n = a.length - 3; BufferedImage first = ImageIO.read(new File(a[3])); int h = w * first.getHeight() / first.getWidth(), rows = (n + c - 1) / c;
  BufferedImage o = new BufferedImage(c * w, rows * h, 1); Graphics2D g = o.createGraphics(); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
  for (int i = 0; i < n; i++) { g.drawImage(ImageIO.read(new File(a[i + 3])), i % c * w, i / c * h, w, h, null); g.drawString(new File(a[i + 3]).getName(), i % c * w + 6, i / c * h + 14); }
  ImageIO.write(o, "png", new File(a[0])); } }
