package pl.edu.project.project.io;

public class ImageLoadException extends Exception {
    public ImageLoadException(String message) {
        super(message);
    }

    public ImageLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}