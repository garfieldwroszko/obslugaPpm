package pl.edu.project.project.controller;

import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextInputDialog;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import pl.edu.project.project.io.ImageLoadException;
import pl.edu.project.project.io.JPEGHandler;
import pl.edu.project.project.io.PPMHandler;
import pl.edu.project.project.model.ImageModel;
import pl.edu.project.project.processing.Histogram;
import pl.edu.project.project.processing.Histogram.Channel;
import pl.edu.project.project.processing.ImageConverter;
import pl.edu.project.project.processing.ImageProcessor;
import pl.edu.project.project.processing.Thresholding;
import pl.edu.project.project.view.HistogramWindow;

import java.io.File;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

public class MainController {

    private static final List<Channel> ALL_CHANNELS =
            List.of(Channel.RED, Channel.GREEN, Channel.BLUE, Channel.LUMINANCE);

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
    private ImageModel originalImageModel;
    private ImageModel preBinarizationModel;
    private boolean lastOperationWasBinarization;
    private HistogramWindow histogramWindow;
    private double dragStartX;
    private double dragStartY;
    private double translateStartX;
    private double translateStartY;

    @FXML
    public void initialize() {
        statusLabel.setText("Gotowy. Wybierz Plik -> Otwórz PPM/JPEG.");

        imageContainer.widthProperty().addListener((obs, oldV, newV) -> centerImage());
        imageContainer.heightProperty().addListener((obs, oldV, newV) -> centerImage());
    }

    public void setPrimaryStage(Stage primaryStage) {
        this.primaryStage = primaryStage;
    }

    @FXML
    private void handleOpenPPM() {
        File file = chooseFile("Otwórz plik PPM", "Pliki PPM", "*.ppm");
        if (file == null) return;

        try {
            statusLabel.setText("Wczytywanie: " + file.getName() + "...");
            loadNewImage(PPMHandler.loadPPM(file), file.getName());
        } catch (ImageLoadException e) {
            showError("Błąd wczytywania PPM", e.getMessage());
            statusLabel.setText("Błąd wczytywania PPM.");
        }
    }

    @FXML
    private void handleOpenJPEG() {
        File file = chooseFile("Otwórz plik JPEG", "Pliki JPEG", "*.jpg", "*.jpeg");
        if (file == null) return;

        try {
            statusLabel.setText("Wczytywanie: " + file.getName() + "...");
            loadNewImage(JPEGHandler.loadJPEG(file), file.getName());
        } catch (ImageLoadException e) {
            showError("Błąd wczytywania JPEG", e.getMessage());
            statusLabel.setText("Błąd wczytywania JPEG.");
        }
    }

    private File chooseFile(String title, String description, String... extensions) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle(title);
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(description, extensions));
        return fileChooser.showOpenDialog(primaryStage);
    }

    private void loadNewImage(ImageModel model, String fileName) {
        currentImageModel = model;
        originalImageModel = model;
        preBinarizationModel = null;
        lastOperationWasBinarization = false;

        displayModel(model, true);
        statusLabel.setText("Wczytano: " + fileName +
                " (" + model.getWidth() + "x" + model.getHeight() + ")");

        if (histogramWindow != null && histogramWindow.isShowing()) {
            histogramWindow.show("Histogram", model, null, ALL_CHANNELS, null);
        }
    }

    @FXML
    private void handleSaveJPEG() {
        if (!requireImage()) return;
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Zapisz jako JPEG");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Pliki JPEG", "*.jpg")
        );
        fileChooser.setInitialFileName("output.jpg");

        File file = fileChooser.showSaveDialog(primaryStage);
        if (file == null) return;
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

        int qualityPercent = Integer.parseInt(result.get().split(" ")[0]);
        float quality = qualityPercent / 100.0f;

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
    private void handleRestoreOriginal() {
        if (!requireImage()) return;
        currentImageModel = originalImageModel;
        preBinarizationModel = null;
        lastOperationWasBinarization = false;
        displayModel(currentImageModel, true);
        statusLabel.setText("Przywrócono oryginalny obraz.");
        if (histogramWindow != null && histogramWindow.isShowing()) {
            histogramWindow.show("Histogram", currentImageModel, null, ALL_CHANNELS, null);
        }
    }

    @FXML
    private void handleExit() {
        System.exit(0);
    }


    @FXML
    private void handleShowHistogram() {
        if (!requireImage()) return;
        getHistogramWindow().show("Histogram", currentImageModel, null, ALL_CHANNELS, null);
    }

    @FXML
    private void handleScaleColors() {
        applyHistogramOperation("Rozszerzenie histogramu", ImageProcessor::scaleColorsLinear);
    }

    @FXML
    private void handleEqualizeRGB() {
        applyHistogramOperation("Wyrównanie histogramu (R, G, B osobno)", ImageProcessor::equalizeRGB);
    }

    @FXML
    private void handleEqualizeLuminance() {
        applyHistogramOperation("Wyrównanie histogramu (jasność)", ImageProcessor::equalizeLuminance);
    }

    @FXML
    private void handleDarken() {
        applyHistogramOperation("Test: ściemnienie obrazu", ImageProcessor::darkenForTest);
    }

    private void applyHistogramOperation(String name, UnaryOperator<ImageModel> operation) {
        if (!requireImage()) return;
        try {
            statusLabel.setText(name + "...");
            ImageModel before = currentImageModel;
            ImageModel after = operation.apply(before);

            currentImageModel = after;
            lastOperationWasBinarization = false;
            displayModel(after, true);

            getHistogramWindow().show(name, before, after, ALL_CHANNELS, null);
            statusLabel.setText("Wykonano: " + name + ".");
        } catch (Exception e) {
            e.printStackTrace();
            showError("Błąd", e.getMessage());
        }
    }

    @FXML
    private void handleThresholdManual() {
        if (!requireImage()) return;

        ImageModel source = getBinarizationSource();
        int w = source.getWidth();
        int h = source.getHeight();
        int[] gray = Histogram.toGray(source);
        int initial = 128;

        Slider slider = new Slider(0, 255, initial);
        slider.setShowTickLabels(true);
        slider.setShowTickMarks(true);
        slider.setMajorTickUnit(64);
        slider.setMinorTickCount(3);
        slider.setBlockIncrement(1);
        slider.setPrefWidth(360);

        Spinner<Integer> spinner = new Spinner<>(0, 255, initial);
        spinner.setEditable(true);

        final int[] chosen = {initial};

        slider.valueProperty().addListener((obs, oldV, newV) -> {
            int t = (int) Math.round(newV.doubleValue());
            if (t == chosen[0]) return;
            chosen[0] = t;
            if (spinner.getValue() != t) {
                spinner.getValueFactory().setValue(t);
            }
            imageView.setImage(ImageConverter.toJavaFXImage(Thresholding.binarize(gray, w, h, t)));
        });
        spinner.valueProperty().addListener((obs, oldV, newV) -> {
            if (newV != null && newV != chosen[0]) {
                slider.setValue(newV);
            }
        });

        imageView.setImage(ImageConverter.toJavaFXImage(Thresholding.binarize(gray, w, h, initial)));

        VBox content = new VBox(10,
                new Label("Piksele o jasności ≤ T będą czarne, pozostałe białe."),
                slider,
                spinner);
        content.setPadding(new Insets(10));

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(primaryStage);
        dialog.setTitle("Binaryzacja – próg ręczny");
        dialog.setHeaderText("Ustaw próg T (0–255)");
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            commitSpinnerText(spinner);
            applyThreshold("próg ręczny", spinner.getValue(), source);
        } else {
            displayModel(currentImageModel, false);
        }
    }

    @FXML
    private void handleThresholdPercentBlack() {
        if (!requireImage()) return;

        TextInputDialog dialog = new TextInputDialog("50");
        dialog.initOwner(primaryStage);
        dialog.setTitle("Procentowa selekcja czarnego");
        dialog.setHeaderText("Jaki procent pikseli ma być czarny?");
        dialog.setContentText("Procent (0–100):");

        Optional<String> input = dialog.showAndWait();
        if (input.isEmpty()) return;

        double percent;
        try {
            percent = Double.parseDouble(input.get().trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            showError("Błędna wartość", "Podaj liczbę z zakresu 0–100.");
            return;
        }
        if (percent < 0 || percent > 100) {
            showError("Błędna wartość", "Podaj liczbę z zakresu 0–100.");
            return;
        }

        ImageModel source = getBinarizationSource();
        int[] hist = Histogram.compute(source, Channel.LUMINANCE);
        int t = Thresholding.percentBlack(hist, percent);
        applyThreshold(String.format("procentowa selekcja czarnego (%.1f%%)", percent), t, source);
    }

    @FXML
    private void handleThresholdMeanIterative() {
        applyAutomaticThreshold("selekcja iteratywna średniej", Thresholding::meanIterative);
    }

    @FXML
    private void handleThresholdEntropy() {
        applyAutomaticThreshold("selekcja entropii", Thresholding::entropy);
    }

    @FXML
    private void handleThresholdMinimumError() {
        applyAutomaticThreshold("błąd minimalny", Thresholding::minimumError);
    }

    @FXML
    private void handleThresholdFuzzy() {
        applyAutomaticThreshold("rozmyty błąd minimalny", Thresholding::fuzzyMinimumError);
    }

    @FXML
    private void handleCompareThresholds() {
        if (!requireImage()) return;
        int[] hist = Histogram.compute(getBinarizationSource(), Channel.LUMINANCE);

        String text = String.format(
                "Procentowa selekcja czarnego (50%%):  T = %d%n" +
                        "Selekcja iteratywna średniej:        T = %d%n" +
                        "Selekcja entropii:                   T = %d%n" +
                        "Błąd minimalny:                      T = %d%n" +
                        "Rozmyty błąd minimalny:              T = %d",
                Thresholding.percentBlack(hist, 50),
                Thresholding.meanIterative(hist),
                Thresholding.entropy(hist),
                Thresholding.minimumError(hist),
                Thresholding.fuzzyMinimumError(hist));

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(primaryStage);
        alert.setTitle("Porównanie progów");
        alert.setHeaderText("Progi wyznaczone przez metody automatyczne");
        Label label = new Label(text);
        label.setStyle("-fx-font-family: monospace;");
        alert.getDialogPane().setContent(label);
        alert.showAndWait();
    }

    private interface ThresholdMethod {
        int compute(int[] histogram);
    }

    private void applyAutomaticThreshold(String name, ThresholdMethod method) {
        if (!requireImage()) return;
        ImageModel source = getBinarizationSource();
        int[] hist = Histogram.compute(source, Channel.LUMINANCE);
        applyThreshold(name, method.compute(hist), source);
    }

    private void applyThreshold(String methodName, int threshold, ImageModel source) {
        try {
            ImageModel result = Thresholding.binarize(source, threshold);

            preBinarizationModel = source;
            lastOperationWasBinarization = true;
            currentImageModel = result;
            displayModel(result, false);

            getHistogramWindow().show("Binaryzacja – " + methodName,
                    source, null, List.of(Channel.LUMINANCE), threshold);
            statusLabel.setText("Binaryzacja (" + methodName + "): T = " + threshold);
        } catch (Exception e) {
            e.printStackTrace();
            showError("Błąd binaryzacji", e.getMessage());
        }
    }

    private ImageModel getBinarizationSource() {
        if (lastOperationWasBinarization && preBinarizationModel != null) {
            return preBinarizationModel;
        }
        return currentImageModel;
    }

    private static void commitSpinnerText(Spinner<Integer> spinner) {
        String text = spinner.getEditor().getText();
        try {
            int v = Integer.parseInt(text.trim());
            spinner.getValueFactory().setValue(Math.max(0, Math.min(255, v)));
        } catch (NumberFormatException ignored) {
        }
    }


    private void displayModel(ImageModel model, boolean resetZoom) {
        Image fxImage = ImageConverter.toJavaFXImage(model);
        imageView.setImage(fxImage);
        if (resetZoom) {
            resetView();
        } else {
            centerImage();
        }
    }

    private HistogramWindow getHistogramWindow() {
        if (histogramWindow == null) {
            histogramWindow = new HistogramWindow(primaryStage);
        }
        return histogramWindow;
    }

    private boolean requireImage() {
        if (currentImageModel == null) {
            showError("Brak obrazu", "Najpierw wczytaj jakiś obraz.");
            return false;
        }
        return true;
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void centerImage() {
        if (imageView.getImage() == null) return;
        double imgW = imageView.getImage().getWidth();
        double imgH = imageView.getImage().getHeight();
        imageView.setLayoutX((imageContainer.getWidth() - imgW) / 2);
        imageView.setLayoutY((imageContainer.getHeight() - imgH) / 2);
    }

    private void resetView() {
        imageView.setScaleX(1.0);
        imageView.setScaleY(1.0);
        imageView.setTranslateX(0);
        imageView.setTranslateY(0);
        centerImage();
    }

    @FXML
    private void handleScroll(ScrollEvent event) {
        double zoomFactor = 1.05;
        if (event.getDeltaY() < 0) {
            zoomFactor = 1 / zoomFactor;
        }

        double oldScale = imageView.getScaleX();
        double newScale = oldScale * zoomFactor;

        if (newScale < 0.05 || newScale > 50) {
            return;
        }

        double pivotX = imageContainer.getWidth() / 2;
        double pivotY = imageContainer.getHeight() / 2;

        Point2D pivotInImage = imageView.parentToLocal(pivotX, pivotY);

        imageView.setScaleX(newScale);
        imageView.setScaleY(newScale);

        Point2D newPivotInParent = imageView.localToParent(pivotInImage);

        double dx = pivotX - newPivotInParent.getX();
        double dy = pivotY - newPivotInParent.getY();

        imageView.setTranslateX(imageView.getTranslateX() + dx);
        imageView.setTranslateY(imageView.getTranslateY() + dy);

        event.consume();
    }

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
}
