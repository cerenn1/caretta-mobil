package com.caretta.proje.veri.model;

/**
 * Otel yoneticisi panelindeki uyelik/koltuk ozeti (GET /api/otel/{id}/uyelik-durumu).
 * Alan adlari backend'deki cevap govdesiyle birebir ayni olmali - Gson bu adlara bakarak eslestirir.
 */
public class UyelikDurumu {

    private Long otelId;
    private Integer satinAlinanKoltukSayisi;
    private Integer kullanilanKoltukSayisi;
    private String uyelikDurumu;
    private Boolean premiumMu;
    private String davetKodu;

    public Long getOtelId() {
        return otelId;
    }

    public void setOtelId(Long otelId) {
        this.otelId = otelId;
    }

    public Integer getSatinAlinanKoltukSayisi() {
        return satinAlinanKoltukSayisi;
    }

    public void setSatinAlinanKoltukSayisi(Integer satinAlinanKoltukSayisi) {
        this.satinAlinanKoltukSayisi = satinAlinanKoltukSayisi;
    }

    public Integer getKullanilanKoltukSayisi() {
        return kullanilanKoltukSayisi;
    }

    public void setKullanilanKoltukSayisi(Integer kullanilanKoltukSayisi) {
        this.kullanilanKoltukSayisi = kullanilanKoltukSayisi;
    }

    public String getUyelikDurumu() {
        return uyelikDurumu;
    }

    public void setUyelikDurumu(String uyelikDurumu) {
        this.uyelikDurumu = uyelikDurumu;
    }

    public Boolean getPremiumMu() {
        return premiumMu;
    }

    public void setPremiumMu(Boolean premiumMu) {
        this.premiumMu = premiumMu;
    }

    public String getDavetKodu() {
        return davetKodu;
    }

    public void setDavetKodu(String davetKodu) {
        this.davetKodu = davetKodu;
    }
}
