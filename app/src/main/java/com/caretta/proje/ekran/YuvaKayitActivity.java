package com.caretta.proje.ekran;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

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

    private final Calendar seciliTarihTakvimi = Calendar.getInstance();
    private String seciliTarihStr;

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
        btnEkle = findViewById(R.id.btnEkle);
        tvHataEkleme = findViewById(R.id.tvHataEkleme);

        progressBarListe = findViewById(R.id.progressBarListe);
        tvListeHata = findViewById(R.id.tvListeHata);
        tvBosListe = findViewById(R.id.tvBosListe);
        recyclerViewKayitlar = findViewById(R.id.recyclerViewKayitlar);

        // Tarih alani varsayilan olarak bugun - kullanici tiklarsa DatePickerDialog acilir.
        seciliTarihStr = TARIH_FORMATI.format(seciliTarihTakvimi.getTime());
        etTarih.setText(seciliTarihStr);
        etTarih.setOnClickListener(v -> tarihSeciciyiGoster());

        adapter = new YuvaKaydiAdapter();
        recyclerViewKayitlar.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewKayitlar.setAdapter(adapter);

        btnEkle.setOnClickListener(v -> kaydiEkleDene());

        kayitlariYukle();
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
                enlem, boylam, seciliTarihStr, durumKodu, notlar.isEmpty() ? null : notlar);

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
}
