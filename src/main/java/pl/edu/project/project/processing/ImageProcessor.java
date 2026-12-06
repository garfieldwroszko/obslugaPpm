package pl.edu.project.project.processing;

import pl.edu.project.project.model.ImageModel;

public class ImageProcessor {

    //liniowe skalowanie kolorów (rozciąganie histogramu).
     //@param source obraz źródłowy
    public static ImageModel scaleColorsLinear(ImageModel source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int[] srcPixels = source.getPixels();

        //min i max dla każdego kanału
        int minR = 255, maxR = 0;
        int minG = 255, maxG = 0;
        int minB = 255, maxB = 0;

        for (int pixel : srcPixels) {
            int r = (pixel >> 16) & 0xFF;
            int g = (pixel >> 8) & 0xFF;
            int b = pixel & 0xFF;

            if (r < minR) minR = r;
            if (r > maxR) maxR = r;
            if (g < minG) minG = g;
            if (g > maxG) maxG = g;
            if (b < minB) minB = b;
            if (b > maxB) maxB = b;
        }

        System.out.println("Zakres R: [" + minR + ", " + maxR + "]");
        System.out.println("Zakres G: [" + minG + ", " + maxG + "]");
        System.out.println("Zakres B: [" + minB + ", " + maxB + "]");

        //współczynniki skalowania (a * x + b)
        double scaleR = (maxR == minR) ? 1.0 : 255.0 / (maxR - minR);
        double scaleG = (maxG == minG) ? 1.0 : 255.0 / (maxG - minG);
        double scaleB = (maxB == minB) ? 1.0 : 255.0 / (maxB - minB);

        //nowy obraz i przeskalowanie pikseli
        ImageModel result = new ImageModel(width, height);
        int[] dstPixels = result.getPixels();

        for (int i = 0; i < srcPixels.length; i++) {
            int pixel = srcPixels[i];
            int r = (pixel >> 16) & 0xFF;
            int g = (pixel >> 8) & 0xFF;
            int b = pixel & 0xFF;

            int newR = (int) Math.round((r - minR) * scaleR);
            int newG = (int) Math.round((g - minG) * scaleG);
            int newB = (int) Math.round((b - minB) * scaleB);

            //zabezpieczenie przed przekroczeniem zakresu
            newR = Math.max(0, Math.min(255, newR));
            newG = Math.max(0, Math.min(255, newG));
            newB = Math.max(0, Math.min(255, newB));

            dstPixels[i] = (255 << 24) | (newR << 16) | (newG << 8) | newB;
        }

        return result;
    }
    //tablica przekodowania (LUT) wyrównująca histogram:
    //LUT[v] = round((cdf[v] - cdf_min) / (N - cdf_min) * 255)
    public static int[] equalizationLut(int[] hist) {
        long[] cdf = Histogram.cumulative(hist);
        long n = cdf[cdf.length - 1];

        long cdfMin = 0;
        for (long c : cdf) {
            if (c > 0) {
                cdfMin = c;
                break;
            }
        }

        int[] lut = new int[Histogram.LEVELS];
        if (n == cdfMin) {
            //obraz jednolity, nie ma czego wyrównywać
            for (int v = 0; v < lut.length; v++) lut[v] = v;
            return lut;
        }

        for (int v = 0; v < lut.length; v++) {
            double value = (double) (cdf[v] - cdfMin) / (n - cdfMin) * 255.0;
            lut[v] = Math.max(0, Math.min(255, (int) Math.round(value)));
        }
        return lut;
    }

    //wyrównanie histogramu osobno dla każdego kanału R, G, B
    //(może przesunąć barwy, bo kanały zmieniają się niezależnie)
    public static ImageModel equalizeRGB(ImageModel source) {
        int[] lutR = equalizationLut(Histogram.compute(source, Histogram.Channel.RED));
        int[] lutG = equalizationLut(Histogram.compute(source, Histogram.Channel.GREEN));
        int[] lutB = equalizationLut(Histogram.compute(source, Histogram.Channel.BLUE));

        int[] src = source.getPixels();
        ImageModel result = new ImageModel(source.getWidth(), source.getHeight());
        int[] dst = result.getPixels();

        for (int i = 0; i < src.length; i++) {
            int r = lutR[(src[i] >> 16) & 0xFF];
            int g = lutG[(src[i] >> 8) & 0xFF];
            int b = lutB[src[i] & 0xFF];
            dst[i] = (255 << 24) | (r << 16) | (g << 8) | b;
        }
        return result;
    }

    //wyrównanie histogramu jasności: RGB -> YCbCr, wyrównanie Y, powrót do RGB
    //(barwy zostają zachowane, zmienia się tylko jasność)
    public static ImageModel equalizeLuminance(ImageModel source) {
        int[] src = source.getPixels();
        int[] lut = equalizationLut(Histogram.compute(source, Histogram.Channel.LUMINANCE));

        ImageModel result = new ImageModel(source.getWidth(), source.getHeight());
        int[] dst = result.getPixels();

        for (int i = 0; i < src.length; i++) {
            int r = (src[i] >> 16) & 0xFF;
            int g = (src[i] >> 8) & 0xFF;
            int b = src[i] & 0xFF;

            double y = 0.299 * r + 0.587 * g + 0.114 * b;
            double cb = 128 - 0.168736 * r - 0.331264 * g + 0.5 * b;
            double cr = 128 + 0.5 * r - 0.418688 * g - 0.081312 * b;

            int yIndex = Math.max(0, Math.min(255, (int) Math.round(y)));
            double newY = lut[yIndex];

            int newR = clamp(newY + 1.402 * (cr - 128));
            int newG = clamp(newY - 0.344136 * (cb - 128) - 0.714136 * (cr - 128));
            int newB = clamp(newY + 1.772 * (cb - 128));

            dst[i] = (255 << 24) | (newR << 16) | (newG << 8) | newB;
        }
        return result;
    }

    private static int clamp(double v) {
        return Math.max(0, Math.min(255, (int) Math.round(v)));
    }

    public static ImageModel darkenForTest(ImageModel source) {
        int[] srcPixels = source.getPixels();
        ImageModel result = new ImageModel(source.getWidth(), source.getHeight());
        int[] dstPixels = result.getPixels();

        for (int i = 0; i < srcPixels.length; i++) {
            int pixel = srcPixels[i];
            int r = ((pixel >> 16) & 0xFF) / 4;
            int g = ((pixel >> 8) & 0xFF) / 4;
            int b = (pixel & 0xFF) / 4;
            dstPixels[i] = (255 << 24) | (r << 16) | (g << 8) | b;
        }
        return result;
    }
}