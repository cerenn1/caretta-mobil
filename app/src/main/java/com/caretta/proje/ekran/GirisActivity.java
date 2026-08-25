package com.caretta.proje.ekran;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.caretta.proje.MainActivity;
import com.caretta.proje.R;
import com.caretta.proje.veri.CarettaDepo;
import com.caretta.proje.veri.model.AuthCevap;
import com.caretta.proje.veri.model.BolgeKaydiSayisi;
import com.caretta.proje.veri.model.GirisIstek;
import com.caretta.proje.veri.model.KapsamAlani;
import com.caretta.proje.veri.model.ResmiKumsalIlGrubu;

import java.util.List;
import java.util.Map;

/**
 * Giris (login) ekrani. Basarili girişte token EncryptedSharedPreferences'e
 * (CarettaDepo -> TokenDepo uzerinden) otomatik kaydedilir ve MainActivity'ye gecilir.
 *
 * Giris formunun ALTINDA, ayni ScrollView icinde, "Etkimiz / Kapsam Alanimiz"
 * bolumu de gosterilir - GET /api/kapsam-alani HERKESE ACIK oldugu icin bu veri
 * giris yapilmadan, ekran acilir acilmaz yuklenir (bkz. onCreate sonu).
 */
public class GirisActivity extends TemelActivity {

    private EditText etEmail;
    private EditText etSifre;
    private ProgressBar progressBar;
    private Button btnGiris;
    private TextView tvHata;
    private TextView tvKayitLink;

    // "Etkimiz / Kapsam Alanimiz" bolumu view'lari
    private ProgressBar progressBarKapsamAlani;
    private TextView tvKapsamAlaniHata;
    private LinearLayout kapsamAlaniIcerik;
    private LinearLayout kumsalListesiKapsayici;
    private TextView tvKumsalKaynak;
    private TextView tvMaviBayrakBaslik;
    private LinearLayout maviBayrakListesiKapsayici;
    private TextView tvMaviBayrakKaynak;
    private TextView tvPlatformToplamKayit;
    private TextView tvPlatformAktifOtel;
    private LinearLayout bolgeListesiKapsayici;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_giris);

        etEmail = findViewById(R.id.etEmail);
        etSifre = findViewById(R.id.etSifre);
        progressBar = findViewById(R.id.progressBar);
        btnGiris = findViewById(R.id.btnGiris);
        tvHata = findViewById(R.id.tvHata);
        tvKayitLink = findViewById(R.id.tvKayitLink);

        progressBarKapsamAlani = findViewById(R.id.progressBarKapsamAlani);
        tvKapsamAlaniHata = findViewById(R.id.tvKapsamAlaniHata);
        kapsamAlaniIcerik = findViewById(R.id.kapsamAlaniIcerik);
        kumsalListesiKapsayici = findViewById(R.id.kumsalListesiKapsayici);
        tvKumsalKaynak = findViewById(R.id.tvKumsalKaynak);
        tvMaviBayrakBaslik = findViewById(R.id.tvMaviBayrakBaslik);
        maviBayrakListesiKapsayici = findViewById(R.id.maviBayrakListesiKapsayici);
        tvMaviBayrakKaynak = findViewById(R.id.tvMaviBayrakKaynak);
        tvPlatformToplamKayit = findViewById(R.id.tvPlatformToplamKayit);
        tvPlatformAktifOtel = findViewById(R.id.tvPlatformAktifOtel);
        bolgeListesiKapsayici = findViewById(R.id.bolgeListesiKapsayici);

        btnGiris.setOnClickListener(v -> girisYapDene());
        tvKayitLink.setOnClickListener(v -> startActivity(new Intent(this, KayitActivity.class)));

        // Giris yapilmasini BEKLEMEDEN, herkese acik olan bu veriyi ekran acilir
        // acilmaz cekiyoruz - giris formunu hic etkilemez, ayri/ikincil bir cagri.
        kapsamAlaniniYukle();
    }

    private void girisYapDene() {
        String email = etEmail.getText().toString().trim();
        String sifre = etSifre.getText().toString();

        if (TextUtils.isEmpty(email) || TextUtils.isEmpty(sifre)) {
            hataGoster(getString(R.string.giris_hata_bos_alan));
            return;
        }

        // Istek surerken buton devre disi + ProgressBar - cift tiklamayla iki istek gitmesin.
        tvHata.setVisibility(View.GONE);
        btnGiris.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);

        CarettaDepo.getInstance(this).girisYap(new GirisIstek(email, sifre), new CarettaDepo.Sonuc<AuthCevap>() {
            @Override
            public void basarili(AuthCevap veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                anaEkraneGit();
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                btnGiris.setEnabled(true);
                progressBar.setVisibility(View.GONE);
                // NOT: Burada 401 (yanlis sifre) normaldir - kullanici zaten giris
                // ekraninda, otomatik yonlendirme YAPILMAZ, sadece mesaj gosterilir.
                hataGoster(mesaj);
            }
        });
    }

    private void hataGoster(String mesaj) {
        tvHata.setText(mesaj);
        tvHata.setVisibility(View.VISIBLE);
    }

    private void anaEkraneGit() {
        Intent intent = new Intent(this, MainActivity.class);
        // Geri tusuyla tekrar giris ekranina donulmesin diye MainActivity'nin ustundeki
        // her seyi temizleyip yeni bir gorev kok'u olarak baslatiyoruz.
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    // -------------------------------------------------------------------
    // "Etkimiz / Kapsam Alanimiz" - GET /api/kapsam-alani, HERKESE ACIK.
    // Bu bolum giris formundan tamamen BAGIMSIZDIR: basarisiz olursa sadece
    // kendi altinda kucuk bir mesaj gosterilir, giris akisi hic etkilenmez.
    // -------------------------------------------------------------------

    private void kapsamAlaniniYukle() {
        CarettaDepo.getInstance(this).kapsamAlaniGetir(new CarettaDepo.Sonuc<KapsamAlani>() {
            @Override
            public void basarili(KapsamAlani veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarKapsamAlani.setVisibility(View.GONE);
                kapsamAlaniniDoldur(veri);
                kapsamAlaniIcerik.setVisibility(View.VISIBLE);
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarKapsamAlani.setVisibility(View.GONE);
                tvKapsamAlaniHata.setText(getString(R.string.kapsam_hata));
                tvKapsamAlaniHata.setVisibility(View.VISIBLE);
            }
        });
    }

    private void kapsamAlaniniDoldur(KapsamAlani veri) {
        // 1) Resmi korumali yuvalama kumsallari - il basina bir satir.
        kumsalListesiKapsayici.removeAllViews();
        List<ResmiKumsalIlGrubu> ilGruplari = veri.getResmiKorumaAltindakiKumsallar();
        if (ilGruplari != null) {
            for (ResmiKumsalIlGrubu grup : ilGruplari) {
                String kumsallarBirlesik = TextUtils.join(", ", grup.getKumsallar());
                kumsalListesiKapsayici.addView(
                        bilgiSatiriOlustur(getString(R.string.kapsam_kumsal_satir, grup.getIl(), kumsallarBirlesik)));
            }
        }
        tvKumsalKaynak.setText(getString(R.string.kapsam_kaynak_etiketi, veri.getResmiVeriKaynagi()));

        // 2) Mavi Bayrak sayilari - il:sayi satirlari, yukaridaki listeden AYRI kart.
        Integer maviBayrakYili = veri.getMaviBayrakYili();
        tvMaviBayrakBaslik.setText(getString(R.string.kapsam_mavi_bayrak_kart_baslik,
                maviBayrakYili != null ? maviBayrakYili : 0));

        maviBayrakListesiKapsayici.removeAllViews();
        Map<String, Integer> maviBayrakSayilari = veri.getMaviBayrakSayilari();
        if (maviBayrakSayilari != null) {
            for (Map.Entry<String, Integer> girdi : maviBayrakSayilari.entrySet()) {
                maviBayrakListesiKapsayici.addView(
                        bilgiSatiriOlustur(getString(R.string.kapsam_mavi_bayrak_satir, girdi.getKey(), girdi.getValue())));
            }
        }
        tvMaviBayrakKaynak.setText(getString(R.string.kapsam_kaynak_etiketi, veri.getMaviBayrakKaynagi()));

        // 3) Platformun kendi verisi - resmi veri DEGIL, sadece platform ici hesap.
        tvPlatformToplamKayit.setText(String.valueOf(
                veri.getPlatformToplamYuvaKaydiSayisi() != null ? veri.getPlatformToplamYuvaKaydiSayisi() : 0));
        tvPlatformAktifOtel.setText(String.valueOf(
                veri.getPlatformAktifOtelSayisi() != null ? veri.getPlatformAktifOtelSayisi() : 0));

        bolgeListesiKapsayici.removeAllViews();
        List<BolgeKaydiSayisi> bolgeler = veri.getPlatformKayitBolgeleri();
        if (bolgeler != null) {
            for (BolgeKaydiSayisi bolge : bolgeler) {
                String bolgeAdi = bolge.getIl() != null
                        ? getString(R.string.kapsam_bolge_satir_il_var, bolge.getBolgeAdi(), bolge.getIl())
                        : bolge.getBolgeAdi();
                long kayitSayisi = bolge.getKayitSayisi() != null ? bolge.getKayitSayisi() : 0L;
                bolgeListesiKapsayici.addView(bilgiSatiriOlustur(bolgeAdi + ": " + kayitSayisi));
            }
        }
    }

    /** Kart icindeki dinamik listeler icin basit, tek satirlik bir TextView uretir. */
    private TextView bilgiSatiriOlustur(String metin) {
        TextView textView = new TextView(this);
        textView.setText(metin);
        textView.setTextColor(getColor(R.color.yazi_lacivert));
        textView.setTextSize(14f);
        LinearLayout.LayoutParams parametreler = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        parametreler.topMargin = 6;
        textView.setLayoutParams(parametreler);
        return textView;
    }
}
