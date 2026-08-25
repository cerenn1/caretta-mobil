package com.caretta.proje.veri;

import java.util.List;

import com.caretta.proje.veri.model.AuthCevap;
import com.caretta.proje.veri.model.GirisIstek;
import com.caretta.proje.veri.model.KapanisKanitiCevap;
import com.caretta.proje.veri.model.KapsamAlani;
import com.caretta.proje.veri.model.KayitIstek;
import com.caretta.proje.veri.model.Otel;
import com.caretta.proje.veri.model.OtelIstek;
import com.caretta.proje.veri.model.OtelOlusturmaCevap;
import com.caretta.proje.veri.model.PanelOzeti;
import com.caretta.proje.veri.model.PuanDetay;
import com.caretta.proje.veri.model.UyumOraniCevap;
import com.caretta.proje.veri.model.YuvaKaydi;
import com.caretta.proje.veri.model.YuvaKaydiIstek;

import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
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

    @POST("api/yuva-kayitlari")
    Call<YuvaKaydi> yuvaKaydiEkle(@Body YuvaKaydiIstek istek);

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
}
