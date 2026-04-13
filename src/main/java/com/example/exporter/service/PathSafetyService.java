package com.example.exporter.service;

import com.example.exporter.config.ExporterProperties;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class PathSafetyService {
    private final ExporterProperties properties;

    public PathSafetyService(ExporterProperties properties) {
        this.properties = properties;
    }

    public Path safeResolveDirectory(String requestedDir) {
        Path base = Paths.get(properties.getBaseDir()).toAbsolutePath().normalize();
        return requestedDir == null || requestedDir.trim().isEmpty()
                ? base
                : Paths.get(requestedDir).toAbsolutePath().normalize();
    }

    public Path safeResolveFile(String requestedFilePath) {
        if (requestedFilePath == null || requestedFilePath.trim().isEmpty()) {
            throw new IllegalArgumentException("文件路径不能为空");
        }
        return Paths.get(requestedFilePath).toAbsolutePath().normalize();
    }
}
