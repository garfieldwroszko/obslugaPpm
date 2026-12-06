package pl.edu.project.project.view;

import javafx.geometry.Insets;
import javafx.geometry.VPos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.GridPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import javafx.stage.Stage;
import javafx.stage.Window;
import pl.edu.project.project.model.ImageModel;
import pl.edu.project.project.processing.Histogram;
import pl.edu.project.project.processing.Histogram.Channel;

import java.util.List;

/**
 * Osobne okno z histogramami. Pokazuje obraz "przed" i opcjonalnie "po"
 * (dwie kolumny) oraz opcjonalnie zaznacza próg binaryzacji.
 * Jedno okno jest używane wielokrotnie - kolejne wywołania podmieniają treść.
 */
public class HistogramWindow {

    private static final int CANVAS_W = 300;
    private static final int CANVAS_H = 140;

    private final Stage stage = new Stage();
    private final GridPane grid = new GridPane();

    public HistogramWindow(Window owner) {
        stage.initOwner(owner);
        stage.setTitle("Histogram");
        grid.setHgap(12);
        grid.setVgap(8);
        grid.setPadding(new Insets(10));
        grid.setStyle("-fx-background-color: #2b2b2b;");
        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: #2b2b2b;");
        stage.setScene(new Scene(scroll));
    }

    public boolean isShowing() {
        return stage.isShowing();
    }

    /**
     * @param before    obraz przed operacją (wymagany)
     * @param after     obraz po operacji albo null, gdy pokazujemy tylko jeden obraz
     * @param channels  które kanały narysować (wiersze)
     * @param threshold próg do zaznaczenia na histogramie jasności albo null
     */
    public void show(String title, ImageModel before, ImageModel after,
                     List<Channel> channels, Integer threshold) {
        grid.getChildren().clear();
        stage.setTitle(title);

        int col = 0;
        addColumn(after != null ? "Przed" : "Obraz", before, channels, threshold, col++);
        if (after != null) {
            addColumn("Po", after, channels, null, col);
        }

        stage.sizeToScene();
        if (!stage.isShowing()) {
            stage.show();
        }
        stage.toFront();
    }

    private void addColumn(String header, ImageModel image, List<Channel> channels,
                           Integer threshold, int col) {
        Label headerLabel = new Label(header);
        headerLabel.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");
        grid.add(headerLabel, col, 0);

        int row = 1;
        for (Channel channel : channels) {
            int[] hist = Histogram.compute(image, channel);
            Integer t = channel == Channel.LUMINANCE ? threshold : null;
            grid.add(drawHistogram(hist, channel, t), col, row++);
        }
    }

    private Canvas drawHistogram(int[] hist, Channel channel, Integer threshold) {
        Canvas canvas = new Canvas(CANVAS_W, CANVAS_H);
        GraphicsContext gc = canvas.getGraphicsContext2D();

        double left = 4, right = 4, top = 18, bottom = 16;
        double plotW = CANVAS_W - left - right;
        double plotH = CANVAS_H - top - bottom;

        gc.setFill(Color.web("#1e1e1e"));
        gc.fillRect(0, 0, CANVAS_W, CANVAS_H);

        int max = 0;
        long n = 0;
        int min = -1, maxLevel = -1;
        for (int i = 0; i < hist.length; i++) {
            max = Math.max(max, hist[i]);
            n += hist[i];
            if (hist[i] > 0) {
                if (min < 0) min = i;
                maxLevel = i;
            }
        }

        gc.setFill(colorFor(channel));
        double barW = plotW / hist.length;
        if (max > 0) {
            for (int i = 0; i < hist.length; i++) {
                double h = (double) hist[i] / max * plotH;
                gc.fillRect(left + i * barW, top + plotH - h, Math.max(1, barW), h);
            }
        }

        //oś i podpisy 0 / 255
        gc.setStroke(Color.GRAY);
        gc.strokeLine(left, top + plotH + 0.5, left + plotW, top + plotH + 0.5);
        gc.setFill(Color.LIGHTGRAY);
        gc.setFont(Font.font(10));
        gc.setTextBaseline(VPos.TOP);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.fillText("0", left, top + plotH + 2);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.fillText("255", left + plotW, top + plotH + 2);

        //nagłówek panelu: kanał i zakres wartości
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.WHITE);
        String info = channel.getLabel() + "   zakres: " + (min < 0 ? "-" : min + "–" + maxLevel);
        gc.fillText(info, left, 2);

        if (threshold != null) {
            double x = left + (threshold + 0.5) * barW;
            gc.setStroke(Color.ORANGERED);
            gc.setLineWidth(2);
            gc.strokeLine(x, top, x, top + plotH);
            long black = 0;
            for (int i = 0; i <= threshold && i < hist.length; i++) black += hist[i];
            gc.setFill(Color.ORANGERED);
            gc.setTextAlign(TextAlignment.RIGHT);
            gc.fillText(String.format("T = %d  (czarne: %.1f%%)", threshold,
                    n == 0 ? 0.0 : 100.0 * black / n), left + plotW, 2);
        }
        return canvas;
    }

    private static Color colorFor(Channel channel) {
        return switch (channel) {
            case RED -> Color.web("#e05555");
            case GREEN -> Color.web("#55c060");
            case BLUE -> Color.web("#5a8ae0");
            case LUMINANCE -> Color.web("#d0d0d0");
        };
    }
}
