package it.lollo.gpsdoctor;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Storico delle prove, salvato nel telefono (ultime 100). by Lollo ®2026 */
final class Storico {
    private static final String FILE = "storico", CHIAVE = "prove";
    private static final int MASSIMO = 100;

    private Storico() { }

    static JSONArray leggi(Context c) {
        try {
            return new JSONArray(c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(CHIAVE, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static void aggiungi(Context c, String tipo, MonitorGnss m, String sintesi, int livello) {
        try {
            JSONObject o = new JSONObject();
            o.put("data", new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ITALY).format(new Date()));
            o.put("tipo", tipo);
            o.put("satelliti", m.visibili);
            o.put("usati", m.usati);
            o.put("segnale", Math.round(m.cn0Top4));
            o.put("ttff", m.ttffMs < 0 ? -1 : m.ttffMs / 1000);
            o.put("precisione", m.ultima != null && m.ultima.hasAccuracy() ? Math.round(m.ultima.getAccuracy()) : -1);
            if (m.ultima != null) {
                o.put("lat", m.ultima.getLatitude());
                o.put("lon", m.ultima.getLongitude());
                if (m.ultima.hasAltitude()) o.put("quota", Math.round(m.ultima.getAltitude()));
            }
            o.put("esito", sintesi);
            o.put("livello", livello);

            JSONArray vecchio = leggi(c), nuovo = new JSONArray();
            nuovo.put(o);                                      // il più recente in cima
            for (int i = 0; i < vecchio.length() && nuovo.length() < MASSIMO; i++) nuovo.put(vecchio.get(i));
            // commit(): scrittura sincrona; Android scrive su file di appoggio e poi rinomina (non si corrompe)
            c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(CHIAVE, nuovo.toString()).commit();
        } catch (Exception ignorato) { }
    }

    static void svuota(Context c) {
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().remove(CHIAVE).commit();
    }

    static String csv(Context c) {
        JSONArray a = leggi(c);
        StringBuilder sb = new StringBuilder("data;tipo;satelliti;usati;segnale_dBHz;primo_fix_s;precisione_m;lat;lon;quota_m;esito\n");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            sb.append(o.optString("data")).append(';').append(o.optString("tipo")).append(';')
              .append(o.optInt("satelliti")).append(';').append(o.optInt("usati")).append(';')
              .append(o.optInt("segnale")).append(';').append(o.optLong("ttff")).append(';')
              .append(o.optInt("precisione")).append(';')
              .append(o.has("lat") ? o.optDouble("lat") : "").append(';')
              .append(o.has("lon") ? o.optDouble("lon") : "").append(';')
              .append(o.has("quota") ? o.optInt("quota") : "").append(';')
              .append(o.optString("esito").replace(';', ',')).append('\n');
        }
        return sb.toString();
    }
}
