package com.example.exporter.model;

import java.time.LocalDateTime;

public class TaskHistoryRecord {
    private String taskId;
    private String taskName;
    private LocalDateTime executedAt;
    private long exportedRows;
    private int fileCount;
    private String outputDir;

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getTaskName() {
        return taskName;
    }

    public void setTaskName(String taskName) {
        this.taskName = taskName;
    }

    public LocalDateTime getExecutedAt() {
        return executedAt;
    }

    public void setExecutedAt(LocalDateTime executedAt) {
        this.executedAt = executedAt;
    }

    public long getExportedRows() {
        return exportedRows;
    }

    public void setExportedRows(long exportedRows) {
        this.exportedRows = exportedRows;
    }

    public int getFileCount() {
        return fileCount;
    }

    public void setFileCount(int fileCount) {
        this.fileCount = fileCount;
    }

    public String getOutputDir() {
        return outputDir;
    }

    public void setOutputDir(String outputDir) {
        this.outputDir = outputDir;
    }
}
