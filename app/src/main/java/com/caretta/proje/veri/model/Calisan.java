package com.caretta.proje.veri.model;

/**
 * Otel yoneticisi panelindeki calisan satiri (GET /api/otel/{id}/calisanlar).
 * Backend sifreyi HIC gondermiyor - bu model de sifre alani icermez.
 */
public class Calisan {

    private Long id;
    private String email;
    private boolean aktif;
    private String createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isAktif() {
        return aktif;
    }

    public void setAktif(boolean aktif) {
        this.aktif = aktif;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
