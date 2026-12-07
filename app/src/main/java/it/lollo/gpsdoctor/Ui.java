package it.lollo.gpsdoctor;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Piccoli aiuti per costruire l'interfaccia (colori del logo: navy, arancio, avorio). by Lollo ®2026 */
final class Ui {
    static final int NAVY = 0xFF14202F;
    static final int NAVY2 = 0xFF1F3048;
    static final int NAVY3 = 0xFF2B4161;
    static final int ARANCIO = 0xFFE8772E;
    static final int AVORIO = 0xFFF4EDE0;
    static final int GRIGIO = 0xFF9AA7B8;
    static final int VERDE = 0xFF5CC46B;
    static final int GIALLO = 0xFFF2C14E;
    static final int ROSSO = 0xFFE5534B;

    private Ui() { }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static TextView testo(Context c, String s, float sp, int colore, boolean grassetto) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(colore);
        if (grassetto) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    static GradientDrawable sfondo(int colore, float raggioDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(colore);
        g.setCornerRadius(dp(c, raggioDp));
        return g;
    }

    static Button bottone(Context c, String s, int sfondo, int coloreTesto) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(coloreTesto);
        b.setBackground(sfondo(sfondo, 14, c));
        b.setMinHeight(dp(c, 54));
        b.setPadding(dp(c, 12), dp(c, 8), dp(c, 12), dp(c, 8));
        b.setStateListAnimator(null);
        return b;
    }

    /** Riquadro scuro con angoli arrotondati. */
    static LinearLayout scheda(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(sfondo(NAVY2, 16, c));
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        return l;
    }

    static LinearLayout.LayoutParams riga(Context c, float margineSopraDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, margineSopraDp);
        return lp;
    }

    /** Casella numerica: valore grande + etichetta piccola. */
    static LinearLayout casella(Context c, TextView valore, String etichetta) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackground(sfondo(NAVY3, 12, c));
        l.setPadding(dp(c, 4), dp(c, 8), dp(c, 4), dp(c, 8));
        valore.setGravity(Gravity.CENTER);
        l.addView(valore);
        TextView e = testo(c, etichetta, 11, GRIGIO, false);
        e.setGravity(Gravity.CENTER);
        l.addView(e);
        return l;
    }

    static int coloreLivello(int livello) {
        return livello == Diagnosi.OK ? VERDE : (livello == Diagnosi.ATTENZIONE ? GIALLO : ROSSO);
    }
}
