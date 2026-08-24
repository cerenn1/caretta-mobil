package com.caretta.proje.veri.model;

/**
 * Mobil ana panel (MainActivity) icin tek ozet cevabi (GET /api/panel-ozeti).
 * Parametre gerektirmez - token'daki kullaniciya gore backend'de hesaplanir.
 *
 * otelId/otelAdi/uyumOrani ve donem alanlari SADECE "OTEL_CALISANI" rolundeki VE
 * bir otele bagli kullanicilar icin dolu gelir - diger tum durumlarda hepsi null'dur.
 * Bu yuzden ekran tarafinda uyum karti/butonlari gosterilip gosterilmeyecegine
 * role ALANINA VE otelId != null kontrolune BIRLIKTE bakilarak karar verilmelidir.
 */
public class PanelOzeti {

    private String email;
    private String role;
    private long yuvaKayitToplam;
    private String sonYuvaKaydiTarih;
    private String sonYuvaKaydiDurum;

    private Long otelId;
    private String otelAdi;
    private Double uyumOrani;
    private String donemBaslangic;
    private String donemBitis;
    private Long donemGunSayisi;
    private Long kanitYuklenenGunSayisi;
    private Boolean bugunKanitYuklendiMi;

    // Puan/rozet sistemi - TUM kullanicilar icin dolu gelir (otel calisani/normal
    // kullanici farki yok). rozet, kullanici henuz 5 yuva kaydina ulasmadiysa null'dur.
    private Long toplamPuan;
    private String rozet;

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

    public long getYuvaKayitToplam() {
        return yuvaKayitToplam;
    }

    public void setYuvaKayitToplam(long yuvaKayitToplam) {
        this.yuvaKayitToplam = yuvaKayitToplam;
    }

    public String getSonYuvaKaydiTarih() {
        return sonYuvaKaydiTarih;
    }

    public void setSonYuvaKaydiTarih(String sonYuvaKaydiTarih) {
        this.sonYuvaKaydiTarih = sonYuvaKaydiTarih;
    }

    public String getSonYuvaKaydiDurum() {
        return sonYuvaKaydiDurum;
    }

    public void setSonYuvaKaydiDurum(String sonYuvaKaydiDurum) {
        this.sonYuvaKaydiDurum = sonYuvaKaydiDurum;
    }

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

    public Double getUyumOrani() {
        return uyumOrani;
    }

    public void setUyumOrani(Double uyumOrani) {
        this.uyumOrani = uyumOrani;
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

    public Long getDonemGunSayisi() {
        return donemGunSayisi;
    }

    public void setDonemGunSayisi(Long donemGunSayisi) {
        this.donemGunSayisi = donemGunSayisi;
    }

    public Long getKanitYuklenenGunSayisi() {
        return kanitYuklenenGunSayisi;
    }

    public void setKanitYuklenenGunSayisi(Long kanitYuklenenGunSayisi) {
        this.kanitYuklenenGunSayisi = kanitYuklenenGunSayisi;
    }

    public Boolean getBugunKanitYuklendiMi() {
        return bugunKanitYuklendiMi;
    }

    public void setBugunKanitYuklendiMi(Boolean bugunKanitYuklendiMi) {
        this.bugunKanitYuklendiMi = bugunKanitYuklendiMi;
    }

    public Long getToplamPuan() {
        return toplamPuan;
    }

    public void setToplamPuan(Long toplamPuan) {
        this.toplamPuan = toplamPuan;
    }

    public String getRozet() {
        return rozet;
    }

    public void setRozet(String rozet) {
        this.rozet = rozet;
    }
}
