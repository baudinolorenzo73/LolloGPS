package it.lollo.gpsdoctor;

import android.location.LocationManager;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/**
 * Comandi «extra» del GPS di Android (stessi usati da GPSTest e GnssLogger di Google).
 * Non servono root: basta il permesso ACCESS_LOCATION_EXTRA_COMMANDS. by Lollo ®2026
 *
 *  delete_aiding_data   cancella effemeridi, almanacco, ora e posizione salvate (prossimo avvio «a freddo»)
 *  force_time_injection chiede l'ora esatta dalla rete
 *  force_psds_injection scarica i dati di assistenza satellitare (A-GPS). Su Android 9 e precedenti
 *                       si chiama force_xtra_injection.
 */
final class Riparatore {

    private Riparatore() { }

    static String comandoScarico() {
        return Build.VERSION.SDK_INT >= 29 ? "force_psds_injection" : "force_xtra_injection";
    }

    /** Esegue i comandi e restituisce le righe del registro. */
    static List<String> esegui(LocationManager lm, boolean cancella) {
        List<String> r = new ArrayList<>();
        if (cancella) r.add(comando(lm, "delete_aiding_data", "Cancella i dati A-GPS vecchi"));
        r.add(comando(lm, "force_time_injection", "Chiedi l'ora esatta"));
        r.add(comando(lm, comandoScarico(), "Scarica i nuovi dati A-GPS"));
        return r;
    }

    private static String comando(LocationManager lm, String cmd, String descrizione) {
        try {
            boolean ok = lm.sendExtraCommand(LocationManager.GPS_PROVIDER, cmd, null);
            return (ok ? "→ Richiesto: " : "✗ Non inviato: ") + descrizione + "  (" + cmd + ")";
        } catch (SecurityException e) {
            return "✗ " + descrizione + "  (" + cmd + ")\n   permesso negato: " + e.getMessage();
        } catch (Exception e) {
            return "✗ " + descrizione + "  (" + cmd + ")\n   errore: " + e.getMessage();
        }
    }
}
