package com.caretta.proje.veri.model;

/** PATCH /api/otel/{id}/calisanlar/{calisanId}/durum istek govdesi. */
public class CalisanDurumIstek {

    private boolean aktif;

    public CalisanDurumIstek(boolean aktif) {
        this.aktif = aktif;
    }

    public boolean isAktif() {
        return aktif;
    }

    public void setAktif(boolean aktif) {
        this.aktif = aktif;
    }
}
