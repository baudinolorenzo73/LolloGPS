package it.lollo.gpsdoctor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Grafico a barre della forza del segnale di ogni satellite.
 * Verde = usato per la posizione, giallo = buono ma non usato, grigio = debole. by Lollo ®2026
 */
final class BarreSatelliti extends View {
    private final List<MonitorGnss.Satellite> dati = new ArrayList<>();
    private final Paint barra = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scritta = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linea = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    BarreSatelliti(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        scritta.setColor(Ui.GRIGIO);
        scritta.setTextSize(9 * d);
        scritta.setTextAlign(Paint.Align.CENTER);
        linea.setColor(0x55F4EDE0);
        linea.setStrokeWidth(d);
    }

    void aggiorna(List<MonitorGnss.Satellite> satelliti) {
        dati.clear();
        dati.addAll(satelliti);
        Collections.sort(dati, (a, b) -> Float.compare(b.cn0, a.cn0));
        while (dati.size() > 40) dati.remove(dati.size() - 1);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float basso = h - 14 * d;
        if (dati.isEmpty()) {
            scritta.setTextSize(13 * d);
            c.drawText("Nessun satellite ricevuto", w / 2, h / 2, scritta);
            scritta.setTextSize(9 * d);
            return;
        }
        // linee guida a 25 e 40 dB-Hz
        for (float v : new float[]{25, 40}) {
            float y = basso - basso * v / 50f;
            c.drawLine(0, y, w, y, linea);
        }
        float passo = w / Math.max(dati.size(), 12);
        for (int i = 0; i < dati.size(); i++) {
            MonitorGnss.Satellite s = dati.get(i);
            float alt = basso * Math.min(s.cn0, 50f) / 50f;
            barra.setColor(s.usato ? Ui.VERDE : (s.cn0 >= Diagnosi.MIN_SEGNALE ? Ui.GIALLO : Ui.GRIGIO));
            float x = i * passo;
            c.drawRect(x + passo * 0.15f, basso - alt, x + passo * 0.85f, basso, barra);
            if (passo >= 16 * d)   // con troppi satelliti le etichette si sovrapporrebbero
                c.drawText(MonitorGnss.sigla(s.costellazione) + s.svid, x + passo / 2, h - 3 * d, scritta);
        }
    }
}
