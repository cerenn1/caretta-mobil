package com.caretta.proje.veri;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import java.security.GeneralSecurityException;
import java.io.IOException;

/**
 * Giris yapan kullanicinin JWT token'ini ve kullanici bilgilerini SIFRELI olarak
 * saklar (EncryptedSharedPreferences). Duz SharedPreferences KULLANILMAZ, cunku
 * token'i duz metin olarak diske yazmak cihaz ele gecirildiginde hesabin ele
 * gecirilmesi demektir.
 *
 * Not (hata yonetimi): EncryptedSharedPreferences.create(...) cagrisi,
 * cihazin sifreleme alt yapisi (Android Keystore) bozuksa GeneralSecurityException
 * veya IOException firlatabilir. Bu durumu "sessizce duz SharedPreferences'e
 * dus" seklinde ele ALMIYORUZ, cunku bu token'i sifresiz saklamak anlamina gelir
 * ve guvenlik kuralini (kural 4) ihlal eder. Bunun yerine hatayi logluyor ve
 * anlasilir Turkce mesajli bir RuntimeException'a cevirip yukari firlatiyoruz.
 * Bu, TokenDepo olusturulamadiginda (pratikte cok nadir - sadece cihazin
 * kriptografi alt yapisi bozuksa olur) uygulamanin belirsiz bir NullPointerException
 * yerine acik bir tanı mesajiyla ve tek bir yerde hata vermesini saglar.
 */
public class TokenDepo {

    private static final String TAG = "TokenDepo";
    private static final String DOSYA_ADI = "caretta_guvenli_tercihler";

    private static final String ANAHTAR_TOKEN = "token";
    private static final String ANAHTAR_EMAIL = "email";
    private static final String ANAHTAR_ROL = "rol";
    private static final String ANAHTAR_OTEL_ID = "otel_id";
    private static final String ANAHTAR_OTEL_ADI = "otel_adi";

    private final SharedPreferences guvenliTercihler;

    public TokenDepo(Context context) {
        // applicationContext kullaniyoruz ki Activity/Fragment context'i uzun sure
        // tutulup memory leak'e yol acmasin.
        Context appContext = context.getApplicationContext();
        try {
            MasterKey masterKey = new MasterKey.Builder(appContext)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();

            this.guvenliTercihler = EncryptedSharedPreferences.create(
                    appContext,
                    DOSYA_ADI,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
        } catch (GeneralSecurityException | IOException hata) {
            Log.e(TAG, "Sifreli token deposu olusturulamadi. Cihazin kriptografi alt yapisinda sorun olabilir.", hata);
            throw new RuntimeException("Sifreli token deposu baslatilamadi: " + hata.getMessage(), hata);
        }
    }

    /** Giris/kayit basarili oldugunda donen token ve kullanici bilgilerini kaydeder. */
    public void kaydet(String token, String email, String rol, Long otelId) {
        SharedPreferences.Editor editor = guvenliTercihler.edit();
        editor.putString(ANAHTAR_TOKEN, token);
        editor.putString(ANAHTAR_EMAIL, email);
        editor.putString(ANAHTAR_ROL, rol);
        if (otelId != null) {
            editor.putLong(ANAHTAR_OTEL_ID, otelId);
        } else {
            editor.remove(ANAHTAR_OTEL_ID);
        }
        editor.apply();
    }

    public String getToken() {
        return guvenliTercihler.getString(ANAHTAR_TOKEN, null);
    }

    public String getEmail() {
        return guvenliTercihler.getString(ANAHTAR_EMAIL, null);
    }

    public String getRol() {
        return guvenliTercihler.getString(ANAHTAR_ROL, null);
    }

    /** Kullanicinin bagli oldugu otelin id'si. Otel calisani degilse veya kayitli degilse null doner. */
    public Long getOtelId() {
        if (!guvenliTercihler.contains(ANAHTAR_OTEL_ID)) {
            return null;
        }
        return guvenliTercihler.getLong(ANAHTAR_OTEL_ID, -1L);
    }

    /**
     * Otel calisaninin bagli oldugu otelin ADI - kaydet(...) girisi/kaydi SIRASINDA degil,
     * MainActivity panel ozetini ("otelAdi" alani) her cektiginde AYRICA guncellenir
     * (bkz. MainActivity.paniDoldur). Boylece "Hesap" alt sayfasi gibi baska bir ekrandan
     * acilan yerlerde EK bir ag istegi atmadan, en son bilinen otel adi yerelden gosterilebilir.
     */
    public void guncelleOtelAdi(String otelAdi) {
        guvenliTercihler.edit().putString(ANAHTAR_OTEL_ADI, otelAdi).apply();
    }

    /** En son bilinen otel adi - hic panel ozeti cekilmediyse (nadir) null doner. */
    public String getOtelAdi() {
        return guvenliTercihler.getString(ANAHTAR_OTEL_ADI, null);
    }

    /** Gecerli bir token varsa true doner - ekran acilista buna gore login/ana ekrana yonlendirebilir. */
    public boolean girisYapilmisMi() {
        String token = getToken();
        return token != null && !token.isEmpty();
    }

    /** Cikis yaparken tum saklanan bilgileri temizler. */
    public void temizle() {
        guvenliTercihler.edit().clear().apply();
    }
}
