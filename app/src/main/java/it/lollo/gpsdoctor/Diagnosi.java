package it.lollo.gpsdoctor;

import android.content.Context;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.PowerManager;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Regole di diagnosi: controlli di sistema + giudizio sui satelliti. by Lollo ®2026 */
final class Diagnosi {

    static final int OK = 0, ATTENZIONE = 1, PROBLEMA = 2;

    // azioni proposte con un pulsante
    static final int AZ_NESSUNA = 0, AZ_POSIZIONE = 1, AZ_DATA = 2, AZ_BATTERIA = 3, AZ_RIPARA = 4, AZ_AEREO = 5;

    // soglie (dB-Hz = forza del segnale; sotto 25 è debole, sopra 30 è buono)
    static final int MIN_SATELLITI = 8;
    static final float MIN_SEGNALE = 25f;
    static final int TTFF_LENTO_S = 40;
    static final float PRECISIONE_SCARSA_M = 20f;
    static final int ETA_FIX_PERSO_S = 10;

    static final class Esito {
        final int livello, azione;
        final String titolo, spiegazione;
        Esito(int livello, String titolo, String spiegazione, int azione) {
            this.livello = livello; this.titolo = titolo; this.spiegazione = spiegazione; this.azione = azione;
        }
    }

    private Diagnosi() { }

    static boolean internet(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            if (n == null) return false;
            NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (Exception e) {
            return false;
        }
    }

    /** Controlli che non richiedono satelliti. */
    static List<Esito> controlliSistema(Context c, LocationManager lm) {
        List<Esito> l = new ArrayList<>();
        boolean gps = lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
        l.add(gps ? new Esito(OK, "Posizione attiva", "Il GPS è acceso.", AZ_NESSUNA)
                  : new Esito(PROBLEMA, "Posizione spenta", "Accendi la Posizione: senza, il GPS non lavora.", AZ_POSIZIONE));

        boolean rete = false;
        try { rete = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER); } catch (Exception ignorato) { }
        if (!rete) l.add(new Esito(ATTENZIONE, "Precisione posizione disattivata",
                "Senza Wi-Fi e celle il primo fix è più lento. Attiva «Precisione posizione Google» nelle impostazioni Posizione.", AZ_POSIZIONE));

        if (Settings.Global.getInt(c.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) == 1)
            l.add(new Esito(ATTENZIONE, "Modalità aereo attiva",
                    "Il GPS funziona lo stesso. Se non hai una rete attiva, non puoi richiedere nuovi dati A-GPS.", AZ_AEREO));
        else if (!internet(c))
            l.add(new Esito(ATTENZIONE, "Nessuna connessione internet",
                    "Senza internet il telefono non scarica i dati A-GPS: il primo fix può richiedere vari minuti.", AZ_NESSUNA));

        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        if (pm != null && pm.isPowerSaveMode())
            l.add(new Esito(ATTENZIONE, "Risparmio energetico attivo",
                    "Su molti telefoni riduce o spegne il GPS a schermo spento. Disattivalo durante le escursioni.", AZ_BATTERIA));

        if (Settings.Global.getInt(c.getContentResolver(), Settings.Global.AUTO_TIME, 1) == 0)
            l.add(new Esito(ATTENZIONE, "Ora automatica disattivata",
                    "Un orologio sbagliato rallenta il GPS. Attiva «Data e ora automatiche».", AZ_DATA));
        return l;
    }

    /** Giudizio finale dopo la prova. */
    static List<Esito> valuta(Context c, LocationManager lm, MonitorGnss m) {
        List<Esito> l = new ArrayList<>();
        boolean fix = m.ultima != null && m.ultima.hasAccuracy();
        int vis = m.visibili;
        float seg = m.cn0Top4;
        long ttffS = m.ttffMs < 0 ? -1 : m.ttffMs / 1000;
        long eta = m.etaFixS();
        boolean perso = m.fixPersoDuranteProva || fix && eta > ETA_FIX_PERSO_S;
        String lati = latiScoperti(m);
        String dati = String.format(Locale.ITALY, "Satelliti ricevuti: %d (usati %d). Segnale finale: %.0f dB-Hz.", vis, m.usati, seg);

        if (perso) l.add(new Esito(PROBLEMA, "Posizione persa durante la prova",
                "Il fix si è interrotto per almeno " + ETA_FIX_PERSO_S + " s. Ultimo fix " + eta
                        + " s fa. Allontanati dalle pareti o dal bosco fitto e verifica di nuovo." + lati, AZ_NESSUNA));

        if (vis == 0) {
            l.add(new Esito(PROBLEMA, "Nessun satellite ricevuto",
                    "Il chip GPS non riceve nulla. Vai all'aperto con il cielo libero e ripeti la prova senza cover metallica.", AZ_NESSUNA));
        } else if (vis < MIN_SATELLITI || seg < MIN_SEGNALE) {
            l.add(new Esito(ATTENZIONE, "Ricezione scarsa",
                    dati + "\nValli strette, versanti ripidi, pareti di roccia, bosco fitto, edifici e auto coprono il cielo. "
                            + "Spostati dove vedi più cielo, tieni il telefono in alto e togli cover metalliche o magnetiche."
                            + lati
                            + (fix ? "" : "\nNessuna posizione ottenuta nella prova."), AZ_NESSUNA));
        } else if (!fix) {
            l.add(new Esito(PROBLEMA, "Segnale buono ma nessuna posizione",
                    dati + "\nI satelliti si ricevono ma non c'è ancora una posizione. Prova con il cielo libero e richiedi i dati di assistenza se hai rete.", AZ_NESSUNA));
        } else {
            boolean lento = ttffS > TTFF_LENTO_S;
            boolean impreciso = m.ultima.getAccuracy() > PRECISIONE_SCARSA_M;
            if (lento) l.add(new Esito(ATTENZIONE, "Primo fix lento (" + ttffS + " s)",
                    dati + "\nCon un buon segnale il fix può arrivare prima con dati di assistenza aggiornati. Se hai rete, prova «Scarica solo i dati A-GPS».", AZ_NESSUNA));
            if (impreciso) l.add(new Esito(ATTENZIONE, String.format(Locale.ITALY, "Precisione scarsa (%.0f m)", m.ultima.getAccuracy()),
                    "Il segnale è buono ma la posizione è imprecisa. Se sei vicino a pareti di roccia o edifici è normale (riflessi). "
                            + "Ripeti in uno spazio aperto per confrontare i risultati.", AZ_NESSUNA));
            if (!lento && !impreciso && !perso && !m.posizioneFinta) l.add(new Esito(OK, "Ricezione buona nella prova",
                    dati + String.format(Locale.ITALY, "\nPrecisione %.0f m, primo fix in %d s.", m.ultima.getAccuracy(), ttffS), AZ_NESSUNA));
        }

        if (m.scartoOrologioMs != Long.MIN_VALUE && Math.abs(m.scartoOrologioMs) > 5000)
            l.add(new Esito(ATTENZIONE, String.format(Locale.ITALY, "Orologio del telefono sfasato di %.0f s", m.scartoOrologioMs / 1000.0),
                    "Attiva «Data e ora automatiche».", AZ_DATA));
        if (m.posizioneFinta)
            l.add(new Esito(PROBLEMA, "Posizione finta attiva",
                    "Un'app di «posizione fittizia» (opzioni sviluppatore) sta sostituendo il GPS. Disattivala.", AZ_NESSUNA));

        l.addAll(controlliSistema(c, lm));
        return l;
    }

    /**
     * Cerca un lato del cielo senza satelliti (est, sud, ovest). Il nord si ignora: ai nostri
     * latitudini i satelliti GPS passano poco a nord, quindi è vuoto anche a cielo libero.
     */
    static String latiScoperti(MonitorGnss m) {
        if (m.satelliti.size() < 6) return "";
        int[] n = new int[4];                                   // 0 nord, 1 est, 2 sud, 3 ovest
        for (MonitorGnss.Satellite s : m.satelliti) {
            int q = (int) (((s.azimut + 45f) % 360f) / 90f);
            n[Math.max(0, Math.min(3, q))]++;
        }
        StringBuilder sb = new StringBuilder();
        String[] nomi = {"nord", "est", "sud", "ovest"};
        for (int i = 1; i < 4; i++) if (n[i] == 0) sb.append(sb.length() > 0 ? ", " : "").append(nomi[i]);
        return sb.length() == 0 ? "" : "\nNessun satellite ricevuto a " + sb + ". Da solo non identifica l'ostacolo.";
    }

    /** Frase breve per lo storico. */
    static String sintesi(List<Esito> esiti) {
        for (Esito e : esiti) if (e.livello == PROBLEMA) return e.titolo;
        for (Esito e : esiti) if (e.livello == ATTENZIONE) return e.titolo;
        return esiti.isEmpty() ? "-" : esiti.get(0).titolo;
    }

    static int peggiore(List<Esito> esiti) {
        int p = OK;
        for (Esito e : esiti) p = Math.max(p, e.livello);
        return p;
    }
}
