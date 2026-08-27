package com.caretta.proje.ekran;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import com.caretta.proje.MainActivity;
import com.caretta.proje.R;
import com.caretta.proje.veri.CarettaDepo;
import com.caretta.proje.veri.model.AuthCevap;
import com.caretta.proje.veri.model.KayitIstek;
import com.caretta.proje.veri.model.Otel;

/**
 * Kayit (register) ekrani. "Otel Calisani" rolu secildiginde otel secimi ve davet
 * kodu alanlari acilir - bu bilgiler backend'de otel-kullanici eslesmesini dogrulamak
 * icin kullanilir.
 */
public class KayitActivity extends TemelActivity {

    // Spinner pozisyonlari res/values/strings.xml -> rol_secenekleri dizisiyle BIREBIR
    // ayni sirada olmali: 0 = Kullanici, 1 = Otel Calisani, 2 = Otel Yoneticisi.
    private static final String[] ROL_KODLARI = {"KULLANICI", "OTEL_CALISANI", "OTEL_YONETICISI"};
    private static final int ROL_POZISYON_OTEL_CALISANI = 1;
    private static final int ROL_POZISYON_OTEL_YONETICISI = 2;

    private EditText etEmail;
    private EditText etSifre;
    private Spinner spinnerRol;
    private View grupOtel;
    private Spinner spinnerOtel;
    private TextView tvOtelHata;
    private Button btnOtelTekrarDene;
    private EditText etDavetKodu;
    private ProgressBar progressBar;
    private Button btnKayit;
    private TextView tvHata;
    private TextView tvGirisLink;

    private final List<Otel> otelListesi = new ArrayList<>();
    private final List<String> otelAdlari = new ArrayList<>();
    private ArrayAdapter<String> otelAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_kayit);

        etEmail = findViewById(R.id.etEmail);
        etSifre = findViewById(R.id.etSifre);
        spinnerRol = findViewById(R.id.spinnerRol);
        grupOtel = findViewById(R.id.grupOtel);
        spinnerOtel = findViewById(R.id.spinnerOtel);
        tvOtelHata = findViewById(R.id.tvOtelHata);
        btnOtelTekrarDene = findViewById(R.id.btnOtelTekrarDene);
        etDavetKodu = findViewById(R.id.etDavetKodu);
        progressBar = findViewById(R.id.progressBar);
        btnKayit = findViewById(R.id.btnKayit);
        tvHata = findViewById(R.id.tvHata);
        tvGirisLink = findViewById(R.id.tvGirisLink);

        spinnerRol.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                // Otel Calisani VE Otel Yoneticisi rolleri AYNI otel secimi/davet kodu
                // alanlarini paylasir - backend'de ikisi de otelId + otelDavetKodu bekliyor.
                boolean otelAlanlariGoster = position == ROL_POZISYON_OTEL_CALISANI
                        || position == ROL_POZISYON_OTEL_YONETICISI;
                grupOtel.setVisibility(otelAlanlariGoster ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                // secim yapilmadan kapandi - yapilacak bir sey yok.
            }
        });

        otelAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, otelAdlari);
        otelAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerOtel.setAdapter(otelAdapter);

        btnOtelTekrarDene.setOnClickListener(v -> otelleriYukle());
        btnKayit.setOnClickListener(v -> kayitOlDene());
        tvGirisLink.setOnClickListener(v -> startActivity(new Intent(this, GirisActivity.class)));

        // Otel listesi token gerektirmeyen bir endpoint - kayit ekraninda hemen cekilebilir.
        otelleriYukle();
    }

    private void otelleriYukle() {
        tvOtelHata.setVisibility(View.GONE);
        btnOtelTekrarDene.setVisibility(View.GONE);

        CarettaDepo.getInstance(this).otelleriGetir(new CarettaDepo.Sonuc<List<Otel>>() {
            @Override
            public void basarili(List<Otel> veri) {
                if (!ekranAktifMi()) {
                    return;
                }
                otelListesi.clear();
                otelListesi.addAll(veri);
                otelAdlari.clear();
                for (Otel otel : veri) {
                    otelAdlari.add(otel.getAd());
                }
                otelAdapter.notifyDataSetChanged();
            }

            @Override
            public void hata(int httpKodu, String mesaj) {
                if (!ekranAktifMi()) {
                    return;
                }
                // Backend kapaliysa ekran COKMESIN - anlasilir bir hata goster ve
                // tekrar denemeye izin ver.
                tvOtelHata.setText(getString(R.string.kayit_otel_yuklenemedi));
                tvOtelHata.setVisibility(View.VISIBLE);
                btnOtelTekrarDene.setVisibility(View.VISIBLE);
            }
        });
    }

    private void kayitOlDene() {
        String email = etEmail.getText().toString().trim();
        String sifre = etSifre.getText().toString();

        if (TextUtils.isEmpty(email) || TextUtils.isEmpty(sifre)) {
            hataGoster(getString(R.string.kayit_hata_bos_alan));
            return;
        }
        if (sifre.length() < 8) {
            hataGoster(getString(R.string.kayit_hata_sifre_kisa));
            return;
        }

        int rolPozisyonu = spinnerRol.getSelectedItemPosition();
        String rolKodu = ROL_KODLARI[rolPozisyonu];

        Long otelId = null;
        String davetKodu = null;
        boolean otelAlanlariGerekli = rolPozisyonu == ROL_POZISYON_OTEL_CALISANI
                || rolPozisyonu == ROL_POZISYON_OTEL_YONETICISI;
        if (otelAlanlariGerekli) {
            int otelPozisyonu = spinnerOtel.getSelectedItemPosition();
            if (otelPozisyonu < 0 || otelPozisyonu >= otelListesi.size()) {
                hataGoster(getString(R.string.kayit_hata_otel_secilmedi));
                return;
            }
            otelId = otelListesi.get(otelPozisyonu).getId();

            davetKodu = etDavetKodu.getText().toString().trim();
            if (TextUtils.isEmpty(davetKodu)) {
                hataGoster(getString(R.string.kayit_hata_davet_kodu_bos));
                return;
            }
        }

        tvHata.setVisibility(View.GONE);
        btnKayit.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);

        KayitIstek istek = new KayitIstek(email, sifre, rolKodu, otelId, davetKodu);
        CarettaDepo.getInstance(this).kayitOl(istek, new CarettaDepo.Sonuc<AuthCevap>() {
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
                btnKayit.setEnabled(true);
                progressBar.setVisibility(View.GONE);
                // NOT: Burada 401/409 gibi kodlar normaldir (ornegin email zaten
                // kayitli) - kullanici zaten kayit ekraninda, otomatik yonlendirme
                // YAPILMAZ, sadece backend'in dondugu ozel mesaj gosterilir, ornegin:
                // "Otel id veya davet kodu hatali", "Bu email adresi zaten kayitli".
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
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }
}
