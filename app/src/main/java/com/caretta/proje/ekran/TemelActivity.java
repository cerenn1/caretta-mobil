package com.caretta.proje.ekran;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import java.io.File;
import java.util.function.Consumer;

import com.caretta.proje.MainActivity;
import com.caretta.proje.R;
import com.caretta.proje.veri.TokenDepo;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;

/**
 * Giris sonrasi ekranlarin (Yuva Kayit, Otel Paneli, Giris, Kayit) ortak ihtiyaclarini
 * tek yerde toplayan taban sinif:
 *  - Activity yok edilme surecindeyse (finish/destroy) callback icinde UI guncellememe kontrolu.
 *  - Token suresi doldugunda (401) otomatik giris ekranina yonlendirme.
 *  - Alt sekme cubugu (BottomNavigationView) kurulumu ve sekmeler arasi gecis (bkz. altSekmeyiKur).
 */
public abstract class TemelActivity extends AppCompatActivity {

    protected TokenDepo tokenDepo;

    private static final String ROL_OTEL_CALISANI = "OTEL_CALISANI";
    private static final String ROL_OTEL_YONETICISI = "OTEL_YONETICISI";

    // Alt sekme menu id'leri - hem menuyu kodda kurarken (menuyuOlustur) hem tiklama
    // dinleyicisinde (sekmeyeGit) AYNI sabitler kullanilir. Her ekran onCreate'inin
    // sonunda altSekmeyiKur(...) cagirirken kendi sabitini verir.
    protected static final int SEKME_ANA_SAYFA = 1;
    protected static final int SEKME_KAYITLARIM = 2;
    protected static final int SEKME_HARITA = 3;
    protected static final int SEKME_OTEL_PANELI = 4;
    protected static final int SEKME_YONETICI_PANELI = 6;
    protected static final int SEKME_HESAP = 5;

    // "Hesap" bir ekran DEGIL, bir BottomSheetDialog actigi icin BottomNavigationView'da
    // hicbir zaman secili gorunmemeli - alt sayfa acilirken/kapanirken cubukta HANGI
    // sekmenin gercekten aktif oldugunu bilmek icin saklanir.
    private BottomNavigationView bottomNavigationView;
    private int aktifSekmeId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tokenDepo = new TokenDepo(this);
    }

    /**
     * MainActivity, sekmeler arasi gecerken ASLA finish() edilmiyor (bkz. sekmeyeGit) -
     * sadece arka planda duraklatiliyor. Bu yuzden kendi bottomNavigationView'i, kullanici
     * baska bir sekmeye DOKUNDUGU anda (navigasyon gerceklesmeden ONCE, Material'in kendi
     * tiklama davranisi geregi) o sekmeyi "secili" olarak isaretlemis olabilir - MainActivity
     * geri tusuyla tekrar on plana geldiginde bu YANLIS/eski secili durumu duzeltmek icin
     * her onResume'da GERCEK aktif sekme yeniden isaretlenir. Yeni acilan bir ekranda da
     * (onCreate -> altSekmeyiKur zaten dogru degeri vermisken) bu tekrar cagri zararsizdir.
     */
    @Override
    protected void onResume() {
        super.onResume();
        if (bottomNavigationView != null && aktifSekmeId != -1) {
            bottomNavigationView.setSelectedItemId(aktifSekmeId);
        }
    }

    /**
     * Ag istegi ana thread'e geri donduğunde Activity hala ekranda mi kontrol eder.
     * Kullanici istek surerken geri tusuna basip ekrandan cikmis olabilir - bu durumda
     * artik var olmayan/yok edilen View'lara erisip coken bir callback yazmamak icin
     * her Sonuc.basarili/hata icinde ilk satirda bu kontrol yapilmalidir.
     */
    protected boolean ekranAktifMi() {
        return !isFinishing() && !isDestroyed();
    }

    /**
     * CarettaDepo'dan gelen HTTP durum kodu "oturum suresi doldu" (401) anlamina geliyorsa,
     * sakli token'i temizler ve kullaniciyi giris ekranina yonlendirir. Karar dogrudan
     * HTTP durum koduna bakilarak verilir - hata mesajinin metnine BAKILMAZ, cunku
     * backend farkli bir mesaj metni donerse metin karsilastirmasi kirilir.
     *
     * @return yonlendirme yapildiysa true - cagiran yer bu durumda AYRICA hata metni GOSTERMEMELI.
     */
    protected boolean oturumGecersizseGirisEkraninaYonlendir(int httpKodu) {
        if (httpKodu != 401) {
            return false;
        }
        tokenDepo.temizle();
        Intent intent = new Intent(this, GirisActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
        return true;
    }

    /**
     * Indirilen bir PDF dosyasini (uyum raporu, katki sertifikasi vb. - CarettaDepo'nun
     * cache/"raporlar/" klasorune yazdigi herhangi bir dosya) sistemin bir PDF
     * goruntuleyicisiyle acmayi dener. Emulatorde/cihazda PDF goruntuleyici bir uygulama
     * YUKLU OLMAYABILIR - bu durumda ActivityNotFoundException firlar, biz de UYGULAMAYI
     * COKERTMEDEN kullaniciya paylasim (ACTION_SEND) secenegi sunariz. Bu mantik
     * OtelPanelActivity (uyum raporu) ve MainActivity (katki sertifikasi) tarafindan
     * ORTAK kullanilir - kod tekrarini onlemek icin buraya (taban sinifa) tasindi.
     *
     * @param dosya indirilen PDF dosyasi (uygulamanin ozel cache dizininde).
     * @param goruntuleyiciYokMesaji goruntuleyici bulunamayip paylasima dusuldugunde
     *        gosterilecek, cagiran ekrana ozel mesaj metni.
     * @param paylasBasligi ACTION_SEND secici (chooser) penceresinin basligi.
     * @param mesajGosterici goruntuleyiciYokMesaji'ni ekranda GOSTERMEK icin cagiran
     *        ekranin kendi (TextView vb.) mekanizmasini kullanan geri cagirim - bu bir
     *        hata degil, bilgi mesajidir (paylasim yolu basariyla sunulmustur).
     */
    protected void pdfDosyasiniGoruntulemeyeDene(File dosya, String goruntuleyiciYokMesaji,
                                                  String paylasBasligi, Consumer<String> mesajGosterici) {
        Uri raporUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", dosya);

        Intent goruntuleIntent = new Intent(Intent.ACTION_VIEW);
        goruntuleIntent.setDataAndType(raporUri, "application/pdf");
        goruntuleIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        try {
            startActivity(goruntuleIntent);
        } catch (ActivityNotFoundException hata) {
            mesajGosterici.accept(goruntuleyiciYokMesaji);

            Intent paylasIntent = new Intent(Intent.ACTION_SEND);
            paylasIntent.setType("application/pdf");
            paylasIntent.putExtra(Intent.EXTRA_STREAM, raporUri);
            paylasIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            try {
                startActivity(Intent.createChooser(paylasIntent, paylasBasligi));
            } catch (ActivityNotFoundException paylasimHatasiYok) {
                // Cihazda paylasim icin de hicbir uygulama yoksa (son derece nadir) yine
                // COKMEDEN sadece yukaridaki "indirildi" mesaji ekranda kalir.
            }
        }
    }

    /**
     * Alt sekme cubugunu kurar. Ekranin layout'unda (setContentView SONRASI cagrilmali)
     * res/layout/alt_sekme.xml <include> ile eklenmis olmasi ve @id/bottomNavigationView
     * bulunmasi GEREKIR - bulunamazsa (programlama hatasi olsa dahi) sessizce cikilir,
     * UYGULAMA COKMEZ.
     *
     * Menu ogeleri BURADA, KODDA kurulur - statik bir menu XML'i kullanip "Otel Paneli"
     * ogesini gizlemek YERINE, o oge normal kullanicida HIC OLUSTURULMAZ (guvenlik).
     *
     * @param aktifSekmeId cagiran ekranin karsilik geldigi SEKME_* sabiti.
     */
    protected void altSekmeyiKur(int aktifSekmeId) {
        this.aktifSekmeId = aktifSekmeId;

        bottomNavigationView = findViewById(R.id.bottomNavigationView);
        if (bottomNavigationView == null) {
            return;
        }

        menuyuOlustur(bottomNavigationView);
        bottomNavigationView.setSelectedItemId(aktifSekmeId);

        bottomNavigationView.setOnItemSelectedListener(item -> {
            int secilenId = item.getItemId();

            if (secilenId == SEKME_HESAP) {
                hesapAltSayfasiniGoster();
                // false donmek BottomNavigationView'a bu ogeyi SECILI OLARAK ISARETLEME
                // der - cubukta onceki gercek aktif sekme isaretli kalir, cunku Hesap
                // bir ekran degil, sadece bir alt sayfa.
                return false;
            }

            if (secilenId == this.aktifSekmeId) {
                // Zaten bulunulan sekme - hicbir sey yapma (yeniden yukleme yok).
                return true;
            }

            sekmeyeGit(secilenId);
            return true;
        });
    }

    /**
     * GUVENLIK: "Otel Paneli" sekmesi SADECE rol tam olarak OTEL_CALISANI VE kullanicinin
     * bagli oldugu bir otel varsa (otelId != null) eklenir - digerlerinde bu menu ogesi
     * HIC OLUSMAZ (statik XML + View.GONE ile gizleme degil).
     */
    private void menuyuOlustur(BottomNavigationView bottomNav) {
        bottomNav.getMenu().clear();
        bottomNav.getMenu().add(0, SEKME_ANA_SAYFA, 0, R.string.sekme_ana_sayfa)
                .setIcon(R.drawable.ic_home);
        bottomNav.getMenu().add(0, SEKME_KAYITLARIM, 1, R.string.sekme_kayitlarim)
                .setIcon(R.drawable.ic_list);
        bottomNav.getMenu().add(0, SEKME_HARITA, 2, R.string.sekme_harita)
                .setIcon(R.drawable.ic_map);

        if (ROL_OTEL_CALISANI.equals(tokenDepo.getRol()) && tokenDepo.getOtelId() != null) {
            bottomNav.getMenu().add(0, SEKME_OTEL_PANELI, 3, R.string.sekme_otel_paneli)
                    .setIcon(R.drawable.ic_hotel);
        }

        // GUVENLIK: "Yonetici Paneli" sekmesi SADECE rol tam olarak OTEL_YONETICISI VE
        // kullanicinin bagli oldugu bir otel varsa eklenir - digerlerinde HIC OLUSMAZ.
        if (ROL_OTEL_YONETICISI.equals(tokenDepo.getRol()) && tokenDepo.getOtelId() != null) {
            bottomNav.getMenu().add(0, SEKME_YONETICI_PANELI, 3, R.string.sekme_yonetici_paneli)
                    .setIcon(R.drawable.ic_hotel);
        }

        bottomNav.getMenu().add(0, SEKME_HESAP, 4, R.string.sekme_hesap)
                .setIcon(R.drawable.ic_badge);
    }

    /**
     * Secilen sekmenin ekranina gecer. Geri yigininin sismesini ONLEMEK icin:
     *  - hedef FLAG_ACTIVITY_SINGLE_TOP | FLAG_ACTIVITY_CLEAR_TOP ile baslatilir,
     *  - su anki ekran MainActivity DEGILSE gecis sonrasi kendini kapatir (finish),
     * boylece yigin en fazla [MainActivity, aktif ekran] olur ve geri tusu HER ZAMAN
     * MainActivity'ye doner (MainActivity'de geri tusu ise mevcut/degismeyen davranisiyla
     * uygulamadan cikar - bu sinif MainActivity icin ayrica bir sey yapmaz).
     */
    @SuppressWarnings("deprecation")
    private void sekmeyeGit(int sekmeId) {
        Class<?> hedefSinif = sekmeSinifi(sekmeId);
        if (hedefSinif == null || hedefSinif.equals(getClass())) {
            return;
        }

        Intent intent = new Intent(this, hedefSinif);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);

        if (!(this instanceof MainActivity)) {
            finish();
        }
        // Sekmeler arasi gecis akici gorunsun diye standart Activity gecis animasyonu
        // (kaydirma/solma) KIRPILIR - Instagram tarzi aninda sekme degisimi hissi verir.
        overridePendingTransition(0, 0);
    }

    private Class<?> sekmeSinifi(int sekmeId) {
        if (sekmeId == SEKME_ANA_SAYFA) {
            return MainActivity.class;
        } else if (sekmeId == SEKME_KAYITLARIM) {
            return YuvaKayitActivity.class;
        } else if (sekmeId == SEKME_HARITA) {
            return HaritaActivity.class;
        } else if (sekmeId == SEKME_OTEL_PANELI) {
            return OtelPanelActivity.class;
        } else if (sekmeId == SEKME_YONETICI_PANELI) {
            return YoneticiPanelActivity.class;
        }
        return null;
    }

    /**
     * "Hesap" sekmesine basildiginda acilan kucuk alt sayfa (BottomSheetDialog). Ayri bir
     * Activity DEGILDIR. Veriler SADECE TokenDepo'dan (yerel, sifreli depo) okunur - burada
     * AG ISTEGI ATILMAZ. Otel adi, TokenDepo.getOtelAdi() ile en son MainActivity'nin panel
     * ozetinden onbelleklenen deger - kullanici hic MainActivity'yi gormediyse (pratikte
     * imkansiza yakin, cunku giris sonrasi HER ZAMAN once MainActivity acilir) bos kalir.
     */
    /** Acik "Hesap" alt sayfasi - Activity yok edilirken kapatilmasi icin tutulur. */
    private BottomSheetDialog hesapAltSayfasi;

    private void hesapAltSayfasiniGoster() {
        // Diyalog ALAN olarak saklanir; aksi halde Activity yok edilirken (ornegin
        // ekran donduruldugunde) diyalogu kapatacak hicbir mekanizma olmaz ve
        // "WindowLeaked" hatasi olusur. Bu emulatorde bizzat dogrulandi.
        hesapAltSayfasi = new BottomSheetDialog(this);
        final BottomSheetDialog dialog = hesapAltSayfasi;
        View view = getLayoutInflater().inflate(R.layout.hesap_alt_sayfa, null);
        dialog.setContentView(view);

        TextView tvEmail = view.findViewById(R.id.tvHesapEmail);
        TextView tvRol = view.findViewById(R.id.tvHesapRol);
        View satirOtelAdi = view.findViewById(R.id.satirHesapOtelAdi);
        TextView tvOtelAdi = view.findViewById(R.id.tvHesapOtelAdi);
        MaterialButton btnCikisYap = view.findViewById(R.id.btnHesapCikisYap);

        String email = tokenDepo.getEmail();
        tvEmail.setText(getString(R.string.main_email_etiketi, email != null ? email : ""));

        String rol = tokenDepo.getRol();
        boolean otelCalisaniMi = ROL_OTEL_CALISANI.equals(rol);
        boolean otelYoneticisiMi = ROL_OTEL_YONETICISI.equals(rol);
        int rolMetniKaynagi;
        if (otelCalisaniMi) {
            rolMetniKaynagi = R.string.main_rol_otel_calisani;
        } else if (otelYoneticisiMi) {
            rolMetniKaynagi = R.string.main_rol_otel_yoneticisi;
        } else {
            rolMetniKaynagi = R.string.main_rol_kullanici;
        }
        tvRol.setText(getString(R.string.main_rol_etiketi, getString(rolMetniKaynagi)));

        String otelAdi = tokenDepo.getOtelAdi();
        if ((otelCalisaniMi || otelYoneticisiMi) && !TextUtils.isEmpty(otelAdi)) {
            tvOtelAdi.setText(getString(R.string.main_otel_adi_etiketi, otelAdi));
            satirOtelAdi.setVisibility(View.VISIBLE);
        } else {
            satirOtelAdi.setVisibility(View.GONE);
        }

        // Cikis davranisi MainActivity'deki (btnCikisYap) ile AYNI: token temizlenir ve
        // GirisActivity'ye, ustundeki her sey temizlenerek gecilir - burada KOPYALANMAZ,
        // ayni iki adim tekrar uygulanir.
        btnCikisYap.setOnClickListener(v -> {
            dialog.dismiss();
            tokenDepo.temizle();
            Intent intent = new Intent(this, GirisActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        // Guvenlik amacli ikinci bir onlem: alt sayfa herhangi bir sekilde kapatildiginda
        // (cikis disinda, ornegin disariya dokunarak) cubukta gercek aktif sekme YENIDEN
        // isaretlenir - normalde zaten hicbir zaman degismemis olur (bkz. yukarida "return false").
        dialog.setOnDismissListener(d -> {
            if (bottomNavigationView != null && aktifSekmeId != -1) {
                bottomNavigationView.setSelectedItemId(aktifSekmeId);
            }
        });

        dialog.show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Ekran donerken/kapanirken acik kalan alt sayfa pencere sizintisina yol acar.
        if (hesapAltSayfasi != null && hesapAltSayfasi.isShowing()) {
            hesapAltSayfasi.dismiss();
        }
        hesapAltSayfasi = null;
    }
}
