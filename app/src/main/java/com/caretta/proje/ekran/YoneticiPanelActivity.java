package com.caretta.proje.ekran;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.List;

import com.caretta.proje.R;
import com.caretta.proje.veri.CarettaDepo;
import com.caretta.proje.veri.model.Calisan;
import com.caretta.proje.veri.model.KoltukSatinAlmaCevap;
import com.caretta.proje.veri.model.UyelikDurumu;

import com.google.android.material.chip.Chip;

/**
 * Otel yoneticisinin uyelik/koltuk durumunu, calisan listesini (aktif/pasif durumu
 * degistirebildigi) ve koltuk satin alma akisini gordugu panel. Web'deki "Otel Yoneticisi
 * Paneli" ile AYNI islevsellik - sadece istemci Retrofit/Java ile.
 *
 * Otel id'si HER ZAMAN kullanicinin kendi hesabina bagli olandan (tokenDepo.getOtelId())
 * alinir - OtelPanelActivity ile AYNI mantik, baska bir otel id'si asla gonderilmez.
 */
public class YoneticiPanelActivity extends TemelActivity {

    private TextView tvHataOtelYok;

    private ProgressBar progressBarUyelik;
    private View grupUyelikIcerik;
    private TextView tvKoltukKullanim;
    private TextView tvUyelikDurumMetni;
    private Chip chipPremium;
    private TextView tvDavetKodu;
    private Button btnDavetKoduKopyala;
    private TextView tvUyelikHata;

    private ProgressBar progressBarCalisanlar;
    private LinearLayout kapsayiciCalisanlar;
    private TextView tvCalisanYok;
    private TextView tvCalisanlarHata;

    private EditText etKoltukSayisi;
    private Button btnKoltukSatinAl;
    private ProgressBar progressBarKoltukSatinAlma;
    private TextView tvKoltukSatinAlmaSonuc;

    private Long otelId;
    private String davetKoduDegeri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_yonetici_paneli);

        tvHataOtelYok = findViewById(R.id.tvYoneticiPanelHataOtelYok);

        progressBarUyelik = findViewById(R.id.progressBarUyelik);
        grupUyelikIcerik = findViewById(R.id.grupUyelikIcerik);
        tvKoltukKullanim = findViewById(R.id.tvKoltukKullanim);
        tvUyelikDurumMetni = findViewById(R.id.tvUyelikDurumMetni);
        chipPremium = findViewById(R.id.chipPremium);
        tvDavetKodu = findViewById(R.id.tvDavetKodu);
        btnDavetKoduKopyala = findViewById(R.id.btnDavetKoduKopyala);
        tvUyelikHata = findViewById(R.id.tvUyelikHata);

        progressBarCalisanlar = findViewById(R.id.progressBarCalisanlar);
        kapsayiciCalisanlar = findViewById(R.id.kapsayiciCalisanlar);
        tvCalisanYok = findViewById(R.id.tvCalisanYok);
        tvCalisanlarHata = findViewById(R.id.tvCalisanlarHata);

        etKoltukSayisi = findViewById(R.id.etKoltukSayisi);
        btnKoltukSatinAl = findViewById(R.id.btnKoltukSatinAl);
        progressBarKoltukSatinAlma = findViewById(R.id.progressBarKoltukSatinAlma);
        tvKoltukSatinAlmaSonuc = findViewById(R.id.tvKoltukSatinAlmaSonuc);

        btnDavetKoduKopyala.setOnClickListener(v -> davetKoduKopyala());
        btnKoltukSatinAl.setOnClickListener(v -> koltukSatinAlDene());

        altSekmeyiKur(SEKME_YONETICI_PANELI);

        // Otel id'si HER ZAMAN kullanicinin kendi hesabina bagli olandan alinir -
        // baska bir otel id'si asla gonderilmez (backend zaten 403 doner ama
        // istemci tarafinda da bunu zorlamak dogru - OtelPanelActivity ile AYNI mantik).
        otelId = tokenDepo.getOtelId();

        if (otelId == null) {
            progressBarUyelik.setVisibility(View.GONE);
            progressBarCalisanlar.setVisibility(View.GONE);
            tvHataOtelYok.setVisibility(View.VISIBLE);
            btnKoltukSatinAl.setEnabled(false);
            return;
        }

        uyelikDurumunuYukle();
        calisanlariYukle();
    }

    private void uyelikDurumunuYukle() {
        progressBarUyelik.setVisibility(View.VISIBLE);
        grupUyelikIcerik.setVisibility(View.GONE);
        tvUyelikHata.setVisibility(View.GONE);

        CarettaDepo.getInstance(this).uyelikDurumuGetir(otelId, new CarettaDepo.Sonuc<UyelikDurumu>() {
            @Override
            public void basarili(UyelikDurumu veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarUyelik.setVisibility(View.GONE);
                grupUyelikIcerik.setVisibility(View.VISIBLE);

                int satinAlinan = veri.getSatinAlinanKoltukSayisi() != null ? veri.getSatinAlinanKoltukSayisi() : 0;
                int kullanilan = veri.getKullanilanKoltukSayisi() != null ? veri.getKullanilanKoltukSayisi() : 0;
                tvKoltukKullanim.setText(getString(R.string.yonetici_panel_koltuk_kullanim, kullanilan, satinAlinan));

                String durum = veri.getUyelikDurumu() != null ? veri.getUyelikDurumu() : "-";
                tvUyelikDurumMetni.setText(getString(R.string.yonetici_panel_durum_etiketi, durum));

                boolean premiumMu = Boolean.TRUE.equals(veri.getPremiumMu());
                chipPremium.setText(premiumMu
                        ? R.string.yonetici_panel_premium_evet
                        : R.string.yonetici_panel_premium_hayir);
                chipPremium.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(
                        ContextCompat.getColor(YoneticiPanelActivity.this,
                                premiumMu ? R.color.basari_yesil : R.color.alt_sekme_pasif)));
                chipPremium.setTextColor(ContextCompat.getColor(YoneticiPanelActivity.this, R.color.white));

                davetKoduDegeri = veri.getDavetKodu();
                if (!TextUtils.isEmpty(davetKoduDegeri)) {
                    tvDavetKodu.setText(getString(R.string.yonetici_panel_davet_kodu_etiketi, davetKoduDegeri));
                    tvDavetKodu.setVisibility(View.VISIBLE);
                    btnDavetKoduKopyala.setVisibility(View.VISIBLE);
                } else {
                    tvDavetKodu.setVisibility(View.GONE);
                    btnDavetKoduKopyala.setVisibility(View.GONE);
                }
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarUyelik.setVisibility(View.GONE);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    return;
                }
                tvUyelikHata.setText(mesaj);
                tvUyelikHata.setVisibility(View.VISIBLE);
            }
        });
    }

    private void davetKoduKopyala() {
        if (TextUtils.isEmpty(davetKoduDegeri)) {
            return;
        }
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("davet_kodu", davetKoduDegeri));
        }
        tvKoltukSatinAlmaSonuc.setVisibility(View.GONE);
        // Kisa bir geri bildirim - ayni sonuc alanini yeniden kullanmak yerine uyelik
        // kartindaki hata TextView'i gecici bilgi mesaji icin AYRICA kullanilmiyor,
        // basit bir Toast yeterli.
        android.widget.Toast.makeText(this, R.string.yonetici_panel_davet_kodu_kopyalandi,
                android.widget.Toast.LENGTH_SHORT).show();
    }

    private void calisanlariYukle() {
        progressBarCalisanlar.setVisibility(View.VISIBLE);
        kapsayiciCalisanlar.removeAllViews();
        tvCalisanYok.setVisibility(View.GONE);
        tvCalisanlarHata.setVisibility(View.GONE);

        CarettaDepo.getInstance(this).calisanlariGetir(otelId, new CarettaDepo.Sonuc<List<Calisan>>() {
            @Override
            public void basarili(List<Calisan> veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarCalisanlar.setVisibility(View.GONE);
                kapsayiciCalisanlar.removeAllViews();

                if (veri == null || veri.isEmpty()) {
                    tvCalisanYok.setVisibility(View.VISIBLE);
                    return;
                }

                for (Calisan calisan : veri) {
                    kapsayiciCalisanlar.addView(calisanSatiriOlustur(calisan));
                }
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarCalisanlar.setVisibility(View.GONE);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    return;
                }
                tvCalisanlarHata.setText(mesaj);
                tvCalisanlarHata.setVisibility(View.VISIBLE);
            }
        });
    }

    /**
     * Tek bir calisan satirini (email + aktif/pasif rozeti + durum degistir butonu)
     * programatik olarak olusturur. Ayri bir item XML/adapter yerine, bu ekranin
     * ihtiyaci basit (RecyclerView gerektirmeyecek kadar kucuk listeler) oldugu icin
     * dinamik LinearLayout satiri tercih edildi.
     */
    private View calisanSatiriOlustur(Calisan calisan) {
        LinearLayout satir = new LinearLayout(this);
        satir.setOrientation(LinearLayout.HORIZONTAL);
        satir.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams satirParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        int altMargin = (int) (8 * getResources().getDisplayMetrics().density);
        satirParams.bottomMargin = altMargin;
        satir.setLayoutParams(satirParams);

        TextView tvEmail = new TextView(this);
        tvEmail.setText(calisan.getEmail() != null ? calisan.getEmail() : "-");
        LinearLayout.LayoutParams emailParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tvEmail.setLayoutParams(emailParams);

        Chip chipDurum = new Chip(this);
        chipDurum.setCheckable(false);
        chipDurum.setClickable(false);
        chipDurum.setFocusable(false);
        chipDurumGuncelle(chipDurum, calisan.isAktif());
        LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        int yanMargin = (int) (4 * getResources().getDisplayMetrics().density);
        chipParams.setMargins(yanMargin, 0, yanMargin, 0);
        chipDurum.setLayoutParams(chipParams);

        Button btnDurumDegistir = new Button(this);
        btnDurumDegistirMetniGuncelle(btnDurumDegistir, calisan.isAktif());
        btnDurumDegistir.setOnClickListener(v ->
                calisanDurumDegistirDene(calisan, !calisan.isAktif(), chipDurum, btnDurumDegistir));

        satir.addView(tvEmail);
        satir.addView(chipDurum);
        satir.addView(btnDurumDegistir);
        return satir;
    }

    private void chipDurumGuncelle(Chip chip, boolean aktif) {
        chip.setText(aktif ? R.string.yonetici_panel_calisan_aktif : R.string.yonetici_panel_calisan_pasif);
        chip.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(this, aktif ? R.color.basari_yesil : R.color.hata_kirmizi)));
        chip.setTextColor(ContextCompat.getColor(this, R.color.white));
    }

    private void btnDurumDegistirMetniGuncelle(Button buton, boolean aktif) {
        buton.setText(aktif ? R.string.yonetici_panel_calisan_pasif_yap : R.string.yonetici_panel_calisan_aktif_yap);
    }

    private void calisanDurumDegistirDene(Calisan calisan, boolean yeniAktifDurum, Chip chipDurum, Button buton) {
        buton.setEnabled(false);

        CarettaDepo.getInstance(this).calisanDurumDegistir(otelId, calisan.getId(), yeniAktifDurum,
                new CarettaDepo.Sonuc<Void>() {
                    @Override
                    public void basarili(Void veri) {
                        if (!ekranAktifMi()) {
                            return;
                        }
                        buton.setEnabled(true);
                        calisan.setAktif(yeniAktifDurum);
                        chipDurumGuncelle(chipDurum, yeniAktifDurum);
                        btnDurumDegistirMetniGuncelle(buton, yeniAktifDurum);
                        android.widget.Toast.makeText(YoneticiPanelActivity.this,
                                R.string.yonetici_panel_calisan_durum_degisti,
                                android.widget.Toast.LENGTH_SHORT).show();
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
                        android.widget.Toast.makeText(YoneticiPanelActivity.this, mesaj,
                                android.widget.Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void koltukSatinAlDene() {
        String metinDeger = etKoltukSayisi.getText() != null ? etKoltukSayisi.getText().toString().trim() : "";
        int koltukSayisi;
        try {
            koltukSayisi = Integer.parseInt(metinDeger);
        } catch (NumberFormatException hata) {
            koltukSayisi = -1;
        }
        if (koltukSayisi <= 0) {
            koltukSatinAlmaSonucGoster(getString(R.string.yonetici_panel_koltuk_hata_gecersiz_sayi), false);
            return;
        }

        btnKoltukSatinAl.setEnabled(false);
        progressBarKoltukSatinAlma.setVisibility(View.VISIBLE);
        tvKoltukSatinAlmaSonuc.setVisibility(View.GONE);

        CarettaDepo.getInstance(this).koltukSatinAl(otelId, koltukSayisi, new CarettaDepo.Sonuc<KoltukSatinAlmaCevap>() {
            @Override
            public void basarili(KoltukSatinAlmaCevap veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarKoltukSatinAlma.setVisibility(View.GONE);
                btnKoltukSatinAl.setEnabled(true);

                String url = veri.getCheckoutUrl();
                if (TextUtils.isEmpty(url)) {
                    koltukSatinAlmaSonucGoster(getString(R.string.yonetici_panel_koltuk_hata), false);
                    return;
                }

                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    koltukSatinAlmaSonucGoster(getString(R.string.yonetici_panel_koltuk_odeme_sayfasi_acildi), true);
                } catch (ActivityNotFoundException tarayiciYok) {
                    koltukSatinAlmaSonucGoster(getString(R.string.yonetici_panel_koltuk_goruntuleyici_yok), false);
                }
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                progressBarKoltukSatinAlma.setVisibility(View.GONE);
                btnKoltukSatinAl.setEnabled(true);
                if (oturumGecersizseGirisEkraninaYonlendir(httpKodu)) {
                    return;
                }
                // NOT: Stripe anahtari henuz tanimli degilse backend 500 donebilir -
                // bu BEKLENEN, ekran COKMEDEN anlasilir bir mesaj gosterir.
                koltukSatinAlmaSonucGoster(mesaj, false);
            }
        });
    }

    private void koltukSatinAlmaSonucGoster(String mesaj, boolean basarili) {
        tvKoltukSatinAlmaSonuc.setText(mesaj);
        tvKoltukSatinAlmaSonuc.setTextColor(ContextCompat.getColor(this,
                basarili ? R.color.basari_yesil : R.color.hata_kirmizi));
        tvKoltukSatinAlmaSonuc.setVisibility(View.VISIBLE);
    }
}
