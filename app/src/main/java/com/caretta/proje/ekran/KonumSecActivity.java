package com.caretta.proje.ekran;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

import java.util.Locale;

import com.caretta.proje.R;

/**
 * Kullanicinin haritaya dokunarak bir yuva/gozlem kaydinin konumunu isaretlemesini
 * saglayan ekran. Saha calisani yuvanin tam ustunde durmuyor olabilir - "Konumumu Al"
 * (GPS) butonunun aksine, kullanici kumsalda biraz uzaktan bakip yuvanin yerini
 * elle isaretleyebilir.
 *
 * Bu ekran hicbir zaman konum izni ISTEMEZ - sadece daha once (baska bir ekranda)
 * verilmisse sessizce kullanir. Izin yoksa/GPS gecikirse harita yine Antalya civarinda
 * varsayilan bir gorunumle acilir, UYGULAMA COKMEZ.
 */
public class KonumSecActivity extends TemelActivity {

    // Cagiran Activity'nin (varsa) formdaki mevcut enlem/boylami gondermesi icin.
    // Sonuc Intent'inde de AYNI anahtarlarla donulur.
    public static final String EXTRA_ENLEM = "com.caretta.proje.ekran.KonumSecActivity.ENLEM";
    public static final String EXTRA_BOYLAM = "com.caretta.proje.ekran.KonumSecActivity.BOYLAM";

    // Formda gecerli koordinat yoksa ve GPS de kullanilamiyorsa haritanin varsayilan
    // olarak odaklanacagi merkez (Antalya civari) ve zoom seviyesi.
    private static final double VARSAYILAN_ENLEM = 36.89;
    private static final double VARSAYILAN_BOYLAM = 30.71;
    private static final double VARSAYILAN_ZOOM = 12.0;

    // Bilinen (formdan gelen ya da GPS'ten alinan) tek bir noktaya odaklanirken
    // kullanilacak zoom seviyesi.
    private static final double SECILI_NOKTA_ZOOM = 15.0;

    // Bu ekran sessizce (kullaniciyi bekletmeden) GPS denedigi icin "Konumumu Al"
    // butonundakinden (20 sn) daha kisa bir zaman asimi kullanilir - sure dolunca
    // sadece varsayilan/mevcut gorunum kalir, hicbir hata mesaji GOSTERILMEZ.
    private static final long KONUM_ZAMAN_ASIMI_MS = 8_000L;

    private static final String DURUM_SECILI_ENLEM = "secili_enlem";
    private static final String DURUM_SECILI_BOYLAM = "secili_boylam";

    private MapView mapView;
    private TextView tvKoordinat;
    private Button btnKonumuKullan;
    private Button btnIptal;

    // Haritada secilen noktayi gosteren TEK isaretci - yeni bir dokunusta yeni isaretci
    // EKLENMEZ, mevcut olanin konumu guncellenir (haritada isaretci birikmesin).
    private Marker secimIsaretcisi;

    private Double seciliEnlem;
    private Double seciliBoylam;

    private FusedLocationProviderClient konumIstemcisi;
    private CancellationTokenSource iptalTokenKaynagi;
    private final Handler zamanAsimiHandler = new Handler(Looper.getMainLooper());
    private Runnable zamanAsimiRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // OSMDroid kurulumu HaritaActivity ile ORTAK - bkz. HaritaKurulum.
        HaritaKurulum.baslat(this);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_konum_sec);

        mapView = findViewById(R.id.mapView);
        tvKoordinat = findViewById(R.id.tvKoordinat);
        btnKonumuKullan = findViewById(R.id.btnKonumuKullan);
        btnIptal = findViewById(R.id.btnIptal);

        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);

        // Haritaya tek dokunusu yakalayan "gorunmez" overlay. index 0'a (listenin basina)
        // eklenir ki ileride eklenecek isaretci overlay'i dokunma onceligini alsin -
        // bu, OSMDroid'in MapEventsOverlay icin onerdigi standart kullanimdir.
        MapEventsReceiver haritaTiklamaAlicisi = new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                noktayiSecVeGoster(p);
                return true;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return false;
            }
        };
        mapView.getOverlays().add(0, new MapEventsOverlay(haritaTiklamaAlicisi));

        konumIstemcisi = LocationServices.getFusedLocationProviderClient(this);

        btnKonumuKullan.setOnClickListener(v -> secilenKonumuOnayla());
        btnIptal.setOnClickListener(v -> iptalEtVeKapat());

        if (savedInstanceState != null && geriYuklenecekSecimVarMi(savedInstanceState)) {
            GeoPoint kayitliNokta = new GeoPoint(
                    savedInstanceState.getDouble(DURUM_SECILI_ENLEM),
                    savedInstanceState.getDouble(DURUM_SECILI_BOYLAM));
            noktayiSecVeGoster(kayitliNokta);
            odaklan(kayitliNokta, SECILI_NOKTA_ZOOM);
            return;
        }

        baslangicNoktasiniBelirle();
    }

    private static boolean geriYuklenecekSecimVarMi(Bundle savedInstanceState) {
        return savedInstanceState.containsKey(DURUM_SECILI_ENLEM)
                && savedInstanceState.containsKey(DURUM_SECILI_BOYLAM);
    }

    /**
     * Ekran ilk acildiginda haritanin nereye odaklanacagina karar verir - oncelik sirasi:
     * 1) Cagiran ekran (YuvaKayitActivity) formda ZATEN gecerli bir koordinat gonderdiyse
     *    o noktaya odaklanilir ve oraya isaretci konur (kullanici onceki secimini duzeltebilsin).
     * 2) Yoksa ve konum izni ZATEN verilmisse (bu ekran IZIN ISTEMEZ), kullanicinin guncel
     *    konumuna sessizce odaklanmayi dener.
     * 3) Hicbiri yoksa/basarisiz olursa Antalya civarinda varsayilan bir gorunum kullanilir.
     */
    private void baslangicNoktasiniBelirle() {
        Intent gelenIntent = getIntent();
        if (gelenIntent.hasExtra(EXTRA_ENLEM) && gelenIntent.hasExtra(EXTRA_BOYLAM)) {
            double enlem = gelenIntent.getDoubleExtra(EXTRA_ENLEM, Double.NaN);
            double boylam = gelenIntent.getDoubleExtra(EXTRA_BOYLAM, Double.NaN);
            if (!Double.isNaN(enlem) && !Double.isNaN(boylam)) {
                GeoPoint nokta = new GeoPoint(enlem, boylam);
                noktayiSecVeGoster(nokta);
                odaklan(nokta, SECILI_NOKTA_ZOOM);
                return;
            }
        }

        // Formda gecerli bir koordinat yoktu - harita hemen BOMBOS/beklemede kalmasin diye
        // once varsayilan gorunume gidilir, ardindan izin zaten varsa (ISTENMEDEN) kullanicinin
        // konumuna sessizce odaklanmayi denenir. GPS sonucu gec gelirse (ya da hic gelmezse)
        // varsayilan gorunum zaten ekranda oldugu icin kullanici bekletilmez.
        odaklan(new GeoPoint(VARSAYILAN_ENLEM, VARSAYILAN_BOYLAM), VARSAYILAN_ZOOM);
        izinVarsaKonumaSessizceOdaklanmayiDene();
    }

    @SuppressLint("MissingPermission")
    private void izinVarsaKonumaSessizceOdaklanmayiDene() {
        boolean fineVerildi = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean coarseVerildi = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;

        if (!fineVerildi && !coarseVerildi) {
            // Izin YOKSA burada ASLA istenmez - varsayilan (Antalya) gorunum yeterlidir.
            return;
        }

        iptalTokenKaynagi = new CancellationTokenSource();

        zamanAsimiRunnable = () -> {
            iptalTokenKaynagi.cancel();
            zamanAsimiRunnable = null;
        };
        zamanAsimiHandler.postDelayed(zamanAsimiRunnable, KONUM_ZAMAN_ASIMI_MS);

        konumIstemcisi.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, iptalTokenKaynagi.getToken())
                .addOnSuccessListener(this::gpsKonumuGeldi)
                .addOnFailureListener(hata -> zamanAsiminiIptalEt());
    }

    private void gpsKonumuGeldi(Location konum) {
        zamanAsiminiIptalEt();

        // Kullanici GPS sonucu gelmeden ONCE haritaya dokunup zaten bir nokta sectiyse,
        // gec gelen GPS sonucu bu secimi EZMEMELI.
        if (!ekranAktifMi() || konum == null || seciliEnlem != null) {
            return;
        }

        odaklan(new GeoPoint(konum.getLatitude(), konum.getLongitude()), SECILI_NOKTA_ZOOM);
    }

    private void zamanAsiminiIptalEt() {
        if (zamanAsimiRunnable != null) {
            zamanAsimiHandler.removeCallbacks(zamanAsimiRunnable);
            zamanAsimiRunnable = null;
        }
    }

    /**
     * MapView henuz olculmeden (layout tamamlanmadan) merkez/zoom ayari dogru
     * calismayabilir - mapView.post(...) ile layout sonrasina birakilir (HaritaActivity'deki
     * ile AYNI desen).
     */
    private void odaklan(GeoPoint nokta, double zoom) {
        mapView.post(() -> {
            mapView.getController().setZoom(zoom);
            mapView.getController().setCenter(nokta);
        });
    }

    /**
     * Haritada dokunulan (ya da bilinen bir baslangic) noktayi secili konum yapar:
     * isaretciyi o noktaya tasir (yeni isaretci EKLEMEZ), alttaki koordinat metnini
     * gunceller ve "Bu Konumu Kullan" butonunu aktif eder.
     */
    private void noktayiSecVeGoster(GeoPoint nokta) {
        seciliEnlem = nokta.getLatitude();
        seciliBoylam = nokta.getLongitude();

        if (secimIsaretcisi == null) {
            secimIsaretcisi = new Marker(mapView);
            // Pin ikonunun sivri ucu koordinatin tam ustunde dursun diye anchor
            // yatayda merkez, dikeyde alt olarak ayarlanir (HaritaActivity'deki ile AYNI).
            secimIsaretcisi.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            secimIsaretcisi.setIcon(secimIsaretIkonu());
            mapView.getOverlays().add(secimIsaretcisi);
        }
        secimIsaretcisi.setPosition(nokta);
        mapView.invalidate();

        // Cihaz dili Turkce oldugunda varsayilan sayi formati ondalik ayirici olarak
        // VIRGUL uretir - bu hem Double.parseDouble'i kirar hem backend'e bozuk veri
        // gonderir. Locale.US ile nokta GARANTI edilir (konum ozelliginde cozulen hata,
        // burada TEKRARLANMAZ).
        tvKoordinat.setText(String.format(Locale.US, "%.6f, %.6f", seciliEnlem, seciliBoylam));
        btnKonumuKullan.setEnabled(true);
    }

    private Drawable secimIsaretIkonu() {
        Drawable pin = ContextCompat.getDrawable(this, R.drawable.ic_marker_pin);
        Drawable renklendirilmisPin = DrawableCompat.wrap(pin.mutate());
        DrawableCompat.setTint(renklendirilmisPin, ContextCompat.getColor(this, R.color.deniz_mavisi_koyu));
        return renklendirilmisPin;
    }

    private void secilenKonumuOnayla() {
        if (seciliEnlem == null || seciliBoylam == null) {
            // Buton zaten devre disi olmali - bu sadece savunma amacli ikinci bir kontrol,
            // bos sonuc DONULMEZ.
            return;
        }

        Intent sonuc = new Intent();
        sonuc.putExtra(EXTRA_ENLEM, seciliEnlem);
        sonuc.putExtra(EXTRA_BOYLAM, seciliBoylam);
        setResult(RESULT_OK, sonuc);
        finish();
    }

    private void iptalEtVeKapat() {
        setResult(RESULT_CANCELED);
        finish();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        // Ekran dondurulunce secilen konum KAYBOLMASIN diye saklanir (OtelPanelActivity'deki
        // kamera fotografi saklama deseniyle AYNI mantik).
        if (seciliEnlem != null && seciliBoylam != null) {
            outState.putDouble(DURUM_SECILI_ENLEM, seciliEnlem);
            outState.putDouble(DURUM_SECILI_BOYLAM, seciliBoylam);
        }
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
        if (iptalTokenKaynagi != null) {
            iptalTokenKaynagi.cancel();
        }
        zamanAsimiHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
