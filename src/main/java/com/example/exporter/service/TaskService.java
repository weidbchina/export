package com.example.exporter.service;

import com.example.exporter.model.ExportTask;
import com.example.exporter.model.TaskStatus;
import com.example.exporter.repository.ExportTaskRepository;
import com.example.exporter.web.form.TaskForm;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class TaskService {
    private final ExportTaskRepository repository;
    private final PathSafetyService pathSafetyService;

    public TaskService(ExportTaskRepository repository, PathSafetyService pathSafetyService) {
        this.repository = repository;
        this.pathSafetyService = pathSafetyService;
    }

    public List<ExportTask> findAll() {
        return repository.findAll();
    }

    public ExportTask requireById(String id) {
        return repository.findById(id).orElseThrow(() -> new IllegalArgumentException("任务不存在"));
    }

    public ExportTask save(TaskForm form) {
        ExportTask task = form.getId() == null || form.getId().trim().isEmpty()
                ? new ExportTask()
                : requireById(form.getId());
        task.setName(form.getName());
        task.setConnectionId(form.getConnectionId());
        task.setSqlText(form.getSqlText());
        task.setMaxRowsPerFile(form.getMaxRowsPerFile());
        task.setExportType(form.getExportType());
        task.setOutputDir(pathSafetyService.safeResolveDirectory(form.getOutputDir()).toString());
        task.setFilePrefix(form.getFilePrefix());
        task.setUpdatedAt(LocalDateTime.now());
        if (task.getStatus() == null) {
            task.setStatus(TaskStatus.PENDING);
        }
        repository.save(task);
        return task;
    }

    public void deleteById(String id) {
        repository.deleteById(id);
    }

    public void update(ExportTask task) {
        task.setUpdatedAt(LocalDateTime.now());
        repository.save(task);
    }
}
