package com.ejemplo.pantallasled.ui;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class Formatos {

    private static final DecimalFormatSymbols ES = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-PE"));
    private static final DecimalFormat ENTERO = new DecimalFormat("#,##0", ES);
    private static final DecimalFormat DOS = new DecimalFormat("#,##0.00", ES);
    private static final DecimalFormat UNO = new DecimalFormat("#,##0.##", ES);

    private Formatos() {
    }

    public static String entero(double v) {
        return ENTERO.format(v);
    }

    public static String dos(double v) {
        return DOS.format(v);
    }

    public static String uno(double v) {
        return UNO.format(v);
    }

    public static String potencia(double w) {
        return w >= 1000 ? DOS.format(w / 1000) + " kW" : ENTERO.format(w) + " W";
    }
}
