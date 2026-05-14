package com.PIDM;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class Main extends Application {

    @Override
    public void start(Stage primaryStage) throws IOException {
        FXMLLoader loader = new FXMLLoader(
            getClass().getResource("/download_manager.fxml")
        );
        Parent root = loader.load();

        Controller controller = loader.getController();
        primaryStage.setOnCloseRequest(event -> controller.shutdown());

        primaryStage.setTitle("Advanced Download Manager");
        Scene scene = new Scene(root, 850, 650);

        scene.getStylesheets().add(
            getClass().getResource("/styles.css").toExternalForm()
        );

        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
