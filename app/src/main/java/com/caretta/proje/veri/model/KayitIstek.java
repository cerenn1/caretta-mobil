package com.caretta.proje.veri.model;

/**
 * Kayit (register) ekraninin backend'e gonderdigi istek govdesi.
 * Alan adlari backend'deki KayitIstek DTO'suyla birebir ayni olmali
 * cunku Gson JSON alanlarini bu alan adlarina bakarak eslestiriyor.
 */
public class KayitIstek {

    private String email;
    private String password;
    private String role;
    private Long otelId;
    private String otelDavetKodu;

    public KayitIstek() {
    }

    public KayitIstek(String email, String password, String role, Long otelId, String otelDavetKodu) {
        this.email = email;
        this.password = password;
        this.role = role;
        this.otelId = otelId;
        this.otelDavetKodu = otelDavetKodu;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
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

    public String getOtelDavetKodu() {
        return otelDavetKodu;
    }

    public void setOtelDavetKodu(String otelDavetKodu) {
        this.otelDavetKodu = otelDavetKodu;
    }
}
