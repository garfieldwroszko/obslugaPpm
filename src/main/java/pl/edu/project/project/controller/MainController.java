package pl.edu.project.project.controller;
import pl.edu.project.project.io.ImageLoadException;
import javafx.fxml.FXML;
import javafx.geometry.Point2D;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import pl.edu.project.project.io.PPMHandler;
import pl.edu.project.project.model.ImageModel;
import pl.edu.project.project.processing.ImageConverter;
import pl.edu.project.project.io.JPEGHandler;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.TextInputDialog;
import java.util.Optional;
import java.io.File;
import pl.edu.project.project.processing.ImageProcessor;
public class MainController {

    @FXML
    private Pane imageContainer;

    @FXML
    private ImageView imageView;

    @FXML
    private Label statusLabel;

    @FXML
    private Label pixelInfoLabel;

    private Stage primaryStage;
    private ImageModel currentImageModel;

    private double dragStartX;
    private double dragStartY;
    private double translateStartX;
    private double translateStartY;

    @FXML
    public void initialize() {
        System.out.println("Kontroler zainicjalizowany.");
        statusLabel.setText("Gotowy. Wybierz Plik -> Otwórz PPM.");

        // Gdy kontener zmienia rozmiar, obraz musi zostać wycentrowany na nowo
        imageContainer.widthProperty().addListener((obs, oldV, newV) -> centerImage());
        imageContainer.heightProperty().addListener((obs, oldV, newV) -> centerImage());
    }

    public void setPrimaryStage(Stage primaryStage) {
        this.primaryStage = primaryStage;
    }

    // --- Wczytanie obrazu PPM ---
    @FXML
    private void handleOpenPPM() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Otwórz plik PPM");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Pliki PPM", "*.ppm")
        );

        File file = fileChooser.showOpenDialog(primaryStage);
        if (file == null) return;

        try {
            statusLabel.setText("Wczytywanie: " + file.getName() + "...");
            currentImageModel = PPMHandler.loadPPM(file);
            Image fxImage = ImageConverter.toJavaFXImage(currentImageModel);
            imageView.setImage(fxImage);
            resetView();
            statusLabel.setText("Wczytano: " + file.getName() +
                    " (" + currentImageModel.getWidth() + "x" + currentImageModel.getHeight() + ")");
        } catch (ImageLoadException e) {
            showError("Błąd wczytywania PPM", e.getMessage());
            statusLabel.setText("Błąd wczytywania PPM.");
        }
    }
    // --- Metoda pomocnicza: centruje obraz w kontenerze ---
    private void centerImage() {
        if (imageView.getImage() == null) return;
        double imgW = imageView.getImage().getWidth();
        double imgH = imageView.getImage().getHeight();
        imageView.setLayoutX((imageContainer.getWidth() - imgW) / 2);
        imageView.setLayoutY((imageContainer.getHeight() - imgH) / 2);
    }

    @FXML
    private void handleOpenJPEG() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Otwórz plik JPEG");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Pliki JPEG", "*.jpg", "*.jpeg")
        );

        File file = fileChooser.showOpenDialog(primaryStage);
        if (file == null) return;

        try {
            statusLabel.setText("Wczytywanie: " + file.getName() + "...");
            currentImageModel = JPEGHandler.loadJPEG(file);
            Image fxImage = ImageConverter.toJavaFXImage(currentImageModel);
            imageView.setImage(fxImage);
            resetView();
            statusLabel.setText("Wczytano JPEG: " + file.getName() +
                    " (" + currentImageModel.getWidth() + "x" + currentImageModel.getHeight() + ")");
        } catch (ImageLoadException e) {
            showError("Błąd wczytywania JPEG", e.getMessage());
            statusLabel.setText("Błąd wczytywania JPEG.");
        }
    }

    @FXML
    private void handleSaveJPEG() {
        if (currentImageModel == null) {
            showError("Brak obrazu", "Najpierw wczytaj jakiś obraz.");
            return;
        }

        // 1. Wybór pliku docelowego
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Zapisz jako JPEG");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Pliki JPEG", "*.jpg")
        );
        fileChooser.setInitialFileName("output.jpg");

        File file = fileChooser.showSaveDialog(primaryStage);
        if (file == null) return;

        // 2. Wybór stopnia kompresji
        // 0 = maksymalna kompresja (najgorsza jakość), 100 = najlepsza jakość
        ChoiceDialog<String> qualityDialog = new ChoiceDialog<>(
                "75 (domyślna)",
                "10 (bardzo słaba jakość, mały plik)",
                "25 (słaba)",
                "50 (średnia)",
                "75 (domyślna)",
                "90 (dobra)",
                "100 (najlepsza, duży plik)"
        );
        qualityDialog.setTitle("Kompresja JPEG");
        qualityDialog.setHeaderText("Wybierz stopień kompresji:");
        qualityDialog.setContentText("Jakość:");

        Optional<String> result = qualityDialog.showAndWait();
        if (result.isEmpty()) return;

        // Wyciągamy liczbę z wybranego stringa (np. "75 (domyślna)" -> 75)
        int qualityPercent = Integer.parseInt(result.get().split(" ")[0]);
        float quality = qualityPercent / 100.0f;

        // 3. Zapis
        try {
            statusLabel.setText("Zapisywanie: " + file.getName() + " (jakość: " + qualityPercent + "%)...");
            JPEGHandler.saveJPEG(currentImageModel, file, quality);
            statusLabel.setText("Zapisano: " + file.getName() + " (jakość: " + qualityPercent + "%)");
        } catch (Exception e) {
            e.printStackTrace();
            showError("Błąd zapisu JPEG", e.getMessage());
            statusLabel.setText("Błąd zapisu JPEG.");
        }
    }

    @FXML
    private void handleScaleColors() {
        if (currentImageModel == null) {
            showError("Brak obrazu", "Najpierw wczytaj jakiś obraz.");
            return;
        }

        try {
            statusLabel.setText("Skalowanie liniowe kolorów...");
            ImageModel scaled = ImageProcessor.scaleColorsLinear(currentImageModel);
            currentImageModel = scaled;

            Image fxImage = ImageConverter.toJavaFXImage(scaled);
            imageView.setImage(fxImage);

            imageView.setScaleX(1.0);
            imageView.setScaleY(1.0);
            imageView.setTranslateX(0);
            imageView.setTranslateY(0);
            centerImage();

            statusLabel.setText("Wykonano skalowanie liniowe kolorów.");
        } catch (Exception e) {
            e.printStackTrace();
            showError("Błąd", e.getMessage());
        }
    }

    @FXML
    private void handleExit() {
        System.exit(0);
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    // --- ZOOM ---
    // --- ZOOM (skalowanie względem środka kontenera) ---
    @FXML
    private void handleScroll(ScrollEvent event) {
        double zoomFactor = 1.05;
        if (event.getDeltaY() < 0) {
            zoomFactor = 1 / zoomFactor;
        }

        double oldScale = imageView.getScaleX();
        double newScale = oldScale * zoomFactor;

        // Ograniczenie zakresu zoomu
        if (newScale < 0.05 || newScale > 50) {
            return;
        }

        // 1. Pivot w układzie RODZICA (imageContainer) – środek kontenera
        double pivotX = imageContainer.getWidth() / 2;
        double pivotY = imageContainer.getHeight() / 2;

        // 2. Znajdź punkt w układzie LOKALNYM ImageView, który odpowiada pivotowi.
        //    (parentToLocal uwzględnia aktualny translate i scale ImageView)
        Point2D pivotInImage = imageView.parentToLocal(pivotX, pivotY);

        // 3. Zmień skalę
        imageView.setScaleX(newScale);
        imageView.setScaleY(newScale);

        // 4. Sprawdź, gdzie teraz znajduje się ten punkt w układzie rodzica
        Point2D newPivotInParent = imageView.localToParent(pivotInImage);

        // 5. Skoryguj translate, żeby pivot wrócił na swoje miejsce
        double dx = pivotX - newPivotInParent.getX();
        double dy = pivotY - newPivotInParent.getY();

        imageView.setTranslateX(imageView.getTranslateX() + dx);
        imageView.setTranslateY(imageView.getTranslateY() + dy);

        event.consume();
    }

    // --- PAN (przeciąganie) ---
    @FXML
    private void handleMousePressed(MouseEvent event) {
        dragStartX = event.getSceneX();
        dragStartY = event.getSceneY();
        translateStartX = imageView.getTranslateX();
        translateStartY = imageView.getTranslateY();
    }

    @FXML
    private void handleMouseDragged(MouseEvent event) {
        double deltaX = event.getSceneX() - dragStartX;
        double deltaY = event.getSceneY() - dragStartY;

        imageView.setTranslateX(translateStartX + deltaX);
        imageView.setTranslateY(translateStartY + deltaY);
    }

    // --- ODCZYT PIKSLI ---
    @FXML
    private void handleMouseMoved(MouseEvent event) {
        if (currentImageModel == null) return;


        Point2D localPoint = imageView.sceneToLocal(event.getSceneX(), event.getSceneY());

        int imageX = (int) localPoint.getX();
        int imageY = (int) localPoint.getY();

        if (imageX >= 0 && imageX < currentImageModel.getWidth() &&
                imageY >= 0 && imageY < currentImageModel.getHeight()) {

            int r = currentImageModel.getRed(imageX, imageY);
            int g = currentImageModel.getGreen(imageX, imageY);
            int b = currentImageModel.getBlue(imageX, imageY);

            pixelInfoLabel.setText("R: " + r + " G: " + g + " B: " + b +
                    " | X: " + imageX + " Y: " + imageY);
        } else {
            pixelInfoLabel.setText("R: - G: - B: -");
        }
    }
    @FXML
    private void handleDarken() {
        if (currentImageModel == null) {
            showError("Brak obrazu", "Najpierw wczytaj jakiś obraz.");
            return;
        }

        try {
            statusLabel.setText("Ściemnianie obrazu (test)...");
            ImageModel darkened = ImageProcessor.darkenForTest(currentImageModel);
            currentImageModel = darkened;

            Image fxImage = ImageConverter.toJavaFXImage(darkened);
            imageView.setImage(fxImage);

            imageView.setScaleX(1.0);
            imageView.setScaleY(1.0);
            imageView.setTranslateX(0);
            imageView.setTranslateY(0);
            centerImage();

            statusLabel.setText("Obraz ściemniony. Teraz użyj 'Skalowanie liniowe kolorów'.");
        } catch (Exception e) {
            e.printStackTrace();
            showError("Błąd", e.getMessage());
        }
    }
    private void resetView() {
        imageView.setScaleX(1.0);
        imageView.setScaleY(1.0);
        imageView.setTranslateX(0);
        imageView.setTranslateY(0);
        centerImage();
    }
}