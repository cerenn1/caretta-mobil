package com.caretta.proje.ekran;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.caretta.proje.R;
import com.caretta.proje.veri.model.YuvaKaydi;

/** Yuva/gozlem kayitlarini bir RecyclerView icinde listelemek icin basit bir adapter. */
public class YuvaKaydiAdapter extends RecyclerView.Adapter<YuvaKaydiAdapter.YuvaKaydiViewHolder> {

    private final List<YuvaKaydi> kayitlar = new ArrayList<>();

    /** Listeyi tamamen yenisiyle degistirir ve RecyclerView'i gunceller. */
    public void listeyiGuncelle(List<YuvaKaydi> yeniKayitlar) {
        kayitlar.clear();
        if (yeniKayitlar != null) {
            kayitlar.addAll(yeniKayitlar);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public YuvaKaydiViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_yuva_kaydi, parent, false);
        return new YuvaKaydiViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull YuvaKaydiViewHolder holder, int position) {
        holder.baglaVeGoster(kayitlar.get(position));
    }

    @Override
    public int getItemCount() {
        return kayitlar.size();
    }

    static class YuvaKaydiViewHolder extends RecyclerView.ViewHolder {

        private final Chip chipMevsim;
        private final TextView tvTarihDurum;
        private final TextView tvKonum;
        private final TextView tvNotlar;

        YuvaKaydiViewHolder(@NonNull View itemView) {
            super(itemView);
            chipMevsim = itemView.findViewById(R.id.chipMevsim);
            tvTarihDurum = itemView.findViewById(R.id.tvTarihDurum);
            tvKonum = itemView.findViewById(R.id.tvKonum);
            tvNotlar = itemView.findViewById(R.id.tvNotlar);
        }

        void baglaVeGoster(YuvaKaydi kayit) {
            Context context = itemView.getContext();

            mevsimGoster(context, kayit.getMevsim());

            String tarih = kayit.getTarih() != null ? kayit.getTarih() : "-";
            String durum = durumGoruntule(kayit.getDurum());
            tvTarihDurum.setText(context.getString(R.string.yuva_ogesi_tarih_durum, tarih, durum));

            String enlem = kayit.getLatitude() != null
                    ? String.format(Locale.US, "%.5f", kayit.getLatitude()) : "-";
            String boylam = kayit.getLongitude() != null
                    ? String.format(Locale.US, "%.5f", kayit.getLongitude()) : "-";
            tvKonum.setText(context.getString(R.string.yuva_ogesi_konum, enlem, boylam));

            String notlar = kayit.getNotlar();
            if (notlar == null || notlar.trim().isEmpty()) {
                tvNotlar.setVisibility(View.GONE);
            } else {
                tvNotlar.setVisibility(View.VISIBLE);
                tvNotlar.setText(notlar);
            }
        }

        /**
         * Backend'in "mevsim" alanina (YUVALAMA_SEZONU / SEZON_DISI) gore etiketi gosterir.
         * Beklenmeyen bir deger (null, bos, eski/hatali cevap) gelirse etiket sadece
         * gizlenir (View.GONE) - uygulama asla cokmez.
         */
        private void mevsimGoster(Context context, String mevsimKodu) {
            if (mevsimKodu == null) {
                chipMevsim.setVisibility(View.GONE);
                return;
            }
            switch (mevsimKodu) {
                case "YUVALAMA_SEZONU":
                    chipMevsim.setVisibility(View.VISIBLE);
                    chipMevsim.setText(R.string.yuva_ogesi_mevsim_sezonda);
                    chipMevsim.setChipBackgroundColor(ColorStateList.valueOf(
                            ContextCompat.getColor(context, R.color.mevsim_sezonda_arkaplan)));
                    chipMevsim.setTextColor(ContextCompat.getColor(context, R.color.mevsim_sezonda_yazi));
                    break;
                case "SEZON_DISI":
                    chipMevsim.setVisibility(View.VISIBLE);
                    chipMevsim.setText(R.string.yuva_ogesi_mevsim_sezon_disi);
                    chipMevsim.setChipBackgroundColor(ColorStateList.valueOf(
                            ContextCompat.getColor(context, R.color.kumsal_bej_acik)));
                    chipMevsim.setTextColor(ContextCompat.getColor(context, R.color.yazi_lacivert));
                    break;
                default:
                    // Bilinmeyen/beklenmedik deger - guvenli taraf: etiketi gosterme.
                    chipMevsim.setVisibility(View.GONE);
                    break;
            }
        }

        /** Backend'in kod degerlerini (AKTIF, CIKIS_YAPTI, RISK_ALTINDA) okunabilir metne cevirir. */
        private String durumGoruntule(String durumKodu) {
            if (durumKodu == null) {
                return "-";
            }
            switch (durumKodu) {
                case "AKTIF":
                    return "Aktif";
                case "CIKIS_YAPTI":
                    return "Cikis Yapti";
                case "RISK_ALTINDA":
                    return "Risk Altinda";
                default:
                    return durumKodu;
            }
        }
    }
}
