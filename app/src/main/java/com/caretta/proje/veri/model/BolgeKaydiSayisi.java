package com.caretta.proje.veri.model;

/**
 * GET /api/kapsam-alani cevabindaki "platformKayitBolgeleri" listesinin her bir
 * ogesi - platforma girilen yuva/gozlem kayitlarinin konumlarina gore OTOMATIK
 * hesaplanan bolge gruplamasi (elle girilmez). "il" alani null olabilir (ornegin
 * "Diger Bolge" grubu icin) - bu yuzden String olarak tutulur, primitive degil.
 */
public class BolgeKaydiSayisi {

    private String bolgeAdi;
    private String il;
    private Long kayitSayisi;

    public String getBolgeAdi() {
        return bolgeAdi;
    }

    public void setBolgeAdi(String bolgeAdi) {
        this.bolgeAdi = bolgeAdi;
    }

    public String getIl() {
        return il;
    }

    public void setIl(String il) {
        this.il = il;
    }

    public Long getKayitSayisi() {
        return kayitSayisi;
    }

    public void setKayitSayisi(Long kayitSayisi) {
        this.kayitSayisi = kayitSayisi;
    }
}
