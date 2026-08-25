package com.caretta.proje.veri.model;

import java.util.List;

/**
 * GET /api/kapsam-alani cevabindaki "resmiKorumaAltindakiKumsallar" listesinin
 * her bir ogesi: bir ilin adi ve o ildeki resmi korumali yuvalama kumsallarinin
 * listesi. Web tarafindaki (frontend/script.js kapsamAlaniHtmlUret) "etki-il-grubu"
 * ile birebir ayni veriyi tasir.
 */
public class ResmiKumsalIlGrubu {

    private String il;
    private List<String> kumsallar;

    public String getIl() {
        return il;
    }

    public void setIl(String il) {
        this.il = il;
    }

    public List<String> getKumsallar() {
        return kumsallar;
    }

    public void setKumsallar(List<String> kumsallar) {
        this.kumsallar = kumsallar;
    }
}
