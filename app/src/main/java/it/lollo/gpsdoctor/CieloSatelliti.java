package it.lollo.gpsdoctor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Grafico del cielo visto dall'alto: il centro è sopra la tua testa (90°), il bordo è l'orizzonte (0°).
 * Il nord è in alto. Ogni punto è un satellite: verde = usato, giallo = buono, grigio = debole.
 * Dove mancano punti, di solito c'è una parete, un versante o il bosco. by Lollo ®2026
 */
final class CieloSatelliti extends View {
    private final List<MonitorGnss.Satellite> dati = new ArrayList<>();
    private final Paint linea = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint punto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scritta = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    CieloSatelliti(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        linea.setStyle(Paint.Style.STROKE);
        linea.setStrokeWidth(d);
        linea.setColor(0x66F4EDE0);
        scritta.setColor(Ui.GRIGIO);
        scritta.setTextSize(11 * d);
        scritta.setTextAlign(Paint.Align.CENTER);
    }

    void aggiorna(List<MonitorGnss.Satellite> satelliti) {
        dati.clear();
        dati.addAll(satelliti);
        invalidate();
    }

    @Override protected void onMeasure(int larghezza, int altezza) {
        int w = MeasureSpec.getSize(larghezza);
        setMeasuredDimension(w, Math.min(w, (int) (320 * d)));      // quadrato, non più alto di 320 dp
    }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(cx, cy) - 18 * d;
        for (float frazione : new float[]{1f, 2f / 3f, 1f / 3f}) c.drawCircle(cx, cy, r * frazione, linea);
        c.drawLine(cx - r, cy, cx + r, cy, linea);
        c.drawLine(cx, cy - r, cx, cy + r, linea);
        c.drawText("N", cx, cy - r - 4 * d, scritta);
        c.drawText("S", cx, cy + r + 13 * d, scritta);
        c.drawText("E", cx + r + 9 * d, cy + 4 * d, scritta);
        c.drawText("O", cx - r - 9 * d, cy + 4 * d, scritta);
        for (MonitorGnss.Satellite s : dati) {
            float dist = r * (90f - Math.max(0f, Math.min(90f, s.elevazione))) / 90f;
            double az = Math.toRadians(s.azimut);
            float x = cx + (float) (dist * Math.sin(az));
            float y = cy - (float) (dist * Math.cos(az));
            punto.setColor(s.usato ? Ui.VERDE : (s.cn0 >= Diagnosi.MIN_SEGNALE ? Ui.GIALLO : Ui.GRIGIO));
            c.drawCircle(x, y, 9 * d, punto);
            scritta.setColor(Ui.NAVY);
            c.drawText(String.valueOf(s.svid), x, y + 4 * d, scritta);
            scritta.setColor(Ui.GRIGIO);
        }
    }
}
