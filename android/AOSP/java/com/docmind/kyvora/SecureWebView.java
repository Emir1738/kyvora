package com.docmind.kyvora;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import android.webkit.WebView;

/**
 * Gizlilik kilidi acikken WebView icerigini cizimi engeller.
 *
 * Asil koruma pencere bayragidir (FLAG_SECURE). Bu sinif ikinci kattir:
 * bazi cihazlarda / ekran yansitmalarinda pencere bayragi tek basina
 * yeterli olmuyor; o durumda icerik hic cizilmez.
 *
 * ONEMLI: varsayilan KAPALI. Ana ekranda ekran goruntusu serbest kalmali.
 */
public class SecureWebView extends WebView {

    private volatile boolean secureWanted = false;
    private final Paint black = new Paint();

    public SecureWebView(Context c) {
        super(c);
        black.setColor(Color.BLACK);
    }

    public void setSecureWanted(boolean on) {
        if (secureWanted == on) return;
        secureWanted = on;
        postInvalidate();
    }

    public boolean isSecureWanted() { return secureWanted; }

    @Override
    public void draw(Canvas canvas) {
        if (secureWanted) {
            // kilitliyken icerik cizilmez (siyah)
            canvas.drawRect(0, 0, getWidth(), getHeight(), black);
            return;
        }
        super.draw(canvas);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (secureWanted) {
            canvas.drawRect(0, 0, getWidth(), getHeight(), black);
            return;
        }
        super.onDraw(canvas);
    }

    /** Ekran goruntusu alma / kayit denemesinde sistemin sordugu yol. */
    @Override
    public boolean onCheckIsTextEditor() { return super.onCheckIsTextEditor(); }
}
