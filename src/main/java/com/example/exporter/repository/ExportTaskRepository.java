package com.example.exporter.repository;

import com.example.exporter.model.ExportType;
import com.example.exporter.model.ExportTask;
import com.example.exporter.model.TaskStatus;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

@Repository
public class ExportTaskRepository {
    private final MetadataDbSupport metadataDbSupport;
    private final ObjectMapper objectMapper;

    public ExportTaskRepository(MetadataDbSupport metadataDbSupport, ObjectMapper objectMapper) {
        this.metadataDbSupport = metadataDbSupport;
        this.objectMapper = objectMapper;
    }

    public synchronized ExportTask save(ExportTask task) {
        String sql = "INSERT INTO export_task(" +
                "id,name,connection_id,sql_text,max_rows_per_file,export_type,output_dir,file_prefix,status,last_run_time,updated_at," +
                "exported_rows,total_rows,exported_files,current_file_name,error_message,generated_files) " +
                "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) " +
                "ON CONFLICT(id) DO UPDATE SET " +
                "name=excluded.name,connection_id=excluded.connection_id,sql_text=excluded.sql_text,max_rows_per_file=excluded.max_rows_per_file," +
                "export_type=excluded.export_type,output_dir=excluded.output_dir,file_prefix=excluded.file_prefix,status=excluded.status," +
                "last_run_time=excluded.last_run_time,updated_at=excluded.updated_at,exported_rows=excluded.exported_rows,total_rows=excluded.total_rows," +
                "exported_files=excluded.exported_files,current_file_name=excluded.current_file_name,error_message=excluded.error_message,generated_files=excluded.generated_files";
        try (Connection connection = metadataDbSupport.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, task.getId());
            statement.setString(2, task.getName());
            statement.setString(3, task.getConnectionId());
            statement.setString(4, task.getSqlText());
            statement.setInt(5, task.getMaxRowsPerFile());
            statement.setString(6, task.getExportType().name());
            statement.setString(7, task.getOutputDir());
            statement.setString(8, task.getFilePrefix());
            statement.setString(9, task.getStatus().name());
            statement.setString(10, task.getLastRunTime() == null ? null : task.getLastRunTime().toString());
            statement.setString(11, task.getUpdatedAt() == null ? LocalDateTime.now().toString() : task.getUpdatedAt().toString());
            statement.setLong(12, task.getExportedRows());
            if (task.getTotalRows() == null) {
                statement.setObject(13, null);
            } else {
                statement.setLong(13, task.getTotalRows());
            }
            statement.setInt(14, task.getExportedFiles());
            statement.setString(15, task.getCurrentFileName());
            statement.setString(16, task.getErrorMessage());
            statement.setString(17, objectMapper.writeValueAsString(task.getGeneratedFiles()));
            statement.executeUpdate();
            return task;
        } catch (Exception ex) {
            throw new IllegalStateException("保存任务失败: " + ex.getMessage(), ex);
        }
    }

    public synchronized Optional<ExportTask> findById(String id) {
        String sql = "SELECT * FROM export_task WHERE id=?";
        try (Connection connection = metadataDbSupport.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRow(resultSet));
            }
        } catch (Exception ex) {
            throw new IllegalStateException("查询任务失败: " + ex.getMessage(), ex);
        }
    }

    public synchronized List<ExportTask> findAll() {
        String sql = "SELECT * FROM export_task ORDER BY updated_at DESC";
        List<ExportTask> tasks = new ArrayList<ExportTask>();
        try (Connection connection = metadataDbSupport.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                tasks.add(mapRow(resultSet));
            }
            return tasks;
        } catch (Exception ex) {
            throw new IllegalStateException("查询任务列表失败: " + ex.getMessage(), ex);
        }
    }

    public synchronized void deleteById(String id) {
        String sql = "DELETE FROM export_task WHERE id=?";
        try (Connection connection = metadataDbSupport.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, id);
            statement.executeUpdate();
        } catch (Exception ex) {
            throw new IllegalStateException("删除任务失败: " + ex.getMessage(), ex);
        }
    }

    private ExportTask mapRow(ResultSet resultSet) throws Exception {
        ExportTask task = new ExportTask();
        task.setId(resultSet.getString("id"));
        task.setName(resultSet.getString("name"));
        task.setConnectionId(resultSet.getString("connection_id"));
        task.setSqlText(resultSet.getString("sql_text"));
        task.setMaxRowsPerFile(resultSet.getInt("max_rows_per_file"));
        task.setExportType(ExportType.valueOf(resultSet.getString("export_type")));
        task.setOutputDir(resultSet.getString("output_dir"));
        task.setFilePrefix(resultSet.getString("file_prefix"));
        task.setStatus(TaskStatus.valueOf(resultSet.getString("status")));
        String lastRunTime = resultSet.getString("last_run_time");
        task.setLastRunTime(lastRunTime == null ? null : LocalDateTime.parse(lastRunTime));
        task.setUpdatedAt(LocalDateTime.parse(resultSet.getString("updated_at")));
        task.setExportedRows(resultSet.getLong("exported_rows"));
        Long totalRows = resultSet.getObject("total_rows") == null ? null : resultSet.getLong("total_rows");
        task.setTotalRows(totalRows);
        task.setExportedFiles(resultSet.getInt("exported_files"));
        task.setCurrentFileName(resultSet.getString("current_file_name"));
        task.setErrorMessage(resultSet.getString("error_message"));
        String generatedFiles = resultSet.getString("generated_files");
        if (generatedFiles != null && !generatedFiles.trim().isEmpty()) {
            task.getGeneratedFiles().addAll(objectMapper.readValue(generatedFiles, new TypeReference<List<String>>() {
            }));
        }
        return task;
    }
}
