package com.caretta.proje.veri;

import android.content.Context;

import com.caretta.proje.BuildConfig;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Retrofit istemcisini tek bir yerden (singleton) uretir. Her ekran yeni bir
 * Retrofit/OkHttp nesnesi olusturmak yerine getApi(context) ile ayni ornegi
 * paylasir - bu hem performansli hem de tutarlidir (ornegin baglanti havuzu tekrar kullanilir).
 */
public final class ApiIstemci {

    /**
     * Backend adresi.
     *
     * NEDEN 127.0.0.1, NEDEN 10.0.2.2 DEGIL:
     * Klasik yontem, emulatorden bilgisayarin localhost'una "10.0.2.2" ozel adresiyle
     * ulasmaktir. Ancak bu projede kullanilan Android 37.1 emulator imajinda uygulama
     * trafigi sanal Wi-Fi arayuzu (wlan0) uzerinden cikiyor ve 10.0.2.2 bu arayuzden
     * host makineye YONLENDIRILMIYOR - istekler 30 saniye sonra SocketTimeout ile
     * basarisiz oluyor. (Ilginc sekilde "adb shell" ayni adrese ulasabiliyor, cunku
     * farkli bir arayuz kullaniyor - bu yuzden sorun ilk bakista kod hatasi gibi gorunuyor.)
     *
     * Cozum: "adb reverse" ile emulatorun 8080 portunu bilgisayarin 8080 portuna
     * baglayip loopback (127.0.0.1) uzerinden konusmak. Loopback yonlendirme
     * tablolarina hic ugramadigi icin bu yontem her emulator imajinda calisir.
     *
     * KULLANMADAN ONCE HER EMULATOR ACILISINDA BIR KEZ CALISTIR:
     *     adb reverse tcp:8080 tcp:8080
     *
     * Emulatoru kapatip actiginda bu komutu TEKRAR calistirman gerekir.
     *
     * Eger ileride 10.0.2.2 calisan bir emulator/imaj kullanilirsa, asagidaki satiri
     * "http://10.0.2.2:8080/" ile degistirmek yeterli (network_security_config.xml
     * her iki adrese de izin veriyor). Gercek cihaz veya production icin ise
     * sunucunun gercek HTTPS adresi yazilmali.
     *
     * Sondaki "/" Retrofit icin ZORUNLU.
     *
     * ARTIK BUILD TIPINE GORE app/build.gradle.kts'TEN GELIYOR:
     * "debug" derlemesi hala yukaridaki 127.0.0.1:8080 adresini kullanir (davranis
     * DEGISMEDI). "release" derlemesi ise su an bilincli bir placeholder adres
     * ("https://DEGISTIR-gercek-sunucu-adresi/") kullanir - gercek sunucuya
     * gecmeden once app/build.gradle.kts icindeki release buildConfigField'i
     * MUTLAKA gercek HTTPS adresiyle DEGISTIRILMELI, yoksa release APK sessizce
     * calismayan bir adrese istek atar.
     */
    public static final String BASE_URL = BuildConfig.BASE_URL;

    private static CarettaApi api;

    private ApiIstemci() {
        // Ornek uretilmesin - sadece static erisim.
    }

    public static synchronized CarettaApi getApi(Context context) {
        if (api == null) {
            api = olustur(context.getApplicationContext());
        }
        return api;
    }

    private static CarettaApi olustur(Context appContext) {
        TokenDepo tokenDepo = new TokenDepo(appContext);

        // Her istege, token varsa "Authorization: Bearer <token>" header'i ekler.
        // Token yoksa (henuz giris yapilmamissa) header eklemez - ornegin
        // GET /api/oteller token olmadan da calisiyor.
        Interceptor tokenEkleyici = new Interceptor() {
            @Override
            public Response intercept(Chain chain) throws IOException {
                Request orijinalIstek = chain.request();
                String token = tokenDepo.getToken();

                if (token == null || token.isEmpty()) {
                    return chain.proceed(orijinalIstek);
                }

                Request tokenliIstek = orijinalIstek.newBuilder()
                        .header("Authorization", "Bearer " + token)
                        .build();
                return chain.proceed(tokenliIstek);
            }
        };

        // GUVENLIK: Seviye kasitli olarak BASIC. BODY seviyesi istek/cevap govdesini
        // (sifreler, JWT token'i dahil) oldugu gibi Logcat'e yazar - bu bir bilgi
        // sizintisi olur. BASIC sadece metodu, URL'yi, durum kodunu ve sureyi loglar.
        HttpLoggingInterceptor loglayici = new HttpLoggingInterceptor();
        loglayici.setLevel(HttpLoggingInterceptor.Level.BASIC);

        OkHttpClient okHttpClient = new OkHttpClient.Builder()
                .addInterceptor(tokenEkleyici)
                .addInterceptor(loglayici)
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        return retrofit.create(CarettaApi.class);
    }
}
