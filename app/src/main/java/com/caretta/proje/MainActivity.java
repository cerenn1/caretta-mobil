package com.caretta.proje;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.io.File;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import com.caretta.proje.ekran.GirisActivity;
import com.caretta.proje.ekran.HaritaActivity;
import com.caretta.proje.ekran.OtelPanelActivity;
import com.caretta.proje.ekran.TemelActivity;
import com.caretta.proje.ekran.YuvaKayitActivity;
import com.caretta.proje.veri.CarettaDepo;
import com.caretta.proje.veri.model.PanelOzeti;
import com.caretta.proje.veri.model.PuanDetay;

/**
 * Uygulamanin LAUNCHER ekrani ve ayni zamanda yonlendirici: giris yapilmamissa
 * dogrudan GirisActivity'ye gonderir, yapilmissa /api/panel-ozeti'nden gelen tek
 * cevaba gore kullanicinin hesap bilgilerini, (otel calisaniysa) uyum durumunu ve
 * yuva kayitlari ozetini gosteren bir ana panel (dashboard) acar.
 *
 * Panel verisi HER onStart()'ta yeniden cekilir - ornegin kullanici Otel Kapanis
 * Panelinde bir kanit yukleyip bu ekrana geri dondugunde, uyum orani eski/bayat
 * degeriyle degil GUNCEL degeriyle gorunmelidir.
 */
public class MainActivity extends TemelActivity {

    private static final String ROL_OTEL_CALISANI = "OTEL_CALISANI";
    private static final String ROL_OTEL_YONETICISI = "OTEL_YONETICISI";

    // Uyum orani renk esikleri - backend'deki (KapanisKanitiService) esiklerle AYNI:
    // >=90 iyi (yesil), 70-90 orta (turuncu), <70 dusuk (kirmizi).
    private static final double UYUM_ESIK_IYI = 90.0;
    private static final double UYUM_ESIK_ORTA = 70.0;

    // Backend tarihleri "yyyy-MM-dd" (ISO/LocalDate) formatinda doner, kullaniciya
    // "gg.aa.yyyy" olarak gosteriyoruz.
    private static final SimpleDateFormat GIREN_TARIH_FORMATI = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private static final SimpleDateFormat GOSTERILEN_TARIH_FORMATI = new SimpleDateFormat("dd.MM.yyyy", Locale.US);

    // Yukleniyor / hata / icerik durumlari
    private ProgressBar progressBarYukleniyor;
    private View icerikKapsayici;
    private View hataKapsayici;
    private TextView tvHataMesaj;
    private MaterialButton btnTekrarDene;

    // Hesap karti
    private TextView tvEmail;
    private TextView tvRol;
    private View satirOtelAdi;
    private TextView tvOtelAdi;

    // Uyum durumu karti
    private MaterialCardView cardUyumDurumu;
    private TextView tvUyumOrani;
    private LinearProgressIndicator progressUyumOrani;
    private TextView tvUyumDonem;
    private Chip chipUyumDurum;

    // Yuva kayitlari karti
    private View grupYuvaDoluDurum;
    private TextView tvYuvaToplam;
    private TextView tvYuvaSonKayit;
    private View grupYuvaBosDurum;
    private MaterialButton btnIlkKaydiEkle;

    // Puan ve rozet karti - TUM kullanicilar icin gorunur (role bagli degil).
    private MaterialCardView cardPuanRozet;
    private TextView tvToplamPuan;
    private Chip chipRozet;
    private TextView tvRozetTesvik;

    // "Puan ve Rozet" kartina tiklaninca acilan detay alt sayfasi - Activity yok
    // edilirken kapatilmasi icin (TemelActivity.hesapAltSayfasi ile AYNI mantik)
    // alan olarak saklanir, aksi halde "WindowLeaked" hatasi olusur.
    private BottomSheetDialog puanDetayAltSayfasi;

    // Indirilen katki sertifikasi PDF'i (uygulamanin cache dizininde) - OtelPanelActivity'deki
    // indirilenRaporDosyasi ile AYNI mantik: birden fazla kez indirilirse eskisi silinip
    // yenisiyle degistirilir, ekran gercekten kapanirken (onDestroy + isFinishing) temizlenir.
    private File indirilenSertifikaDosyasi;

    // Hizli erisim
    private MaterialButton btnYuvaKayitlarim;
    private MaterialButton btnHaritadaGoster;
    private View grupUyumHizliErisim;
    private MaterialButton btnKapanisKanitiYukle;
    private MaterialButton btnUyumRaporuIndir;
    private MaterialButton btnCikisYap;

    // onCreate'te giris yapilmadigi icin erkenden GirisActivity'ye yonlendirilip
    // setContentView hic cagrilmadiysa, onStart'in bos View'lara erisip cokmesini
    // onlemek icin bu bayrak kullanilir.
    private boolean viewsHazirMi = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!tokenDepo.girisYapilmisMi()) {
            girisEkraninaGit();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        goruntuleriBagla();
        tiklamaDinleyicileriniAyarla();
        altSekmeyiKur(SEKME_ANA_SAYFA);
        viewsHazirMi = true;
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Panel verisi burada, onCreate'te DEGIL, cekilir - boylece ekrana HER
        // geri donuste (ornegin kapanis kaniti yuklendikten sonra) veri tazelenir.
        if (viewsHazirMi) {
            panelVerisiniYukle();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Ekran donerken/kapanirken acik kalan alt sayfa pencere sizintisina yol acar -
        // TemelActivity.onDestroy()'daki hesapAltSayfasi temizligiyle AYNI mantik.
        if (puanDetayAltSayfasi != null && puanDetayAltSayfasi.isShowing()) {
            puanDetayAltSayfasi.dismiss();
        }
        puanDetayAltSayfasi = null;

        // Indirilen katki sertifikasi da ekran gercekten kapanirken silinir -
        // OtelPanelActivity'deki uyum raporu temizligiyle AYNI mantik (bkz. oradaki
        // isFinishing() aciklamasi).
        if (isFinishing() && indirilenSertifikaDosyasi != null) {
            indirilenSertifikaDosyasi.delete();
            indirilenSertifikaDosyasi = null;
        }
    }

    private void goruntuleriBagla() {
        progressBarYukleniyor = findViewById(R.id.progressBarYukleniyor);
        icerikKapsayici = findViewById(R.id.icerikKapsayici);
        hataKapsayici = findViewById(R.id.hataKapsayici);
        tvHataMesaj = findViewById(R.id.tvHataMesaj);
        btnTekrarDene = findViewById(R.id.btnTekrarDene);

        tvEmail = findViewById(R.id.tvEmail);
        tvRol = findViewById(R.id.tvRol);
        satirOtelAdi = findViewById(R.id.satirOtelAdi);
        tvOtelAdi = findViewById(R.id.tvOtelAdi);

        cardUyumDurumu = findViewById(R.id.cardUyumDurumu);
        tvUyumOrani = findViewById(R.id.tvUyumOrani);
        progressUyumOrani = findViewById(R.id.progressUyumOrani);
        tvUyumDonem = findViewById(R.id.tvUyumDonem);
        chipUyumDurum = findViewById(R.id.chipUyumDurum);

        grupYuvaDoluDurum = findViewById(R.id.grupYuvaDoluDurum);
        tvYuvaToplam = findViewById(R.id.tvYuvaToplam);
        tvYuvaSonKayit = findViewById(R.id.tvYuvaSonKayit);
        grupYuvaBosDurum = findViewById(R.id.grupYuvaBosDurum);
        btnIlkKaydiEkle = findViewById(R.id.btnIlkKaydiEkle);

        cardPuanRozet = findViewById(R.id.cardPuanRozet);
        tvToplamPuan = findViewById(R.id.tvToplamPuan);
        chipRozet = findViewById(R.id.chipRozet);
        tvRozetTesvik = findViewById(R.id.tvRozetTesvik);

        btnYuvaKayitlarim = findViewById(R.id.btnYuvaKayitlarim);
        btnHaritadaGoster = findViewById(R.id.btnHaritadaGoster);
        grupUyumHizliErisim = findViewById(R.id.grupUyumHizliErisim);
        btnKapanisKanitiYukle = findViewById(R.id.btnKapanisKanitiYukle);
        btnUyumRaporuIndir = findViewById(R.id.btnUyumRaporuIndir);
        btnCikisYap = findViewById(R.id.btnCikisYap);
    }

    private void tiklamaDinleyicileriniAyarla() {
        btnTekrarDene.setOnClickListener(v -> panelVerisiniYukle());

        cardPuanRozet.setOnClickListener(v -> puanDetayiniGoster());

        // "Yuva Kayitlarim" (hizli erisim) ve "Ilk Kaydini Ekle" (bos durum) AYNI ekrana
        // gider - YuvaKayitActivity zaten hem ekleme formunu hem listeyi tek ekranda tutuyor.
        btnIlkKaydiEkle.setOnClickListener(v -> startActivity(new Intent(this, YuvaKayitActivity.class)));
        btnYuvaKayitlarim.setOnClickListener(v -> startActivity(new Intent(this, YuvaKayitActivity.class)));
        btnHaritadaGoster.setOnClickListener(v -> startActivity(new Intent(this, HaritaActivity.class)));

        // Kapanis kaniti yukleme VE uyum raporu indirme ikisi de OtelPanelActivity
        // icinde - o ekran zaten her iki islevi de barindiriyor.
        btnKapanisKanitiYukle.setOnClickListener(v -> startActivity(new Intent(this, OtelPanelActivity.class)));
        btnUyumRaporuIndir.setOnClickListener(v -> startActivity(new Intent(this, OtelPanelActivity.class)));

        btnCikisYap.setOnClickListener(v -> {
            tokenDepo.temizle();
            girisEkraninaGit();
        });
    }

    private void panelVerisiniYukle() {
        hataKapsayici.setVisibility(View.GONE);
        progressBarYukleniyor.setVisibility(View.VISIBLE);

        // Daha once basariyla yuklenmis veri varsa (icerik zaten gorunurse) ekrandaki
        // eski veri TAMAMEN gizlenmez, sadece soluklastirilip butonlar devre disi
        // birakilir - kullanici yenileme surerken yanlislikla bir yere basamaz.
        boolean dahaOnceYuklenmis = icerikKapsayici.getVisibility() == View.VISIBLE;
        if (dahaOnceYuklenmis) {
            icerikKapsayici.setAlpha(0.4f);
            tiklanabilirleriEtkinlestir(false);
        } else {
            icerikKapsayici.setVisibility(View.GONE);
        }

        CarettaDepo.getInstance(this).panelOzetiGetir(new CarettaDepo.Sonuc<PanelOzeti>() {
            @Override
            public void basarili(PanelOzeti veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarYukleniyor.setVisibility(View.GONE);
                icerikKapsayici.setAlpha(1f);
                icerikKapsayici.setVisibility(View.VISIBLE);
                tiklanabilirleriEtkinlestir(true);
                paneliDoldur(veri);
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarYukleniyor.setVisibility(View.GONE);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    return;
                }
                // Yarim/bayat veriyle karisiklik olmasin diye hata durumunda icerik
                // TAMAMEN gizlenir, sadece anlasilir mesaj + "Tekrar Dene" gosterilir.
                icerikKapsayici.setVisibility(View.GONE);
                tvHataMesaj.setText(mesaj);
                hataKapsayici.setVisibility(View.VISIBLE);
            }
        });
    }

    private void tiklanabilirleriEtkinlestir(boolean etkin) {
        btnIlkKaydiEkle.setEnabled(etkin);
        btnYuvaKayitlarim.setEnabled(etkin);
        btnHaritadaGoster.setEnabled(etkin);
        btnKapanisKanitiYukle.setEnabled(etkin);
        btnUyumRaporuIndir.setEnabled(etkin);
        btnCikisYap.setEnabled(etkin);
    }

    private void paneliDoldur(PanelOzeti veri) {
        // GUVENLIK: uyum karti/butonlari SADECE backend'in role alani "OTEL_CALISANI"
        // OLDUGUNDA VE otelId doluysa gosterilir - tek basina role yeterli degildir.
        boolean otelCalisaniMi = ROL_OTEL_CALISANI.equals(veri.getRole()) && veri.getOtelId() != null;

        tvEmail.setText(getString(R.string.main_email_etiketi, veri.getEmail() != null ? veri.getEmail() : ""));
        tvRol.setText(getString(R.string.main_rol_etiketi, rolMetni(veri.getRole())));

        if (otelCalisaniMi && !TextUtils.isEmpty(veri.getOtelAdi())) {
            tvOtelAdi.setText(getString(R.string.main_otel_adi_etiketi, veri.getOtelAdi()));
            satirOtelAdi.setVisibility(View.VISIBLE);
            // Otel adi TokenDepo'da AYRICA onbelleklenir - boylece "Hesap" alt sayfasi
            // (bkz. TemelActivity.hesapAltSayfasiniGoster) baska bir ekrandan acildiginda
            // EK bir ag istegi atmadan en son bilinen otel adini yerelden gosterebilir.
            tokenDepo.guncelleOtelAdi(veri.getOtelAdi());
        } else {
            satirOtelAdi.setVisibility(View.GONE);
        }

        cardUyumDurumu.setVisibility(otelCalisaniMi ? View.VISIBLE : View.GONE);
        grupUyumHizliErisim.setVisibility(otelCalisaniMi ? View.VISIBLE : View.GONE);
        if (otelCalisaniMi) {
            uyumDurumunuDoldur(veri);
        }

        long toplam = veri.getYuvaKayitToplam();
        boolean kayitVar = toplam > 0;
        grupYuvaDoluDurum.setVisibility(kayitVar ? View.VISIBLE : View.GONE);
        grupYuvaBosDurum.setVisibility(kayitVar ? View.GONE : View.VISIBLE);
        if (kayitVar) {
            tvYuvaToplam.setText(getString(R.string.main_yuva_toplam_deger, toplam));
            tvYuvaSonKayit.setText(getString(
                    R.string.main_yuva_son_kayit_detay,
                    tarihGosterimi(veri.getSonYuvaKaydiTarih()),
                    durumMetni(veri.getSonYuvaKaydiDurum())));
        }

        // Puan/rozet karti uyum kartinin aksine role bagli degil - HERKESE gosterilir.
        puanRozetKartiniDoldur(veri);
    }

    /**
     * Puan ve rozet kartini doldurur. Rozet henuz kazanilmadiysa (yuvaKayitToplam < 5)
     * chip gizlenip yerine kac kayit kaldigini soyleyen tesvik edici bir mesaj gosterilir.
     */
    private void puanRozetKartiniDoldur(PanelOzeti veri) {
        long toplamPuan = veri.getToplamPuan() != null ? veri.getToplamPuan() : 0L;
        tvToplamPuan.setText(getString(R.string.main_puan_deger, toplamPuan));

        String rozet = veri.getRozet();
        if (rozet != null) {
            chipRozet.setVisibility(View.VISIBLE);
            tvRozetTesvik.setVisibility(View.GONE);
            chipRozet.setText(rozetMetni(rozet));
            chipRozet.setChipBackgroundColor(ColorStateList.valueOf(rozetRengi(rozet)));
        } else {
            chipRozet.setVisibility(View.GONE);
            // BRONZ esigi 5 kayit - negatif/sifir cikarsa (teorik olarak olmamali,
            // backend zaten 5'e ulasinca rozet dolduruyor) mesaj gosterilmez.
            long kalan = 5 - veri.getYuvaKayitToplam();
            if (kalan > 0) {
                tvRozetTesvik.setVisibility(View.VISIBLE);
                tvRozetTesvik.setText(getString(R.string.main_rozet_tesvik, kalan));
            } else {
                tvRozetTesvik.setVisibility(View.GONE);
            }
        }
    }

    /**
     * "Puan ve Rozet" kartina tiklaninca acilan detay alt sayfasini (BottomSheetDialog)
     * gosterir. TemelActivity.hesapAltSayfasiniGoster() akisinin AKSINE burada bir AG
     * ISTEGI atilir (GET /api/puan-detay) - bu yuzden dialog ONCE ProgressBar ile
     * gosterilir, veri gelince icerik doldurulur.
     */
    private void puanDetayiniGoster() {
        // Diyalog ALAN olarak saklanir (bkz. onDestroy) - aksi halde Activity yok
        // edilirken (ornegin ekran donduruldugunde) diyalogu kapatacak hicbir
        // mekanizma olmaz ve "WindowLeaked" hatasi olusur.
        puanDetayAltSayfasi = new BottomSheetDialog(this);
        final BottomSheetDialog dialog = puanDetayAltSayfasi;
        View view = getLayoutInflater().inflate(R.layout.puan_detay_alt_sayfa, null);
        dialog.setContentView(view);

        ProgressBar progressBarPuanDetay = view.findViewById(R.id.progressBarPuanDetay);
        TextView tvDetayHata = view.findViewById(R.id.tvDetayHata);
        View layoutPuanDetayIcerik = view.findViewById(R.id.layoutPuanDetayIcerik);
        TextView tvDetayToplamPuan = view.findViewById(R.id.tvDetayToplamPuan);
        Chip chipDetayMevcutRozet = view.findViewById(R.id.chipDetayMevcutRozet);
        TextView tvDetayRozetYok = view.findViewById(R.id.tvDetayRozetYok);
        TextView tvDetaySiradakiRozet = view.findViewById(R.id.tvDetaySiradakiRozet);
        View layoutDetayOdulKutusu = view.findViewById(R.id.layoutDetayOdulKutusu);
        TextView tvDetayOdul = view.findViewById(R.id.tvDetayOdul);
        TextView tvBasamakBronz = view.findViewById(R.id.tvBasamakBronz);
        TextView tvBasamakGumus = view.findViewById(R.id.tvBasamakGumus);
        TextView tvBasamakAltin = view.findViewById(R.id.tvBasamakAltin);
        MaterialButton btnDetaySertifikaIndir = view.findViewById(R.id.btnDetaySertifikaIndir);
        TextView tvDetaySertifikaSonuc = view.findViewById(R.id.tvDetaySertifikaSonuc);
        MaterialButton btnDetayKapat = view.findViewById(R.id.btnDetayKapat);

        btnDetayKapat.setOnClickListener(v -> dialog.dismiss());
        btnDetaySertifikaIndir.setOnClickListener(v ->
                katkiSertifikasiniIndirDene(btnDetaySertifikaIndir, tvDetaySertifikaSonuc));

        dialog.show();

        CarettaDepo.getInstance(this).puanDetayGetir(new CarettaDepo.Sonuc<PuanDetay>() {
            @Override
            public void basarili(PuanDetay veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarPuanDetay.setVisibility(View.GONE);
                layoutPuanDetayIcerik.setVisibility(View.VISIBLE);

                long toplamPuan = veri.getToplamPuan() != null ? veri.getToplamPuan() : 0L;
                tvDetayToplamPuan.setText(getString(R.string.main_puan_deger, toplamPuan));

                String rozet = veri.getRozet();
                if (rozet != null) {
                    chipDetayMevcutRozet.setVisibility(View.VISIBLE);
                    tvDetayRozetYok.setVisibility(View.GONE);
                    chipDetayMevcutRozet.setText(rozetMetni(rozet));
                    chipDetayMevcutRozet.setChipBackgroundColor(ColorStateList.valueOf(rozetRengi(rozet)));
                } else {
                    chipDetayMevcutRozet.setVisibility(View.GONE);
                    tvDetayRozetYok.setVisibility(View.VISIBLE);
                }

                String sonrakiRozet = veri.getSonrakiRozet();
                Long kalanKayit = veri.getSonrakiRozeteKalanKayit();
                if (sonrakiRozet != null && kalanKayit != null) {
                    tvDetaySiradakiRozet.setText(getString(
                            R.string.main_puan_detay_siradaki_rozet_detay,
                            rozetMetni(sonrakiRozet),
                            kalanKayit));
                } else {
                    // sonrakiRozet null gelmisse kullanici zaten en ust seviyede (ALTIN) demektir.
                    tvDetaySiradakiRozet.setText(R.string.main_puan_detay_ust_seviye);
                }

                // odulMesaji artik rozet seviyesinden BAGIMSIZ, SPESIFIK bir sey (yuzde/para)
                // vaat etmeyen TEK genel mesaj - eski mevcutRozetOdulu/sonrakiRozetOdulu/
                // odulTeslimBilgisi alanlari KALDIRILDI.
                String odulMesaji = veri.getOdulMesaji();
                if (!TextUtils.isEmpty(odulMesaji)) {
                    layoutDetayOdulKutusu.setVisibility(View.VISIBLE);
                    tvDetayOdul.setText(getString(R.string.main_puan_detay_odul_etiketi, odulMesaji));
                } else {
                    layoutDetayOdulKutusu.setVisibility(View.GONE);
                }

                rozetBasamaklariniDoldur(
                        tvBasamakBronz, tvBasamakGumus, tvBasamakAltin, veri.getRozet());
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarPuanDetay.setVisibility(View.GONE);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    dialog.dismiss();
                    return;
                }
                tvDetayHata.setText(mesaj);
                tvDetayHata.setVisibility(View.VISIBLE);
            }
        });
    }

    /** Backend'den gelen rozet kodunu ("BRONZ"/"GUMUS"/"ALTIN") okunabilir metne cevirir. */
    private String rozetMetni(String rozetKodu) {
        switch (rozetKodu) {
            case "BRONZ":
                return getString(R.string.main_rozet_bronz);
            case "GUMUS":
                return getString(R.string.main_rozet_gumus);
            case "ALTIN":
                return getString(R.string.main_rozet_altin);
            default:
                // Backend yeni bir rozet kodu eklerse UYGULAMA COKMEZ, ham kodu gosterir.
                return rozetKodu;
        }
    }

    /** Rozet seviyesine gore ayirt edici bir renk dondurur (bronz/gumus/altin). */
    private int rozetRengi(String rozetKodu) {
        int renkKaynagi;
        switch (rozetKodu) {
            case "GUMUS":
                renkKaynagi = R.color.rozet_gumus;
                break;
            case "ALTIN":
                renkKaynagi = R.color.rozet_altin;
                break;
            case "BRONZ":
            default:
                renkKaynagi = R.color.rozet_bronz;
                break;
        }
        return ContextCompat.getColor(this, renkKaynagi);
    }

    /**
     * Kullanicinin ilerlemesinden BAGIMSIZ, HER ZAMAN gorunen sabit "Rozet Basamaklari"
     * referans listesini doldurur - boylece henuz hic rozeti olmayan bir kullanici bile
     * odul sisteminin tamamini (Bronz/Gumus/Altin ve karsiliklarini) tek bakista gorebilir.
     */
    private void rozetBasamaklariniDoldur(TextView tvBronz, TextView tvGumus, TextView tvAltin,
                                           String mevcutRozet) {
        basamakSatiriniDoldur(tvBronz, "BRONZ", 5, getString(R.string.main_rozet_bronz), mevcutRozet);
        basamakSatiriniDoldur(tvGumus, "GUMUS", 20, getString(R.string.main_rozet_gumus), mevcutRozet);
        basamakSatiriniDoldur(tvAltin, "ALTIN", 50, getString(R.string.main_rozet_altin), mevcutRozet);
    }

    /** Tek bir rozet basamagi satirini (isaret + ad + esik) doldurur, kazanilmissa kalinlastirir. */
    private void basamakSatiriniDoldur(TextView tv, String rozetKodu, int esikKayit,
                                        String rozetAdi, String mevcutRozet) {
        String[] siralama = {"BRONZ", "GUMUS", "ALTIN"};
        int mevcutIndex = mevcutRozet == null ? -1 : java.util.Arrays.asList(siralama).indexOf(mevcutRozet);
        int builIndex = java.util.Arrays.asList(siralama).indexOf(rozetKodu);
        boolean kazanildiMi = mevcutIndex >= builIndex;
        String isaret = kazanildiMi ? "✓" : "•"; // check mark / bullet
        tv.setText(getString(R.string.main_puan_detay_basamak_satiri, isaret, rozetAdi, esikKayit));
        tv.setTypeface(null, kazanildiMi ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    /**
     * "Katki Sertifikami Indir" butonuna basildiginda cagrilir - OtelPanelActivity'nin
     * uyumRaporuIndirDene() ile BIREBIR AYNI desen (indirirken buton devre disi, sonuc
     * mesaji, PDF'i acmayi deneme). Rol/rozet seviyesi FARKETMEKSIZIN kimligi dogrulanmis
     * HERKES bu sertifikayi indirebilir - backend tarafinda ek bir yetki kontrolu yok.
     */
    private void katkiSertifikasiniIndirDene(MaterialButton buton, TextView sonucView) {
        buton.setEnabled(false);
        sonucView.setVisibility(View.GONE);

        CarettaDepo.getInstance(this).katkiSertifikasiIndir(new CarettaDepo.Sonuc<File>() {
            @Override
            public void basarili(File dosya) {
                if (!ekranAktifMi()) {
                    return;
                }
                buton.setEnabled(true);

                // Onceden indirilmis, artik kullanilmayan bir sertifika dosyasi varsa
                // (kullanici butona birden fazla kez bastiysa) cache'te birikmesin diye silinir.
                if (indirilenSertifikaDosyasi != null && !indirilenSertifikaDosyasi.equals(dosya)) {
                    indirilenSertifikaDosyasi.delete();
                }
                indirilenSertifikaDosyasi = dosya;

                sertifikaSonucGoster(sonucView, getString(R.string.main_puan_detay_sertifika_basarili), true);
                pdfDosyasiniGoruntulemeyeDene(
                        dosya,
                        getString(R.string.main_puan_detay_sertifika_goruntuleyici_yok),
                        getString(R.string.main_puan_detay_sertifika_paylas_baslik),
                        mesaj -> sertifikaSonucGoster(sonucView, mesaj, true));
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                buton.setEnabled(true);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    return;
                }
                sertifikaSonucGoster(sonucView, mesaj, false);
            }
        });
    }

    private void sertifikaSonucGoster(TextView sonucView, String mesaj, boolean basarili) {
        sonucView.setText(mesaj);
        sonucView.setTextColor(ContextCompat.getColor(this, basarili ? R.color.basari_yesil : R.color.hata_kirmizi));
        sonucView.setVisibility(View.VISIBLE);
    }

    private void uyumDurumunuDoldur(PanelOzeti veri) {
        double oran = veri.getUyumOrani() != null ? veri.getUyumOrani() : 0.0;
        int renk = uyumRengi(oran);

        tvUyumOrani.setText(String.format(Locale.US, "%%%.1f", oran));
        tvUyumOrani.setTextColor(renk);

        int yuzde = (int) Math.round(Math.max(0, Math.min(100, oran)));
        progressUyumOrani.setIndicatorColor(renk);
        progressUyumOrani.setProgress(yuzde);

        long donemGun = veri.getDonemGunSayisi() != null ? veri.getDonemGunSayisi() : 0L;
        long kanitGun = veri.getKanitYuklenenGunSayisi() != null ? veri.getKanitYuklenenGunSayisi() : 0L;
        tvUyumDonem.setText(getString(
                R.string.main_uyum_donem_detay,
                tarihGosterimi(veri.getDonemBaslangic()),
                tarihGosterimi(veri.getDonemBitis()),
                donemGun,
                kanitGun));

        // Bu rozet urunun asil isini hatirlatan en kritik bilgi - bugun kanit
        // yuklenmediyse dikkat cekici (kirmizi) gosterilir.
        boolean bugunYuklendi = Boolean.TRUE.equals(veri.getBugunKanitYuklendiMi());
        chipUyumDurum.setText(bugunYuklendi
                ? R.string.main_uyum_chip_yuklendi
                : R.string.main_uyum_chip_bekleniyor);
        int chipRengi = ContextCompat.getColor(this, bugunYuklendi ? R.color.basari_yesil : R.color.hata_kirmizi);
        chipUyumDurum.setChipBackgroundColor(ColorStateList.valueOf(chipRengi));
        chipUyumDurum.setTextColor(Color.WHITE);
        chipUyumDurum.setChipIconResource(bugunYuklendi ? R.drawable.ic_check_circle : R.drawable.ic_warning);
        chipUyumDurum.setChipIconTint(ColorStateList.valueOf(Color.WHITE));
    }

    /** Backend ile AYNI esiklere gore uyum oraninin rengini dondurur (>=90 yesil, 70-90 turuncu, <70 kirmizi). */
    private int uyumRengi(double oran) {
        int renkKaynagi;
        if (oran >= UYUM_ESIK_IYI) {
            renkKaynagi = R.color.basari_yesil;
        } else if (oran >= UYUM_ESIK_ORTA) {
            renkKaynagi = R.color.uyum_orta_turuncu;
        } else {
            renkKaynagi = R.color.hata_kirmizi;
        }
        return ContextCompat.getColor(this, renkKaynagi);
    }

    private String rolMetni(String rol) {
        if (ROL_OTEL_CALISANI.equals(rol)) {
            return getString(R.string.main_rol_otel_calisani);
        }
        if (ROL_OTEL_YONETICISI.equals(rol)) {
            return getString(R.string.main_rol_otel_yoneticisi);
        }
        return getString(R.string.main_rol_kullanici);
    }

    private String durumMetni(String durumKodu) {
        if (durumKodu == null) {
            return "";
        }
        switch (durumKodu) {
            case "AKTIF":
                return getString(R.string.main_durum_aktif);
            case "CIKIS_YAPTI":
                return getString(R.string.main_durum_cikis_yapti);
            case "RISK_ALTINDA":
                return getString(R.string.main_durum_risk_altinda);
            default:
                // Backend yeni bir durum kodu eklerse UYGULAMA COKMEZ, ham kodu gosterir.
                return durumKodu;
        }
    }

    /** "yyyy-MM-dd" formatindaki bir tarihi kullaniciya "gg.aa.yyyy" olarak gosterir. Parse edilemezse ham metni doner. */
    private String tarihGosterimi(String isoTarih) {
        if (TextUtils.isEmpty(isoTarih)) {
            return "";
        }
        try {
            Date tarih = GIREN_TARIH_FORMATI.parse(isoTarih);
            return tarih != null ? GOSTERILEN_TARIH_FORMATI.format(tarih) : isoTarih;
        } catch (ParseException hata) {
            return isoTarih;
        }
    }

    private void girisEkraninaGit() {
        startActivity(new Intent(this, GirisActivity.class));
        finish();
    }
}
