package com.example.exporter.service;

import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

@Service
public class SqlValidationService {
    public void validateSelectSql(Connection connection, String sql) throws SQLException {
        String normalized = sql == null ? "" : sql.trim().toLowerCase();
        if (!normalized.startsWith("select")) {
            throw new IllegalArgumentException("仅支持SELECT语句导出");
        }
        String executableSql = stripTrailingSemicolon(sql);
        try (PreparedStatement statement = connection.prepareStatement(executableSql)) {
            statement.setMaxRows(1);
            statement.setFetchSize(1);
            statement.executeQuery();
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
