package com.ejemplo.pantallasled.ui;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class SaDuJoErFormatos {

    private static final DecimalFormatSymbols ES = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-PE"));
    private static final DecimalFormat ENTERO = new DecimalFormat("#,##0", ES);
    private static final DecimalFormat DOS = new DecimalFormat("#,##0.00", ES);
    private static final DecimalFormat UNO = new DecimalFormat("#,##0.##", ES);

    private SaDuJoErFormatos() {
    }

    public static String saDuJoErEntero(double saDuJoErV) {
        return ENTERO.format(saDuJoErV);
    }

    public static String saDuJoErDos(double saDuJoErV) {
        return DOS.format(saDuJoErV);
    }

    public static String saDuJoErUno(double saDuJoErV) {
        return UNO.format(saDuJoErV);
    }

    public static String saDuJoErPotencia(double saDuJoErW) {
        return saDuJoErW >= 1000 ? DOS.format(saDuJoErW / 1000) + " kW" : ENTERO.format(saDuJoErW) + " W";
    }
}
