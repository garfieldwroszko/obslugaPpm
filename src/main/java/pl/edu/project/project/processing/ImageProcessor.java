package pl.edu.project.project.processing;

import pl.edu.project.project.model.ImageModel;

public class ImageProcessor {

    /**
     * Wykonuje liniowe skalowanie kolorów (rozciąganie histogramu).
     * Dla każdego kanału R, G, B niezależnie znajduje min i max,
     * a następnie rozciąga wartości do zakresu 0-255.
     *
     * @param source obraz źródłowy
     * @return NOWY obraz (nie modyfikuje źródłowego)
     */
    public static ImageModel scaleColorsLinear(ImageModel source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int[] srcPixels = source.getPixels();

        // 1. Znajdź min i max dla każdego kanału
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

        // 2. Oblicz współczynniki skalowania (a * x + b)
        double scaleR = (maxR == minR) ? 1.0 : 255.0 / (maxR - minR);
        double scaleG = (maxG == minG) ? 1.0 : 255.0 / (maxG - minG);
        double scaleB = (maxB == minB) ? 1.0 : 255.0 / (maxB - minB);

        // 3. Utwórz nowy obraz i przeskaluj piksele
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

            // Zabezpieczenie przed przekroczeniem zakresu
            newR = Math.max(0, Math.min(255, newR));
            newG = Math.max(0, Math.min(255, newG));
            newB = Math.max(0, Math.min(255, newB));

            dstPixels[i] = (255 << 24) | (newR << 16) | (newG << 8) | newB;
        }

        return result;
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