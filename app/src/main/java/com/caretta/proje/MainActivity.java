package com.caretta.proje;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.caretta.proje.ekran.GirisActivity;
import com.caretta.proje.ekran.OtelPanelActivity;
import com.caretta.proje.ekran.YuvaKayitActivity;
import com.caretta.proje.veri.TokenDepo;

/**
 * Uygulamanin LAUNCHER ekrani ve ayni zamanda yonlendirici: giris yapilmamissa
 * dogrudan GirisActivity'ye gonderir, yapilmissa kullanicinin bilgilerini ve
 * rolune uygun butonlari gosteren ana ekrani acar.
 */
public class MainActivity extends AppCompatActivity {

    private static final String ROL_OTEL_CALISANI = "OTEL_CALISANI";

    private TokenDepo tokenDepo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        tokenDepo = new TokenDepo(this);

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

        TextView tvEmail = findViewById(R.id.tvEmail);
        TextView tvRol = findViewById(R.id.tvRol);
        Button btnYuvaKayitlarim = findViewById(R.id.btnYuvaKayitlarim);
        Button btnOtelPaneli = findViewById(R.id.btnOtelPaneli);
        Button btnCikisYap = findViewById(R.id.btnCikisYap);

        String email = tokenDepo.getEmail();
        String rol = tokenDepo.getRol();

        tvEmail.setText(getString(R.string.main_email_etiketi, email != null ? email : ""));
        tvRol.setText(getString(R.string.main_rol_etiketi, rol != null ? rol : ""));

        // Otel Kapanis Paneli SADECE otel calisani rolundeki kullanicilara gorunur.
        btnOtelPaneli.setVisibility(ROL_OTEL_CALISANI.equals(rol) ? View.VISIBLE : View.GONE);

        btnYuvaKayitlarim.setOnClickListener(v -> startActivity(new Intent(this, YuvaKayitActivity.class)));
        btnOtelPaneli.setOnClickListener(v -> startActivity(new Intent(this, OtelPanelActivity.class)));
        btnCikisYap.setOnClickListener(v -> {
            tokenDepo.temizle();
            girisEkraninaGit();
        });
    }

    private void girisEkraninaGit() {
        startActivity(new Intent(this, GirisActivity.class));
        finish();
    }
}
