package pl.edu.project.project.processing;

import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import pl.edu.project.project.model.ImageModel;

public class ImageConverter {

    public static WritableImage toJavaFXImage(ImageModel model) {
        int width = model.getWidth();
        int height = model.getHeight();
        int[] pixels = model.getPixels();

        WritableImage writableImage = new WritableImage(width, height);
        PixelWriter pixelWriter = writableImage.getPixelWriter();

        pixelWriter.setPixels(
                0, 0, width, height,
                javafx.scene.image.PixelFormat.getIntArgbInstance(),
                pixels, 0, width
        );

        return writableImage;
    }
}