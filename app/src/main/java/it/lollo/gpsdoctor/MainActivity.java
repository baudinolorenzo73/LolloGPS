package it.lollo.gpsdoctor;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * GPS Doctor — diagnosi del GPS, riparazione e scarico dei dati A-GPS. Senza root.
 * by Lollo ®2026
 */
public class MainActivity extends Activity {

    private static final String[] PACCHETTI_GPSTEST = {
            "com.android.gpstest.osmdroid", "com.android.gpstest"
    };
    private static final int DURATA_S = 60;            // durata massima della prova
    private static final int RICHIESTA_PERMESSO = 7;
    private static final int AZ_DIAGNOSI = 1, AZ_RIPARA = 2, AZ_SCARICA = 3;

    private LocationManager lm;
    private MonitorGnss monitor;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int azioneInAttesa;
    private String tipoProva = "Diagnosi";

    // struttura
    private FrameLayout contenuto;
    private final Button[] schede = new Button[4];
    private final View[] pagine = new View[4];

    // pagina Diagnosi
    private Button btnProva;
    private TextView txtStato, valVisibili, valUsati, valSegnale, valPrecisione, valFix, txtCostellazioni, txtPosizione;
    private BarreSatelliti barre;
    private CieloSatelliti cielo;
    private LinearLayout boxEsito, boxControlli;

    // pagina Ripara
    private TextView txtRegistro;
    private Button btnVerifica;

    // pagina Storico
    private LinearLayout boxStorico;

    @Override
    protected void onCreate(Bundle stato) {
        super.onCreate(stato);
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        monitor = new MonitorGnss(lm);
        getWindow().setStatusBarColor(Ui.NAVY);
        getWindow().setNavigationBarColor(Ui.NAVY);
        setContentView(costruisci());
        mostraPagina(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!monitor.attivo()) aggiornaControlli();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (monitor.attivo()) {          // senza servizio in primo piano Android blocca il GPS in background
            fermaProva(false);
            txtStato.setText("Prova interrotta: l'app è passata in secondo piano. Ripetila tenendo lo schermo acceso.");
        }
    }

    @Override
    protected void onDestroy() {
        monitor.ferma();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ───────────────────────── interfaccia ─────────────────────────

    private View costruisci() {
        LinearLayout radice = new LinearLayout(this);
        radice.setOrientation(LinearLayout.VERTICAL);
        radice.setBackgroundColor(Ui.NAVY);
        // Android 15: l'app disegna sotto le barre di sistema, quindi lascio spazio
        if (Build.VERSION.SDK_INT >= 35) {
            radice.setOnApplyWindowInsetsListener((v, ins) -> {
                Insets i = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            });
        }

        // testata: logo + nome + marchio
        LinearLayout testata = new LinearLayout(this);
        testata.setGravity(Gravity.CENTER_VERTICAL);
        int p = Ui.dp(this, 12);
        testata.setPadding(p, p, p, Ui.dp(this, 6));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        testata.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 46)));
        LinearLayout titoli = new LinearLayout(this);
        titoli.setOrientation(LinearLayout.VERTICAL);
        titoli.setPadding(Ui.dp(this, 10), 0, 0, 0);
        titoli.addView(Ui.testo(this, "GPS Doctor", 22, Ui.AVORIO, true));
        titoli.addView(Ui.testo(this, "Diagnosi · Ripara · A-GPS   by Lollo ®2026", 12, Ui.ARANCIO, false));
        testata.addView(titoli);
        radice.addView(testata);

        // schede
        LinearLayout barraSchede = new LinearLayout(this);
        barraSchede.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 6));
        String[] nomi = {"Diagnosi", "Ripara", "Storico", "Info"};
        for (int i = 0; i < 4; i++) {
            final int n = i;
            Button b = Ui.bottone(this, nomi[i], Ui.NAVY2, Ui.AVORIO);
            b.setTextSize(14);
            b.setMinHeight(Ui.dp(this, 44));
            b.setOnClickListener(v -> mostraPagina(n));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            barraSchede.addView(b, lp);
            schede[i] = b;
        }
        radice.addView(barraSchede);

        contenuto = new FrameLayout(this);
        radice.addView(contenuto, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        pagine[0] = pagina(paginaDiagnosi());
        pagine[1] = pagina(paginaRipara());
        pagine[2] = pagina(paginaStorico());
        pagine[3] = pagina(paginaInfo());
        for (View v : pagine) contenuto.addView(v);
        return radice;
    }

    private ScrollView pagina(LinearLayout dentro) {
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        int p = Ui.dp(this, 12);
        dentro.setPadding(p, Ui.dp(this, 4), p, Ui.dp(this, 24));
        s.addView(dentro);
        return s;
    }

    private void mostraPagina(int n) {
        for (int i = 0; i < 4; i++) {
            pagine[i].setVisibility(i == n ? View.VISIBLE : View.GONE);
            schede[i].setBackground(Ui.sfondo(i == n ? Ui.ARANCIO : Ui.NAVY2, 12, this));
            schede[i].setTextColor(i == n ? Ui.NAVY : Ui.AVORIO);
        }
        if (n == 2) aggiornaStorico();
    }

    private LinearLayout colonna() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout paginaDiagnosi() {
        LinearLayout l = colonna();

        btnProva = Ui.bottone(this, "▶  Avvia diagnosi", Ui.ARANCIO, Ui.NAVY);
        btnProva.setTextSize(18);
        btnProva.setOnClickListener(v -> {
            if (monitor.attivo()) fermaProva(true);
            else { tipoProva = "Diagnosi"; chiediEAvvia(AZ_DIAGNOSI); }
        });
        l.addView(btnProva, Ui.riga(this, 4));

        Button btnGpsTest = Ui.bottone(this, "Apri GPSTest", Ui.NAVY3, Ui.AVORIO);
        btnGpsTest.setOnClickListener(v -> apriGpsTest());
        l.addView(btnGpsTest, Ui.riga(this, 6));

        txtStato = Ui.testo(this, "Vai all'aperto, con il cielo libero, e premi Avvia. La prova dura al massimo "
                + DURATA_S + " secondi: tieni lo schermo acceso.", 14, Ui.AVORIO, false);
        l.addView(txtStato, Ui.riga(this, 10));

        // caselle numeriche
        LinearLayout r1 = new LinearLayout(this), r2 = new LinearLayout(this);
        valVisibili = Ui.testo(this, "–", 24, Ui.AVORIO, true);
        valUsati = Ui.testo(this, "–", 24, Ui.AVORIO, true);
        valSegnale = Ui.testo(this, "–", 24, Ui.AVORIO, true);
        valPrecisione = Ui.testo(this, "–", 24, Ui.AVORIO, true);
        valFix = Ui.testo(this, "–", 24, Ui.AVORIO, true);
        aggiungiCasella(r1, valVisibili, "satelliti ricevuti");
        aggiungiCasella(r1, valUsati, "usati nel calcolo");
        aggiungiCasella(r1, valSegnale, "segnale dB-Hz");
        aggiungiCasella(r2, valPrecisione, "precisione m");
        aggiungiCasella(r2, valFix, "primo fix s");
        l.addView(r1, Ui.riga(this, 10));
        l.addView(r2, Ui.riga(this, 6));

        LinearLayout schedaBarre = Ui.scheda(this);
        schedaBarre.addView(Ui.testo(this, "Segnale di ogni satellite", 14, Ui.AVORIO, true));
        schedaBarre.addView(Ui.testo(this, "verde = usato · giallo = buono · grigio = debole (linee a 25 e 40 dB-Hz)", 11, Ui.GRIGIO, false));
        barre = new BarreSatelliti(this);
        schedaBarre.addView(barre, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 150)));
        txtCostellazioni = Ui.testo(this, "", 12, Ui.GRIGIO, false);
        schedaBarre.addView(txtCostellazioni);
        txtPosizione = Ui.testo(this, "", 12, Ui.GRIGIO, false);
        schedaBarre.addView(txtPosizione);
        l.addView(schedaBarre, Ui.riga(this, 10));

        LinearLayout schedaCielo = Ui.scheda(this);
        schedaCielo.addView(Ui.testo(this, "Il cielo visto dall'alto", 14, Ui.AVORIO, true));
        schedaCielo.addView(Ui.testo(this, "Nord in alto, centro = sopra la testa, bordo = orizzonte. "
                + "I settori senza punti possono dipendere anche dalla posizione dei satelliti.", 11, Ui.GRIGIO, false));
        cielo = new CieloSatelliti(this);
        schedaCielo.addView(cielo, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        l.addView(schedaCielo, Ui.riga(this, 10));

        boxEsito = colonna();
        l.addView(boxEsito, Ui.riga(this, 4));

        l.addView(Ui.testo(this, "Controlli del telefono", 15, Ui.ARANCIO, true), Ui.riga(this, 14));
        boxControlli = colonna();
        l.addView(boxControlli);
        return l;
    }

    private void aggiungiCasella(LinearLayout riga, TextView valore, String etichetta) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        riga.addView(Ui.casella(this, valore, etichetta), lp);
    }

    private LinearLayout paginaRipara() {
        LinearLayout l = colonna();
        LinearLayout s = Ui.scheda(this);
        s.addView(Ui.testo(this, "Cos'è l'A-GPS", 15, Ui.ARANCIO, true));
        s.addView(Ui.testo(this, "I dati di assistenza possono ridurre il tempo del primo fix. "
                + "Se mancano i satelliti per ostacoli o vegetazione, serve spostarsi verso il cielo aperto.", 14, Ui.AVORIO, false));
        l.addView(s, Ui.riga(this, 4));

        Button scarica = Ui.bottone(this, "⬇  Scarica solo i dati A-GPS", Ui.NAVY3, Ui.AVORIO);
        scarica.setOnClickListener(v -> chiediEAvvia(AZ_SCARICA));
        l.addView(scarica, Ui.riga(this, 12));
        l.addView(Ui.testo(this, "Chiede ad Android di aggiornare ora e orbite senza cancellare nulla. Utile prima di partire per un'escursione, "
                + "quando hai ancora campo.", 12, Ui.GRIGIO, false), Ui.riga(this, 4));

        Button completa = Ui.bottone(this, "🛠  Reimposta dati A-GPS", Ui.ARANCIO, Ui.NAVY);
        completa.setOnClickListener(v -> {
            if (!Diagnosi.internet(this)) {
                mostraReteAssente();
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle("Reimpostare i dati A-GPS?")
                    .setMessage("Cancella i dati satellitari memorizzati. Il prossimo fix può richiedere più tempo.")
                    .setNegativeButton("Annulla", null)
                    .setPositiveButton("Reimposta", (dialog, scelta) -> chiediEAvvia(AZ_RIPARA))
                    .show();
        });
        l.addView(completa, Ui.riga(this, 12));

        txtRegistro = Ui.testo(this, "", 13, Ui.AVORIO, false);
        txtRegistro.setTypeface(android.graphics.Typeface.MONOSPACE);
        l.addView(txtRegistro, Ui.riga(this, 12));

        btnVerifica = Ui.bottone(this, "▶  Verifica ora con una diagnosi", Ui.VERDE, Ui.NAVY);
        btnVerifica.setVisibility(View.GONE);
        btnVerifica.setOnClickListener(v -> {
            mostraPagina(0);
            tipoProva = "Dopo riparazione";
            chiediEAvvia(AZ_DIAGNOSI);
        });
        l.addView(btnVerifica, Ui.riga(this, 8));

        l.addView(Ui.testo(this, "Impostazioni utili", 15, Ui.ARANCIO, true), Ui.riga(this, 18));
        l.addView(bottoneImpostazioni("Posizione / Precisione posizione", Settings.ACTION_LOCATION_SOURCE_SETTINGS), Ui.riga(this, 6));
        l.addView(bottoneImpostazioni("Data e ora automatiche", Settings.ACTION_DATE_SETTINGS), Ui.riga(this, 6));
        l.addView(bottoneImpostazioni("Risparmio energetico", Settings.ACTION_BATTERY_SAVER_SETTINGS), Ui.riga(this, 6));
        return l;
    }

    private Button bottoneImpostazioni(String testo, String azione) {
        Button b = Ui.bottone(this, testo, Ui.NAVY2, Ui.AVORIO);
        b.setTextSize(14);
        b.setOnClickListener(v -> apriImpostazioni(azione));
        return b;
    }

    private LinearLayout paginaStorico() {
        LinearLayout l = colonna();
        LinearLayout pulsanti = new LinearLayout(this);
        Button condividi = Ui.bottone(this, "Condividi CSV", Ui.NAVY3, Ui.AVORIO);
        condividi.setOnClickListener(v -> condividiCsv());
        Button svuota = Ui.bottone(this, "Svuota", Ui.NAVY2, Ui.ROSSO);
        svuota.setOnClickListener(v -> {
            if (svuota.getTag() == null) {                 // primo tocco: chiede conferma
                svuota.setTag("conferma");
                svuota.setText("Tocca ancora");
                handler.postDelayed(() -> { svuota.setTag(null); svuota.setText("Svuota"); }, 3000);
            } else {
                Storico.svuota(this);
                svuota.setTag(null);
                svuota.setText("Svuota");
                aggiornaStorico();
            }
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2);
        lp1.rightMargin = Ui.dp(this, 6);
        pulsanti.addView(condividi, lp1);
        pulsanti.addView(svuota, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        l.addView(pulsanti, Ui.riga(this, 4));
        l.addView(Ui.testo(this, "Confronta i luoghi: tocca una prova per vederla sulla mappa.", 12, Ui.GRIGIO, false), Ui.riga(this, 8));
        boxStorico = colonna();
        l.addView(boxStorico, Ui.riga(this, 4));
        return l;
    }

    private LinearLayout paginaInfo() {
        LinearLayout l = colonna();
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 170), Ui.dp(this, 170));
        lp.topMargin = Ui.dp(this, 8);
        l.addView(logo, lp);
        TextView marchio = Ui.testo(this, "GPS Doctor " + versione() + "\nby Lollo ®2026", 16, Ui.ARANCIO, true);
        marchio.setGravity(Gravity.CENTER);
        l.addView(marchio, Ui.riga(this, 8));

        LinearLayout s = Ui.scheda(this);
        s.addView(Ui.testo(this,
                "Diagnosi — misura i satelliti per un minuto e segnala anche le perdite temporanee della posizione.\n\n"
                        + "A-GPS — chiede ad Android di aggiornare i dati di assistenza. La reimpostazione cancella i dati precedenti e richiede conferma. Non serve il root.\n\n"
                        + "Storico — salva ogni prova con luogo e risultati, per confrontare le zone.\n\n"
                        + "Come leggere il segnale: sopra 30 dB-Hz è buono, 25-30 è discreto, sotto 25 è debole. "
                        + "Servono almeno 4 satelliti usati per una posizione; con 8 o più è affidabile.\n\n"
                        + "Consiglio per la montagna: prima di partire, con il campo, usa «Scarica solo i dati A-GPS». "
                        + "Il fix può arrivare prima se il telefono riceve i satelliti.",
                14, Ui.AVORIO, false));
        l.addView(s, Ui.riga(this, 12));
        TextView crediti = Ui.testo(this, "Idee prese da GPSTest di Sean Barbeau (Apache-2.0) e GnssLogger di Google. "
                + "Nessun dato lascia il telefono.", 12, Ui.GRIGIO, false);
        crediti.setGravity(Gravity.CENTER);
        l.addView(crediti, Ui.riga(this, 12));
        return l;
    }

    private String versione() {
        try {
            return "v" + getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    // ───────────────────────── permessi ─────────────────────────

    private boolean haPermesso() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void chiediEAvvia(int azione) {
        if (haPermesso()) { esegui(azione); return; }
        azioneInAttesa = azione;
        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, RICHIESTA_PERMESSO);
    }

    @Override
    public void onRequestPermissionsResult(int codice, String[] permessi, int[] risultati) {
        super.onRequestPermissionsResult(codice, permessi, risultati);
        if (codice != RICHIESTA_PERMESSO) return;
        if (haPermesso()) {
            esegui(azioneInAttesa);
        } else {
            String msg = "Senza il permesso di posizione PRECISA l'app non può leggere il GPS. "
                    + "Concedilo da Impostazioni → App → GPS Doctor → Autorizzazioni → Posizione.";
            txtStato.setText(msg);
            txtRegistro.setText(msg);
        }
    }

    private void esegui(int azione) {
        if (azione == AZ_DIAGNOSI) avviaProva();
        else if (azione == AZ_RIPARA) ripara(true);
        else if (azione == AZ_SCARICA) ripara(false);
    }

    // ───────────────────────── diagnosi ─────────────────────────

    private void avviaProva() {
        boxEsito.removeAllViews();
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            txtStato.setText("La Posizione è spenta: accendila e riprova.");
            aggiornaControlli();
            return;
        }
        try {
            monitor.avvia();
        } catch (SecurityException e) {
            txtStato.setText("Permesso di posizione mancante.");
            return;
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        btnProva.setText("■  Ferma");
        btnProva.setBackground(Ui.sfondo(Ui.ROSSO, 14, this));
        handler.post(battito);
    }

    private final Runnable battito = new Runnable() {
        @Override public void run() {
            if (!monitor.attivo()) return;
            aggiornaValori();
            long s = monitor.secondi();
            if (monitor.etaFixS() > Diagnosi.ETA_FIX_PERSO_S) monitor.fixPersoDuranteProva = true;
            if (s >= DURATA_S) {
                fermaProva(true);
                return;
            }
            handler.postDelayed(this, 1000);
        }
    };

    private void aggiornaValori() {
        MonitorGnss m = monitor;
        long s = m.secondi();
        long eta = m.etaFixS();
        if (m.attivo()) {
            if (m.ultima == null)
                txtStato.setText(String.format(Locale.ITALY, "%s in corso… %d s su %d. Ricerca della posizione.", tipoProva, s, DURATA_S));
            else if (eta > Diagnosi.ETA_FIX_PERSO_S / 2)
                txtStato.setText(String.format(Locale.ITALY, "%s in corso… %d s. ⚠ Posizione non aggiornata da %d s.", tipoProva, s, eta));
            else
                txtStato.setText(String.format(Locale.ITALY, "%s in corso… %d s. Posizione trovata, controllo la stabilità.", tipoProva, s));
        }
        valVisibili.setText(String.valueOf(m.visibili));
        valUsati.setText(String.valueOf(m.usati));
        valUsati.setTextColor(m.usati >= 4 ? Ui.VERDE : Ui.AVORIO);
        valSegnale.setText(m.visibili == 0 ? "–" : String.format(Locale.ITALY, "%.0f", m.cn0Top4));
        valSegnale.setTextColor(m.visibili == 0 ? Ui.AVORIO : (m.cn0Top4 >= 30 ? Ui.VERDE : (m.cn0Top4 >= 25 ? Ui.GIALLO : Ui.ROSSO)));
        if (m.ultima != null && m.ultima.hasAccuracy()) {
            float a = m.ultima.getAccuracy();
            valPrecisione.setText(String.format(Locale.ITALY, "%.0f", a));
            valPrecisione.setTextColor(a <= 10 ? Ui.VERDE : (a <= 20 ? Ui.GIALLO : Ui.ROSSO));
        } else valPrecisione.setText("–");
        valFix.setText(m.ttffMs < 0 ? "–" : String.valueOf(m.ttffMs / 1000));
        barre.aggiorna(m.satelliti);
        cielo.aggiorna(m.satelliti);

        StringBuilder sb = new StringBuilder();
        int[] ordine = {1, 6, 3, 5, 4, 2, 7};
        for (int t : ordine) {
            int v = 0, u = 0;
            for (MonitorGnss.Satellite sat : m.satelliti) if (sat.costellazione == t) { v++; if (sat.usato) u++; }
            if (v > 0) sb.append(sb.length() > 0 ? " · " : "").append(MonitorGnss.nomeCostellazione(t)).append(' ').append(u).append('/').append(v);
        }
        txtCostellazioni.setText(sb.length() > 0 ? "Usati/ricevuti: " + sb : "");
        if (m.ultima != null) {
            txtPosizione.setText(String.format(Locale.ITALY, "Posizione: %.5f, %.5f%s",
                    m.ultima.getLatitude(), m.ultima.getLongitude(),
                    (m.ultima.hasAltitude() ? String.format(Locale.ITALY, " · quota GPS %.0f m", m.ultima.getAltitude()) : "")
                            + String.format(Locale.ITALY, " · aggiornata %d s fa", eta)));
        } else txtPosizione.setText("");
    }

    private void fermaProva(boolean conclusa) {
        handler.removeCallbacks(battito);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        btnProva.setText("▶  Avvia diagnosi");
        btnProva.setBackground(Ui.sfondo(Ui.ARANCIO, 14, this));
        if (!monitor.attivo()) return;
        aggiornaValori();
        long durata = monitor.secondi();
        monitor.ferma();
        if (!conclusa) return;

        List<Diagnosi.Esito> esiti = Diagnosi.valuta(this, lm, monitor);
        if (durata < 20 && monitor.ttffMs < 0) {
            txtStato.setText("Prova fermata dopo " + durata + " s: troppo breve per un giudizio. Lasciala andare almeno 30-60 s.");
        } else {
            txtStato.setText(tipoProva + " conclusa in " + durata + " s.");
            Storico.aggiungi(this, tipoProva, monitor, Diagnosi.sintesi(esiti), Diagnosi.peggiore(esiti));
        }
        boxEsito.removeAllViews();
        boxEsito.addView(Ui.testo(this, "Risultato", 15, Ui.ARANCIO, true), Ui.riga(this, 10));
        boolean primo = true;
        for (Diagnosi.Esito e : esiti) {
            if (e.livello == Diagnosi.OK && !primo) continue;     // i controlli OK restano sotto
            boxEsito.addView(schedaEsito(e), Ui.riga(this, 6));
            primo = false;
        }
        aggiornaControlli();
    }

    private void aggiornaControlli() {
        if (boxControlli == null) return;
        boxControlli.removeAllViews();
        for (Diagnosi.Esito e : Diagnosi.controlliSistema(this, lm)) boxControlli.addView(schedaEsito(e), Ui.riga(this, 6));
    }

    private View schedaEsito(Diagnosi.Esito e) {
        LinearLayout s = Ui.scheda(this);
        s.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        String icona = e.livello == Diagnosi.OK ? "✔ " : (e.livello == Diagnosi.ATTENZIONE ? "⚠ " : "✖ ");
        s.addView(Ui.testo(this, icona + e.titolo, 15, Ui.coloreLivello(e.livello), true));
        s.addView(Ui.testo(this, e.spiegazione, 13, Ui.AVORIO, false));
        String etichetta = null;
        switch (e.azione) {
            case Diagnosi.AZ_POSIZIONE: etichetta = "Apri impostazioni Posizione"; break;
            case Diagnosi.AZ_DATA: etichetta = "Apri Data e ora"; break;
            case Diagnosi.AZ_BATTERIA: etichetta = "Apri Risparmio energetico"; break;
            case Diagnosi.AZ_AEREO: etichetta = "Apri Modalità aereo"; break;
            case Diagnosi.AZ_RIPARA: etichetta = "🛠  Ripara A-GPS adesso"; break;
            default: break;
        }
        if (etichetta != null) {
            Button b = Ui.bottone(this, etichetta, e.azione == Diagnosi.AZ_RIPARA ? Ui.ARANCIO : Ui.NAVY3,
                    e.azione == Diagnosi.AZ_RIPARA ? Ui.NAVY : Ui.AVORIO);
            b.setTextSize(14);
            b.setMinHeight(Ui.dp(this, 44));
            b.setOnClickListener(v -> azione(e.azione));
            s.addView(b, Ui.riga(this, 8));
        }
        return s;
    }

    private void azione(int a) {
        switch (a) {
            case Diagnosi.AZ_POSIZIONE: apriImpostazioni(Settings.ACTION_LOCATION_SOURCE_SETTINGS); break;
            case Diagnosi.AZ_DATA: apriImpostazioni(Settings.ACTION_DATE_SETTINGS); break;
            case Diagnosi.AZ_BATTERIA: apriImpostazioni(Settings.ACTION_BATTERY_SAVER_SETTINGS); break;
            case Diagnosi.AZ_AEREO: apriImpostazioni(Settings.ACTION_AIRPLANE_MODE_SETTINGS); break;
            case Diagnosi.AZ_RIPARA: mostraPagina(1); chiediEAvvia(AZ_RIPARA); break;
            default: break;
        }
    }

    private void apriImpostazioni(String azione) {
        try {
            startActivity(new Intent(azione));
        } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Exception ignorato) { }
        }
    }

    private void apriGpsTest() {
        for (String pacchetto : PACCHETTI_GPSTEST) {
            Intent avvio = getPackageManager().getLaunchIntentForPackage(pacchetto);
            if (avvio != null) {
                try {
                    startActivity(avvio);
                    return;
                } catch (Exception ignorato) {
                    // Prova l'altra variante di GPSTest.
                }
            }
        }
        if (!Diagnosi.internet(this)) {
            Toast.makeText(this, "GPSTest non trovata. Per installarla serve una connessione.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://f-droid.org/packages/com.android.gpstest.osmdroid/")));
        } catch (Exception e) {
            Toast.makeText(this, "Apri f-droid.org e cerca GPSTest.", Toast.LENGTH_LONG).show();
        }
    }

    // ───────────────────────── riparazione ─────────────────────────

    private void ripara(boolean cancella) {
        if (!Diagnosi.internet(this)) {
            mostraReteAssente();
            return;
        }
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            txtRegistro.setText("La Posizione è spenta: accendila e riprova.");
            return;
        }
        if (monitor.attivo()) fermaProva(false);
        StringBuilder sb = new StringBuilder(new SimpleDateFormat("HH:mm:ss", Locale.ITALY).format(new Date()))
                .append(cancella ? "  Riparazione A-GPS\n" : "  Scarico dati A-GPS\n");
        for (String riga : Riparatore.esegui(lm, cancella)) sb.append(riga).append('\n');
        sb.append(cancella
                ? "\nRichieste inviate ad Android. Il download e l'iniezione dei dati dipendono dal telefono e dalla rete. Verifica all'aperto con una nuova diagnosi."
                : "\nRichieste inviate ad Android. Il download dei dati non è verificabile da questa app.");
        txtRegistro.setText(sb.toString());
        btnVerifica.setVisibility(View.VISIBLE);
    }

    private void mostraReteAssente() {
        String messaggio = "Nessuna connessione Internet disponibile. I dati A-GPS esistenti non vengono cancellati. Riprova quando hai rete.";
        txtRegistro.setText(messaggio);
        new AlertDialog.Builder(this)
                .setTitle("Operazione bloccata")
                .setMessage(messaggio)
                .setPositiveButton("OK", null)
                .show();
    }

    // ───────────────────────── storico ─────────────────────────

    private void aggiornaStorico() {
        boxStorico.removeAllViews();
        JSONArray a = Storico.leggi(this);
        if (a.length() == 0) {
            boxStorico.addView(Ui.testo(this, "Nessuna prova salvata.", 14, Ui.GRIGIO, false), Ui.riga(this, 8));
            return;
        }
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            LinearLayout s = Ui.scheda(this);
            s.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            s.addView(Ui.testo(this, o.optString("data") + " · " + o.optString("tipo"), 12, Ui.GRIGIO, false));
            s.addView(Ui.testo(this, o.optString("esito"), 15, Ui.coloreLivello(o.optInt("livello")), true));
            long ttff = o.optLong("ttff", -1);
            int prec = o.optInt("precisione", -1);
            s.addView(Ui.testo(this, String.format(Locale.ITALY, "%d satelliti (%d usati) · %d dB-Hz · fix %s · %s%s",
                    o.optInt("satelliti"), o.optInt("usati"), o.optInt("segnale"),
                    ttff < 0 ? "nessuno" : ttff + " s",
                    prec < 0 ? "–" : "±" + prec + " m",
                    o.has("quota") ? " · quota GPS " + o.optInt("quota") + " m" : ""), 13, Ui.AVORIO, false));
            if (o.has("lat")) {
                double lat = o.optDouble("lat"), lon = o.optDouble("lon");
                s.setOnClickListener(v -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(Prova GPS)", lat, lon, lat, lon))));
                    } catch (Exception ignorato) { }
                });
            }
            boxStorico.addView(s, Ui.riga(this, 6));
        }
    }

    private void condividiCsv() {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "GPS Doctor - storico prove");
        i.putExtra(Intent.EXTRA_TEXT, Storico.csv(this));
        try { startActivity(Intent.createChooser(i, "Condividi lo storico")); } catch (Exception ignorato) { }
    }
}
