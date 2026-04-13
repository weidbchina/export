package com.example.exporter.service;

import org.apache.poi.util.DefaultTempFileCreationStrategy;
import org.apache.poi.util.TempFile;
import org.apache.poi.util.TempFileCreationStrategy;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;

@Service
public class PoiTempFileService {
    private static final ThreadLocal<File> TASK_TEMP_DIR = new ThreadLocal<File>();

    public PoiTempFileService() {}

    @PostConstruct
    public void init() {
        TempFile.setTempFileCreationStrategy(new TaskScopedTempFileCreationStrategy());
    }

    public void bindTaskOutputDir(Path outputDir) throws IOException {
        Path poiTmp = outputDir.resolve("_poi_tmp").toAbsolutePath().normalize();
        Files.createDirectories(poiTmp);
        TASK_TEMP_DIR.set(poiTmp.toFile());
    }

    public void clearTaskOutputDir() {
        TASK_TEMP_DIR.remove();
    }

    private static class TaskScopedTempFileCreationStrategy implements TempFileCreationStrategy {
        private final DefaultTempFileCreationStrategy fallback = new DefaultTempFileCreationStrategy();

        @Override
        public File createTempFile(String prefix, String suffix) throws IOException {
            File dir = TASK_TEMP_DIR.get();
            if (dir == null) {
                return fallback.createTempFile(prefix, suffix);
            }
            return File.createTempFile(prefix, suffix, dir);
        }

        @Override
        public File createTempDirectory(String prefix) throws IOException {
            File dir = TASK_TEMP_DIR.get();
            if (dir == null) {
                return fallback.createTempDirectory(prefix);
            }
            File created = File.createTempFile(prefix, "", dir);
            if (!created.delete() || !created.mkdirs()) {
                throw new IOException("创建临时目录失败: " + created.getAbsolutePath());
            }
            return created;
        }
    }
}
