package com.ejemplo.pantallasled.ui;

import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.util.StringConverter;

import java.util.Locale;

/** Spinners que aceptan lo que se escribe al instante (sin tener que pulsar Enter). */
public final class SaDuJoErSpinners {

    private SaDuJoErSpinners() {
    }

    public static void saDuJoErDecimal(Spinner<Double> saDuJoErS, double saDuJoErMin, double saDuJoErMax, double saDuJoErValor, double saDuJoErPaso) {
        var saDuJoErF = new SpinnerValueFactory.DoubleSpinnerValueFactory(saDuJoErMin, saDuJoErMax, saDuJoErValor, saDuJoErPaso);
        saDuJoErF.setConverter(new StringConverter<>() {
            @Override
            public String toString(Double saDuJoErV) {
                return saDuJoErV == null ? "" : (saDuJoErV == Math.rint(saDuJoErV) ? String.valueOf(saDuJoErV.longValue()) : String.format(Locale.ROOT, "%.2f", saDuJoErV).replaceAll("0+$", ""));
            }

            @Override
            public Double fromString(String saDuJoErT) {
                try {
                    return Double.parseDouble(saDuJoErT.trim().replace(',', '.'));
                } catch (NumberFormatException saDuJoErE) {
                    return saDuJoErF.getValue();
                }
            }
        });
        saDuJoErS.setValueFactory(saDuJoErF);
        saDuJoErS.setEditable(true);
        saDuJoErConfirmarAlEscribir(saDuJoErS);
    }

    public static void saDuJoErEntero(Spinner<Integer> saDuJoErS, int saDuJoErMin, int saDuJoErMax, int saDuJoErValor) {
        saDuJoErS.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(saDuJoErMin, saDuJoErMax, saDuJoErValor));
        saDuJoErS.setEditable(true);
        saDuJoErConfirmarAlEscribir(saDuJoErS);
    }

    /** Lee lo que esta escrito ahora mismo (aunque no se haya confirmado), dentro de los limites. */
    public static double saDuJoErLeerDecimal(Spinner<Double> saDuJoErS) {
        var saDuJoErF = (SpinnerValueFactory.DoubleSpinnerValueFactory) saDuJoErS.getValueFactory();
        double saDuJoErV = saDuJoErF.getConverter().fromString(saDuJoErS.getEditor().getText());
        return Math.max(saDuJoErF.getMin(), Math.min(saDuJoErF.getMax(), saDuJoErV));
    }

    public static int saDuJoErLeerEntero(Spinner<Integer> saDuJoErS) {
        var saDuJoErF = (SpinnerValueFactory.IntegerSpinnerValueFactory) saDuJoErS.getValueFactory();
        try {
            int saDuJoErV = Integer.parseInt(saDuJoErS.getEditor().getText().trim());
            return Math.max(saDuJoErF.getMin(), Math.min(saDuJoErF.getMax(), saDuJoErV));
        } catch (NumberFormatException saDuJoErE) {
            return saDuJoErF.getValue();
        }
    }

    /** Al salir del campo se confirma el valor escrito (o se corrige si no era un numero). */
    private static <T> void saDuJoErConfirmarAlEscribir(Spinner<T> saDuJoErS) {
        saDuJoErS.focusedProperty().addListener((saDuJoErO, saDuJoErAntes, saDuJoErAhora) -> {
            if (!saDuJoErAhora) {
                try {
                    T saDuJoErValor = saDuJoErS.getValueFactory().getConverter().fromString(saDuJoErS.getEditor().getText());
                    if (saDuJoErValor != null) {
                        saDuJoErS.getValueFactory().setValue(saDuJoErValor);
                    }
                } catch (RuntimeException saDuJoErIgnorado) {
                    // no era un numero: se deja el valor anterior
                }
                saDuJoErS.getEditor().setText(saDuJoErS.getValueFactory().getConverter().toString(saDuJoErS.getValue()));
            }
        });
    }
}
