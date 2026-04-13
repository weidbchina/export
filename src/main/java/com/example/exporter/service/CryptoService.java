package com.example.exporter.service;

import com.example.exporter.config.ExporterProperties;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

@Service
public class CryptoService {
    private final ExporterProperties properties;
    private SecretKeySpec secretKey;

    public CryptoService(ExporterProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void init() throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] keyBytes = sha.digest(properties.getCryptoKey().getBytes(StandardCharsets.UTF_8));
        byte[] key16 = new byte[16];
        System.arraycopy(keyBytes, 0, key16, 0, 16);
        secretKey = new SecretKeySpec(key16, "AES");
    }

    public String encrypt(String plainText) {
        try {
            Cipher cipher = Cipher.getInstance("AES");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey);
            return Base64.getEncoder().encodeToString(cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("密码加密失败", ex);
        }
    }

    public String decrypt(String encryptedText) {
        try {
            Cipher cipher = Cipher.getInstance("AES");
            cipher.init(Cipher.DECRYPT_MODE, secretKey);
            byte[] bytes = Base64.getDecoder().decode(encryptedText);
            return new String(cipher.doFinal(bytes), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("密码解密失败", ex);
        }
    }
}
