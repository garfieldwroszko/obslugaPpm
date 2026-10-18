package pl.edu.project.project.io;

import pl.edu.project.project.model.ImageModel;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Iterator;

public class JPEGHandler {

    /**
     * Wczytuje plik JPEG i konwertuje go do naszego wewnętrznego ImageModel.
     */
    public static ImageModel loadJPEG(File file) throws ImageLoadException {
        if (!file.exists()) {
            throw new ImageLoadException("Plik nie istnieje: " + file.getName());
        }
        if (!file.canRead()) {
            throw new ImageLoadException("Brak uprawnień do odczytu pliku: " + file.getName());
        }

        try {
            BufferedImage bufferedImage = ImageIO.read(file);
            if (bufferedImage == null) {
                throw new ImageLoadException(
                        "Nie udało się odczytać pliku JPEG.\n" +
                                "Plik może być uszkodzony lub nie jest prawdziwym plikiem JPEG."
                );
            }

            int width = bufferedImage.getWidth();
            int height = bufferedImage.getHeight();
            ImageModel image = new ImageModel(width, height);
            int[] pixels = image.getPixels();
            bufferedImage.getRGB(0, 0, width, height, pixels, 0, width);

            return image;
        } catch (IOException e) {
            throw new ImageLoadException("Błąd odczytu JPEG: " + e.getMessage(), e);
        }
    }

    /**
     * Zapisuje ImageModel do pliku JPEG z określoną jakością kompresji.
     * @param image obraz do zapisania
     * @param file plik docelowy
     * @param quality jakość od 0.0 (maksymalna kompresja) do 1.0 (najlepsza jakość)
     */
    public static void saveJPEG(ImageModel image, File file, float quality) throws IOException {
        int width = image.getWidth();
        int height = image.getHeight();

        // 1. Konwertujemy nasz int[] ARGB na BufferedImage
        BufferedImage bufferedImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        bufferedImage.setRGB(0, 0, width, height, image.getPixels(), 0, width);

        // 2. Znajdujemy writer dla formatu JPEG
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        if (!writers.hasNext()) {
            throw new IOException("Brak dostępnego writera JPEG w systemie.");
        }
        ImageWriter writer = writers.next();

        // 3. Ustawiamy parametry kompresji
        ImageWriteParam param = writer.getDefaultWriteParam();
        if (param.canWriteCompressed()) {
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            // Jakość: 0.0 – maksymalna kompresja, 1.0 – brak kompresji
            param.setCompressionQuality(quality);
        }

        // 4. Zapisujemy do pliku
        try (ImageOutputStream outputStream = ImageIO.createImageOutputStream(file)) {
            writer.setOutput(outputStream);
            IIOImage ioImage = new IIOImage(bufferedImage, null, null);
            writer.write(null, ioImage, param);
        } finally {
            writer.dispose();
        }
    }
}