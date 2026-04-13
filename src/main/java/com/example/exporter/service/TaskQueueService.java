package com.example.exporter.service;

import com.example.exporter.config.ExporterProperties;
import com.example.exporter.model.ExportTask;
import com.example.exporter.model.TaskHistoryRecord;
import com.example.exporter.model.TaskStatus;
import com.example.exporter.repository.TaskHistoryRepository;
import org.springframework.stereotype.Service;

import javax.annotation.PreDestroy;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class TaskQueueService {
    private final TaskService taskService;
    private final ExportExecutionService exportExecutionService;
    private final TaskHistoryRepository taskHistoryRepository;
    private final ThreadPoolExecutor executor;
    private final Map<String, AtomicBoolean> cancelSignals = new ConcurrentHashMap<String, AtomicBoolean>();
    private final Map<String, Future<?>> runningFutures = new ConcurrentHashMap<String, Future<?>>();

    public TaskQueueService(TaskService taskService,
                            ExportExecutionService exportExecutionService,
                            TaskHistoryRepository taskHistoryRepository,
                            ExporterProperties properties) {
        this.taskService = taskService;
        this.exportExecutionService = exportExecutionService;
        this.taskHistoryRepository = taskHistoryRepository;
        int poolSize = properties.getMaxParallelTasks();
        this.executor = new ThreadPoolExecutor(poolSize, poolSize, 60, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());
    }

    public synchronized void submit(String taskId) {
        ExportTask task = taskService.requireById(taskId);
        if (runningFutures.containsKey(taskId)) {
            return;
        }
        task.setStatus(TaskStatus.QUEUED);
        task.setLastRunTime(LocalDateTime.now());
        taskService.update(task);
        AtomicBoolean cancelSignal = new AtomicBoolean(false);
        cancelSignals.put(taskId, cancelSignal);
        Future<?> future = executor.submit(new Runnable() {
            @Override
            public void run() {
                ExportTask current = taskService.requireById(taskId);
                current.setStatus(TaskStatus.RUNNING);
                taskService.update(current);
                try {
                    exportExecutionService.execute(current, cancelSignal);
                    if (cancelSignal.get()) {
                        current.setStatus(TaskStatus.CANCELED);
                    } else {
                        current.setStatus(TaskStatus.SUCCESS);
                        saveHistory(current);
                    }
                } catch (Exception ex) {
                    current.setStatus(TaskStatus.FAILED);
                    String message = ex.getMessage();
                    if (message == null || message.trim().isEmpty()) {
                        message = ex.getClass().getSimpleName();
                    }
                    current.setErrorMessage(message);
                } finally {
                    taskService.update(current);
                    runningFutures.remove(taskId);
                    cancelSignals.remove(taskId);
                }
            }
        });
        runningFutures.put(taskId, future);
    }

    public synchronized void cancel(String taskId) {
        AtomicBoolean signal = cancelSignals.get(taskId);
        if (signal != null) {
            signal.set(true);
        }
    }

    public int getQueueSize() {
        return executor.getQueue().size();
    }

    public int getActiveCount() {
        return executor.getActiveCount();
    }

    public boolean isRunning(String taskId) {
        return runningFutures.containsKey(taskId);
    }

    private void saveHistory(ExportTask task) {
        TaskHistoryRecord historyRecord = new TaskHistoryRecord();
        historyRecord.setTaskId(task.getId());
        historyRecord.setTaskName(task.getName());
        historyRecord.setExecutedAt(LocalDateTime.now());
        historyRecord.setExportedRows(task.getExportedRows());
        historyRecord.setFileCount(task.getExportedFiles());
        historyRecord.setOutputDir(task.getOutputDir());
        taskHistoryRepository.add(historyRecord);
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }
}
