package pl.edu.project.project.model;

public class ImageModel {
    private int width;
    private int height;
    private int[] pixels; // Tablica pikseli w formacie ARGB

    public ImageModel(int width, int height) {
        this.width = width;
        this.height = height;
        this.pixels = new int[width * height];
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int[] getPixels() {
        return pixels;
    }

    // Metoda pomocnicza do ustawiania piksela
    public void setPixel(int x, int y, int r, int g, int b) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            // Składamy kolor w formacie ARGB (Alpha = 255, czyli pełne krycie)
            int argb = (255 << 24) | (r << 16) | (g << 8) | b;
            pixels[y * width + x] = argb;
        }
    }

    // Metoda pomocnicza do pobierania składowych koloru
    public int getRed(int x, int y) {
        return (pixels[y * width + x] >> 16) & 0xFF;
    }

    public int getGreen(int x, int y) {
        return (pixels[y * width + x] >> 8) & 0xFF;
    }

    public int getBlue(int x, int y) {
        return pixels[y * width + x] & 0xFF;
    }
}