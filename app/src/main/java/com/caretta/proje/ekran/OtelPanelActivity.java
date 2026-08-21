package com.caretta.proje.ekran;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

import com.caretta.proje.R;
import com.caretta.proje.veri.CarettaDepo;
import com.caretta.proje.veri.model.KapanisKanitiCevap;
import com.caretta.proje.veri.model.UyumOraniCevap;

/**
 * Otel calisaninin gunluk kapanis kaniti fotografi yukledigi ve otelinin guncel
 * uyum oranini gordugu panel. Fotograf ya sistemin modern PickVisualMedia secicisiyle
 * (READ_MEDIA_IMAGES gibi runtime izin GEREKMEZ) galeriden secilir, ya da dogrudan
 * kamerayla cekilir (CAMERA runtime izni istenir, reddedilirse cokme olmadan
 * galeriden secim yolu calismaya devam eder). Iki yol da ayni yukleme akisini kullanir.
 */
public class OtelPanelActivity extends TemelActivity {

    // Backend 10MB ustunu reddediyor - istek atmadan ONCE burada kontrol edilir.
    private static final long MAKS_DOSYA_BOYUTU_BAYT = 10L * 1024 * 1024;

    private static final String DURUM_SECILI_FOTO_URI = "secili_foto_uri";
    private static final String DURUM_AKTIF_KAMERA_DOSYA_YOLU = "aktif_kamera_dosya_yolu";
    private static final String DURUM_INDIRILEN_RAPOR_DOSYA_YOLU = "indirilen_rapor_dosya_yolu";

    private TextView tvUyumOrani;
    private ProgressBar progressBarOran;
    private TextView tvUyumDetay;
    private ProgressBar progressBarUyumYukleniyor;
    private TextView tvUyumHata;

    private Button btnUyumRaporuIndir;
    private ProgressBar progressBarRaporIndiriliyor;
    private TextView tvRaporSonucu;

    private ImageView ivOnizleme;
    private TextView tvFotoDurum;
    private Button btnFotoSec;
    private Button btnFotoCek;
    private Button btnYukle;
    private ProgressBar progressBarYukleniyor;
    private TextView tvYuklemeSonucu;

    // Bu suredan eski gecici dosyalar acilista silinir (bkz. eskiGeciciDosyalariSupur).
    private static final long ESKI_DOSYA_ESIGI_MS = 24L * 60 * 60 * 1000;

    private Long otelId;
    private Uri seciliFotografUri;

    // Kamerayla cekilip henuz yuklenmemis/silinmemis gecici dosya (FileProvider'in
    // isaret ettigi gercek dosya) - yuklendiginde ya da baska bir secimle degistirildiginde
    // cache'te birikmesin diye silinir. Galeriden secim yapildiysa bu alan null'dur.
    private File aktifKameraGeciciDosyasi;

    // Kamera Intent'i baslatilirken olusturulan, sonuc (basarili/iptal) donene kadar
    // "beklemede" olan dosya/Uri. Sonuc gelince ya aktif secime doner ya da silinir.
    private File beklenenCekimDosyasi;
    private Uri beklenenCekimUri;

    // Indirilen uyum raporu PDF'i (uygulamanin cache dizininde). Kullanici birden
    // fazla kez indirirse bir onceki dosya, kamera akisindaki gecici dosya gibi,
    // silinip yenisiyle degistirilir. Ekran gercekten kapanirken (onDestroy +
    // isFinishing) de bu dosya temizlenir.
    private File indirilenRaporDosyasi;

    private final ActivityResultLauncher<PickVisualMediaRequest> fotoSeciciLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::fotografSecildi);

    private final ActivityResultLauncher<Uri> cekimLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), this::fotografCekildi);

    private final ActivityResultLauncher<String> kameraIzniLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), this::kameraIzinSonucuGeldi);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_otel_panel);

        tvUyumOrani = findViewById(R.id.tvUyumOrani);
        progressBarOran = findViewById(R.id.progressBarOran);
        tvUyumDetay = findViewById(R.id.tvUyumDetay);
        progressBarUyumYukleniyor = findViewById(R.id.progressBarUyumYukleniyor);
        tvUyumHata = findViewById(R.id.tvUyumHata);

        btnUyumRaporuIndir = findViewById(R.id.btnUyumRaporuIndir);
        progressBarRaporIndiriliyor = findViewById(R.id.progressBarRaporIndiriliyor);
        tvRaporSonucu = findViewById(R.id.tvRaporSonucu);

        ivOnizleme = findViewById(R.id.ivOnizleme);
        tvFotoDurum = findViewById(R.id.tvFotoDurum);
        btnFotoSec = findViewById(R.id.btnFotoSec);
        btnFotoCek = findViewById(R.id.btnFotoCek);
        btnYukle = findViewById(R.id.btnYukle);
        progressBarYukleniyor = findViewById(R.id.progressBarYukleniyor);
        tvYuklemeSonucu = findViewById(R.id.tvYuklemeSonucu);

        btnFotoSec.setOnClickListener(v -> fotoSeciciyiAc());
        btnFotoCek.setOnClickListener(v -> fotoCekmeyiBaslat());
        btnYukle.setOnClickListener(v -> kanitiYukleDene());
        btnUyumRaporuIndir.setOnClickListener(v -> uyumRaporuIndirDene());

        altSekmeyiKur(SEKME_OTEL_PANELI);

        // Cihazda kamera yoksa (ornegin bazi tabletler/emulator profilleri) buton
        // gizlenir - tiklaninca cokecek bir kamera Intent'i asla baslatilmaz.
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
            String raporDosyaYolu = savedInstanceState.getString(DURUM_INDIRILEN_RAPOR_DOSYA_YOLU);
            if (raporDosyaYolu != null) {
                indirilenRaporDosyasi = new File(raporDosyaYolu);
            }
            if (seciliFotografUri != null) {
                ivOnizleme.setImageURI(seciliFotografUri);
                ivOnizleme.setVisibility(View.VISIBLE);
                btnYukle.setEnabled(true);
                tvFotoDurum.setText(R.string.otel_panel_foto_secildi);
            }
        }

        // Onceki oturumlardan kalmis olabilecek yuklenmemis kanit fotograflarini temizle.
        eskiGeciciDosyalariSupur();

        // Otel id'si HER ZAMAN kullanicinin kendi hesabina bagli olandan alinir -
        // baska bir otel id'si asla gonderilmez (backend zaten 403 doner ama
        // istemci tarafinda da bunu zorlamak dogru).
        otelId = tokenDepo.getOtelId();

        if (otelId == null) {
            progressBarUyumYukleniyor.setVisibility(View.GONE);
            tvUyumHata.setText(R.string.otel_panel_hata_otel_yok);
            tvUyumHata.setVisibility(View.VISIBLE);
            btnFotoSec.setEnabled(false);
            btnFotoCek.setEnabled(false);
            btnUyumRaporuIndir.setEnabled(false);
            return;
        }

        uyumOraniniYukle();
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
        if (indirilenRaporDosyasi != null) {
            outState.putString(DURUM_INDIRILEN_RAPOR_DOSYA_YOLU, indirilenRaporDosyasi.getAbsolutePath());
        }
    }

    /**
     * Bundle.getParcelable(String) API 33'ten itibaren deprecated - yerine tip belirten
     * overload geldi. minSdk 24 oldugu icin SDK surumune gore dallaniyoruz, tek satirlik
     * deprecated cagriyi da @SuppressWarnings ile daraltiyoruz.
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
            // Kullanici sistem seciciden hicbir sey secmeden geri dondu - yapilacak bir sey yok.
            return;
        }

        // Galeriden yeni bir secim yapildi - daha once kamerayla cekilip henuz
        // yuklenmemis bir gecici dosya varsa artik kullanilmayacak, silinir.
        kameraGeciciDosyasiniTemizle();

        // Backend sadece image/jpeg ve image/png kabul ediyor - istek atmadan ONCE
        // burada kontrol edip kullaniciyi uyariyoruz.
        ContentResolver contentResolver = getContentResolver();
        String mimeTipi = contentResolver.getType(uri);
        boolean desteklenenTip = "image/jpeg".equals(mimeTipi) || "image/png".equals(mimeTipi);
        if (!desteklenenTip) {
            seciliFotografUri = null;
            ivOnizleme.setVisibility(View.GONE);
            btnYukle.setEnabled(false);
            tvFotoDurum.setText(R.string.otel_panel_hata_mime);
            return;
        }

        seciliFotografUri = uri;
        ivOnizleme.setImageURI(uri);
        ivOnizleme.setVisibility(View.VISIBLE);
        btnYukle.setEnabled(true);
        tvFotoDurum.setText(R.string.otel_panel_foto_secildi);
    }

    /**
     * "Fotograf Cek" butonuna basildiginda cagrilir. Izin zaten varsa dogrudan kamera
     * acilir, yoksa runtime izin diyalogu gosterilir.
     */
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

        // shouldShowRequestPermissionRationale, kullanici "bir daha sorma" secip izni
        // KALICI reddettiginde false doner - bu durumda ayarlara yonlendirme mesaji
        // gosterilir. Her iki durumda da UYGULAMA COKMEZ, galeriden secim calismaya devam eder.
        boolean tekrarSorulabilir = ActivityCompat.shouldShowRequestPermissionRationale(
                this, Manifest.permission.CAMERA);

        tvFotoDurum.setText(tekrarSorulabilir
                ? R.string.otel_panel_kamera_izni_reddedildi
                : R.string.otel_panel_kamera_izni_kalici_reddedildi);
    }

    /**
     * Kamera uygulamasina verilecek hedef dosyayi (uygulamanin OZEL cache dizininde,
     * paylasilan galeride DEGIL) olusturur ve FileProvider ile bir content:// Uri'ye
     * cevirip TakePicture Intent'ini baslatir. Dosya adi MUTLAKA .jpg uzantili olmali -
     * ContentResolver.getType() bu Uri icin MIME tipini uzantidan turetir; backend de
     * sadece image/jpeg / image/png kabul ediyor.
     */
    private void kamerayiAc() {
        // Onceki cekimden kalan, sonucu henuz gelmemis "beklemede" bir dosya varsa
        // (ornegin ekran donduyse) once o silinir.
        if (beklenenCekimDosyasi != null) {
            beklenenCekimDosyasi.delete();
            beklenenCekimDosyasi = null;
        }

        File dizin = new File(getCacheDir(), "kanitlar");
        if (!dizin.exists() && !dizin.mkdirs()) {
            tvFotoDurum.setText(R.string.otel_panel_kamera_hata);
            return;
        }

        File dosya = new File(dizin, "kanit_" + System.currentTimeMillis() + ".jpg");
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
            // Kullanici cekimi iptal etti - bu bir HATA degildir, onizleme AYNEN kalir,
            // sadece bos/yarim kalan gecici dosya temizlenir.
            if (dosya != null) {
                dosya.delete();
            }
            return;
        }

        // Onceki cekimden kalan, henuz yuklenmemis bir gecici dosya varsa (kullanici
        // birden fazla kez cekim yaptiysa) artik gecersiz - silinir.
        kameraGeciciDosyasiniTemizle();
        aktifKameraGeciciDosyasi = dosya;

        seciliFotografUri = uri;
        ivOnizleme.setImageURI(uri);
        ivOnizleme.setVisibility(View.VISIBLE);
        btnYukle.setEnabled(true);
        tvFotoDurum.setText(R.string.otel_panel_foto_cekildi);
    }

    private void kameraGeciciDosyasiniTemizle() {
        if (aktifKameraGeciciDosyasi != null) {
            aktifKameraGeciciDosyasi.delete();
            aktifKameraGeciciDosyasi = null;
        }
    }

    /**
     * Onceki oturumlardan kalmis, yuklenmemis kanit fotograflarini VE indirilmis
     * uyum raporu PDF'lerini siler ("kanitlar/" ve "raporlar/" klasorleri).
     *
     * Sadece BIR GUNDEN eski dosyalara dokunur; boylece ekran donmesi sonrasi
     * geri yuklenen (saniyeler once cekilmis/indirilmis) aktif dosya yanlislikla silinmez.
     */
    private void eskiGeciciDosyalariSupur() {
        eskiGeciciDosyalariSupur(new File(getCacheDir(), "kanitlar"));
        eskiGeciciDosyalariSupur(new File(getCacheDir(), "raporlar"));
    }

    private void eskiGeciciDosyalariSupur(File dizin) {
        File[] dosyalar = dizin.listFiles();
        if (dosyalar == null) {
            return;
        }

        long sinir = System.currentTimeMillis() - ESKI_DOSYA_ESIGI_MS;
        for (File dosya : dosyalar) {
            if (dosya.isFile() && dosya.lastModified() < sinir) {
                dosya.delete();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        // DIKKAT: isFinishing() kontrolu SART. onDestroy ekran donmesinde de calisir;
        // orada dosyayi silersek kullanicinin cektigi fotograf kaybolur (durumu
        // onSaveInstanceState ile saklayip geri yukluyoruz). Sadece ekran gercekten
        // kapaniyorsa temizlik yapilir.
        if (!isFinishing()) {
            return;
        }

        // Yuklenmeden ekrandan cikildiysa gecici dosya cache'te birikmesin.
        kameraGeciciDosyasiniTemizle();
        if (beklenenCekimDosyasi != null) {
            beklenenCekimDosyasi.delete();
            beklenenCekimDosyasi = null;
        }

        // Indirilen uyum raporu da ekran gercekten kapanirken silinir - kamera
        // gecici dosyasiyla AYNI mantik (bkz. yukaridaki isFinishing() aciklamasi).
        if (indirilenRaporDosyasi != null) {
            indirilenRaporDosyasi.delete();
            indirilenRaporDosyasi = null;
        }
    }

    private void uyumOraniniYukle() {
        progressBarUyumYukleniyor.setVisibility(View.VISIBLE);
        tvUyumHata.setVisibility(View.GONE);

        CarettaDepo.getInstance(this).uyumOraniGetir(otelId, new CarettaDepo.Sonuc<UyumOraniCevap>() {
            @Override
            public void basarili(UyumOraniCevap veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarUyumYukleniyor.setVisibility(View.GONE);

                double oran = veri.getUyumOrani();
                tvUyumOrani.setText(String.format(Locale.US, "%%%.1f", oran));

                int progresYuzde = (int) Math.round(Math.max(0, Math.min(100, oran)));
                progressBarOran.setProgress(progresYuzde);

                tvUyumDetay.setText(getString(
                        R.string.otel_panel_uyum_detay,
                        veri.getDonemGunSayisi(),
                        veri.getKanitYuklenenGunSayisi()));
                tvUyumDetay.setVisibility(View.VISIBLE);
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarUyumYukleniyor.setVisibility(View.GONE);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    return;
                }
                tvUyumHata.setText(mesaj);
                tvUyumHata.setVisibility(View.VISIBLE);
            }
        });
    }

    /**
     * "Uyum Raporu Indir" butonuna basildiginda cagrilir. Indirme surerken buton
     * devre disi birakilir, bitince (basarili/hatali) eski haline doner.
     */
    private void uyumRaporuIndirDene() {
        btnUyumRaporuIndir.setEnabled(false);
        progressBarRaporIndiriliyor.setVisibility(View.VISIBLE);
        tvRaporSonucu.setVisibility(View.GONE);

        CarettaDepo.getInstance(this).uyumRaporuIndir(otelId, new CarettaDepo.Sonuc<File>() {
            @Override
            public void basarili(File dosya) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarRaporIndiriliyor.setVisibility(View.GONE);
                btnUyumRaporuIndir.setEnabled(true);

                // Onceden indirilmis, artik kullanilmayan bir rapor dosyasi varsa
                // (kullanici butona birden fazla kez bastiysa) cache'te birikmesin diye silinir.
                if (indirilenRaporDosyasi != null && !indirilenRaporDosyasi.equals(dosya)) {
                    indirilenRaporDosyasi.delete();
                }
                indirilenRaporDosyasi = dosya;

                raporSonucGoster(getString(R.string.otel_panel_rapor_basarili), true);
                raporuGoruntulemeyeDene(dosya);
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarRaporIndiriliyor.setVisibility(View.GONE);
                btnUyumRaporuIndir.setEnabled(true);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    return;
                }
                // Ag hatasi / 403 (baska otelin raporu istenirse) / 400 / 500 - hepsi
                // burada anlasilir bir mesajla gosterilir, COKME olmaz.
                raporSonucGoster(mesaj, false);
            }
        });
    }

    /**
     * Indirilen PDF'i sistemin bir PDF goruntuleyicisiyle acmayi dener. Emulatorde/cihazda
     * PDF goruntuleyici bir uygulama YUKLU OLMAYABILIR - bu durumda ActivityNotFoundException
     * firlar, biz de UYGULAMAYI COKERTMEDEN kullaniciya paylasim (ACTION_SEND) secenegi
     * sunariz (ornegin e-posta/Drive/WhatsApp ile raporu baskasina iletebilir).
     */
    private void raporuGoruntulemeyeDene(File dosya) {
        Uri raporUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", dosya);

        Intent goruntuleIntent = new Intent(Intent.ACTION_VIEW);
        goruntuleIntent.setDataAndType(raporUri, "application/pdf");
        goruntuleIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        try {
            startActivity(goruntuleIntent);
        } catch (ActivityNotFoundException hata) {
            raporSonucGoster(getString(R.string.otel_panel_rapor_goruntuleyici_yok), true);

            Intent paylasIntent = new Intent(Intent.ACTION_SEND);
            paylasIntent.setType("application/pdf");
            paylasIntent.putExtra(Intent.EXTRA_STREAM, raporUri);
            paylasIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            try {
                startActivity(Intent.createChooser(paylasIntent, getString(R.string.otel_panel_rapor_paylas_baslik)));
            } catch (ActivityNotFoundException paylasimHatasiYok) {
                // Cihazda paylasim icin de hicbir uygulama yoksa (son derece nadir) yine
                // COKMEDEN sadece yukaridaki "indirildi" mesaji ekranda kalir.
            }
        }
    }

    private void raporSonucGoster(String mesaj, boolean basarili) {
        tvRaporSonucu.setText(mesaj);
        tvRaporSonucu.setTextColor(getColor(basarili ? R.color.basari_yesil : R.color.hata_kirmizi));
        tvRaporSonucu.setVisibility(View.VISIBLE);
    }

    private void kanitiYukleDene() {
        if (seciliFotografUri == null) {
            sonucGoster(getString(R.string.otel_panel_hata_foto_secilmedi), false);
            return;
        }

        // Backend 10MB ustunu reddediyor - istegi hic atmadan once burada kontrol edilir.
        long boyutBayt = dosyaBoyutuBayt(seciliFotografUri);
        if (boyutBayt > MAKS_DOSYA_BOYUTU_BAYT) {
            sonucGoster(getString(R.string.otel_panel_hata_dosya_buyuk), false);
            return;
        }

        btnYukle.setEnabled(false);
        btnFotoSec.setEnabled(false);
        btnFotoCek.setEnabled(false);
        progressBarYukleniyor.setVisibility(View.VISIBLE);
        tvYuklemeSonucu.setVisibility(View.GONE);

        CarettaDepo.getInstance(this).kapanisKanitiYukle(seciliFotografUri, new CarettaDepo.Sonuc<KapanisKanitiCevap>() {
            @Override
            public void basarili(KapanisKanitiCevap veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarYukleniyor.setVisibility(View.GONE);
                btnFotoSec.setEnabled(true);
                btnFotoCek.setEnabled(true);

                // Yukleme basarili - secim sifirlanir, kamera gecici dosyasi (varsa)
                // silinir, guncel uyum orani tekrar cekilir.
                seciliFotografUri = null;
                kameraGeciciDosyasiniTemizle();
                ivOnizleme.setVisibility(View.GONE);
                tvFotoDurum.setText(R.string.otel_panel_secili_foto_yok);

                sonucGoster(getString(R.string.otel_panel_basarili), true);
                uyumOraniniYukle();
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarYukleniyor.setVisibility(View.GONE);
                btnYukle.setEnabled(true);
                btnFotoSec.setEnabled(true);
                btnFotoCek.setEnabled(true);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    return;
                }
                // Backend'in ayni gun ikinci kaniti reddettigi 409 mesaji
                // ("Bugun icin kapanis kaniti zaten yuklenmis") dahil, tum hatalar
                // burada anlasilir sekilde gosterilir - COKME olmaz.
                sonucGoster(mesaj, false);
            }
        });
    }

    /**
     * Verilen Uri'nin isaret ettigi dosyanin boyutunu bayt cinsinden dondurur. Hem galeriden
     * secilen hem kameradan cekilen (FileProvider) Uri'ler content:// semasinda oldugu icin
     * ayni yontemle calisir. Boyut belirlenemezse -1 doner - bu durumda engellenmez, nihai
     * kontrolu zaten backend yapar.
     */
    private long dosyaBoyutuBayt(Uri uri) {
        try (AssetFileDescriptor afd = getContentResolver().openAssetFileDescriptor(uri, "r")) {
            return afd != null ? afd.getLength() : -1L;
        } catch (IOException hata) {
            return -1L;
        }
    }

    private void sonucGoster(String mesaj, boolean basarili) {
        tvYuklemeSonucu.setText(mesaj);
        tvYuklemeSonucu.setTextColor(getColor(basarili ? R.color.basari_yesil : R.color.hata_kirmizi));
        tvYuklemeSonucu.setVisibility(View.VISIBLE);
    }
}
