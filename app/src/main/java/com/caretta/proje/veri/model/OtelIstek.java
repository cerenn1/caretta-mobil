package com.caretta.proje.veri.model;

/** Yeni otel eklemek (POST /api/oteller) icin gonderilen istek govdesi. */
public class OtelIstek {

    private String ad;
    private Double latitude;
    private Double longitude;

    public OtelIstek() {
    }

    public OtelIstek(String ad, Double latitude, Double longitude) {
        this.ad = ad;
        this.latitude = latitude;
        this.longitude = longitude;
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
}
