package com.caretta.proje.veri.model;

/**
 * POST /api/otel/{id}/koltuk-satin-alma cevabi - Stripe Checkout URL'i ile
 * satin alma kaydinin id'sini tasir. checkoutUrl, tarayicida (ACTION_VIEW) acilir.
 */
public class KoltukSatinAlmaCevap {

    private String checkoutUrl;
    private Long koltukSatinAlmaId;

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public void setCheckoutUrl(String checkoutUrl) {
        this.checkoutUrl = checkoutUrl;
    }

    public Long getKoltukSatinAlmaId() {
        return koltukSatinAlmaId;
    }

    public void setKoltukSatinAlmaId(Long koltukSatinAlmaId) {
        this.koltukSatinAlmaId = koltukSatinAlmaId;
    }
}
