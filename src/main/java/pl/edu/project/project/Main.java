package pl.edu.project.project;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import pl.edu.project.project.controller.MainController;

import java.io.IOException;

public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {
        try {
            FXMLLoader loader = new FXMLLoader(Main.class.getResource("main-view.fxml"));
            BorderPane root = loader.load();

            //pobranie kontroler i przekazujemy mu Stage
            MainController controller = loader.getController();
            controller.setPrimaryStage(primaryStage);

            Scene scene = new Scene(root, 1024, 768);
            primaryStage.setTitle("Projekt #5 - Histogram i binaryzacja");
            primaryStage.setScene(scene);
            primaryStage.show();

        } catch (IOException e) {
            e.printStackTrace();
            System.err.println("Nie udało się załadować pliku FXML.");
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}