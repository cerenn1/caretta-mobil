package com.caretta.proje.veri.model;

import java.util.List;
import java.util.Map;

/**
 * GET /api/kapsam-alani cevabi - HERKESE ACIK (giris/token GEREKMEZ), kisisel
 * veri icermez. Web tarafindaki (frontend/index.html "Etkimiz / Kapsam Alanimiz"
 * bolumu, frontend/script.js kapsamAlaniHtmlUret) ile AYNI mobil karsiligi.
 *
 * UC AYRI veri kumesi tasir - BILINCLI olarak birbirinden ayri gosterilmesi
 * gerekir, birbirine KARISTIRILMAMALIDIR:
 *   1) resmiKorumaAltindakiKumsallar / resmiVeriKaynagi - resmi kaynaklardan
 *      derlenmis korumali yuvalama kumsali listesi.
 *   2) maviBayrakSayilari / maviBayrakYili / maviBayrakKaynagi - Mavi Bayrak
 *      sertifikasi (FEE/TURCEV), yukaridaki listeden AYRI ve FARKLI bir sertifika.
 *   3) platformToplamYuvaKaydiSayisi / platformAktifOtelSayisi / platformKayitBolgeleri -
 *      resmi veri DEGIL, platforma girilen gercek kayitlardan anlik hesaplanir.
 */
public class KapsamAlani {

    private List<ResmiKumsalIlGrubu> resmiKorumaAltindakiKumsallar;
    private String resmiVeriKaynagi;

    private Map<String, Integer> maviBayrakSayilari;
    private Integer maviBayrakYili;
    private String maviBayrakKaynagi;

    private Long platformToplamYuvaKaydiSayisi;
    private Long platformAktifOtelSayisi;
    private List<BolgeKaydiSayisi> platformKayitBolgeleri;

    public List<ResmiKumsalIlGrubu> getResmiKorumaAltindakiKumsallar() {
        return resmiKorumaAltindakiKumsallar;
    }

    public void setResmiKorumaAltindakiKumsallar(List<ResmiKumsalIlGrubu> resmiKorumaAltindakiKumsallar) {
        this.resmiKorumaAltindakiKumsallar = resmiKorumaAltindakiKumsallar;
    }

    public String getResmiVeriKaynagi() {
        return resmiVeriKaynagi;
    }

    public void setResmiVeriKaynagi(String resmiVeriKaynagi) {
        this.resmiVeriKaynagi = resmiVeriKaynagi;
    }

    public Map<String, Integer> getMaviBayrakSayilari() {
        return maviBayrakSayilari;
    }

    public void setMaviBayrakSayilari(Map<String, Integer> maviBayrakSayilari) {
        this.maviBayrakSayilari = maviBayrakSayilari;
    }

    public Integer getMaviBayrakYili() {
        return maviBayrakYili;
    }

    public void setMaviBayrakYili(Integer maviBayrakYili) {
        this.maviBayrakYili = maviBayrakYili;
    }

    public String getMaviBayrakKaynagi() {
        return maviBayrakKaynagi;
    }

    public void setMaviBayrakKaynagi(String maviBayrakKaynagi) {
        this.maviBayrakKaynagi = maviBayrakKaynagi;
    }

    public Long getPlatformToplamYuvaKaydiSayisi() {
        return platformToplamYuvaKaydiSayisi;
    }

    public void setPlatformToplamYuvaKaydiSayisi(Long platformToplamYuvaKaydiSayisi) {
        this.platformToplamYuvaKaydiSayisi = platformToplamYuvaKaydiSayisi;
    }

    public Long getPlatformAktifOtelSayisi() {
        return platformAktifOtelSayisi;
    }

    public void setPlatformAktifOtelSayisi(Long platformAktifOtelSayisi) {
        this.platformAktifOtelSayisi = platformAktifOtelSayisi;
    }

    public List<BolgeKaydiSayisi> getPlatformKayitBolgeleri() {
        return platformKayitBolgeleri;
    }

    public void setPlatformKayitBolgeleri(List<BolgeKaydiSayisi> platformKayitBolgeleri) {
        this.platformKayitBolgeleri = platformKayitBolgeleri;
    }
}
