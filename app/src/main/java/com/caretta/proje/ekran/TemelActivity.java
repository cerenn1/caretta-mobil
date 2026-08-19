package com.caretta.proje.ekran;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.caretta.proje.veri.TokenDepo;

/**
 * Giris sonrasi ekranlarin (Yuva Kayit, Otel Paneli, Giris, Kayit) ortak ihtiyaclarini
 * tek yerde toplayan taban sinif:
 *  - Activity yok edilme surecindeyse (finish/destroy) callback icinde UI guncellememe kontrolu.
 *  - Token suresi doldugunda (401) otomatik giris ekranina yonlendirme.
 */
public abstract class TemelActivity extends AppCompatActivity {

    protected TokenDepo tokenDepo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tokenDepo = new TokenDepo(this);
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
}
