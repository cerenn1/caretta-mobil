package com.caretta.proje.veri.model;

/** Backend'den donen, zaten kayitli bir yuva/gozlem kaydi (id ve olusturma zamani dahil). */
public class YuvaKaydi {

    private Long id;
    private Double latitude;
    private Double longitude;
    private String tarih;
    private String durum;
    private String notlar;
    private String createdAt;
    private String mevsim;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }

    public String getTarih() {
        return tarih;
    }

    public void setTarih(String tarih) {
        this.tarih = tarih;
    }

    public String getDurum() {
        return durum;
    }

    public void setDurum(String durum) {
        this.durum = durum;
    }

    public String getNotlar() {
        return notlar;
    }

    public void setNotlar(String notlar) {
        this.notlar = notlar;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getMevsim() {
        return mevsim;
    }

    public void setMevsim(String mevsim) {
        this.mevsim = mevsim;
    }
}
