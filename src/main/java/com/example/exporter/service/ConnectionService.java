package com.example.exporter.service;

import com.example.exporter.model.ConnectionConfig;
import com.example.exporter.repository.ConnectionRepository;
import com.example.exporter.web.form.ConnectionForm;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;

@Service
public class ConnectionService {
    private final ConnectionRepository repository;
    private final CryptoService cryptoService;

    public ConnectionService(ConnectionRepository repository, CryptoService cryptoService) {
        this.repository = repository;
        this.cryptoService = cryptoService;
    }

    public List<ConnectionConfig> findAll() {
        return repository.findAll();
    }

    public ConnectionConfig requireById(String id) {
        return repository.findById(id).orElseThrow(() -> new IllegalArgumentException("连接不存在"));
    }

    public ConnectionConfig save(ConnectionForm form) {
        ConnectionConfig config = form.getId() == null || form.getId().trim().isEmpty()
                ? new ConnectionConfig()
                : requireById(form.getId());
        config.setName(form.getName());
        config.setJdbcUrl(form.getJdbcUrl());
        config.setUsername(form.getUsername());
        String password = form.getPassword() == null ? "" : form.getPassword().trim();
        if (config.getEncryptedPassword() == null || config.getEncryptedPassword().trim().isEmpty()) {
            if (password.isEmpty()) {
                throw new IllegalArgumentException("密码不能为空");
            }
            config.setEncryptedPassword(cryptoService.encrypt(password));
        } else if (!password.isEmpty()) {
            config.setEncryptedPassword(cryptoService.encrypt(password));
        }
        repository.save(config);
        return config;
    }

    public void deleteById(String id) {
        repository.deleteById(id);
    }

    public void testConnection(ConnectionForm form) throws SQLException {
        String password = resolvePassword(form);
        try (Connection ignored = DriverManager.getConnection(form.getJdbcUrl(), form.getUsername(), password)) {
        }
    }

    public Connection openConnection(String connectionId) throws SQLException {
        ConnectionConfig config = requireById(connectionId);
        return DriverManager.getConnection(config.getJdbcUrl(), config.getUsername(), cryptoService.decrypt(config.getEncryptedPassword()));
    }

    private String resolvePassword(ConnectionForm form) {
        String password = form.getPassword() == null ? "" : form.getPassword().trim();
        if (!password.isEmpty()) {
            return password;
        }
        if (form.getId() == null || form.getId().trim().isEmpty()) {
            throw new IllegalArgumentException("密码不能为空");
        }
        ConnectionConfig config = requireById(form.getId());
        return cryptoService.decrypt(config.getEncryptedPassword());
    }
}
