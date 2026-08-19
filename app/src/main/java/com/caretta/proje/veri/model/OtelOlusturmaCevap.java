package com.caretta.proje.veri.model;

/** Otel olusturma basarili oldugunda backend'den donen cevap (davet kodu dahil). */
public class OtelOlusturmaCevap {

    private Long id;
    private String ad;
    private Double latitude;
    private Double longitude;
    private String davetKodu;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAd() {
        return ad;
    }

    public void setAd(String ad) {
        this.ad = ad;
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

    public String getDavetKodu() {
        return davetKodu;
    }

    public void setDavetKodu(String davetKodu) {
        this.davetKodu = davetKodu;
    }
}
