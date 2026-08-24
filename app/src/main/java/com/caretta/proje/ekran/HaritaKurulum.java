package com.caretta.proje.ekran;

import android.content.Context;

import org.osmdroid.config.Configuration;

import java.io.File;

import com.caretta.proje.BuildConfig;

/**
 * HaritaActivity ve YuvaKayitActivity'nin (konum secici haritasi) ikisinin de ihtiyac
 * duydugu ortak OSMDroid yapilandirmasini TEK yerde toplar - iki ekranda ayni kodun
 * birebir kopyalanmasini onler.
 *
 * ONEMLI: baslat(...) HER ZAMAN Activity.onCreate() icinde, setContentView(...)
 * CAGRILMADAN ONCE cagrilmalidir. Aksi halde OpenStreetMap tile sunuculari
 * User-Agent'siz istekleri HTTP 403 ile reddeder ve harita bombos/gri kalir.
 */
final class HaritaKurulum {

    private HaritaKurulum() {
        // Sadece statik yardimci metot icin - ornek olusturulmaz.
    }

    static void baslat(Context context) {
        Configuration.getInstance().setUserAgentValue(BuildConfig.APPLICATION_ID);

        // Tile onbellegini uygulamanin kendi (uygulamaya ozel) dizininde tutuyoruz ki
        // depolama izni (WRITE_EXTERNAL_STORAGE) ISTEMEMIZE gerek kalmasin.
        // getExternalFilesDir(null) API 19+'ta izin gerektirmeyen, uygulamaya ozel bir
        // dizin dondurur; bazi cihazlarda null donebilecegi icin getCacheDir() ile
        // guvenli bir yedek saglanir.
        File onbellekTemelDizini = context.getExternalFilesDir(null);
        if (onbellekTemelDizini == null) {
            onbellekTemelDizini = context.getCacheDir();
        }
        Configuration.getInstance().setOsmdroidBasePath(onbellekTemelDizini);
        Configuration.getInstance().setOsmdroidTileCache(new File(onbellekTemelDizini, "osmdroid/tiles"));
    }
}
