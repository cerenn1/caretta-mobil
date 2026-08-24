package com.caretta.proje.veri.model;

/**
 * Yeni bir yuva/gozlem kaydi eklemek (POST /api/yuva-kayitlari) icin
 * gonderilen istek govdesi. Tarih "yyyy-MM-dd" formatinda String olarak gonderilir.
 */
public class YuvaKaydiIstek {

    private Double latitude;
    private Double longitude;
    private String tarih;
    private String durum;
    private String notlar;
    // Opsiyonel: konum haritadan secildiyse true gonderilir ve backend +5 bonus puan
    // verir. GPS ile alinan ya da elle girilen konumlarda null/false gonderilir.
    private Boolean haritadanSecildiMi;

    public YuvaKaydiIstek() {
    }

    public YuvaKaydiIstek(Double latitude, Double longitude, String tarih, String durum, String notlar,
                           Boolean haritadanSecildiMi) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.tarih = tarih;
        this.durum = durum;
        this.notlar = notlar;
        this.haritadanSecildiMi = haritadanSecildiMi;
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

    public Boolean getHaritadanSecildiMi() {
        return haritadanSecildiMi;
    }

    public void setHaritadanSecildiMi(Boolean haritadanSecildiMi) {
        this.haritadanSecildiMi = haritadanSecildiMi;
    }
}
