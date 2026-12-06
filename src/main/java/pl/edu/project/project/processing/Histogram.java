package pl.edu.project.project.processing;

import pl.edu.project.project.model.ImageModel;

/**
 * Narzędzia do liczenia histogramów i jasności pikseli.
 */
public final class Histogram {

    public static final int LEVELS = 256;

    public enum Channel {
        RED("R"), GREEN("G"), BLUE("B"), LUMINANCE("Jasność");

        private final String label;

        Channel(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private Histogram() {
    }

    //jasność piksela ARGB wg ITU-R BT.601: Y = 0.299R + 0.587G + 0.114B
    public static int luminance(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        int y = (int) Math.round(0.299 * r + 0.587 * g + 0.114 * b);
        return Math.max(0, Math.min(255, y));
    }

    //tablica jasności (0-255) dla całego obrazu
    public static int[] toGray(ImageModel model) {
        int[] src = model.getPixels();
        int[] gray = new int[src.length];
        for (int i = 0; i < src.length; i++) {
            gray[i] = luminance(src[i]);
        }
        return gray;
    }

    //histogram wybranego kanału (256 kubełków)
    public static int[] compute(ImageModel model, Channel channel) {
        int[] hist = new int[LEVELS];
        for (int pixel : model.getPixels()) {
            int v = switch (channel) {
                case RED -> (pixel >> 16) & 0xFF;
                case GREEN -> (pixel >> 8) & 0xFF;
                case BLUE -> pixel & 0xFF;
                case LUMINANCE -> luminance(pixel);
            };
            hist[v]++;
        }
        return hist;
    }

    //histogram z gotowej tablicy jasności
    public static int[] compute(int[] gray) {
        int[] hist = new int[LEVELS];
        for (int v : gray) {
            hist[v]++;
        }
        return hist;
    }

    //histogram skumulowany (dystrybuanta)
    public static long[] cumulative(int[] hist) {
        long[] cdf = new long[hist.length];
        long sum = 0;
        for (int i = 0; i < hist.length; i++) {
            sum += hist[i];
            cdf[i] = sum;
        }
        return cdf;
    }

    public static long total(int[] hist) {
        long n = 0;
        for (int h : hist) {
            n += h;
        }
        return n;
    }
}
