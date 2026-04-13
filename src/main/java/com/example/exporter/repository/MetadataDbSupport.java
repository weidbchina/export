package com.example.exporter.repository;

import com.example.exporter.config.ExporterProperties;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

@Component
public class MetadataDbSupport {
    private final ExporterProperties properties;
    private String jdbcUrl;

    public MetadataDbSupport(ExporterProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void init() throws Exception {
        Path baseDir = Paths.get(properties.getBaseDir()).toAbsolutePath().normalize();
        Files.createDirectories(baseDir);
        Path dbPath = baseDir.resolve("metadata.db");
        jdbcUrl = "jdbc:sqlite:" + dbPath.toString();
        try (Connection connection = openConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS connection_config (" +
                    "id TEXT PRIMARY KEY," +
                    "name TEXT NOT NULL," +
                    "jdbc_url TEXT NOT NULL," +
                    "username TEXT NOT NULL," +
                    "encrypted_password TEXT NOT NULL," +
                    "created_at TEXT NOT NULL)");
            statement.execute("CREATE TABLE IF NOT EXISTS export_task (" +
                    "id TEXT PRIMARY KEY," +
                    "name TEXT NOT NULL," +
                    "connection_id TEXT NOT NULL," +
                    "sql_text TEXT NOT NULL," +
                    "max_rows_per_file INTEGER NOT NULL," +
                    "export_type TEXT NOT NULL," +
                    "output_dir TEXT NOT NULL," +
                    "file_prefix TEXT NOT NULL," +
                    "status TEXT NOT NULL," +
                    "last_run_time TEXT," +
                    "updated_at TEXT NOT NULL," +
                    "exported_rows INTEGER NOT NULL," +
                    "total_rows INTEGER," +
                    "exported_files INTEGER NOT NULL," +
                    "current_file_name TEXT," +
                    "error_message TEXT," +
                    "generated_files TEXT NOT NULL)");
        }
    }

    public Connection openConnection() throws Exception {
        return DriverManager.getConnection(jdbcUrl);
    }
}
