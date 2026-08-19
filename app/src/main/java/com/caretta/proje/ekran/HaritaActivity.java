package com.caretta.proje.ekran;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import com.caretta.proje.BuildConfig;
import com.caretta.proje.R;
import com.caretta.proje.veri.CarettaDepo;
import com.caretta.proje.veri.model.YuvaKaydi;

/**
 * Kullanicinin yuva/gozlem kayitlarini bir OSMDroid haritasi uzerinde, konumlarina
 * gore isaretcilerle (marker) gosteren ekran. Isaretci rengi kaydin durumuna gore
 * degisir (Aktif = yesil, Risk Altinda = kirmizi, Cikis Yapti = mavi).
 *
 * Tile'lar internetten indirildigi icin emulatorde internet erisimi kisitliysa
 * harita zemini bombos/gri kalabilir - bu durumda bile isaretciler yine gorunur
 * ve uygulama COKMEZ (bkz. isaretcileriGosterVeOdaklan).
 */
public class HaritaActivity extends TemelActivity {

    // Kayit yoksa (veya hicbirinin gecerli konumu yoksa) haritanin varsayilan olarak
    // odaklanacagi merkez (Antalya civari) ve zoom seviyesi.
    private static final double VARSAYILAN_ENLEM = 36.89;
    private static final double VARSAYILAN_BOYLAM = 30.71;
    private static final double VARSAYILAN_ZOOM = 10.0;

    // Tek kayit varsa o noktaya bu zoom seviyesiyle odaklanilir.
    private static final double TEK_KAYIT_ZOOM = 15.0;

    // Birden fazla kayit varsa sinir kutusunun (bounding box) etrafinda birakilacak
    // bosluk (piksel) - isaretciler haritanin kenarina yapismasin diye.
    private static final int SINIR_KUTUSU_DOLGUSU_PX = 100;

    private MapView mapView;
    private ProgressBar progressBarHarita;
    private TextView tvHaritaMesaj;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // OSMDroid'in OpenStreetMap tile sunucularindan harita gorseli indirebilmesi
        // icin User-Agent ZORUNLU - sunucular User-Agent'siz istekleri HTTP 403 ile
        // reddeder ve harita bombos/gri kalir. MapView olusturulmadan (setContentView'dan)
        // ONCE ayarlanmali.
        Configuration.getInstance().setUserAgentValue(BuildConfig.APPLICATION_ID);

        // Tile onbellegini uygulamanin kendi (uygulamaya ozel) dizininde tutuyoruz ki
        // depolama izni (WRITE_EXTERNAL_STORAGE) ISTEMEMIZE gerek kalmasin.
        // getExternalFilesDir(null) API 19+'ta izin gerektirmeyen, uygulamaya ozel bir
        // dizin dondurur; bazi cihazlarda null donebilecegi icin getCacheDir() ile
        // guvenli bir yedek saglanir.
        File onbellekTemelDizini = getExternalFilesDir(null);
        if (onbellekTemelDizini == null) {
            onbellekTemelDizini = getCacheDir();
        }
        Configuration.getInstance().setOsmdroidBasePath(onbellekTemelDizini);
        Configuration.getInstance().setOsmdroidTileCache(new File(onbellekTemelDizini, "osmdroid/tiles"));

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_harita);

        mapView = findViewById(R.id.mapView);
        progressBarHarita = findViewById(R.id.progressBarHarita);
        tvHaritaMesaj = findViewById(R.id.tvHaritaMesaj);

        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);

        kayitlariYukle();
    }

    private void kayitlariYukle() {
        mesajGizle();
        progressBarHarita.setVisibility(View.VISIBLE);

        CarettaDepo.getInstance(this).yuvaKayitlariniGetir(new CarettaDepo.Sonuc<List<YuvaKaydi>>() {
            @Override
            public void basarili(List<YuvaKaydi> veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarHarita.setVisibility(View.GONE);
                isaretcileriGosterVeOdaklan(veri);
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarHarita.setVisibility(View.GONE);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    return;
                }
                // Kayitlar cekilemese bile harita yine acik kalir (varsayilan gorunumde) -
                // sadece anlasilir bir hata mesaji gosterilir, uygulama COKMEZ.
                mesajGoster(mesaj);
                varsayilanGorunumeGit();
            }
        });
    }

    /**
     * Gelen her yuva kaydi icin durumuna gore renklendirilmis bir isaretci ekler ve
     * haritayi kayitlarin bulundugu bolgeye odaklar. Kayit yoksa (ya da hicbirinin
     * gecerli konumu yoksa) harita yine acik kalir, sadece bilgilendirici bir mesaj
     * gosterilir - COKMEZ.
     */
    private void isaretcileriGosterVeOdaklan(List<YuvaKaydi> kayitlar) {
        mapView.getOverlays().clear();

        if (kayitlar == null || kayitlar.isEmpty()) {
            mesajGoster(getString(R.string.harita_bos_liste));
            varsayilanGorunumeGit();
            return;
        }

        List<GeoPoint> noktalar = new ArrayList<>();

        for (YuvaKaydi kayit : kayitlar) {
            if (kayit.getLatitude() == null || kayit.getLongitude() == null) {
                // Konumu olmayan/gecersiz bir kayit haritada gosterilemez - atlanir, COKMEZ.
                continue;
            }

            GeoPoint nokta = new GeoPoint(kayit.getLatitude(), kayit.getLongitude());
            noktalar.add(nokta);

            Marker isaretci = new Marker(mapView);
            isaretci.setPosition(nokta);
            // Pin ikonunun sivri ucu koordinatin tam ustunde dursun diye anchor
            // yatayda merkez, dikeyde alt olarak ayarlanir.
            isaretci.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            isaretci.setIcon(durumIsaretIkonu(kayit.getDurum()));

            String tarih = kayit.getTarih() != null ? kayit.getTarih() : "-";
            isaretci.setTitle(getString(R.string.harita_ogesi_tarih_durum, tarih, durumGoruntule(kayit.getDurum())));
            String notlar = kayit.getNotlar();
            isaretci.setSnippet(notlar == null || notlar.trim().isEmpty()
                    ? getString(R.string.harita_not_yok) : notlar);

            // Isaretciye tiklaninca OSMDroid'in varsayilan davranisi (ozel bir
            // OnMarkerClickListener atanmadigi icin) baslik/aciklamayi gosteren
            // varsayilan InfoWindow'u acar - ayrica kod yazmaya gerek yok.
            mapView.getOverlays().add(isaretci);
        }

        mapView.invalidate();

        if (noktalar.isEmpty()) {
            // Kayitlar vardi ama hicbirinin gecerli (latitude/longitude dolu) konumu yoktu.
            mesajGoster(getString(R.string.harita_bos_liste));
            varsayilanGorunumeGit();
            return;
        }

        if (noktalar.size() == 1) {
            GeoPoint tekNokta = noktalar.get(0);
            // MapView henuz olculmeden (layout tamamlanmadan) merkez/zoom ayari
            // dogru calismayabilir - mapView.post(...) ile layout sonrasina birakilir.
            mapView.post(() -> {
                mapView.getController().setZoom(TEK_KAYIT_ZOOM);
                mapView.getController().setCenter(tekNokta);
            });
            return;
        }

        // zoomToBoundingBox, MapView henuz olculmemisken (layout tamamlanmadan) yanlis
        // calisir/etkisiz kalir - bu yuzden mapView.post(...) ile layout tamamlandiktan
        // SONRA cagrilir.
        BoundingBox sinirKutusu = BoundingBox.fromGeoPoints(noktalar);
        mapView.post(() -> mapView.zoomToBoundingBox(sinirKutusu, false, SINIR_KUTUSU_DOLGUSU_PX));
    }

    /** Kayit yoksa/hata olusursa haritayi Antalya civarinda varsayilan bir gorunume getirir. */
    private void varsayilanGorunumeGit() {
        mapView.post(() -> {
            mapView.getController().setZoom(VARSAYILAN_ZOOM);
            mapView.getController().setCenter(new GeoPoint(VARSAYILAN_ENLEM, VARSAYILAN_BOYLAM));
        });
    }

    /**
     * Tek bir pin drawable'ini (ic_marker_pin) kaydin durumuna gore renklendirir:
     * AKTIF = yesil, RISK_ALTINDA = kirmizi, CIKIS_YAPTI (veya bilinmeyen bir kod) = mavi.
     */
    private Drawable durumIsaretIkonu(String durumKodu) {
        int renk;
        if ("AKTIF".equals(durumKodu)) {
            renk = ContextCompat.getColor(this, R.color.marker_aktif_yesil);
        } else if ("RISK_ALTINDA".equals(durumKodu)) {
            renk = ContextCompat.getColor(this, R.color.marker_risk_kirmizi);
        } else {
            renk = ContextCompat.getColor(this, R.color.marker_cikis_mavi);
        }

        Drawable pin = ContextCompat.getDrawable(this, R.drawable.ic_marker_pin);
        Drawable renklendirilmisPin = DrawableCompat.wrap(pin.mutate());
        DrawableCompat.setTint(renklendirilmisPin, renk);
        return renklendirilmisPin;
    }

    /**
     * Backend'in kod degerlerini (AKTIF, CIKIS_YAPTI, RISK_ALTINDA) okunabilir Turkce
     * metne cevirir - YuvaKaydiAdapter'daki karsiligiyla BIREBIR ayni.
     */
    private String durumGoruntule(String durumKodu) {
        if (durumKodu == null) {
            return "-";
        }
        switch (durumKodu) {
            case "AKTIF":
                return "Aktif";
            case "CIKIS_YAPTI":
                return "Cikis Yapti";
            case "RISK_ALTINDA":
                return "Risk Altinda";
            default:
                return durumKodu;
        }
    }

    private void mesajGoster(String mesaj) {
        tvHaritaMesaj.setText(mesaj);
        tvHaritaMesaj.setVisibility(View.VISIBLE);
    }

    private void mesajGizle() {
        tvHaritaMesaj.setVisibility(View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        mapView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        mapView.onDetach();
        super.onDestroy();
    }
}
