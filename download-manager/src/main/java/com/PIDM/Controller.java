package com.PIDM;

import javafx.concurrent.Task;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class Controller {

    @FXML
    private TextField urlTextField;
    @FXML
    private Button downloadButton;
    @FXML
    private VBox downloadsVBox;
    @FXML
    private ToggleButton themeToggleButton;
    @FXML
    private VBox rootVBox;

    private ExecutorService executorService;
    private static final int MAX_CONCURRENT_DOWNLOADS = 3;
    private static final int MAX_SEGMENTS_PER_DOWNLOAD = 5;

    private boolean isDarkMode = false;

    private List<DownloadMetadata> downloadList;
    private static final String DOWNLOAD_METADATA_FILE = "downloads.json";

    @FXML
    public void initialize() {
        executorService = Executors.newFixedThreadPool(MAX_CONCURRENT_DOWNLOADS);

        downloadList = loadDownloads();
        for (DownloadMetadata metadata : downloadList) {
            addDownloadItem(metadata);
            if (metadata.getStatus() == DownloadStatus.DOWNLOADING || metadata.getStatus() == DownloadStatus.PAUSED) {
                metadata.setStatus(DownloadStatus.PENDING);
                DownloadTask downloadTask = new DownloadTask(metadata, MAX_SEGMENTS_PER_DOWNLOAD);
                executorService.submit(downloadTask);
            }
        }

        Platform.runLater(() -> {
            applyTheme("light-mode");
            themeToggleButton.setText("Switch to Dark Mode");
        });

        themeToggleButton.setOnAction(event -> toggleTheme());
    }

    @FXML
    private void handleDownloadButton() {
        String urlString = urlTextField.getText().trim();
        if (urlString.isEmpty()) {
            System.out.println("Please enter a URL.");
            return;
        }

        try {
            URL url = new URL(urlString);
            String fileName = Paths.get(url.getPath()).getFileName().toString();
            if (fileName.isEmpty() || fileName.equals("/")) {
                fileName = "downloaded_file_" + System.currentTimeMillis();
            }

            Optional<DownloadMetadata> existingDownload = downloadList.stream()
                    .filter(d -> d.getUrl().equals(urlString))
                    .findFirst();

            if (existingDownload.isPresent()) {
                System.out.println("Download for this URL already exists. Resuming if possible.");
                return;
            }

            DirectoryChooser directoryChooser = new DirectoryChooser();
            directoryChooser.setTitle("Select Download Location");
            File selectedDirectory = directoryChooser.showDialog(downloadButton.getScene().getWindow());

            if (selectedDirectory != null) {
                File outputFile = new File(selectedDirectory, fileName);

                DownloadMetadata newMetadata = new DownloadMetadata(urlString, outputFile.getAbsolutePath(), 0, 0, DownloadStatus.PENDING);
                downloadList.add(newMetadata);
                saveDownloads();

                addDownloadItem(newMetadata);
                DownloadTask downloadTask = new DownloadTask(newMetadata, MAX_SEGMENTS_PER_DOWNLOAD);
                executorService.submit(downloadTask);
            } else {
                System.out.println("Download location not selected.");
            }

        } catch (MalformedURLException e) {
            System.err.println("Invalid URL: " + urlString + " - " + e.getMessage());
        }
    }

    private void addDownloadItem(DownloadMetadata metadata) {
        VBox downloadItem = new VBox(5);
        downloadItem.getStyleClass().add("download-item");

        Label nameLabel = new Label("File: " + Paths.get(metadata.getFilePath()).getFileName().toString());
        nameLabel.getStyleClass().add("download-item-label");
        
        Label urlLabel = new Label("URL: " + metadata.getUrl());
        urlLabel.getStyleClass().add("download-item-label");
        
        ProgressBar progressBar = new ProgressBar(0);
        progressBar.setPrefWidth(450);
        progressBar.getStyleClass().add("download-progress-bar");
        
        Label statusLabel = new Label("Status: " + metadata.getStatus().toString());
        statusLabel.getStyleClass().add("download-item-status");
        
        Label speedLabel = new Label("Speed: 0 KB/s");
        speedLabel.getStyleClass().add("download-item-info");
        
        Label etaLabel = new Label("ETA: Calculating...");
        etaLabel.getStyleClass().add("download-item-info");

        Button cancelButton = new Button("Cancel");
        cancelButton.getStyleClass().add("cancel-button");
        
        Button deleteButton = new Button("Delete");
        deleteButton.getStyleClass().add("delete-button");

        DownloadTask task = new DownloadTask(metadata, MAX_SEGMENTS_PER_DOWNLOAD);

        if (metadata.getTotalSize() > 0) {
            double progress = (double) metadata.getDownloadedBytes() / metadata.getTotalSize();
            progressBar.setProgress(progress);
        } else {
            progressBar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        }

        task.progressProperty().addListener((obs, oldVal, newVal) -> {
            Platform.runLater(() -> {
                progressBar.setProgress(newVal.doubleValue());
                if (metadata.getTotalSize() > 0) {
                    metadata.setDownloadedBytes((long) (newVal.doubleValue() * metadata.getTotalSize()));
                }
                saveDownloads();
            });
        });

        task.messageProperty().addListener((obs, oldVal, newVal) -> {
            Platform.runLater(() -> {
                statusLabel.setText(newVal);
                if (newVal != null && newVal.startsWith("Status: ")) {
                    String statusStr = newVal.substring("Status: ".length());
                    try {
                        metadata.setStatus(DownloadStatus.valueOf(statusStr.toUpperCase().replace(" ", "_").replace(".", "")));
                    } catch (IllegalArgumentException e) {
                        // Ignore if status string doesn't match enum
                    }
                }
                saveDownloads();
            });
        });

        task.speedProperty().addListener((obs, oldVal, newVal) -> {
            Platform.runLater(() -> speedLabel.setText(newVal));
        });

        task.etaProperty().addListener((obs, oldVal, newVal) -> {
            Platform.runLater(() -> etaLabel.setText(newVal));
        });

        cancelButton.setOnAction(event -> {
            task.cancel();
            cancelButton.setDisable(true);
            metadata.setStatus(DownloadStatus.CANCELLED);
            saveDownloads();
        });
        
        deleteButton.setOnAction(event -> {
            removeDownloadItem(downloadItem, metadata);
        });

        if (metadata.getStatus() == DownloadStatus.COMPLETED || 
            metadata.getStatus() == DownloadStatus.FAILED || 
            metadata.getStatus() == DownloadStatus.CANCELLED) {
            cancelButton.setDisable(true);
        }

        HBox controls = new HBox(10, progressBar, cancelButton, deleteButton);
        controls.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        downloadItem.getChildren().addAll(nameLabel, urlLabel, controls, statusLabel, speedLabel, etaLabel);
        downloadsVBox.getChildren().add(downloadItem);

        task.setOnSucceeded(event -> {
            System.out.println("Download of " + metadata.getFilePath() + " completed.");
            metadata.setStatus(DownloadStatus.COMPLETED);
            saveDownloads();
            cancelButton.setDisable(true);
        });
        
        task.setOnFailed(event -> {
            System.err.println("Download of " + metadata.getFilePath() + " failed: " + task.getException().getMessage());
            metadata.setStatus(DownloadStatus.FAILED);
            saveDownloads();
            cancelButton.setDisable(true);
        });
        
        task.setOnCancelled(event -> {
            System.out.println("Download of " + metadata.getFilePath() + " cancelled.");
            metadata.setStatus(DownloadStatus.CANCELLED);
            saveDownloads();
            cancelButton.setDisable(true);
        });

        if (metadata.getStatus() == DownloadStatus.PENDING || 
            metadata.getStatus() == DownloadStatus.DOWNLOADING) {
            executorService.submit(task);
        }
    }
    
    private void removeDownloadItem(VBox downloadItem, DownloadMetadata metadata) {
        Task<Void> removeTask = new Task<Void>() {
            @Override
            protected Void call() throws Exception {
                if (metadata.getStatus() == DownloadStatus.DOWNLOADING) {
                    metadata.setStatus(DownloadStatus.CANCELLED);
                }
                
                Platform.runLater(() -> {
                    downloadsVBox.getChildren().remove(downloadItem);
                    downloadList.remove(metadata);
                    saveDownloads();
                });
                
                return null;
            }
        };
        
        new Thread(removeTask).start();
    }

    private void toggleTheme() {
        if (rootVBox != null) {
            if (isDarkMode) {
                applyTheme("light-mode");
                themeToggleButton.setText("Switch to Dark Mode");
            } else {
                applyTheme("dark-mode");
                themeToggleButton.setText("Switch to Light Mode");
            }
            isDarkMode = !isDarkMode;
        }
    }

    private void applyTheme(String themeClass) {
        if (rootVBox != null) {
            rootVBox.getStyleClass().remove("light-mode");
            rootVBox.getStyleClass().remove("dark-mode");
            rootVBox.getStyleClass().add(themeClass);
        }
    }

    private List<DownloadMetadata> loadDownloads() {
        Gson gson = new Gson();
        File file = new File(DOWNLOAD_METADATA_FILE);
        if (file.exists()) {
            try (FileReader reader = new FileReader(file)) {
                Type listType = new TypeToken<ArrayList<DownloadMetadata>>(){}.getType();
                List<DownloadMetadata> loadedList = gson.fromJson(reader, listType);
                return loadedList != null ? loadedList : new ArrayList<>();
            } catch (IOException e) {
                System.err.println("Error loading downloads: " + e.getMessage());
            }
        }
        return new ArrayList<>();
    }

    private void saveDownloads() {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        File file = new File(DOWNLOAD_METADATA_FILE);
        try (FileWriter writer = new FileWriter(file)) {
            gson.toJson(downloadList, writer);
        } catch (IOException e) {
            System.err.println("Error saving downloads: " + e.getMessage());
        }
    }

    public void shutdown() {
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
        }
        saveDownloads();
    }
}