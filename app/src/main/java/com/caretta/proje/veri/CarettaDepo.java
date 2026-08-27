package com.caretta.proje.veri;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.caretta.proje.veri.model.ApiHata;
import com.caretta.proje.veri.model.AuthCevap;
import com.caretta.proje.veri.model.Calisan;
import com.caretta.proje.veri.model.CalisanDurumIstek;
import com.caretta.proje.veri.model.GirisIstek;
import com.caretta.proje.veri.model.KapanisKanitiCevap;
import com.caretta.proje.veri.model.KapsamAlani;
import com.caretta.proje.veri.model.KayitIstek;
import com.caretta.proje.veri.model.KoltukSatinAlmaCevap;
import com.caretta.proje.veri.model.KoltukSatinAlmaIstek;
import com.caretta.proje.veri.model.Otel;
import com.caretta.proje.veri.model.OtelIstek;
import com.caretta.proje.veri.model.OtelOlusturmaCevap;
import com.caretta.proje.veri.model.PanelOzeti;
import com.caretta.proje.veri.model.PuanDetay;
import com.caretta.proje.veri.model.UyelikDurumu;
import com.caretta.proje.veri.model.UyumOraniCevap;
import com.caretta.proje.veri.model.YuvaKaydi;
import com.caretta.proje.veri.model.YuvaKaydiIstek;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Ekranlarin (Activity) dogrudan Retrofit ile ugrasmamasi icin bir katman.
 * Her metot, ilgili API cagrisini enqueue() ile ASENKRON yapar (ana thread'i
 * bloklamaz) ve sonucu basit bir Sonuc<T> callback'i ile geri doner.
 *
 * Retrofit Android'de enqueue() sonrasi onResponse/onFailure'i otomatik olarak
 * ana thread'e (main thread) geri postalar - yani Sonuc.basarili/hata metotlarinin
 * icinde dogrudan UI guncellemesi yapmak guvenlidir.
 */
public class CarettaDepo {

    private static final String TAG = "CarettaDepo";
    private static final String AG_HATASI_MESAJI = "Sunucuya baglanilamadi. Backend calisiyor mu?";
    private static final String FOTOGRAF_OKUMA_HATASI_MESAJI = "Fotograf okunamadi, lutfen baska bir gorsel deneyin.";
    private static final String RAPOR_YAZMA_HATASI_MESAJI = "Rapor indirildi ama diske kaydedilemedi, lutfen tekrar deneyin.";
    private static final String RAPOR_GECERSIZ_MESAJI = "Sunucudan gecerli bir PDF alinamadi, lutfen tekrar deneyin.";

    /**
     * Basit basari/hata callback'i. Ekranlar bunu implement ederek sonucu alir.
     * hata(), cagiran ekranin (TemelActivity) metin karsilastirmasi yerine dogrudan
     * HTTP durum koduna (ornegin 401) bakabilmesi icin httpKodu'nu da tasir.
     * Sunucuya hic ulasilamayan bir ag hatasinda (onFailure) httpKodu 0 gonderilir.
     */
    public interface Sonuc<T> {
        void basarili(T veri);
        void hata(int httpKodu, String mesaj);
    }

    private static CarettaDepo instance;

    private final Context appContext;
    private final CarettaApi api;
    private final TokenDepo tokenDepo;
    private final Gson gson = new Gson();

    // Kapanis kaniti fotografini diskten okumak (Uri -> byte[]) ana thread'i
    // bloklamamasi icin bu tek is parcacikli havuzda yapilir. CarettaDepo singleton
    // oldugu icin bu havuz da uygulama boyunca TEK ornek olur - her ekran kendi
    // ExecutorService'ini yaratip sizdirmaz.
    private final ExecutorService dosyaOkumaHavuzu = Executors.newSingleThreadExecutor();
    private final Handler anaThreadHandler = new Handler(Looper.getMainLooper());

    private CarettaDepo(Context context) {
        this.appContext = context.getApplicationContext();
        this.api = ApiIstemci.getApi(appContext);
        this.tokenDepo = new TokenDepo(appContext);
    }

    /**
     * CarettaDepo'yu tek bir ornek (singleton) olarak dondurur. Her ekran kendi
     * CarettaDepo'sunu "new" ile yaratirsa, her seferinde yeni bir ExecutorService
     * (dosyaOkumaHavuzu) olusur ve hicbiri kapatilmadigi icin thread sizintisina
     * yol acar. getInstance(context) ile tum uygulama ayni CarettaDepo'yu, dolayisiyla
     * ayni tek thread havuzunu paylasir.
     */
    public static synchronized CarettaDepo getInstance(Context context) {
        if (instance == null) {
            instance = new CarettaDepo(context.getApplicationContext());
        }
        return instance;
    }

    // ---------------------------------------------------------------------
    // Auth
    // ---------------------------------------------------------------------

    public void kayitOl(KayitIstek istek, Sonuc<AuthCevap> sonuc) {
        api.kayitOl(istek).enqueue(new Callback<AuthCevap>() {
            @Override
            public void onResponse(Call<AuthCevap> call, Response<AuthCevap> response) {
                if (response.isSuccessful() && response.body() != null) {
                    tokenKaydetVeBildir(response.body(), sonuc);
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<AuthCevap> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    public void girisYap(GirisIstek istek, Sonuc<AuthCevap> sonuc) {
        api.girisYap(istek).enqueue(new Callback<AuthCevap>() {
            @Override
            public void onResponse(Call<AuthCevap> call, Response<AuthCevap> response) {
                if (response.isSuccessful() && response.body() != null) {
                    tokenKaydetVeBildir(response.body(), sonuc);
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<AuthCevap> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    /** Giris/kayit basarili oldugunda token'i otomatik EncryptedSharedPreferences'e kaydeder. */
    private void tokenKaydetVeBildir(AuthCevap cevap, Sonuc<AuthCevap> sonuc) {
        tokenDepo.kaydet(cevap.getToken(), cevap.getEmail(), cevap.getRole(), cevap.getOtelId());
        sonuc.basarili(cevap);
    }

    // ---------------------------------------------------------------------
    // Oteller
    // ---------------------------------------------------------------------

    public void otelleriGetir(Sonuc<List<Otel>> sonuc) {
        api.otelleriGetir().enqueue(new Callback<List<Otel>>() {
            @Override
            public void onResponse(Call<List<Otel>> call, Response<List<Otel>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sonuc.basarili(response.body());
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<List<Otel>> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    // ---------------------------------------------------------------------
    // Kapsam alani ("Etkimiz / Kapsam Alanimiz") - herkese acik, token gerekmez
    // ---------------------------------------------------------------------

    /**
     * GET /api/kapsam-alani - herkese acik (token gerekmez), giris ekraninda
     * (GirisActivity) giris yapilmadan once de yuklenir. panelOzetiGetir ile
     * BIREBIR AYNI desen.
     */
    public void kapsamAlaniGetir(Sonuc<KapsamAlani> sonuc) {
        api.kapsamAlaniGetir().enqueue(new Callback<KapsamAlani>() {
            @Override
            public void onResponse(Call<KapsamAlani> call, Response<KapsamAlani> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sonuc.basarili(response.body());
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<KapsamAlani> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    public void otelEkle(OtelIstek istek, Sonuc<OtelOlusturmaCevap> sonuc) {
        api.otelEkle(istek).enqueue(new Callback<OtelOlusturmaCevap>() {
            @Override
            public void onResponse(Call<OtelOlusturmaCevap> call, Response<OtelOlusturmaCevap> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sonuc.basarili(response.body());
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<OtelOlusturmaCevap> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    // ---------------------------------------------------------------------
    // Yuva kayitlari
    // ---------------------------------------------------------------------

    /**
     * Backend artik yuva kaydini multipart/form-data olarak bekliyor (opsiyonel fotograf
     * destegi eklendi) - JSON @Body ile CALISMAZ (415 doner). fotografUri null olabilir
     * (fotografsiz kayit, eskisi gibi calismaya devam eder). Fotograf varsa diskten
     * okuma islemi ana thread'i bloklamamasi icin dosyaOkumaHavuzu uzerinde yapilir.
     */
    public void yuvaKaydiEkle(YuvaKaydiIstek istek, Uri fotografUri, Sonuc<YuvaKaydi> sonuc) {
        dosyaOkumaHavuzu.execute(() -> {
            try {
                RequestBody latitude = metinPartOlustur(String.valueOf(istek.getLatitude()));
                RequestBody longitude = metinPartOlustur(String.valueOf(istek.getLongitude()));
                RequestBody tarih = metinPartOlustur(istek.getTarih());
                RequestBody durum = metinPartOlustur(istek.getDurum());
                RequestBody notlar = istek.getNotlar() != null ? metinPartOlustur(istek.getNotlar()) : null;
                RequestBody haritadanSecildiMi = metinPartOlustur(
                        String.valueOf(Boolean.TRUE.equals(istek.getHaritadanSecildiMi())));
                MultipartBody.Part fotografParcasi = fotografUri != null
                        ? fotografPartOlustur(appContext, fotografUri)
                        : null;

                api.yuvaKaydiEkle(latitude, longitude, tarih, durum, notlar, haritadanSecildiMi, fotografParcasi)
                        .enqueue(new Callback<YuvaKaydi>() {
                            @Override
                            public void onResponse(Call<YuvaKaydi> call, Response<YuvaKaydi> response) {
                                if (response.isSuccessful() && response.body() != null) {
                                    sonuc.basarili(response.body());
                                } else {
                                    sonuc.hata(response.code(), hataMesajiCikar(response));
                                }
                            }

                            @Override
                            public void onFailure(Call<YuvaKaydi> call, Throwable t) {
                                sonuc.hata(0, AG_HATASI_MESAJI);
                            }
                        });
            } catch (IOException hata) {
                // Kapanis kaniti yuklemesindeki AYNI mantik: ham hata mesaji GOSTERILMEZ,
                // sadece loglanir - kullaniciya sabit ve anlasilir bir mesaj gosterilir.
                Log.w(TAG, "Yuva kaydi fotografi okunamadi", hata);
                anaThreadHandler.post(() -> sonuc.hata(0, FOTOGRAF_OKUMA_HATASI_MESAJI));
            }
        });
    }

    private static RequestBody metinPartOlustur(String deger) {
        return RequestBody.create(deger, MediaType.parse("text/plain"));
    }

    public void yuvaKayitlariniGetir(Sonuc<List<YuvaKaydi>> sonuc) {
        api.yuvaKayitlariniGetir().enqueue(new Callback<List<YuvaKaydi>>() {
            @Override
            public void onResponse(Call<List<YuvaKaydi>> call, Response<List<YuvaKaydi>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sonuc.basarili(response.body());
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<List<YuvaKaydi>> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    // ---------------------------------------------------------------------
    // Panel ozeti
    // ---------------------------------------------------------------------

    /** MainActivity ana paneli icin tek cagrida tum ozet veriyi ceker. */
    public void panelOzetiGetir(Sonuc<PanelOzeti> sonuc) {
        api.panelOzetiGetir().enqueue(new Callback<PanelOzeti>() {
            @Override
            public void onResponse(Call<PanelOzeti> call, Response<PanelOzeti> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sonuc.basarili(response.body());
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<PanelOzeti> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    // ---------------------------------------------------------------------
    // Puan detayi
    // ---------------------------------------------------------------------

    /** "Puan ve Rozet" kartina tiklaninca acilan detay alt sayfasi icin puan/rozet detayini ceker. */
    public void puanDetayGetir(Sonuc<PuanDetay> sonuc) {
        api.puanDetayGetir().enqueue(new Callback<PuanDetay>() {
            @Override
            public void onResponse(Call<PuanDetay> call, Response<PuanDetay> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sonuc.basarili(response.body());
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<PuanDetay> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    // ---------------------------------------------------------------------
    // Kapanis kaniti / uyum orani
    // ---------------------------------------------------------------------

    /**
     * Verilen fotograf Uri'sini (ornegin kameradan/galeriden secilen fotograf) once
     * arka plan is parcacigda okuyup MultipartBody.Part'a cevirir, sonra backend'e yukler.
     * Dosya okuma diskten oldugu icin ana thread'de degil, dosyaOkumaHavuzu uzerinde yapilir.
     */
    public void kapanisKanitiYukle(Uri fotografUri, Sonuc<KapanisKanitiCevap> sonuc) {
        dosyaOkumaHavuzu.execute(() -> {
            try {
                MultipartBody.Part fotografParcasi = fotografPartOlustur(appContext, fotografUri);
                api.kapanisKanitiYukle(fotografParcasi).enqueue(new Callback<KapanisKanitiCevap>() {
                    @Override
                    public void onResponse(Call<KapanisKanitiCevap> call, Response<KapanisKanitiCevap> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            sonuc.basarili(response.body());
                        } else {
                            sonuc.hata(response.code(), hataMesajiCikar(response));
                        }
                    }

                    @Override
                    public void onFailure(Call<KapanisKanitiCevap> call, Throwable t) {
                        sonuc.hata(0, AG_HATASI_MESAJI);
                    }
                });
            } catch (IOException hata) {
                // Ham sistem hata mesaji (hata.getMessage()) kullaniciya GOSTERILMEZ -
                // dosya yolu gibi teknik detaylar sizdirabilir. Sadece Log.w ile
                // loglanir, kullaniciya sabit ve anlasilir bir mesaj gosterilir.
                // Dosya okuma arka plan thread'inde oldugu icin, hata callback'ini
                // Retrofit ile tutarli olsun diye elle ana thread'e postaliyoruz.
                Log.w(TAG, "Kapanis kaniti fotografi okunamadi", hata);
                anaThreadHandler.post(() -> sonuc.hata(0, FOTOGRAF_OKUMA_HATASI_MESAJI));
            }
        });
    }

    public void uyumOraniGetir(long otelId, Sonuc<UyumOraniCevap> sonuc) {
        api.uyumOraniGetir(otelId).enqueue(new Callback<UyumOraniCevap>() {
            @Override
            public void onResponse(Call<UyumOraniCevap> call, Response<UyumOraniCevap> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sonuc.basarili(response.body());
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<UyumOraniCevap> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    /**
     * Otelin uyum raporu PDF'ini indirir ve uygulamanin ozel cache dizinindeki
     * "raporlar/" klasorune yazar. @Streaming sayesinde govde tek seferde belleğe
     * alinmadan (InputStream olarak) gelir; biz de onu parca parca diske yaziyoruz -
     * diske yazma islemi ana thread'i bloklamasin diye dosyaOkumaHavuzu'nda yapilir.
     * Sunucudan gelen ilk baytlar "%PDF" degilse (ornegin beklenmedik bir HTML/JSON
     * govde) dosya diske hic yazilmadan anlasilir bir hata ile sonuclanir.
     */
    public void uyumRaporuIndir(long otelId, Sonuc<File> sonuc) {
        api.uyumRaporuIndir(otelId).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (response.isSuccessful() && response.body() != null) {
                    ResponseBody govde = response.body();
                    dosyaOkumaHavuzu.execute(() -> {
                        try {
                            File dosya = pdfDiskeYaz(appContext, govde, "uyum-raporu-");
                            anaThreadHandler.post(() -> sonuc.basarili(dosya));
                        } catch (GecersizPdfException hata) {
                            Log.w(TAG, "Sunucudan gecerli bir PDF alinamadi", hata);
                            anaThreadHandler.post(() -> sonuc.hata(0, RAPOR_GECERSIZ_MESAJI));
                        } catch (IOException hata) {
                            Log.w(TAG, "Uyum raporu diske yazilamadi", hata);
                            anaThreadHandler.post(() -> sonuc.hata(0, RAPOR_YAZMA_HATASI_MESAJI));
                        }
                    });
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    /**
     * Katki sertifikasi PDF'ini indirir - uyumRaporuIndir ile BIREBIR AYNI desen
     * (Streaming govde, magic-byte "%PDF" kontrolu, ayni cache dizini "raporlar/"),
     * sadece dosya adi onekiyle ("katki-sertifikasi-") ayirt edilir.
     */
    public void katkiSertifikasiIndir(Sonuc<File> sonuc) {
        api.katkiSertifikasiIndir().enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (response.isSuccessful() && response.body() != null) {
                    ResponseBody govde = response.body();
                    dosyaOkumaHavuzu.execute(() -> {
                        try {
                            File dosya = pdfDiskeYaz(appContext, govde, "katki-sertifikasi-");
                            anaThreadHandler.post(() -> sonuc.basarili(dosya));
                        } catch (GecersizPdfException hata) {
                            Log.w(TAG, "Sunucudan gecerli bir PDF alinamadi", hata);
                            anaThreadHandler.post(() -> sonuc.hata(0, RAPOR_GECERSIZ_MESAJI));
                        } catch (IOException hata) {
                            Log.w(TAG, "Katki sertifikasi diske yazilamadi", hata);
                            anaThreadHandler.post(() -> sonuc.hata(0, RAPOR_YAZMA_HATASI_MESAJI));
                        }
                    });
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    /**
     * Govdenin ilk baytlari PDF imzasiyla ("%PDF") baslamiyorsa firlatilir -
     * boylece beklenmedik bir HTML/JSON govde yanlislikla ".pdf" olarak diske yazilmaz.
     */
    private static final class GecersizPdfException extends IOException {
        GecersizPdfException(String mesaj) {
            super(mesaj);
        }
    }

    /**
     * ResponseBody'nin akisini uygulamanin cache dizinindeki "raporlar/" klasorune,
     * sunucudan/kullanicidan gelen degil KENDI uretimimiz olan bir dosya adiyla yazar
     * (kamera akisinda kapanis kaniti icin uyguladigimiz kuralin aynisi - Content-Disposition
     * PARSE EDILMEZ). Ilk 4 bayt "%PDF" degilse dosya hic diske yazilmadan hata firlatilir.
     * dosyaAdiOneki, uyum raporu ve katki sertifikasi gibi birden fazla PDF turunu AYNI
     * klasorde birbirine karismadan tutabilmek icin cagiran metot tarafindan verilir.
     */
    private File pdfDiskeYaz(Context context, ResponseBody govde, String dosyaAdiOneki) throws IOException {
        File dizin = new File(context.getCacheDir(), "raporlar");
        if (!dizin.exists() && !dizin.mkdirs()) {
            throw new IOException("Rapor klasoru olusturulamadi.");
        }

        File dosya = new File(dizin, dosyaAdiOneki + System.currentTimeMillis() + ".pdf");

        try (InputStream girisAkisi = govde.byteStream()) {
            byte[] ilkBaytlar = new byte[4];
            int okunanIlk = girisAkisi.read(ilkBaytlar);
            boolean pdfImzasiVar = okunanIlk == 4
                    && ilkBaytlar[0] == '%' && ilkBaytlar[1] == 'P'
                    && ilkBaytlar[2] == 'D' && ilkBaytlar[3] == 'F';
            if (!pdfImzasiVar) {
                throw new GecersizPdfException("Sunucudan PDF disinda bir govde geldi.");
            }

            try (OutputStream cikisAkisi = new FileOutputStream(dosya)) {
                cikisAkisi.write(ilkBaytlar, 0, okunanIlk);
                byte[] parca = new byte[8192];
                int okunanBayt;
                while ((okunanBayt = girisAkisi.read(parca)) != -1) {
                    cikisAkisi.write(parca, 0, okunanBayt);
                }
            }
        } catch (IOException hata) {
            // Yazma sirasinda hata olduysa (ornegin baglanti kesildi) yarim kalan
            // dosya cache'te birikmesin diye silinir.
            dosya.delete();
            throw hata;
        } finally {
            govde.close();
        }

        return dosya;
    }

    /**
     * Content resolver uzerinden Uri'nin isaret ettigi fotografi okuyup, backend'in
     * bekledigi "fotograf" adli multipart form-data parcasina cevirir.
     * Backend sadece image/jpeg veya image/png kabul ediyor; tip belirlenemezse
     * ya da desteklenmeyen bir tipse guvenli varsayilan olarak image/jpeg kullanilir.
     */
    private static MultipartBody.Part fotografPartOlustur(Context context, Uri fotografUri) throws IOException {
        ContentResolver contentResolver = context.getContentResolver();
        String mimeTipi = contentResolver.getType(fotografUri);
        boolean desteklenenTip = "image/jpeg".equals(mimeTipi) || "image/png".equals(mimeTipi);
        if (!desteklenenTip) {
            mimeTipi = "image/jpeg";
        }
        String dosyaUzantisi = "image/png".equals(mimeTipi) ? "png" : "jpg";
        String dosyaAdi = "kapanis_kaniti." + dosyaUzantisi;

        InputStream girisAkisi = contentResolver.openInputStream(fotografUri);
        if (girisAkisi == null) {
            throw new IOException("Fotograf dosyasi acilamadi (gecersiz Uri).");
        }

        ByteArrayOutputStream tampon = new ByteArrayOutputStream();
        try {
            byte[] parca = new byte[8192];
            int okunanBayt;
            while ((okunanBayt = girisAkisi.read(parca)) != -1) {
                tampon.write(parca, 0, okunanBayt);
            }
        } finally {
            girisAkisi.close();
        }

        RequestBody istekGovdesi = RequestBody.create(tampon.toByteArray(), MediaType.parse(mimeTipi));
        return MultipartBody.Part.createFormData("fotograf", dosyaAdi, istekGovdesi);
    }

    // ---------------------------------------------------------------------
    // Otel Yoneticisi Paneli - uyelik/koltuk durumu, calisan listeleme/durum,
    // koltuk satin alma.
    // ---------------------------------------------------------------------

    public void uyelikDurumuGetir(long otelId, Sonuc<UyelikDurumu> sonuc) {
        api.uyelikDurumuGetir(otelId).enqueue(new Callback<UyelikDurumu>() {
            @Override
            public void onResponse(Call<UyelikDurumu> call, Response<UyelikDurumu> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sonuc.basarili(response.body());
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<UyelikDurumu> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    public void calisanlariGetir(long otelId, Sonuc<List<Calisan>> sonuc) {
        api.calisanlariGetir(otelId).enqueue(new Callback<List<Calisan>>() {
            @Override
            public void onResponse(Call<List<Calisan>> call, Response<List<Calisan>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sonuc.basarili(response.body());
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<List<Calisan>> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    /** Basarili oldugunda Sonuc.basarili(null) cagirilir - backend govde donmuyor (204/200 bos). */
    public void calisanDurumDegistir(long otelId, long calisanId, boolean aktif, Sonuc<Void> sonuc) {
        api.calisanDurumDegistir(otelId, calisanId, new CalisanDurumIstek(aktif)).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    sonuc.basarili(null);
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    public void koltukSatinAl(long otelId, int koltukSayisi, Sonuc<KoltukSatinAlmaCevap> sonuc) {
        api.koltukSatinAl(otelId, new KoltukSatinAlmaIstek(koltukSayisi)).enqueue(new Callback<KoltukSatinAlmaCevap>() {
            @Override
            public void onResponse(Call<KoltukSatinAlmaCevap> call, Response<KoltukSatinAlmaCevap> response) {
                if (response.isSuccessful() && response.body() != null) {
                    sonuc.basarili(response.body());
                } else {
                    sonuc.hata(response.code(), hataMesajiCikar(response));
                }
            }

            @Override
            public void onFailure(Call<KoltukSatinAlmaCevap> call, Throwable t) {
                sonuc.hata(0, AG_HATASI_MESAJI);
            }
        });
    }

    // ---------------------------------------------------------------------
    // Hata mesaji cikarma
    // ---------------------------------------------------------------------

    /**
     * Basarisiz bir cevaptan (!response.isSuccessful()) anlasilir bir Turkce hata
     * mesaji cikarir. Once backend'in ApiHata JSON govdesindeki "message" alanini
     * dener, bulamazsa/parse edemezse HTTP durum koduna gore genel bir mesaja duser.
     */
    private String hataMesajiCikar(Response<?> response) {
        if (response.errorBody() != null) {
            try {
                String json = response.errorBody().string();
                ApiHata apiHata = gson.fromJson(json, ApiHata.class);
                if (apiHata != null && apiHata.getMessage() != null && !apiHata.getMessage().isEmpty()) {
                    return apiHata.getMessage();
                }
            } catch (IOException | JsonSyntaxException ignored) {
                // JSON parse edilemedi - asagida HTTP koduna gore genel mesaja dusuyoruz.
            }
        }
        return httpKoduMesaji(response.code());
    }

    private String httpKoduMesaji(int kod) {
        switch (kod) {
            case 400:
                return "Gonderilen bilgiler gecersiz.";
            case 401:
                return "Oturum gecersiz, tekrar giris yapin.";
            case 403:
                return "Bu islem icin yetkiniz yok.";
            case 404:
                return "Istenen kayit bulunamadi.";
            case 409:
                return "Bu kayit zaten mevcut (cakisma).";
            case 500:
                return "Sunucuda bir hata olustu. Lutfen daha sonra tekrar deneyin.";
            default:
                return "Beklenmeyen bir hata olustu (kod: " + kod + ").";
        }
    }
}
