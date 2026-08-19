package com.caretta.proje.ekran;

import android.content.ContentResolver;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;

import java.util.Locale;

import com.caretta.proje.R;
import com.caretta.proje.veri.CarettaDepo;
import com.caretta.proje.veri.model.KapanisKanitiCevap;
import com.caretta.proje.veri.model.UyumOraniCevap;

/**
 * Otel calisaninin gunluk kapanis kaniti fotografi yukledigi ve otelinin guncel
 * uyum oranini gordugu panel. Fotograf secimi icin modern PickVisualMedia sistem
 * secicisi kullanilir - bu sayede READ_MEDIA_IMAGES gibi runtime izin GEREKMEZ.
 */
public class OtelPanelActivity extends TemelActivity {

    private TextView tvUyumOrani;
    private ProgressBar progressBarOran;
    private TextView tvUyumDetay;
    private ProgressBar progressBarUyumYukleniyor;
    private TextView tvUyumHata;

    private ImageView ivOnizleme;
    private TextView tvFotoDurum;
    private Button btnFotoSec;
    private Button btnYukle;
    private ProgressBar progressBarYukleniyor;
    private TextView tvYuklemeSonucu;

    private Long otelId;
    private Uri seciliFotografUri;

    private final ActivityResultLauncher<PickVisualMediaRequest> fotoSeciciLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::fotografSecildi);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_otel_panel);

        tvUyumOrani = findViewById(R.id.tvUyumOrani);
        progressBarOran = findViewById(R.id.progressBarOran);
        tvUyumDetay = findViewById(R.id.tvUyumDetay);
        progressBarUyumYukleniyor = findViewById(R.id.progressBarUyumYukleniyor);
        tvUyumHata = findViewById(R.id.tvUyumHata);

        ivOnizleme = findViewById(R.id.ivOnizleme);
        tvFotoDurum = findViewById(R.id.tvFotoDurum);
        btnFotoSec = findViewById(R.id.btnFotoSec);
        btnYukle = findViewById(R.id.btnYukle);
        progressBarYukleniyor = findViewById(R.id.progressBarYukleniyor);
        tvYuklemeSonucu = findViewById(R.id.tvYuklemeSonucu);

        btnFotoSec.setOnClickListener(v -> fotoSeciciyiAc());
        btnYukle.setOnClickListener(v -> kanitiYukleDene());

        // Otel id'si HER ZAMAN kullanicinin kendi hesabina bagli olandan alinir -
        // baska bir otel id'si asla gonderilmez (backend zaten 403 doner ama
        // istemci tarafinda da bunu zorlamak dogru).
        otelId = tokenDepo.getOtelId();

        if (otelId == null) {
            progressBarUyumYukleniyor.setVisibility(View.GONE);
            tvUyumHata.setText(R.string.otel_panel_hata_otel_yok);
            tvUyumHata.setVisibility(View.VISIBLE);
            btnFotoSec.setEnabled(false);
            return;
        }

        uyumOraniniYukle();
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

    private void kanitiYukleDene() {
        if (seciliFotografUri == null) {
            sonucGoster(getString(R.string.otel_panel_hata_foto_secilmedi), false);
            return;
        }

        btnYukle.setEnabled(false);
        btnFotoSec.setEnabled(false);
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

                // Yukleme basarili - secim sifirlanir, guncel uyum orani tekrar cekilir.
                seciliFotografUri = null;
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

    private void sonucGoster(String mesaj, boolean basarili) {
        tvYuklemeSonucu.setText(mesaj);
        tvYuklemeSonucu.setTextColor(getColor(basarili ? R.color.basari_yesil : R.color.hata_kirmizi));
        tvYuklemeSonucu.setVisibility(View.VISIBLE);
    }
}
