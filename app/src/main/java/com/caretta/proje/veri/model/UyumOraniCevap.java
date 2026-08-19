package com.caretta.proje.veri.model;

/** Bir otelin belirli bir donemdeki kapanis kaniti uyum oranini gosteren cevap (GET /api/otel/{id}/uyum-orani). */
public class UyumOraniCevap {

    private Long otelId;
    private String otelAdi;
    private String donemBaslangic;
    private String donemBitis;
    private long donemGunSayisi;
    private long kanitYuklenenGunSayisi;
    private double uyumOrani;

    public Long getOtelId() {
        return otelId;
    }

    public void setOtelId(Long otelId) {
        this.otelId = otelId;
    }

    public String getOtelAdi() {
        return otelAdi;
    }

    public void setOtelAdi(String otelAdi) {
        this.otelAdi = otelAdi;
    }

    public String getDonemBaslangic() {
        return donemBaslangic;
    }

    public void setDonemBaslangic(String donemBaslangic) {
        this.donemBaslangic = donemBaslangic;
    }

    public String getDonemBitis() {
        return donemBitis;
    }

    public void setDonemBitis(String donemBitis) {
        this.donemBitis = donemBitis;
    }

    public long getDonemGunSayisi() {
        return donemGunSayisi;
    }

    public void setDonemGunSayisi(long donemGunSayisi) {
        this.donemGunSayisi = donemGunSayisi;
    }

    public long getKanitYuklenenGunSayisi() {
        return kanitYuklenenGunSayisi;
    }

    public void setKanitYuklenenGunSayisi(long kanitYuklenenGunSayisi) {
        this.kanitYuklenenGunSayisi = kanitYuklenenGunSayisi;
    }

    public double getUyumOrani() {
        return uyumOrani;
    }

    public void setUyumOrani(double uyumOrani) {
        this.uyumOrani = uyumOrani;
    }
}
