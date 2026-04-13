package com.example.exporter.service;

import com.example.exporter.model.ExportTask;
import com.example.exporter.model.ExportType;
import com.opencsv.CSVWriter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class ExportExecutionService {
    private final ConnectionService connectionService;
    private final SqlValidationService sqlValidationService;
    private final TaskService taskService;
    private final PoiTempFileService poiTempFileService;

    public ExportExecutionService(ConnectionService connectionService, SqlValidationService sqlValidationService, TaskService taskService, PoiTempFileService poiTempFileService) {
        this.connectionService = connectionService;
        this.sqlValidationService = sqlValidationService;
        this.taskService = taskService;
        this.poiTempFileService = poiTempFileService;
    }

    public void execute(ExportTask task, AtomicBoolean cancelSignal) throws Exception {
        Path outputDir = Paths.get(task.getOutputDir()).toAbsolutePath().normalize();
        String baseSql = stripTrailingSemicolon(task.getSqlText());
        Files.createDirectories(outputDir);
        task.getGeneratedFiles().clear();
        task.setExportedRows(0);
        task.setExportedFiles(0);
        task.setErrorMessage(null);
        task.setTotalRows(null);
        taskService.update(task);
        poiTempFileService.bindTaskOutputDir(outputDir);
        try {
            try (Connection connection = connectionService.openConnection(task.getConnectionId())) {
                sqlValidationService.validateSelectSql(connection, baseSql);
                Long totalRows = countTotalRows(connection, baseSql);
                task.setTotalRows(totalRows);
                taskService.update(task);
                runPagedExport(connection, task, outputDir, cancelSignal, baseSql);
            }
        } finally {
            poiTempFileService.clearTaskOutputDir();
        }
    }

    private void runPagedExport(Connection connection, ExportTask task, Path outputDir, AtomicBoolean cancelSignal, String baseSql) throws Exception {
        int offset = 0;
        int fileIndex = 1;
        int maxRows = task.getMaxRowsPerFile();
        while (!cancelSignal.get()) {
            String pagedSql = baseSql + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
            int written = task.getExportType() == ExportType.CSV
                    ? exportCsvPage(connection, pagedSql, offset, maxRows, outputDir, task, fileIndex)
                    : exportXlsxPage(connection, pagedSql, offset, maxRows, outputDir, task, fileIndex);
            if (written == 0) {
                break;
            }
            offset += written;
            fileIndex++;
            taskService.update(task);
            if (task.getTotalRows() != null && task.getExportedRows() >= task.getTotalRows()) {
                break;
            }
        }
    }

    private int exportCsvPage(Connection connection, String pagedSql, int offset, int maxRows, Path outputDir, ExportTask task, int fileIndex) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(pagedSql)) {
            statement.setInt(1, offset);
            statement.setInt(2, maxRows);
            statement.setFetchSize(2000);
            try (ResultSet resultSet = statement.executeQuery()) {
                ResultSetMetaData metaData = resultSet.getMetaData();
                int columnCount = metaData.getColumnCount();
                String fileName = task.getFilePrefix() + "_" + fileIndex + ".csv";
                Path file = outputDir.resolve(fileName);
                int written = 0;
                try (CSVWriter writer = new CSVWriter(new OutputStreamWriter(new FileOutputStream(file.toFile()), StandardCharsets.UTF_8))) {
                    String[] headers = new String[columnCount];
                    for (int i = 1; i <= columnCount; i++) {
                        headers[i - 1] = metaData.getColumnLabel(i);
                    }
                    writer.writeNext(headers);
                    while (resultSet.next()) {
                        String[] row = new String[columnCount];
                        for (int i = 1; i <= columnCount; i++) {
                            Object value = resultSet.getObject(i);
                            row[i - 1] = value == null ? "" : String.valueOf(value);
                        }
                        writer.writeNext(row);
                        written++;
                    }
                }
                if (written == 0) {
                    Files.deleteIfExists(file);
                    return 0;
                }
                task.setCurrentFileName(fileName);
                task.setExportedRows(task.getExportedRows() + written);
                task.setExportedFiles(task.getExportedFiles() + 1);
                task.getGeneratedFiles().add(file.toString());
                return written;
            }
        }
    }

    private int exportXlsxPage(Connection connection, String pagedSql, int offset, int maxRows, Path outputDir, ExportTask task, int fileIndex) throws Exception {
        try (PreparedStatement statement = connection.prepareStatement(pagedSql)) {
            statement.setInt(1, offset);
            statement.setInt(2, maxRows);
            statement.setFetchSize(2000);
            try (ResultSet resultSet = statement.executeQuery()) {
                ResultSetMetaData metaData = resultSet.getMetaData();
                int columnCount = metaData.getColumnCount();
                String fileName = task.getFilePrefix() + "_" + fileIndex + ".xlsx";
                Path file = outputDir.resolve(fileName);
                int rowIndex = 0;
                try (SXSSFWorkbook workbook = new SXSSFWorkbook(100); FileOutputStream outputStream = new FileOutputStream(file.toFile())) {
                    workbook.setCompressTempFiles(true);
                    SXSSFSheet sheet = workbook.createSheet("data");
                    Row headerRow = sheet.createRow(rowIndex++);
                    for (int i = 1; i <= columnCount; i++) {
                        Cell cell = headerRow.createCell(i - 1);
                        cell.setCellValue(metaData.getColumnLabel(i));
                    }
                    int written = 0;
                    while (resultSet.next()) {
                        Row row = sheet.createRow(rowIndex++);
                        for (int i = 1; i <= columnCount; i++) {
                            Cell cell = row.createCell(i - 1);
                            Object value = resultSet.getObject(i);
                            cell.setCellValue(value == null ? "" : String.valueOf(value));
                        }
                        written++;
                    }
                    if (written == 0) {
                        workbook.dispose();
                        Files.deleteIfExists(file);
                        return 0;
                    }
                    workbook.write(outputStream);
                    workbook.dispose();
                    task.setCurrentFileName(fileName);
                    task.setExportedRows(task.getExportedRows() + written);
                    task.setExportedFiles(task.getExportedFiles() + 1);
                    task.getGeneratedFiles().add(file.toString());
                    return written;
                }
            }
        }
    }

    private Long countTotalRows(Connection connection, String sql) {
        String countSql = "SELECT COUNT(1) FROM (" + sql + ") t";
        try (PreparedStatement statement = connection.prepareStatement(countSql);
             ResultSet resultSet = statement.executeQuery()) {
            if (resultSet.next()) {
                return resultSet.getLong(1);
            }
            return null;
        } catch (Exception ex) {
            return null;
        }
    }

    private String stripTrailingSemicolon(String sql) {
        if (sql == null) {
            return "";
        }
        String result = sql.trim();
        while (result.endsWith(";")) {
            result = result.substring(0, result.length() - 1).trim();
        }
        return result;
    }
}
