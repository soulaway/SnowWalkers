import static java.lang.Math.*;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintStream;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

/**
 * Evaluates the 2000 x 1150 formula image and draws it as console text art.
 *
 *   java SnowWalkers.java                  text art by day: dense snow, blank walkers, 110 columns
 *   java SnowWalkers.java 160              wider
 *   java SnowWalkers.java 110 --night      at night: dense walkers, blank snow (light walkers on a dark terminal)
 *   java SnowWalkers.java 110 --png a.png  also save the full-size picture
 *   java SnowWalkers.java 110 --cp437      raw bytes 176-178, 219-223 instead of UTF-8
 */
public class SnowWalkers {
    static final int W = 2000, H = 1150;
    static final double DARK = 0.54, LIGHT = 0.90;        // brightness range spread over the palette

    // Extended ASCII (code page 437): blank, 176, 177, 178, 219, 220, 221, 222, 223
    static final String GLYPHS = " \u2591\u2592\u2593\u2588\u2584\u258C\u2590\u2580";
    // How much ink each glyph puts in its quarters: top-left, top-right, bottom-left, bottom-right
    static final double[][] INK = {
        {0, 0, 0, 0}, {.25, .25, .25, .25}, {.5, .5, .5, .5}, {.75, .75, .75, .75}, {1, 1, 1, 1},
        {0, 0, 1, 1}, {1, 0, 1, 0}, {0, 1, 0, 1}, {1, 1, 0, 0}
    };

    static double q(int s, double x) {
        return (1 + sin(8*s)/20) * (x - 22/10.0 + s + 3/20.0*cos(84*s));
    }

    static double p(int s, double y, double q) {
        return (1 + cos(28*s)/40)*y + (1 + 2/3.0*cos(28*s))*q/20;
    }

    // Leg 1
    static double b(int s, double x, double y, double p, double q) {
        double s2 = sin(s*s);
        double a = 100*abs(q + 0.1 + 0.003*cos(20*y + 2*x + 4.3*cos(7*y + 8*x))
                + (3 + s2)/12*(p - 0.3)
                - (9 + 3*s2)/30*(0.5 + atan(-30*p - 3)/PI)*(p + 0.1))
                - 7 - (5 + 10/PI*atan(30*p + 3))*(p + 0.1);
        return 1 - exp(-exp(a) - exp(100*p - 30) - exp(-50*y - sin(8*x + 3*sin(5*x)) - 22.5));
    }

    // Leg 2
    static double c(int s, double x, double y, double p, double q) {
        double s2 = sin(s*s);
        double a = 100*abs(q + 0.1 + 0.003*cos(20*y + 3*x + 4*cos(9*y + 10*x))
                - (3 + s2)/12*(p - 0.3)
                - (3 + s2)/15*(0.5 + atan(-30*p - 3)/PI)*(p + 0.1))
                - 7 - (5 + 10/PI*atan(30*p + 3))*(p + 0.1);
        return 1 - exp(-exp(a) - exp(100*p - 30) - exp(-50*y - sin(9*x + 3*sin(7*x)) - 22.5));
    }

    // Hood opening
    static double w(double p, double q) {
        return exp(-exp(-30*atan(24*(p - 0.9)) + 120*(q - 0.1))
                - exp(-60*atan(6*(p + 0.95*q - 1.05)) + 276*(q + (p - 1)/5 - 0.05)));
    }

    // Hood
    static double e(int s, double x, double y, double p, double q) {
        double t = atan(-100*p + 78);
        double a = 100*q + cos(90*y + 7*x + 4*cos(28*y + 10*x))/10
                + 100*pow(p - 0.53 + 0.15*sin(8*s), 6)
                - (20 - 20/PI*t)*pow(abs(p - 0.78), 0.7 - 2/(5*PI)*t) - 2;
        return 1 - exp(-exp(a) - exp(-100*p + 10))*(1 - w(p, q));
    }

    // Coat
    static double l(int s, double x, double y, double p, double q) {
        double a = 100*abs(q + 0.1 + 0.003*cos(47*y + 4*x + 4*cos(17*y + 8*x))
                + (6 + 2*sin(s*s))/15*(p - 0.7))
                - 7 + 100*pow(p - 1, 20) - (5 + 10/PI*atan(30*p - 14.1))*(p - 0.47);
        return 1 - exp(-exp(a) - exp(100*p - 70));
    }

    // Arm
    static double t(int s, double x, double y, double p, double q) {
        double a = 100*abs(q + 0.15 + 0.003*cos(30*y + 5*x + 4*cos(7*y + 8*x))
                - 0.35*(0.7 + sin(19*s))*(p - 0.7)
                + 0.35*(1 + sin(19*s))*(0.5 + atan(-30*p + 15)/PI)*(p - 0.5))
                - 7 + 100*pow(p - 1, 20) - (5 + 10/PI*atan(30*p - 15))*(p - 0.5);
        return 1 - exp(-exp(a) - exp(100*p - 70));
    }

    // Walking stick
    static double r(double x, double y) {
        return 1 - exp(-exp(150*abs(x - y/10 + cos(12*y + 3*x + 4*cos(4*y + 10*x))/500 - 1.45) - 1.5)
                - exp(70*(abs(y + x/10 - 0.25) - 0.52)));
    }

    // Product of all the shapes: about 0 inside a figure, 1 outside
    static double a(double x, double y) {
        double prod = 1;
        for (int s = 1; s <= 4; s++) {
            double q = q(s, x), p = p(s, y, q);
            prod *= b(s, x, y, p, q)*c(s, x, y, p, q)*e(s, x, y, p, q)
                  * l(s, x, y, p, q)*t(s, x, y, p, q)*r(x, y);
        }
        return prod;
    }

    // Blowing snow: 100 layers of streaks
    static double k(double x, double y) {
        double sum = 0;
        for (int s = 1; s <= 100; s++) {
            double u = 1 + cos(5*s)/5, v = 0.5 + cos(7*s)/5;
            sum += exp(-exp(-5*pow(cos((3 + s/40.0)*(u*x + v*y) + 4*cos(16*s)), 10)
                    * pow(cos((6 + s/20.0)*(u*y - v*x) + 4*cos(18*s)), 20) + 4.85))/10;
        }
        return sum;
    }

    static double h(int v, double y, double a, double k) {
        return ((10 + v)/20.0 + (30 - 3*v)/100.0*exp(-exp(10*y - 6))*(3 - 5*y)/5 + k)
                * (1 - (19 + 2*y)/20*a) + (97 + v*v)/500.0*(4.5 + 11*y/20 + k)*a;
    }

    static int f(double x) {
        double z = floor(255*exp(-exp(-1000*x))*pow(abs(x), exp(-exp(1000*(x - 1)))));
        return (int) max(0, min(255, z));
    }

    /** Color of the pixel in column m (1..2000), row n (1..1150), as 0xRRGGBB. */
    static int pixel(int m, int n) {
        double x = (m - 1100)/450.0, y = (781 - n)/450.0;
        double a = a(x, y), k = k(x, y);
        return f(h(0, y, a, k)) << 16 | f(h(1, y, a, k)) << 8 | f(h(2, y, a, k));
    }

    /** Average ink wanted (0..1) in the block of pixels x0..x1, y0..y1. */
    static double ink(int[][] img, int x0, int x1, int y0, int y1) {
        x1 = max(x0 + 1, x1);
        y1 = max(y0 + 1, y1);
        double sum = 0;
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++) {
                int c = img[y][x];
                sum += 0.299*(c >> 16 & 255) + 0.587*(c >> 8 & 255) + 0.114*(c & 255);
            }
        double light = sum/((y1 - y0)*(x1 - x0))/255;
        return max(0, min(1, (LIGHT - light)/(LIGHT - DARK)));
    }

    /**
     * For every character cell, picks the glyph whose four quarters match the picture best.
     * By day the bright snow gets the ink and the walkers stay blank; at night it is the other
     * way round, so on a dark terminal the walkers come out light on the dark background.
     */
    static String textArt(int[][] img, int cols, boolean night) {
        int rows = (int) round(cols*(double) H/W/2);      // characters are about twice as tall as wide
        int gw = 2*cols, gh = 2*rows;
        double[][] d = new double[gh][gw];
        for (int j = 0; j < gh; j++)
            for (int i = 0; i < gw; i++)
                d[j][i] = night ? ink(img, i*W/gw, (i + 1)*W/gw, j*H/gh, (j + 1)*H/gh)
                                : 1 - ink(img, i*W/gw, (i + 1)*W/gw, j*H/gh, (j + 1)*H/gh);

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < gh; j += 2) {
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < gw; i += 2) {
                double[] want = {d[j][i], d[j][i + 1], d[j + 1][i], d[j + 1][i + 1]};
                int best = 0;
                double bestErr = Double.MAX_VALUE;
                for (int g = 0; g < INK.length; g++) {
                    double err = 0;
                    for (int c = 0; c < 4; c++) err += pow(want[c] - INK[g][c], 2);
                    if (err < bestErr) { bestErr = err; best = g; }
                }
                line.append(GLYPHS.charAt(best));
            }
            out.append(line.toString().stripTrailing()).append(System.lineSeparator());
        }
        return out.toString();
    }

    public static void main(String[] args) throws Exception {
        int cols = 110;
        boolean night = false;
        String charset = "UTF-8";
        String png = null;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--night")) night = true;
            else if (args[i].equals("--cp437")) charset = "IBM437";
            else if (args[i].equals("--png") && i + 1 < args.length) png = args[++i];
            else cols = max(20, min(W/2, Integer.parseInt(args[i])));
        }

        int[][] img = new int[H][W];
        IntStream.range(0, H).parallel().forEach(j -> {
            for (int i = 0; i < W; i++) img[j][i] = pixel(i + 1, j + 1);
        });

        if (png != null) {
            BufferedImage bi = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
            for (int j = 0; j < H; j++) bi.setRGB(0, j, W, 1, img[j], 0, W);
            ImageIO.write(bi, "png", new File(png));
        }
        new PrintStream(System.out, true, charset).print(textArt(img, cols, night));
    }
}
