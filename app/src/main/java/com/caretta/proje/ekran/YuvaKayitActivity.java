package com.caretta.proje.ekran;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.DatePickerDialog;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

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

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.caretta.proje.R;
import com.caretta.proje.veri.CarettaDepo;
import com.caretta.proje.veri.model.YuvaKaydi;
import com.caretta.proje.veri.model.YuvaKaydiIstek;

/**
 * Kullanicinin yuva/gozlem kayitlarini eklemesini ve listelemesini saglayan ekran.
 * Ustte ekleme formu, altta RecyclerView ile mevcut kayitlarin listesi bulunur.
 *
 * Konum SADECE haritadan seciliyor: form acilir acilmaz harita dogrudan gorunur
 * (ayri bir "baslat" butonu yok), varsayilan olarak Antalya civarina odaklanip bir
 * isaretciyle gelir, ardindan konum izni varsa/verilirse GERCEK konuma tasinir.
 * Kullanici her zaman haritaya dokunarak isaretciyi istedigi yere kaydirabilir.
 * Bu davranis, web tarafindaki (Leaflet) esdeger degisiklikle BIREBIR aynidir.
 */
public class YuvaKayitActivity extends TemelActivity {

    // Spinner pozisyonlari res/values/strings.xml -> durum_secenekleri dizisiyle
    // BIREBIR ayni sirada olmali: 0 = Aktif, 1 = Cikis Yapti, 2 = Risk Altinda.
    private static final String[] DURUM_KODLARI = {"AKTIF", "CIKIS_YAPTI", "RISK_ALTINDA"};

    // Backend LocalDate bekliyor - format sabit "yyyy-MM-dd" olmali.
    private static final SimpleDateFormat TARIH_FORMATI = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    // Formda gecerli bir koordinat olmadigi (ilk acilis) durumunda haritanin varsayilan
    // olarak odaklanacagi merkez (Antalya civari) ve zoom seviyesi - KonumSecActivity'de
    // kullanilan degerlerle AYNI.
    private static final double VARSAYILAN_ENLEM = 36.89;
    private static final double VARSAYILAN_BOYLAM = 30.71;
    private static final double VARSAYILAN_ZOOM = 12.0;

    // Bilinen (GPS'ten alinan ya da kullanicinin dokundugu) tek bir noktaya odaklanirken
    // kullanilacak zoom seviyesi.
    private static final double SECILI_NOKTA_ZOOM = 15.0;

    // Bu ekran acilir acilmaz (kullanici bir seye tiklamadan) sessizce GPS denedigi icin
    // kisa bir zaman asimi kullanilir - sure dolunca hicbir hata mesaji GOSTERILMEZ,
    // harita zaten Antalya varsayilaninda gorunur durumdadir.
    private static final long KONUM_ZAMAN_ASIMI_MS = 8_000L;

    private EditText etTarih;
    private Spinner spinnerDurum;
    private EditText etNotlar;
    private ProgressBar progressBarEkleme;
    private Button btnEkle;
    private TextView tvHataEkleme;

    private ProgressBar progressBarListe;
    private TextView tvListeHata;
    private TextView tvBosListe;
    private RecyclerView recyclerViewKayitlar;
    private YuvaKaydiAdapter adapter;

    private Button btnHaritadaGoster;

    // Fotograf (opsiyonel) - OtelPanelActivity'deki kapanis kaniti yukleme akisiyla
    // AYNI desen (kamera/galeri secimi, FileProvider, gecici dosya temizligi).
    private static final String DURUM_SECILI_FOTO_URI = "yuva_secili_foto_uri";
    private static final String DURUM_AKTIF_KAMERA_DOSYA_YOLU = "yuva_aktif_kamera_dosya_yolu";

    private ImageView ivOnizleme;
    private TextView tvFotoDurum;
    private Button btnFotoSec;
    private Button btnFotoCek;

    private Uri seciliFotografUri;
    private File aktifKameraGeciciDosyasi;
    private File beklenenCekimDosyasi;
    private Uri beklenenCekimUri;

    private final ActivityResultLauncher<PickVisualMediaRequest> fotoSeciciLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::fotografSecildi);

    private final ActivityResultLauncher<Uri> cekimLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), this::fotografCekildi);

    private final ActivityResultLauncher<String> kameraIzniLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), this::kameraIzinSonucuGeldi);

    private MapView mapViewKonumSecici;
    private TextView tvSeciliKonum;

    // Haritada secilen noktayi gosteren TEK isaretci - yeni bir dokunusta yeni isaretci
    // EKLENMEZ, mevcut olanin konumu guncellenir (haritada isaretci birikmesin).
    private Marker secimIsaretcisi;

    private Double seciliEnlem;
    private Double seciliBoylam;

    // Kullanici haritaya (GPS sonucu gelmeden ONCE) zaten dokunduysa, gec gelen GPS
    // sonucu bu secimi EZMEMELI - bkz. konumAlindi().
    private boolean kullaniciHaritayaDokunduMu = false;

    private FusedLocationProviderClient konumIstemcisi;
    private CancellationTokenSource iptalTokenKaynagi;
    private final Handler zamanAsimiHandler = new Handler(Looper.getMainLooper());
    private Runnable zamanAsimiRunnable;

    // FINE veya COARSE'dan en az biri verilirse konum alma denenir; ikisi de reddedilirse
    // (ya da hata olursa) UYGULAMA COKMEZ, harita sessizce Antalya varsayilaninda kalir.
    private final ActivityResultLauncher<String[]> konumIzniLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), this::konumIzinSonucuGeldi);

    private final Calendar seciliTarihTakvimi = Calendar.getInstance();
    private String seciliTarihStr;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // OSMDroid kurulumu HaritaActivity ile ORTAK - bkz. HaritaKurulum. setContentView(...)
        // CAGRILMADAN ONCE cagrilmalidir, aksi halde tile sunuculari 403 doner.
        HaritaKurulum.baslat(this);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_yuva_kayit);

        etTarih = findViewById(R.id.etTarih);
        spinnerDurum = findViewById(R.id.spinnerDurum);
        etNotlar = findViewById(R.id.etNotlar);
        progressBarEkleme = findViewById(R.id.progressBarEkleme);
        btnEkle = findViewById(R.id.btnEkle);
        tvHataEkleme = findViewById(R.id.tvHataEkleme);

        progressBarListe = findViewById(R.id.progressBarListe);
        tvListeHata = findViewById(R.id.tvListeHata);
        tvBosListe = findViewById(R.id.tvBosListe);
        recyclerViewKayitlar = findViewById(R.id.recyclerViewKayitlar);

        ivOnizleme = findViewById(R.id.ivOnizleme);
        tvFotoDurum = findViewById(R.id.tvFotoDurum);
        btnFotoSec = findViewById(R.id.btnFotoSec);
        btnFotoCek = findViewById(R.id.btnFotoCek);
        btnFotoSec.setOnClickListener(v -> fotoSeciciyiAc());
        btnFotoCek.setOnClickListener(v -> fotoCekmeyiBaslat());

        // Cihazda kamera yoksa (emulator profili/tablet) buton gizlenir - tiklaninca
        // cokecek bir kamera Intent'i asla baslatilmaz (OtelPanelActivity ile AYNI).
        boolean kameraVar = getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY);
        if (!kameraVar) {
            btnFotoCek.setVisibility(View.GONE);
        }

        if (savedInstanceState != null) {
            seciliFotografUri = uriKurtar(savedInstanceState, DURUM_SECILI_FOTO_URI);
            String kameraDosyaYolu = savedInstanceState.getString(DURUM_AKTIF_KAMERA_DOSYA_YOLU);
            if (kameraDosyaYolu != null) {
                aktifKameraGeciciDosyasi = new File(kameraDosyaYolu);
            }
            if (seciliFotografUri != null) {
                ivOnizleme.setImageURI(seciliFotografUri);
                ivOnizleme.setVisibility(View.VISIBLE);
                tvFotoDurum.setText(R.string.yuva_foto_secildi);
            }
        }

        mapViewKonumSecici = findViewById(R.id.mapViewKonumSecici);
        tvSeciliKonum = findViewById(R.id.tvSeciliKonum);
        // konumIstemcisi, konumSeciciyiKur() ICINDE (konumAlmayaBasla -> konumuAl uzerinden)
        // KULLANILDIGI icin buradan ONCE atanmis olmasi SART - aksi halde NullPointerException.
        konumIstemcisi = LocationServices.getFusedLocationProviderClient(this);
        konumSeciciyiKur();

        // Tarih alani varsayilan olarak bugun - kullanici tiklarsa DatePickerDialog acilir.
        seciliTarihStr = TARIH_FORMATI.format(seciliTarihTakvimi.getTime());
        etTarih.setText(seciliTarihStr);
        etTarih.setOnClickListener(v -> tarihSeciciyiGoster());

        adapter = new YuvaKaydiAdapter();
        recyclerViewKayitlar.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewKayitlar.setAdapter(adapter);

        btnEkle.setOnClickListener(v -> kaydiEkleDene());

        // Kayitlari harita uzerinde gormek icin HaritaActivity'yi acar - kendi ekrani
        // kayitlari CarettaDepo uzerinden tekrar cektigi icin burada veri tasimaya gerek yok.
        btnHaritadaGoster = findViewById(R.id.btnHaritadaGoster);
        btnHaritadaGoster.setOnClickListener(v -> startActivity(new Intent(this, HaritaActivity.class)));

        altSekmeyiKur(SEKME_KAYITLARIM);

        kayitlariYukle();
    }

    /**
     * Konum secici haritayi kurar: once Antalya varsayilanina odaklanip bir isaretci
     * yerlestirir (kullanici hic dokunmasa bile HER ZAMAN gecerli bir konum olsun diye),
     * sonra konum izni varsa/verilirse GERCEK konuma tasimayi dener.
     */
    private void konumSeciciyiKur() {
        mapViewKonumSecici.setTileSource(TileSourceFactory.MAPNIK);
        mapViewKonumSecici.setMultiTouchControls(true);

        // Haritaya tek dokunusu yakalayan "gorunmez" overlay. index 0'a (listenin basina)
        // eklenir ki isaretci overlay'i dokunma onceligini alsin - OSMDroid'in
        // MapEventsOverlay icin onerdigi standart kullanimdir.
        MapEventsReceiver haritaTiklamaAlicisi = new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                kullaniciHaritayaDokunduMu = true;
                noktayiSecVeGoster(p);
                return true;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return false;
            }
        };
        mapViewKonumSecici.getOverlays().add(0, new MapEventsOverlay(haritaTiklamaAlicisi));

        GeoPoint varsayilanNokta = new GeoPoint(VARSAYILAN_ENLEM, VARSAYILAN_BOYLAM);
        noktayiSecVeGoster(varsayilanNokta);
        odaklan(varsayilanNokta, VARSAYILAN_ZOOM);

        konumAlmayaBasla();
    }

    /**
     * Izin zaten varsa dogrudan konum alinir; yoksa runtime izin diyalogu gosterilir.
     * Web'deki navigator.geolocation.getCurrentPosition() gerekirse izni otomatik
     * sordugu icin, mobilde de AYNI davranis icin izin burada aktif olarak istenir
     * (KonumSecActivity'nin "asla izin istemem" davranisindan BILINCLI olarak FARKLIDIR).
     */
    private void konumAlmayaBasla() {
        boolean fineVerildi = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean coarseVerildi = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;

        if (fineVerildi || coarseVerildi) {
            konumuAl();
            return;
        }

        konumIzniLauncher.launch(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        });
    }

    /**
     * Izin sonucu geldiginde cagrilir. Izin verilirse konum alinir; reddedilirse
     * (kalici ya da degil) SESSIZCE Antalya varsayilaninda kalinir - hicbir hata
     * mesaji GOSTERILMEZ, UYGULAMA COKMEZ.
     */
    private void konumIzinSonucuGeldi(Map<String, Boolean> sonuclar) {
        boolean izinVerildi = Boolean.TRUE.equals(sonuclar.get(Manifest.permission.ACCESS_FINE_LOCATION))
                || Boolean.TRUE.equals(sonuclar.get(Manifest.permission.ACCESS_COARSE_LOCATION));

        if (izinVerildi) {
            konumuAl();
        }
    }

    /**
     * getLastLocation() TEK BASINA YETMEZ - taze baslatilmis bir emulatorde/cihazda
     * genelde null doner. getCurrentLocation() aktif olarak yeni bir konum ister.
     * Cagrilmadan once konumAlmayaBasla() icinde izin kontrolu zaten yapildigi icin
     * lint uyarisi @SuppressLint ile bastiriliyor.
     */
    @SuppressLint("MissingPermission")
    private void konumuAl() {
        iptalTokenKaynagi = new CancellationTokenSource();

        zamanAsimiRunnable = () -> {
            iptalTokenKaynagi.cancel();
            zamanAsimiRunnable = null;
        };
        zamanAsimiHandler.postDelayed(zamanAsimiRunnable, KONUM_ZAMAN_ASIMI_MS);

        konumIstemcisi.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, iptalTokenKaynagi.getToken())
                .addOnSuccessListener(this::konumAlindi)
                .addOnFailureListener(hata -> zamanAsiminiIptalEt());
    }

    private void konumAlindi(Location konum) {
        zamanAsiminiIptalEt();

        // Ekran kapandiysa, konum alinamadiysa ya da kullanici GPS sonucu gelmeden
        // ONCE haritaya zaten dokunduysa bu sonuc yoksayilir - kullanicinin kendi
        // secimi GPS'in gec gelen sonucuyla EZILMEZ.
        if (!ekranAktifMi() || konum == null || kullaniciHaritayaDokunduMu) {
            return;
        }

        GeoPoint nokta = new GeoPoint(konum.getLatitude(), konum.getLongitude());
        noktayiSecVeGoster(nokta);
        odaklan(nokta, SECILI_NOKTA_ZOOM);
    }

    private void zamanAsiminiIptalEt() {
        if (zamanAsimiRunnable != null) {
            zamanAsimiHandler.removeCallbacks(zamanAsimiRunnable);
            zamanAsimiRunnable = null;
        }
    }

    /**
     * MapView henuz olculmeden (layout tamamlanmadan) merkez/zoom ayari dogru
     * calismayabilir - mapView.post(...) ile layout sonrasina birakilir (HaritaActivity
     * ve eski KonumSecActivity'deki ile AYNI desen).
     */
    private void odaklan(GeoPoint nokta, double zoom) {
        mapViewKonumSecici.post(() -> {
            mapViewKonumSecici.getController().setZoom(zoom);
            mapViewKonumSecici.getController().setCenter(nokta);
        });
    }

    /**
     * Haritada dokunulan (ya da bilinen bir baslangic) noktayi secili konum yapar:
     * isaretciyi o noktaya tasir (yeni isaretci EKLEMEZ) ve alttaki salt-okunur
     * koordinat metnini gunceller.
     */
    private void noktayiSecVeGoster(GeoPoint nokta) {
        seciliEnlem = nokta.getLatitude();
        seciliBoylam = nokta.getLongitude();

        if (secimIsaretcisi == null) {
            secimIsaretcisi = new Marker(mapViewKonumSecici);
            // Pin ikonunun sivri ucu koordinatin tam ustunde dursun diye anchor
            // yatayda merkez, dikeyde alt olarak ayarlanir (HaritaActivity'deki ile AYNI).
            secimIsaretcisi.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            secimIsaretcisi.setIcon(secimIsaretIkonu());
            mapViewKonumSecici.getOverlays().add(secimIsaretcisi);
        }
        secimIsaretcisi.setPosition(nokta);
        mapViewKonumSecici.invalidate();

        // Cihaz dili Turkce oldugunda varsayilan sayi formati ondalik ayirici olarak
        // VIRGUL uretir - bu hem Double.parseDouble'i kirar hem backend'e bozuk veri
        // gonderir. String.format(Locale.US, ...) ile nokta GARANTI edilir; koordinat
        // metni getString(...) UZERINDEN degil (o da cihaz diline gore bicimlendirir)
        // duz metin birlestirmeyle olusturulur - bu hata daha once bulunup duzeltilmisti,
        // TEKRARLANMASIN. NOT: XML string kaynaklarinda SONDAKI bosluk aapt tarafindan
        // KIRPILIR - bu yuzden etiket ile koordinat arasindaki bosluk burada, kodda eklenir.
        String koordinatStr = String.format(Locale.US, "%.6f, %.6f", seciliEnlem, seciliBoylam);
        tvSeciliKonum.setText(getString(R.string.yuva_konum_secili_etiket) + " " + koordinatStr);
    }

    private Drawable secimIsaretIkonu() {
        Drawable pin = ContextCompat.getDrawable(this, R.drawable.ic_marker_pin);
        Drawable renklendirilmisPin = DrawableCompat.wrap(pin.mutate());
        DrawableCompat.setTint(renklendirilmisPin, ContextCompat.getColor(this, R.color.deniz_mavisi_koyu));
        return renklendirilmisPin;
    }

    private void tarihSeciciyiGoster() {
        int yil = seciliTarihTakvimi.get(Calendar.YEAR);
        int ay = seciliTarihTakvimi.get(Calendar.MONTH);
        int gun = seciliTarihTakvimi.get(Calendar.DAY_OF_MONTH);

        new DatePickerDialog(this, (view, secilenYil, secilenAy, secilenGun) -> {
            seciliTarihTakvimi.set(secilenYil, secilenAy, secilenGun);
            seciliTarihStr = TARIH_FORMATI.format(seciliTarihTakvimi.getTime());
            etTarih.setText(seciliTarihStr);
        }, yil, ay, gun).show();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (seciliFotografUri != null) {
            outState.putParcelable(DURUM_SECILI_FOTO_URI, seciliFotografUri);
        }
        if (aktifKameraGeciciDosyasi != null) {
            outState.putString(DURUM_AKTIF_KAMERA_DOSYA_YOLU, aktifKameraGeciciDosyasi.getAbsolutePath());
        }
    }

    /**
     * Bundle.getParcelable(String) API 33'ten itibaren deprecated - OtelPanelActivity
     * ile AYNI SDK-surumune-gore dallanma.
     */
    @SuppressWarnings("deprecation")
    private static Uri uriKurtar(Bundle bundle, String anahtar) {
        if (Build.VERSION.SDK_INT >= 33) {
            return bundle.getParcelable(anahtar, Uri.class);
        }
        return bundle.getParcelable(anahtar);
    }

    private void fotoSeciciyiAc() {
        PickVisualMediaRequest istek = new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build();
        fotoSeciciLauncher.launch(istek);
    }

    private void fotografSecildi(Uri uri) {
        if (uri == null) {
            return;
        }

        kameraGeciciDosyasiniTemizle();

        ContentResolver contentResolver = getContentResolver();
        String mimeTipi = contentResolver.getType(uri);
        boolean desteklenenTip = "image/jpeg".equals(mimeTipi) || "image/png".equals(mimeTipi);
        if (!desteklenenTip) {
            seciliFotografUri = null;
            ivOnizleme.setVisibility(View.GONE);
            tvFotoDurum.setText(R.string.otel_panel_hata_mime);
            return;
        }

        seciliFotografUri = uri;
        ivOnizleme.setImageURI(uri);
        ivOnizleme.setVisibility(View.VISIBLE);
        tvFotoDurum.setText(R.string.yuva_foto_secildi);
    }

    private void fotoCekmeyiBaslat() {
        boolean izinVerildi = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;

        if (izinVerildi) {
            kamerayiAc();
            return;
        }

        kameraIzniLauncher.launch(Manifest.permission.CAMERA);
    }

    private void kameraIzinSonucuGeldi(boolean izinVerildi) {
        if (izinVerildi) {
            kamerayiAc();
            return;
        }

        boolean tekrarSorulabilir = ActivityCompat.shouldShowRequestPermissionRationale(
                this, Manifest.permission.CAMERA);

        tvFotoDurum.setText(tekrarSorulabilir
                ? R.string.otel_panel_kamera_izni_reddedildi
                : R.string.otel_panel_kamera_izni_kalici_reddedildi);
    }

    private void kamerayiAc() {
        if (beklenenCekimDosyasi != null) {
            beklenenCekimDosyasi.delete();
            beklenenCekimDosyasi = null;
        }

        File dizin = new File(getCacheDir(), "yuva_fotograflari");
        if (!dizin.exists() && !dizin.mkdirs()) {
            tvFotoDurum.setText(R.string.otel_panel_kamera_hata);
            return;
        }

        File dosya = new File(dizin, "yuva_" + System.currentTimeMillis() + ".jpg");
        Uri hedefUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", dosya);

        beklenenCekimDosyasi = dosya;
        beklenenCekimUri = hedefUri;

        cekimLauncher.launch(hedefUri);
    }

    private void fotografCekildi(boolean basarili) {
        File dosya = beklenenCekimDosyasi;
        Uri uri = beklenenCekimUri;
        beklenenCekimDosyasi = null;
        beklenenCekimUri = null;

        if (!basarili) {
            if (dosya != null) {
                dosya.delete();
            }
            return;
        }

        kameraGeciciDosyasiniTemizle();
        aktifKameraGeciciDosyasi = dosya;

        seciliFotografUri = uri;
        ivOnizleme.setImageURI(uri);
        ivOnizleme.setVisibility(View.VISIBLE);
        tvFotoDurum.setText(R.string.yuva_foto_cekildi);
    }

    private void kameraGeciciDosyasiniTemizle() {
        if (aktifKameraGeciciDosyasi != null) {
            aktifKameraGeciciDosyasi.delete();
            aktifKameraGeciciDosyasi = null;
        }
    }

    private void kaydiEkleDene() {
        // Harita her zaman bir varsayilanla (Antalya) basladigi icin bu ASLA null
        // olmamalidir - yine de savunma amacli bir kontrol.
        if (seciliEnlem == null || seciliBoylam == null) {
            hataGosterEkleme(getString(R.string.yuva_hata_konum_yok));
            return;
        }

        String durumKodu = DURUM_KODLARI[spinnerDurum.getSelectedItemPosition()];
        String notlar = etNotlar.getText().toString().trim();

        tvHataEkleme.setVisibility(View.GONE);
        btnEkle.setEnabled(false);
        progressBarEkleme.setVisibility(View.VISIBLE);

        // Konum artik TEK bir akistan (harita) geldigi icin haritadanSecildiMi HER ZAMAN
        // true gonderilir - GPS'ten gelen baslangic konumu da nihayetinde haritanin
        // kendisidir, kullanici onu degistirmeden birakmis olsa bile.
        YuvaKaydiIstek istek = new YuvaKaydiIstek(
                seciliEnlem, seciliBoylam, seciliTarihStr, durumKodu, notlar.isEmpty() ? null : notlar,
                Boolean.TRUE);

        CarettaDepo.getInstance(this).yuvaKaydiEkle(istek, seciliFotografUri, new CarettaDepo.Sonuc<YuvaKaydi>() {
            @Override
            public void basarili(YuvaKaydi veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                btnEkle.setEnabled(true);
                progressBarEkleme.setVisibility(View.GONE);
                etNotlar.setText("");
                // Fotograf secimi/gecici kamera dosyasi kayit basariyla eklendikten
                // sonra sifirlanir - bir sonraki kayit icin eski fotograf tekrar
                // gonderilmez (OtelPanelActivity'deki ile AYNI mantik).
                seciliFotografUri = null;
                kameraGeciciDosyasiniTemizle();
                ivOnizleme.setVisibility(View.GONE);
                tvFotoDurum.setText(R.string.yuva_secili_foto_yok);
                // Harita/isaretci SON SECILEN konumda kalir (sifirlanmaz) - ardisik yakin
                // gozlemler icin kullanisli, web'de de boyleydi.
                // Kayit eklendikten sonra liste otomatik yenilenir.
                kayitlariYukle();
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                btnEkle.setEnabled(true);
                progressBarEkleme.setVisibility(View.GONE);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    return;
                }
                hataGosterEkleme(mesaj);
            }
        });
    }

    private void hataGosterEkleme(String mesaj) {
        tvHataEkleme.setText(mesaj);
        tvHataEkleme.setVisibility(View.VISIBLE);
    }

    private void kayitlariYukle() {
        tvListeHata.setVisibility(View.GONE);
        progressBarListe.setVisibility(View.VISIBLE);

        CarettaDepo.getInstance(this).yuvaKayitlariniGetir(new CarettaDepo.Sonuc<List<YuvaKaydi>>() {
            @Override
            public void basarili(List<YuvaKaydi> veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarListe.setVisibility(View.GONE);
                adapter.listeyiGuncelle(veri);
                tvBosListe.setVisibility(veri == null || veri.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarListe.setVisibility(View.GONE);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    return;
                }
                tvListeHata.setText(mesaj);
                tvListeHata.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapViewKonumSecici.onResume();
    }

    @Override
    protected void onPause() {
        mapViewKonumSecici.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        // Ekran kapanirken harita kaynaklari, bekleyen konum istegi ve zaman asimi
        // Handler'i temizlenir - aksi halde yok edilmis Activity'ye erisen sizinti olusabilir.
        mapViewKonumSecici.onDetach();
        super.onDestroy();
        if (iptalTokenKaynagi != null) {
            iptalTokenKaynagi.cancel();
        }
        zamanAsimiHandler.removeCallbacksAndMessages(null);

        // Ekran gercekten kapaniyorsa (donme degil) yuklenmemis kamera gecici
        // dosyasi cache'te birikmesin diye silinir - OtelPanelActivity ile AYNI mantik.
        if (isFinishing()) {
            kameraGeciciDosyasiniTemizle();
            if (beklenenCekimDosyasi != null) {
                beklenenCekimDosyasi.delete();
                beklenenCekimDosyasi = null;
            }
        }
    }
}
