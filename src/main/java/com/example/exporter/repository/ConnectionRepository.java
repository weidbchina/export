package com.example.exporter.repository;

import com.example.exporter.model.ConnectionConfig;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.time.LocalDateTime;

@Repository
public class ConnectionRepository {
    private final MetadataDbSupport metadataDbSupport;

    public ConnectionRepository(MetadataDbSupport metadataDbSupport) {
        this.metadataDbSupport = metadataDbSupport;
    }

    public synchronized ConnectionConfig save(ConnectionConfig config) {
        String sql = "INSERT INTO connection_config(id,name,jdbc_url,username,encrypted_password,created_at) " +
                "VALUES(?,?,?,?,?,?) " +
                "ON CONFLICT(id) DO UPDATE SET " +
                "name=excluded.name,jdbc_url=excluded.jdbc_url,username=excluded.username,encrypted_password=excluded.encrypted_password";
        try (Connection connection = metadataDbSupport.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, config.getId());
            statement.setString(2, config.getName());
            statement.setString(3, config.getJdbcUrl());
            statement.setString(4, config.getUsername());
            statement.setString(5, config.getEncryptedPassword());
            statement.setString(6, config.getCreatedAt().toString());
            statement.executeUpdate();
            return config;
        } catch (Exception ex) {
            throw new IllegalStateException("保存连接失败: " + ex.getMessage(), ex);
        }
    }

    public synchronized Optional<ConnectionConfig> findById(String id) {
        String sql = "SELECT id,name,jdbc_url,username,encrypted_password,created_at FROM connection_config WHERE id=?";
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
            throw new IllegalStateException("查询连接失败: " + ex.getMessage(), ex);
        }
    }

    public synchronized List<ConnectionConfig> findAll() {
        String sql = "SELECT id,name,jdbc_url,username,encrypted_password,created_at FROM connection_config ORDER BY created_at DESC";
        List<ConnectionConfig> configs = new ArrayList<ConnectionConfig>();
        try (Connection connection = metadataDbSupport.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                configs.add(mapRow(resultSet));
            }
            return configs;
        } catch (Exception ex) {
            throw new IllegalStateException("查询连接列表失败: " + ex.getMessage(), ex);
        }
    }

    public synchronized void deleteById(String id) {
        String sql = "DELETE FROM connection_config WHERE id=?";
        try (Connection connection = metadataDbSupport.openConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, id);
            statement.executeUpdate();
        } catch (Exception ex) {
            throw new IllegalStateException("删除连接失败: " + ex.getMessage(), ex);
        }
    }

    private ConnectionConfig mapRow(ResultSet resultSet) throws Exception {
        ConnectionConfig config = new ConnectionConfig();
        config.setId(resultSet.getString("id"));
        config.setName(resultSet.getString("name"));
        config.setJdbcUrl(resultSet.getString("jdbc_url"));
        config.setUsername(resultSet.getString("username"));
        config.setEncryptedPassword(resultSet.getString("encrypted_password"));
        config.setCreatedAt(LocalDateTime.parse(resultSet.getString("created_at")));
        return config;
    }
}
