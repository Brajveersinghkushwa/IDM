package com.PIDM;

import java.io.File;

public class DownloadMetadata {
    private String url;
    private String filePath;
    private long totalSize;
    private long downloadedBytes;
    private DownloadStatus status;

    public DownloadMetadata() {
    }

    public DownloadMetadata(String url, String filePath, long totalSize, long downloadedBytes, DownloadStatus status) {
        this.url = url;
        this.filePath = filePath;
        this.totalSize = totalSize;
        this.downloadedBytes = downloadedBytes;
        this.status = status;
    }

    // Getters
    public String getUrl() {
        return url;
    }

    public String getFilePath() {
        return filePath;
    }

    public long getTotalSize() {
        return totalSize;
    }

    public long getDownloadedBytes() {
        return downloadedBytes;
    }

    public DownloadStatus getStatus() {
        return status;
    }

    // Setters
    public void setUrl(String url) {
        this.url = url;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public void setTotalSize(long totalSize) {
        this.totalSize = totalSize;
    }

    public void setDownloadedBytes(long downloadedBytes) {
        this.downloadedBytes = downloadedBytes;
    }

    public void setStatus(DownloadStatus status) {
        this.status = status;
    }

    @Override
    public String toString() {
        return "DownloadMetadata{" +
               "url='" + url + '\'' +
               ", filePath='" + filePath + '\'' +
               ", totalSize=" + totalSize +
               ", downloadedBytes=" + downloadedBytes +
               ", status=" + status +
               '}';
    }
}