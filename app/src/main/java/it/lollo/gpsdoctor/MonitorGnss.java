package it.lollo.gpsdoctor;

import android.annotation.SuppressLint;
import android.location.GnssStatus;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Ascolta il chip GPS: satelliti (GnssStatus) e posizioni (provider "gps").
 * Tiene anche i valori migliori visti durante la prova. by Lollo ®2026
 */
final class MonitorGnss {

    /** Un satellite visto dal telefono. */
    static final class Satellite {
        int costellazione, svid;
        float cn0, elevazione, azimut;
        boolean usato;
    }

    private final LocationManager lm;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean attivo;

    // valori correnti
    final List<Satellite> satelliti = new ArrayList<>();
    int visibili, usati;
    float cn0Top4;               // media dei 4 segnali più forti (dB-Hz): misura usata anche da GPSTest
    Location ultima;

    // valori migliori della prova
    int maxVisibili, maxUsati;
    float maxCn0Top4;
    float migliorePrecisione = Float.MAX_VALUE;
    long avvioMs, ttffMs = -1;
    long scartoOrologioMs = Long.MIN_VALUE;  // ora GPS - ora del telefono
    boolean posizioneFinta;
    boolean fixPersoDuranteProva;
    final int[] perCostVisibili = new int[8];
    final int[] perCostUsati = new int[8];

    MonitorGnss(LocationManager lm) { this.lm = lm; }

    boolean attivo() { return attivo; }

    /** Secondi trascorsi dall'ultima posizione ricevuta; -1 se non ce n'è ancora nessuna. */
    long etaFixS() {
        if (ultima == null) return -1;
        long ns = SystemClock.elapsedRealtimeNanos() - ultima.getElapsedRealtimeNanos();
        return Math.max(0, ns / 1_000_000_000L);
    }

    long secondi() { return (SystemClock.elapsedRealtime() - avvioMs) / 1000; }

    private void azzera() {
        satelliti.clear();
        visibili = usati = maxVisibili = maxUsati = 0;
        cn0Top4 = maxCn0Top4 = 0;
        ultima = null;
        migliorePrecisione = Float.MAX_VALUE;
        ttffMs = -1;
        scartoOrologioMs = Long.MIN_VALUE;
        posizioneFinta = false;
        fixPersoDuranteProva = false;
        for (int i = 0; i < 8; i++) { perCostVisibili[i] = 0; perCostUsati[i] = 0; }
    }

    private final GnssStatus.Callback statoGnss = new GnssStatus.Callback() {
        @Override public void onFirstFix(int ttffMillis) {
            if (ttffMs < 0) ttffMs = ttffMillis;
        }

        @Override public void onSatelliteStatusChanged(GnssStatus s) {
            satelliti.clear();
            int[] vis = new int[8], us = new int[8];
            List<Float> segnali = new ArrayList<>();
            int u = 0;
            for (int i = 0; i < s.getSatelliteCount(); i++) {
                Satellite sat = new Satellite();
                sat.costellazione = s.getConstellationType(i);
                sat.svid = s.getSvid(i);
                sat.cn0 = s.getCn0DbHz(i);
                sat.elevazione = s.getElevationDegrees(i);
                sat.azimut = s.getAzimuthDegrees(i);
                sat.usato = s.usedInFix(i);
                if (sat.cn0 <= 0) continue;              // elencato ma non ricevuto: non conta
                satelliti.add(sat);
                segnali.add(sat.cn0);
                int k = (sat.costellazione >= 0 && sat.costellazione < 8) ? sat.costellazione : 0;
                vis[k]++;
                if (sat.usato) { u++; us[k]++; }
            }
            visibili = satelliti.size();
            usati = u;
            Collections.sort(segnali, Collections.reverseOrder());
            float somma = 0;
            int n = Math.min(4, segnali.size());
            for (int i = 0; i < n; i++) somma += segnali.get(i);
            cn0Top4 = n == 0 ? 0 : somma / n;

            if (visibili > maxVisibili) {
                maxVisibili = visibili;
                System.arraycopy(vis, 0, perCostVisibili, 0, 8);
                System.arraycopy(us, 0, perCostUsati, 0, 8);
            }
            maxUsati = Math.max(maxUsati, usati);
            maxCn0Top4 = Math.max(maxCn0Top4, cn0Top4);
        }
    };

    private final LocationListener ascoltaPosizione = new LocationListener() {
        @Override public void onLocationChanged(Location l) {
            ultima = l;
            if (ttffMs < 0) ttffMs = SystemClock.elapsedRealtime() - avvioMs;
            if (l.hasAccuracy()) migliorePrecisione = Math.min(migliorePrecisione, l.getAccuracy());
            if (scartoOrologioMs == Long.MIN_VALUE) scartoOrologioMs = l.getTime() - System.currentTimeMillis();
            if (Build.VERSION.SDK_INT >= 31 ? l.isMock() : l.isFromMockProvider()) posizioneFinta = true;
        }
        // Su Android 10 e precedenti questi tre metodi sono obbligatori: senza, l'app si chiude.
        @Override public void onStatusChanged(String provider, int status, Bundle extras) { }
        @Override public void onProviderEnabled(String provider) { }
        @Override public void onProviderDisabled(String provider) { }
    };

    @SuppressLint("MissingPermission")   // il permesso è controllato da MainActivity prima di avviare
    void avvia() {
        if (attivo) return;
        azzera();
        avvioMs = SystemClock.elapsedRealtime();
        if (Build.VERSION.SDK_INT >= 30) {
            lm.registerGnssStatusCallback(r -> handler.post(r), statoGnss);
        } else {
            lm.registerGnssStatusCallback(statoGnss, handler);
        }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, ascoltaPosizione, Looper.getMainLooper());
            attivo = true;
        } catch (RuntimeException e) {
            lm.unregisterGnssStatusCallback(statoGnss);
            throw e;
        }
    }

    void ferma() {
        if (!attivo) return;
        try { lm.unregisterGnssStatusCallback(statoGnss); } catch (Exception ignorato) { }
        try { lm.removeUpdates(ascoltaPosizione); } catch (Exception ignorato) { }
        attivo = false;
    }

    static String nomeCostellazione(int tipo) {
        switch (tipo) {
            case 1: return "GPS";
            case 2: return "SBAS";
            case 3: return "GLONASS";
            case 4: return "QZSS";
            case 5: return "BeiDou";
            case 6: return "Galileo";
            case 7: return "NavIC";
            default: return "Altro";
        }
    }

    static String sigla(int tipo) {
        switch (tipo) {
            case 1: return "G";
            case 2: return "S";
            case 3: return "R";
            case 4: return "J";
            case 5: return "C";
            case 6: return "E";
            case 7: return "I";
            default: return "?";
        }
    }
}
