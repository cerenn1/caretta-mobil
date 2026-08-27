package com.caretta.proje.veri;

import java.util.List;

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

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Streaming;

/**
 * Backend'deki REST endpoint'lerinin Retrofit tanimlari. Retrofit bu arayuzden
 * otomatik olarak gercek HTTP isteklerini uretir - biz sadece imzayi yaziyoruz.
 */
public interface CarettaApi {

    @POST("api/auth/register")
    Call<AuthCevap> kayitOl(@Body KayitIstek istek);

    @POST("api/auth/login")
    Call<AuthCevap> girisYap(@Body GirisIstek istek);

    @GET("api/oteller")
    Call<List<Otel>> otelleriGetir();

    // Herkese acik (token GEREKMEZ) - landing/giris ekraninda "Etkimiz / Kapsam
    // Alanimiz" bolumu icin. tokenEkleyici interceptor'i token yoksa header
    // eklemedigi icin bu cagri giris yapilmamis haldeyken de normal calisir.
    @GET("api/kapsam-alani")
    Call<KapsamAlani> kapsamAlaniGetir();

    @POST("api/oteller")
    Call<OtelOlusturmaCevap> otelEkle(@Body OtelIstek istek);

    // Multipart: backend artik opsiyonel fotograf destegi icin form-data bekliyor
    // (JSON DEGIL). notlar ve fotograf null olabilir - Retrofit null @Part'lari
    // istekten atlar, backend'de bu alanlar zaten opsiyonel.
    @Multipart
    @POST("api/yuva-kayitlari")
    Call<YuvaKaydi> yuvaKaydiEkle(
            @Part("latitude") RequestBody latitude,
            @Part("longitude") RequestBody longitude,
            @Part("tarih") RequestBody tarih,
            @Part("durum") RequestBody durum,
            @Part("notlar") RequestBody notlar,
            @Part("haritadanSecildiMi") RequestBody haritadanSecildiMi,
            @Part MultipartBody.Part fotograf);

    @GET("api/yuva-kayitlari")
    Call<List<YuvaKaydi>> yuvaKayitlariniGetir();

    // MainActivity ana panelinin tek cagrida ihtiyac duydugu tum ozet veri - parametre
    // gerekmez, token'daki kullaniciya gore backend'de hesaplanir.
    @GET("api/panel-ozeti")
    Call<PanelOzeti> panelOzetiGetir();

    // "Puan ve Rozet" kartina tiklaninca acilan detay alt sayfasi icin - parametre
    // gerekmez, token'daki kullaniciya gore backend'de hesaplanir.
    @GET("api/puan-detay")
    Call<PuanDetay> puanDetayGetir();

    // Multipart: fotograf dosyasi form-data olarak gonderilir.
    // Backend @RequestParam("fotograf") bekliyor, bu yuzden parca adi "fotograf" olmali.
    @Multipart
    @POST("api/kapanis-kaniti")
    Call<KapanisKanitiCevap> kapanisKanitiYukle(@Part MultipartBody.Part fotograf);

    @GET("api/otel/{id}/uyum-orani")
    Call<UyumOraniCevap> uyumOraniGetir(@Path("id") long otelId);

    // @Streaming ZORUNLU: bu olmadan Retrofit tum PDF govdesini once belleğe
    // (byte[]) alir, sonra diske yazar - buyuk raporlarda gereksiz bellek
    // tuketir. @Streaming ile govde dogrudan bir akis (InputStream) olarak
    // gelir, biz de onu parca parca diske yaziyoruz.
    @Streaming
    @GET("api/otel/{id}/uyum-raporu")
    Call<ResponseBody> uyumRaporuIndir(@Path("id") long otelId);

    // Katki Sertifikasi (PDF) - rol/rozet seviyesi farketmeksizin, kimligi
    // dogrulanmis HERKESIN kendi sertifikasini indirebildigi uc nokta. @Streaming
    // ZORUNLU - yukaridaki uyumRaporuIndir ile AYNI nedenle (bkz. yorum orada).
    @Streaming
    @GET("api/katki-sertifikasi")
    Call<ResponseBody> katkiSertifikasiIndir();

    // ---------------------------------------------------------------------
    // Otel Yoneticisi Paneli - uyelik/koltuk durumu, calisan listeleme/durum,
    // koltuk satin alma. Yatay yetki kontrolu (otelId token'daki ile ayni
    // olmali) BACKEND tarafinda zorlaniyor, istemci sadece kendi tokenDepo'sundaki
    // otelId'yi gonderir.
    // ---------------------------------------------------------------------

    @GET("api/otel/{id}/uyelik-durumu")
    Call<UyelikDurumu> uyelikDurumuGetir(@Path("id") long otelId);

    @GET("api/otel/{id}/calisanlar")
    Call<List<Calisan>> calisanlariGetir(@Path("id") long otelId);

    @PATCH("api/otel/{id}/calisanlar/{calisanId}/durum")
    Call<Void> calisanDurumDegistir(@Path("id") long otelId, @Path("calisanId") long calisanId,
                                     @Body CalisanDurumIstek istek);

    @POST("api/otel/{id}/koltuk-satin-alma")
    Call<KoltukSatinAlmaCevap> koltukSatinAl(@Path("id") long otelId, @Body KoltukSatinAlmaIstek istek);
}
