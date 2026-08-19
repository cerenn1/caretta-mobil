package com.caretta.proje.veri.model;

/** Kayit veya giris basarili oldugunda backend'den donen cevap (JWT token'i icerir). */
public class AuthCevap {

    private String token;
    private String email;
    private String role;
    private Long otelId;

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Long getOtelId() {
        return otelId;
    }

    public void setOtelId(Long otelId) {
        this.otelId = otelId;
    }
}
