package com.caretta.proje.veri.model;

/**
 * Puan/rozet detay alt sayfasi (MainActivity - "Puan ve Rozet" kartina tiklaninca
 * acilan BottomSheetDialog) icin cevap (GET /api/puan-detay). Token'daki kullaniciya
 * gore backend'de hesaplanir, parametre gerekmez.
 *
 * rozet, sonrakiRozet, sonrakiRozeteKalanKayit, mevcutRozetOdulu, sonrakiRozetOdulu ve
 * odulTeslimBilgisi alanlarinin HEPSI null gelebilir (ornegin henuz rozet yoksa ya da
 * kullanici zaten en ust seviyedeyse) - bu yuzden hepsi kutulanmis (Long/String) tip,
 * primitive DEGIL.
 */
public class PuanDetay {

    private Long toplamPuan;
    private String rozet;
    private Long yuvaKayitToplam;
    private String sonrakiRozet;
    private Long sonrakiRozeteKalanKayit;
    private String mevcutRozetOdulu;
    private String sonrakiRozetOdulu;
    private String odulTeslimBilgisi;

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

    public Long getYuvaKayitToplam() {
        return yuvaKayitToplam;
    }

    public void setYuvaKayitToplam(Long yuvaKayitToplam) {
        this.yuvaKayitToplam = yuvaKayitToplam;
    }

    public String getSonrakiRozet() {
        return sonrakiRozet;
    }

    public void setSonrakiRozet(String sonrakiRozet) {
        this.sonrakiRozet = sonrakiRozet;
    }

    public Long getSonrakiRozeteKalanKayit() {
        return sonrakiRozeteKalanKayit;
    }

    public void setSonrakiRozeteKalanKayit(Long sonrakiRozeteKalanKayit) {
        this.sonrakiRozeteKalanKayit = sonrakiRozeteKalanKayit;
    }

    public String getMevcutRozetOdulu() {
        return mevcutRozetOdulu;
    }

    public void setMevcutRozetOdulu(String mevcutRozetOdulu) {
        this.mevcutRozetOdulu = mevcutRozetOdulu;
    }

    public String getSonrakiRozetOdulu() {
        return sonrakiRozetOdulu;
    }

    public void setSonrakiRozetOdulu(String sonrakiRozetOdulu) {
        this.sonrakiRozetOdulu = sonrakiRozetOdulu;
    }

    public String getOdulTeslimBilgisi() {
        return odulTeslimBilgisi;
    }

    public void setOdulTeslimBilgisi(String odulTeslimBilgisi) {
        this.odulTeslimBilgisi = odulTeslimBilgisi;
    }
}
