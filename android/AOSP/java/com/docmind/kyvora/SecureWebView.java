package com.docmind.kyvora;

import android.content.Context;
import android.webkit.WebView;

/**
 * Kyvora WebView'i.
 *
 * ONEMLI: Bu sinif ARTIK HICBIR SEKILDE cizimi engellemez / karartmaz.
 * Onceki surumde "kilitliyken siyah ciz" vardi ve bazi cihazlarda ekran
 * tamamen SIYAH kaliyordu ("Enter Room'a basiyorum, siyah ekran").
 * Ekran goruntusu kilidi yalnizca pencere bayragi (FLAG_SECURE) ile yapilir;
 * bu da icerigi asla karartmaz.
 */
public class SecureWebView extends WebView {

    /** Sadece bilgi amacli; cizimi ETKILEMEZ. */
    private volatile boolean secureWanted = false;

    public SecureWebView(Context c) {
        super(c);
    }

    public void setSecureWanted(boolean on) {
        secureWanted = on;      // cizime dokunmuyoruz
    }

    public boolean isSecureWanted() { return secureWanted; }

    /** Donanim hizlandirma acik kalsin: siyah ekran riskini kokten keser. */
    public void enableHardwareLayer() {
        try { setLayerType(LAYER_TYPE_HARDWARE, null); } catch (Exception ignored) {}
    }
}
