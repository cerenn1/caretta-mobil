package com.caretta.proje.ekran;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.caretta.proje.MainActivity;
import com.caretta.proje.R;
import com.caretta.proje.veri.CarettaDepo;
import com.caretta.proje.veri.model.AuthCevap;
import com.caretta.proje.veri.model.GirisIstek;

/**
 * Giris (login) ekrani. Basarili girişte token EncryptedSharedPreferences'e
 * (CarettaDepo -> TokenDepo uzerinden) otomatik kaydedilir ve MainActivity'ye gecilir.
 */
public class GirisActivity extends TemelActivity {

    private EditText etEmail;
    private EditText etSifre;
    private ProgressBar progressBar;
    private Button btnGiris;
    private TextView tvHata;
    private TextView tvKayitLink;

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

        btnGiris.setOnClickListener(v -> girisYapDene());
        tvKayitLink.setOnClickListener(v -> startActivity(new Intent(this, KayitActivity.class)));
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
}
