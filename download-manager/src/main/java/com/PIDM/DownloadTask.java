package com.PIDM;

import javafx.concurrent.Task;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public class DownloadTask extends Task<Void> {
    private final DownloadMetadata metadata; 
    private final int numberOfSegments;
    private long totalFileSize = -1;
    private boolean rangeSupported = false;
    private final AtomicLong downloadedBytesAtomic;
    private final AtomicLong lastDownloadedBytes = new AtomicLong(0);
    private long lastUpdateTime = System.nanoTime();

    private final StringProperty speedProperty = new SimpleStringProperty("0 KB/s");
    private final StringProperty etaProperty = new SimpleStringProperty("Calculating...");

    private ExecutorService segmentExecutor;
    private List<Future<?>> segmentFutures = new ArrayList<>();

    public DownloadTask(DownloadMetadata metadata, int numberOfSegments) {
        this.metadata = metadata;
        this.numberOfSegments = numberOfSegments;
        this.downloadedBytesAtomic = new AtomicLong(metadata.getDownloadedBytes());
        updateMessage("Status: Initializing...");
    }

    public String getUrl() {
        return metadata.getUrl();
    }

    public StringProperty speedProperty() {
        return speedProperty;
    }

    public StringProperty etaProperty() {
        return etaProperty;
    }

    @Override
    protected Void call() throws Exception {
        Platform.runLater(() -> metadata.setStatus(DownloadStatus.DOWNLOADING));
        updateMessage("Status: Connecting to server...");
        HttpURLConnection connection = null;
        try {
            URL url = new URL(metadata.getUrl());
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("HEAD");
            connection.connect();

            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("Server returned HTTP error code: " + connection.getResponseCode());
            }

            totalFileSize = connection.getContentLengthLong();
            String acceptRanges = connection.getHeaderField("Accept-Ranges");
            rangeSupported = (acceptRanges != null && acceptRanges.equalsIgnoreCase("bytes"));

            Platform.runLater(() -> metadata.setTotalSize(totalFileSize));

            if (totalFileSize <= 0) {
                updateMessage("Status: Downloading (size unknown, multi-part not supported)...");
                rangeSupported = false;
            } else {
                updateMessage("Status: File size: " + formatBytes(totalFileSize));
            }

            File outputFile = new File(metadata.getFilePath());
            if (outputFile.exists() && downloadedBytesAtomic.get() > 0 && rangeSupported) {
                if (outputFile.length() > totalFileSize && totalFileSize > 0) {
                    try (RandomAccessFile raf = new RandomAccessFile(outputFile, "rw")) {
                        raf.setLength(totalFileSize);
                    }
                    downloadedBytesAtomic.set(totalFileSize);
                } else if (outputFile.length() < downloadedBytesAtomic.get()) {
                    downloadedBytesAtomic.set(outputFile.length());
                }
                updateMessage("Status: Resuming from " + formatBytes(downloadedBytesAtomic.get()));
            } else {
                try (RandomAccessFile raf = new RandomAccessFile(outputFile, "rw")) {
                    if (totalFileSize > 0) {
                        raf.setLength(totalFileSize);
                    }
                }
                downloadedBytesAtomic.set(0);
            }
            Platform.runLater(() -> metadata.setDownloadedBytes(downloadedBytesAtomic.get()));

            if (rangeSupported && totalFileSize > 0) {
                startMultiPartDownload();
            } else {
                startSinglePartDownload();
            }

        } catch (IOException e) {
            updateMessage("Status: Failed - " + e.getMessage());
            Platform.runLater(() -> metadata.setStatus(DownloadStatus.FAILED));
            throw e;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
        return null;
    }

    private void startMultiPartDownload() throws Exception {
        updateMessage("Status: Starting multi-part download...");
        segmentExecutor = Executors.newFixedThreadPool(numberOfSegments);

        long segmentSize = totalFileSize / numberOfSegments;
        long remainingBytes = totalFileSize % numberOfSegments;

        for (int i = 0; i < numberOfSegments; i++) {
            long startByte = i * segmentSize;
            long endByte = startByte + segmentSize - 1;
            if (i == numberOfSegments - 1) {
                endByte += remainingBytes;
            }

            DownloadSegmentTask segmentTask = new DownloadSegmentTask(metadata.getUrl(), new File(metadata.getFilePath()), startByte, endByte, downloadedBytesAtomic);
            segmentFutures.add(segmentExecutor.submit(segmentTask));
        }

        while (!isCancelled() && !allSegmentsCompleted()) {
            updateOverallProgress();
            Thread.sleep(500);
        }

        for (Future<?> future : segmentFutures) {
            if (!future.isDone()) {
                future.cancel(true);
            }
        }
        shutdownSegmentExecutor();

        if (isCancelled()) {
            updateMessage("Status: Download Cancelled.");
            Platform.runLater(() -> metadata.setStatus(DownloadStatus.CANCELLED));
            if (new File(metadata.getFilePath()).exists()) {
                new File(metadata.getFilePath()).delete();
            }
        } else {
            updateProgress(1.0, 1.0);
            updateMessage("Status: Completed.");
            Platform.runLater(() -> metadata.setStatus(DownloadStatus.COMPLETED));
        }
    }

    private boolean allSegmentsCompleted() {
        for (Future<?> future : segmentFutures) {
            if (!future.isDone()) {
                return false;
            }
        }
        return true;
    }

    private void startSinglePartDownload() throws Exception {
        updateMessage("Status: Starting single-part download...");
        HttpURLConnection connection = null;
        File outputFile = new File(metadata.getFilePath());
        try (RandomAccessFile raf = new RandomAccessFile(outputFile, "rw")) {
            URL url = new URL(metadata.getUrl());
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");

            if (downloadedBytesAtomic.get() > 0 && outputFile.exists() && outputFile.length() > 0) {
                connection.setRequestProperty("Range", "bytes=" + downloadedBytesAtomic.get() + "-");
                raf.seek(downloadedBytesAtomic.get());
                updateMessage("Status: Resuming single-part from " + formatBytes(downloadedBytesAtomic.get()));
            }

            connection.connect();

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK && responseCode != HttpURLConnection.HTTP_PARTIAL) {
                throw new IOException("HTTP error code: " + responseCode);
            }

            try (java.io.InputStream inputStream = connection.getInputStream()) {
                byte[] buffer = new byte[4096];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    if (isCancelled()) {
                        updateMessage("Status: Cancelled.");
                        Platform.runLater(() -> metadata.setStatus(DownloadStatus.CANCELLED));
                        if (outputFile.exists()) {
                            outputFile.delete();
                        }
                        return;
                    }
                    raf.write(buffer, 0, bytesRead);
                    downloadedBytesAtomic.addAndGet(bytesRead);
                    Platform.runLater(() -> metadata.setDownloadedBytes(downloadedBytesAtomic.get()));
                    updateOverallProgress();
                }
            }
            updateProgress(1.0, 1.0);
            updateMessage("Status: Completed.");
            Platform.runLater(() -> metadata.setStatus(DownloadStatus.COMPLETED));
        } catch (IOException e) {
            updateMessage("Status: Failed - " + e.getMessage());
            Platform.runLater(() -> metadata.setStatus(DownloadStatus.FAILED));
            throw e;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void updateOverallProgress() {
        long currentDownloaded = downloadedBytesAtomic.get();
        if (totalFileSize > 0) {
            updateProgress(currentDownloaded, totalFileSize);
        } else {
            updateProgress(-1, totalFileSize);
        }

        long currentTime = System.nanoTime();
        long timeElapsed = currentTime - lastUpdateTime;
        long bytesSinceLastUpdate = currentDownloaded - lastDownloadedBytes.get();

        if (timeElapsed > 0) {
            double speedBps = (double) bytesSinceLastUpdate / (timeElapsed / 1_000_000_000.0);
            double speedKbps = speedBps / 1024.0;
            double speedMbps = speedKbps / 1024.0;

            if (speedMbps >= 1) {
                speedProperty.set(String.format("Speed: %.2f MB/s", speedMbps));
            } else if (speedKbps >= 1) {
                speedProperty.set(String.format("Speed: %.2f KB/s", speedKbps));
            } else {
                speedProperty.set(String.format("Speed: %.0f B/s", speedBps));
            }

            if (totalFileSize > 0 && currentDownloaded < totalFileSize && speedBps > 0) {
                long remainingBytes = totalFileSize - currentDownloaded;
                long etaSeconds = (long) (remainingBytes / speedBps);
                etaProperty.set("ETA: " + formatTime(etaSeconds));
            } else {
                etaProperty.set("ETA: N/A");
            }
        }

        lastDownloadedBytes.set(currentDownloaded);
        lastUpdateTime = currentTime;
    }

    @Override
    protected void cancelled() {
        super.cancelled();
        shutdownSegmentExecutor();
        Platform.runLater(() -> metadata.setStatus(DownloadStatus.CANCELLED));
        if (new File(metadata.getFilePath()).exists()) {
            new File(metadata.getFilePath()).delete();
        }
    }

    @Override
    protected void failed() {
        super.failed();
        shutdownSegmentExecutor();
        Platform.runLater(() -> metadata.setStatus(DownloadStatus.FAILED));
    }

    private void shutdownSegmentExecutor() {
        if (segmentExecutor != null) {
            segmentExecutor.shutdown();
            try {
                if (!segmentExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    segmentExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                segmentExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        String pre = "KMGTPE".charAt(exp - 1) + "";
        return String.format("%.2f %sB", bytes / Math.pow(1024, exp), pre);
    }

    private String formatTime(long seconds) {
        long hours = seconds / 3600;
        long mins = (seconds % 3600) / 60;
        long secs = seconds % 60;
        if (hours > 0)
            return String.format("%dh %02dm %02ds", hours, mins, secs);
        else if (mins > 0)
            return String.format("%dm %02ds", mins, secs);
        else
            return String.format("%ds", secs);
    }
}
