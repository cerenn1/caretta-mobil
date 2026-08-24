package com.caretta.proje.ekran;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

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
 */
public class YuvaKayitActivity extends TemelActivity {

    // Spinner pozisyonlari res/values/strings.xml -> durum_secenekleri dizisiyle
    // BIREBIR ayni sirada olmali: 0 = Aktif, 1 = Cikis Yapti, 2 = Risk Altinda.
    private static final String[] DURUM_KODLARI = {"AKTIF", "CIKIS_YAPTI", "RISK_ALTINDA"};

    // Backend LocalDate bekliyor - format sabit "yyyy-MM-dd" olmali.
    private static final SimpleDateFormat TARIH_FORMATI = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    // getCurrentLocation sinyal yoksa cok uzun surebilir - kullanici sonsuza kadar
    // beklemesin diye 20 saniye sonra istek iptal edilip anlasilir bir hata gosterilir.
    private static final long KONUM_ZAMAN_ASIMI_MS = 20_000L;

    private EditText etEnlem;
    private EditText etBoylam;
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

    private Button btnKonumAl;
    private ProgressBar progressBarKonum;
    private TextView tvKonumDurum;

    private Button btnHaritadaGoster;
    private Button btnHaritadanSec;

    private FusedLocationProviderClient konumIstemcisi;
    private CancellationTokenSource iptalTokenKaynagi;
    private final Handler zamanAsimiHandler = new Handler(Looper.getMainLooper());
    private Runnable zamanAsimiRunnable;

    // FINE veya COARSE'dan en az biri verilirse konum alma denenir; ikisi de reddedilirse
    // kullaniciya cokme olmadan anlasilir bir mesaj gosterilir, elle giris calismaya devam eder.
    private final ActivityResultLauncher<String[]> konumIzniLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), this::konumIzinSonucuGeldi);

    // "Haritadan Sec" butonuyla acilan KonumSecActivity'nin sonucunu (secilen enlem/boylam
    // ya da iptal) alir - KonumSecActivity kendi ekraninda setResult(...) ile doner.
    private final ActivityResultLauncher<Intent> konumSecLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), this::konumSecSonucuGeldi);

    private final Calendar seciliTarihTakvimi = Calendar.getInstance();
    private String seciliTarihStr;

    // Bu kayittaki konumun "Haritadan Sec" ile mi belirlendigini tutar - backend bu
    // bilgiye gore +5 bonus puan veriyor (bkz. kaydiEkleDene). GPS ya da elle giriste
    // false'a donmelidir, sadece haritadan basariyla secim yapildiginda true olur.
    private boolean sonKonumHaritadanSecildiMi = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_yuva_kayit);

        etEnlem = findViewById(R.id.etEnlem);
        etBoylam = findViewById(R.id.etBoylam);
        etTarih = findViewById(R.id.etTarih);
        spinnerDurum = findViewById(R.id.spinnerDurum);
        etNotlar = findViewById(R.id.etNotlar);
        progressBarEkleme = findViewById(R.id.progressBarEkleme);

        // Kullanici enlem/boylami ELLE degistirirse (haritadan secim ya da GPS sonrasi
        // bile olsa) bonus puan bayragi sifirlanmali - aksi halde haritadan secip sonra
        // elle duzenleyen kullanici yanlislikla bonus almaya devam eder. NOT: asagida
        // konumSecSonucuGeldi/konumAlindi icindeki setText(...) cagrilari da bu
        // TextWatcher'i tetikler - o metodlarda setText'ten SONRA bayrak degeri tekrar
        // atanarak TextWatcher'in bu yanlis sifirlamasinin uzerine yazilir.
        TextWatcher elleDuzenlemeTextWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                sonKonumHaritadanSecildiMi = false;
            }
        };
        etEnlem.addTextChangedListener(elleDuzenlemeTextWatcher);
        etBoylam.addTextChangedListener(elleDuzenlemeTextWatcher);
        btnEkle = findViewById(R.id.btnEkle);
        tvHataEkleme = findViewById(R.id.tvHataEkleme);

        progressBarListe = findViewById(R.id.progressBarListe);
        tvListeHata = findViewById(R.id.tvListeHata);
        tvBosListe = findViewById(R.id.tvBosListe);
        recyclerViewKayitlar = findViewById(R.id.recyclerViewKayitlar);

        btnKonumAl = findViewById(R.id.btnKonumAl);
        progressBarKonum = findViewById(R.id.progressBarKonum);
        tvKonumDurum = findViewById(R.id.tvKonumDurum);
        konumIstemcisi = LocationServices.getFusedLocationProviderClient(this);
        btnKonumAl.setOnClickListener(v -> konumAlmayiBaslat());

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

        btnHaritadanSec = findViewById(R.id.btnHaritadanSec);
        btnHaritadanSec.setOnClickListener(v -> haritadanSecmeyiBaslat());

        altSekmeyiKur(SEKME_KAYITLARIM);

        kayitlariYukle();
    }

    /**
     * "Haritadan Sec" butonuna basildiginda KonumSecActivity'yi acar. Formda ZATEN gecerli
     * bir enlem/boylam varsa (harita orada acilip kullanici onceki secimini duzeltebilsin
     * diye) Intent extra olarak gonderilir - formda harf/bos gibi gecersiz bir deger varsa
     * NumberFormatException riskine girmeden extra HIC gonderilmez.
     */
    private void haritadanSecmeyiBaslat() {
        Intent intent = new Intent(this, KonumSecActivity.class);

        String enlemStr = etEnlem.getText().toString().trim();
        String boylamStr = etBoylam.getText().toString().trim();
        try {
            double enlem = Double.parseDouble(enlemStr);
            double boylam = Double.parseDouble(boylamStr);
            intent.putExtra(KonumSecActivity.EXTRA_ENLEM, enlem);
            intent.putExtra(KonumSecActivity.EXTRA_BOYLAM, boylam);
        } catch (NumberFormatException hata) {
            // Form bos/gecersizse extra gonderilmez - KonumSecActivity kendi varsayilan
            // gorunumuyle (GPS varsa konum, yoksa Antalya) acilir.
        }

        konumSecLauncher.launch(intent);
    }

    /**
     * KonumSecActivity'den donen sonucu isler. Iptal edildiyse (RESULT_CANCELED ya da
     * veri yoksa) formdaki mevcut degerlere HICBIR SEKILDE dokunulmaz.
     */
    private void konumSecSonucuGeldi(ActivityResult sonuc) {
        if (sonuc.getResultCode() != RESULT_OK || sonuc.getData() == null) {
            return;
        }

        Intent veri = sonuc.getData();
        double enlem = veri.getDoubleExtra(KonumSecActivity.EXTRA_ENLEM, Double.NaN);
        double boylam = veri.getDoubleExtra(KonumSecActivity.EXTRA_BOYLAM, Double.NaN);
        if (Double.isNaN(enlem) || Double.isNaN(boylam)) {
            return;
        }

        // Cihaz dili Turkce oldugunda varsayilan sayi formati ondalik ayirici olarak
        // VIRGUL uretir - Locale.US ile nokta GARANTI edilir (ayni kural "Konumumu Al"
        // icin de gecerli, bkz. konumAlindi).
        etEnlem.setText(String.format(Locale.US, "%.6f", enlem));
        etBoylam.setText(String.format(Locale.US, "%.6f", boylam));
        // setText(...) yukarida elleDuzenlemeTextWatcher'i tetikleyip bayragi false'a
        // cekti - konum haritadan secildigi icin burada tekrar true yaziyoruz (TextWatcher'in
        // uzerine yazariz), boylece kaydiEkleDene() backend'e dogru bilgiyi gonderir.
        sonKonumHaritadanSecildiMi = true;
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

    private void kaydiEkleDene() {
        String enlemStr = etEnlem.getText().toString().trim();
        String boylamStr = etBoylam.getText().toString().trim();

        if (TextUtils.isEmpty(enlemStr) || TextUtils.isEmpty(boylamStr)) {
            hataGosterEkleme(getString(R.string.yuva_hata_enlem_boylam_bos));
            return;
        }

        double enlem;
        double boylam;
        try {
            enlem = Double.parseDouble(enlemStr);
            boylam = Double.parseDouble(boylamStr);
        } catch (NumberFormatException hata) {
            // Kullanici sayi olmayan bir sey yazarsa istek atmadan once burada yakalanir,
            // NumberFormatException ile UYGULAMA COKMEZ.
            hataGosterEkleme(getString(R.string.yuva_hata_enlem_boylam_gecersiz));
            return;
        }

        String durumKodu = DURUM_KODLARI[spinnerDurum.getSelectedItemPosition()];
        String notlar = etNotlar.getText().toString().trim();

        tvHataEkleme.setVisibility(View.GONE);
        btnEkle.setEnabled(false);
        progressBarEkleme.setVisibility(View.VISIBLE);

        YuvaKaydiIstek istek = new YuvaKaydiIstek(
                enlem, boylam, seciliTarihStr, durumKodu, notlar.isEmpty() ? null : notlar,
                sonKonumHaritadanSecildiMi);

        CarettaDepo.getInstance(this).yuvaKaydiEkle(istek, new CarettaDepo.Sonuc<YuvaKaydi>() {
            @Override
            public void basarili(YuvaKaydi veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                btnEkle.setEnabled(true);
                progressBarEkleme.setVisibility(View.GONE);
                etEnlem.setText("");
                etBoylam.setText("");
                etNotlar.setText("");
                // Bir sonraki kayit icin bayrak sifirlanir - yoksa formu bosalttiktan
                // sonra kullanici GPS/elle yeni konum girse bile eski deger kalabilirdi.
                sonKonumHaritadanSecildiMi = false;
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

    /**
     * "Konumumu Al" butonuna basildiginda cagrilir. Izin zaten varsa dogrudan konum
     * alinir, yoksa runtime izin diyalogu gosterilir - AYNI ANDA tekrar sorulmaz.
     */
    private void konumAlmayiBaslat() {
        tvKonumDurum.setVisibility(View.GONE);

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

    private void konumIzinSonucuGeldi(Map<String, Boolean> sonuclar) {
        boolean izinVerildi = Boolean.TRUE.equals(sonuclar.get(Manifest.permission.ACCESS_FINE_LOCATION))
                || Boolean.TRUE.equals(sonuclar.get(Manifest.permission.ACCESS_COARSE_LOCATION));

        if (izinVerildi) {
            konumuAl();
            return;
        }

        // shouldShowRequestPermissionRationale, kullanici "bir daha sorma" secip izni
        // KALICI reddettiginde false doner - bu durumda kullaniciya ayarlara yonlendirme
        // mesaji gosterilir. UYGULAMA COKMEZ, elle koordinat girisi calismaya devam eder.
        boolean tekrarSorulabilir = ActivityCompat.shouldShowRequestPermissionRationale(
                this, Manifest.permission.ACCESS_FINE_LOCATION)
                || ActivityCompat.shouldShowRequestPermissionRationale(
                this, Manifest.permission.ACCESS_COARSE_LOCATION);

        konumDurumGoster(getString(tekrarSorulabilir
                ? R.string.yuva_konum_izin_reddedildi
                : R.string.yuva_konum_izin_kalici_reddedildi));
    }

    /**
     * getLastLocation() TEK BASINA YETMEZ - taze baslatilmis bir emulatorde/cihazda
     * genelde null doner. getCurrentLocation() aktif olarak yeni bir konum ister.
     * Cagrilmadan once konumAlmayiBaslat() icinde izin kontrolu zaten yapildigi icin
     * lint uyarisi @SuppressLint ile bastiriliyor.
     */
    @SuppressLint("MissingPermission")
    private void konumuAl() {
        btnKonumAl.setEnabled(false);
        progressBarKonum.setVisibility(View.VISIBLE);
        tvKonumDurum.setVisibility(View.GONE);

        iptalTokenKaynagi = new CancellationTokenSource();

        zamanAsimiRunnable = () -> {
            iptalTokenKaynagi.cancel();
            zamanAsimiRunnable = null;
            konumIstegiBitti();
            konumDurumGoster(getString(R.string.yuva_konum_alinamadi));
        };
        zamanAsimiHandler.postDelayed(zamanAsimiRunnable, KONUM_ZAMAN_ASIMI_MS);

        konumIstemcisi.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, iptalTokenKaynagi.getToken())
                .addOnSuccessListener(this::konumAlindi)
                .addOnFailureListener(hata -> {
                    // zamanAsimiRunnable null ise zaman asimi zaten devreye girip
                    // durumu ele almis demektir - gec gelen bu callback yoksayilir.
                    if (!ekranAktifMi() || zamanAsimiRunnable == null) {
                        return;
                    }
                    zamanAsiminiIptalEt();
                    konumIstegiBitti();
                    konumDurumGoster(getString(R.string.yuva_konum_alinamadi));
                });
    }

    private void konumAlindi(Location konum) {
        if (!ekranAktifMi() || zamanAsimiRunnable == null) {
            return;
        }
        zamanAsiminiIptalEt();
        konumIstegiBitti();

        if (konum == null) {
            konumDurumGoster(getString(R.string.yuva_konum_alinamadi));
            return;
        }

        // Cihaz dili Turkce oldugunda varsayilan sayi formati ondalik ayirici olarak
        // VIRGUL uretir ("36,880000") - bu deger Double.parseDouble'da NumberFormatException
        // atar ve backend'e yanlis gider. Locale.US ile nokta GARANTI edilir.
        etEnlem.setText(String.format(Locale.US, "%.6f", konum.getLatitude()));
        etBoylam.setText(String.format(Locale.US, "%.6f", konum.getLongitude()));
        // GPS ile alinan konum bonus puan kazandirmaz - setText(...) zaten TextWatcher
        // uzerinden bayragi false yapar, burada aciklik icin tekrar ayni deger atanir.
        sonKonumHaritadanSecildiMi = false;
    }

    private void zamanAsiminiIptalEt() {
        if (zamanAsimiRunnable != null) {
            zamanAsimiHandler.removeCallbacks(zamanAsimiRunnable);
            zamanAsimiRunnable = null;
        }
    }

    private void konumIstegiBitti() {
        btnKonumAl.setEnabled(true);
        progressBarKonum.setVisibility(View.GONE);
    }

    private void konumDurumGoster(String mesaj) {
        tvKonumDurum.setText(mesaj);
        tvKonumDurum.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Ekran kapanirken bekleyen konum istegi ve zaman asimi Handler'i temizlenir -
        // aksi halde yok edilmis Activity'ye erisen sizinti olusabilir.
        if (iptalTokenKaynagi != null) {
            iptalTokenKaynagi.cancel();
        }
        zamanAsimiHandler.removeCallbacksAndMessages(null);
    }
}
