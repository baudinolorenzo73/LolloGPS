# GPS Doctor — by Lollo ®2026

App Android per **diagnosticare il GPS** e **richiedere ad Android l'aggiornamento dei dati A-GPS**. Funziona senza root e senza Google Play Services.

Versione: **1.2.1** (`versionName` in `app/build.gradle`; aumentala sempre insieme a `versionCode` e a `versione.js`/`versione.json`).

## Cosa fa

| Scheda | Funzione |
|---|---|
| Diagnosi | Ascolta i satelliti per 60 s, mostra precisione ed età dell'ultima posizione e rileva le interruzioni durante la prova. Il pulsante **Apri GPSTest** avvia GPSTest installata anche senza Internet. |
| Ripara | Con rete attiva richiede a Android i dati A-GPS. Senza rete mostra subito un avviso e blocca la cancellazione. La reimpostazione richiede conferma. L'esito del download non è verificabile da questa app. |
| Storico | Le ultime 100 prove con il punto sulla mappa, esportabili in CSV. |
| Info | Guida rapida e crediti. |

Permessi: posizione precisa, `ACCESS_LOCATION_EXTRA_COMMANDS` (comandi A-GPS, concesso in automatico), stato della rete.

## Novità della v1.2.1

- Se manca Internet, **Reimposta dati A-GPS** mostra subito «Operazione bloccata» prima della conferma. Il controllo si ripete immediatamente prima dei comandi Android, anche se la rete cade dopo la conferma. I dati esistenti restano disponibili.

## Novità della v1.2.0

- Diagnosi di 60 s completa: segnala le perdite del fix anche se il segnale torna prima della fine e valuta i dati finali.
- Dati A-GPS: richiesta con connessione verificata; reimpostazione con conferma; messaggi coerenti con le risposte di Android.
- Pagina di presentazione offline: apertura diretta di index.html e fallback dalla cache.
- Storico con qualità del segnale finale e quota GPS senza indicazione erronea di metri sul livello del mare.

## Novità della v1.1.1

- **Apri GPSTest** nella scheda Diagnosi: supporta la versione F-Droid e quella Play. Non richiede permessi aggiuntivi.

## Novità della v1.1

- **Età del fix**: durante la prova compare «aggiornata N s fa». Se la posizione resta ferma per più di 10 secondi, il risultato dice «Posizione persa».
- **Grafico del cielo**: i satelliti visti dall'alto (nord in alto, centro = sopra la testa, bordo = orizzonte). Verde = usato, giallo = buono, grigio = debole.
- **Lati scoperti**: segnala i settori senza satelliti, senza attribuire la causa a un ostacolo specifico.
- La riparazione A-GPS resta una scelta: la Diagnosi non cancella mai nulla, e «Ripara» compare solo se serve.

## Compilare su GitHub (consigliato)

1. Pubblica questo ZIP con **Pubblica** nel repository `gps-doctor`.
2. GitHub avvia da solo il lavoro **Compila APK** (scheda *Actions*). Dura circa 3-5 minuti.
3. Al termine l'APK compare in **Releases** → `GPSDoctor-v1.2.1-prova.apk`. Lo scarichi dal telefono anche senza accedere a GitHub. Lo trovi anche nella pagina vetrina: `https://baudinolorenzo73.github.io/gps-doctor/` → «Scarica l'APK».
4. Se il lavoro fallisce (pallino rosso in *Actions*): apri l'esecuzione, poi il passo in rosso, copia le righe di errore e mandamele.

**Firma.** Senza segreti l'APK è «di prova»: ogni compilazione usa una chiave diversa, quindi per aggiornare l'app devi prima disinstallarla. Per una firma fissa:
1. Crea una chiave con `compila.bat` (scelta 3) sul PC: la trovi in `%USERPROFILE%\.firme-android\it.lollo.gpsdoctor.jks`.
2. Convertila in base64. In PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\.firme-android\it.lollo.gpsdoctor.jks")) | Set-Clipboard` copia il testo negli appunti.
3. Su GitHub: repository → *Settings* → *Secrets and variables* → *Actions* → *New repository secret*. Crea:
   - `FIRMA_KEYSTORE_B64`: incolla il testo;
   - `FIRMA_PASSWORD`: la password della chiave;
   - `FIRMA_ALIAS`: `gpsdoctor`.
4. Dalla compilazione successiva l'APK si chiama `GPSDoctor-v1.2.1.apk` (senza «-prova») e gli aggiornamenti si installano sopra.

**Nuova versione.** Aumenta `versionCode` (es. 15) e `versionName` (es. `1.2.2`) in `app/build.gradle`. Aggiorna anche `versione.js` e `versione.json` (la pagina vetrina). Il rilascio si chiama come la versione: con la stessa versione il file in Releases viene sostituito.

## Compilare sul PC Windows

Fai doppio clic su `compila.bat`. Se compare «PC protetto da Windows», scegli *Ulteriori informazioni* → *Esegui comunque*.
- 1 = APK di prova · 2 = prova + installazione sul telefono via USB (serve *Debug USB* attivo) · 3 = APK firmato · 4 = pulizia.
- L'APK finisce nella cartella del progetto: `GPSDoctor-v1.2.1-prova.apk`.
- **Fai una copia della chiave `.jks` e della password**: senza la stessa chiave non potrai aggiornare l'app.

In alternativa:
- **Android Studio**: *File → Open* → cartella del progetto → *Trust* → attendi il *Gradle Sync* → ▶ *Run*.
- **WSL/Ubuntu**: crea `local.properties` con `sdk.dir=/percorso/android-sdk`, poi `chmod +x gradlew && ./gradlew assembleDebug`.

## Struttura

```
app/src/main/java/it/lollo/gpsdoctor/
  MainActivity.java    interfaccia e flusso (4 schede)
  MonitorGnss.java     ascolto di satelliti e posizioni
  Diagnosi.java        regole del giudizio e controlli del telefono
  Riparatore.java      comandi A-GPS (sendExtraCommand)
  Storico.java         salvataggio delle prove
  BarreSatelliti.java  grafico del segnale
  CieloSatelliti.java  grafico del cielo
  Ui.java              colori e componenti
.github/workflows/apk.yml   compilazione su GitHub
index.html                  pagina vetrina (PWA)
```

Stack: AGP 8.7.3 · Gradle 8.11.1 · compileSdk/targetSdk 35 · minSdk 24 · Java 17 · nessuna libreria esterna.

Idee da [GPSTest](https://github.com/barbeau/gpstest) (Apache-2.0) e [GnssLogger](https://github.com/google/gps-measurement-tools) di Google. Il codice è scritto da zero.
