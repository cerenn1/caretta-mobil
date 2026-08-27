package com.caretta.proje.veri.model;

/** POST /api/otel/{id}/koltuk-satin-alma istek govdesi. */
public class KoltukSatinAlmaIstek {

    private int koltukSayisi;

    public KoltukSatinAlmaIstek(int koltukSayisi) {
        this.koltukSayisi = koltukSayisi;
    }

    public int getKoltukSayisi() {
        return koltukSayisi;
    }

    public void setKoltukSayisi(int koltukSayisi) {
        this.koltukSayisi = koltukSayisi;
    }
}
