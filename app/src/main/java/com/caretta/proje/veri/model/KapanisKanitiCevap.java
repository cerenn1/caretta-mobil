package com.caretta.proje.veri.model;

/** Kapanis kaniti fotografi yuklendiginde (POST /api/kapanis-kaniti) backend'den donen cevap. */
public class KapanisKanitiCevap {

    private Long id;
    private Long otelId;
    private String tarih;
    private String fotografYolu;
    private String olusturulmaZamani;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getOtelId() {
        return otelId;
    }

    public void setOtelId(Long otelId) {
        this.otelId = otelId;
    }

    public String getTarih() {
        return tarih;
    }

    public void setTarih(String tarih) {
        this.tarih = tarih;
    }

    public String getFotografYolu() {
        return fotografYolu;
    }

    public void setFotografYolu(String fotografYolu) {
        this.fotografYolu = fotografYolu;
    }

    public String getOlusturulmaZamani() {
        return olusturulmaZamani;
    }

    public void setOlusturulmaZamani(String olusturulmaZamani) {
        this.olusturulmaZamani = olusturulmaZamani;
    }
}
