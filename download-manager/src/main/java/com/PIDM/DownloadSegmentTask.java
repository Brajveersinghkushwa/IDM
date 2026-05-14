package com.PIDM;

import javafx.concurrent.Task;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.atomic.AtomicLong;

public class DownloadSegmentTask extends Task<Void> {
    private final String urlString;
    private final File outputFile;
    private final long startByte;
    private final long endByte;
    private final AtomicLong overallDownloadedBytes; // Reference to the overall downloaded bytes counter

    public DownloadSegmentTask(String urlString, File outputFile, long startByte, long endByte, AtomicLong overallDownloadedBytes) {
        this.urlString = urlString;
        this.outputFile = outputFile;
        this.startByte = startByte;
        this.endByte = endByte;
        this.overallDownloadedBytes = overallDownloadedBytes;
        updateMessage("Segment " + startByte + "-" + endByte + ": Initializing...");
    }

    @Override
    protected Void call() throws Exception {
        long currentSegmentDownloaded = 0; 
        long segmentLength = endByte - startByte + 1;

        try (RandomAccessFile rafCheck = new RandomAccessFile(outputFile, "r")) {
            if (rafCheck.length() > startByte) {
                long existingBytesInSegment = Math.min(rafCheck.length() - startByte, segmentLength);
                if (existingBytesInSegment > 0) {
                    currentSegmentDownloaded = existingBytesInSegment;
                    overallDownloadedBytes.addAndGet(currentSegmentDownloaded); 
                    updateMessage("Segment " + startByte + "-" + endByte + ": Resuming from " + currentSegmentDownloaded + " bytes.");
                }
            }
        } catch (IOException e) {
            System.err.println("Error checking existing file for segment: " + e.getMessage());
        }


        HttpURLConnection connection = null;
        try (RandomAccessFile raf = new RandomAccessFile(outputFile, "rw")) {
            URL url = new URL(urlString);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");

            long effectiveStartByte = startByte + currentSegmentDownloaded;
            if (effectiveStartByte <= endByte) {
                connection.setRequestProperty("Range", "bytes=" + effectiveStartByte + "-" + endByte);
            } else {
                updateMessage("Segment " + startByte + "-" + endByte + ": Already completed.");
                return null;
            }


            connection.connect();

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK && responseCode != HttpURLConnection.HTTP_PARTIAL) {
                throw new IOException("Server returned HTTP error code: " + responseCode + " for segment " + startByte + "-" + endByte);
            }

            raf.seek(effectiveStartByte);

            try (InputStream inputStream = connection.getInputStream()) {
                byte[] buffer = new byte[4096];
                int bytesRead;

                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    if (isCancelled()) {
                        updateMessage("Segment " + startByte + "-" + endByte + ": Cancelled.");
                        return null;
                    }
                    raf.write(buffer, 0, bytesRead);
                    currentSegmentDownloaded += bytesRead;
                    overallDownloadedBytes.addAndGet(bytesRead);

                    updateProgress(currentSegmentDownloaded, segmentLength);
                    updateMessage("Segment " + startByte + "-" + endByte + ": Downloading " + formatBytes(currentSegmentDownloaded) + "/" + formatBytes(segmentLength));
                }
            }
            updateMessage("Segment " + startByte + "-" + endByte + ": Completed.");

        } catch (IOException e) {
            updateMessage("Segment " + startByte + "-" + endByte + ": Failed - " + e.getMessage());
            throw e;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
        return null;
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        String pre = "KMGTPE".charAt(exp - 1) + "";
        return String.format("%.2f %sB", bytes / Math.pow(1024, exp), pre);
    }
}