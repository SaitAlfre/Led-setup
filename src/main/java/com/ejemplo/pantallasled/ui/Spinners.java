package com.ejemplo.pantallasled.ui;

import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.util.StringConverter;

import java.util.Locale;

/** Spinners que aceptan lo que se escribe al instante (sin tener que pulsar Enter). */
public final class Spinners {

    private Spinners() {
    }

    public static void decimal(Spinner<Double> s, double min, double max, double valor, double paso) {
        var f = new SpinnerValueFactory.DoubleSpinnerValueFactory(min, max, valor, paso);
        f.setConverter(new StringConverter<>() {
            @Override
            public String toString(Double v) {
                return v == null ? "" : (v == Math.rint(v) ? String.valueOf(v.longValue()) : String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", ""));
            }

            @Override
            public Double fromString(String t) {
                try {
                    return Double.parseDouble(t.trim().replace(',', '.'));
                } catch (NumberFormatException e) {
                    return f.getValue();
                }
            }
        });
        s.setValueFactory(f);
        s.setEditable(true);
        confirmarAlEscribir(s);
    }

    public static void entero(Spinner<Integer> s, int min, int max, int valor) {
        s.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(min, max, valor));
        s.setEditable(true);
        confirmarAlEscribir(s);
    }

    /** Lee lo que esta escrito ahora mismo (aunque no se haya confirmado), dentro de los limites. */
    public static double leerDecimal(Spinner<Double> s) {
        var f = (SpinnerValueFactory.DoubleSpinnerValueFactory) s.getValueFactory();
        double v = f.getConverter().fromString(s.getEditor().getText());
        return Math.max(f.getMin(), Math.min(f.getMax(), v));
    }

    public static int leerEntero(Spinner<Integer> s) {
        var f = (SpinnerValueFactory.IntegerSpinnerValueFactory) s.getValueFactory();
        try {
            int v = Integer.parseInt(s.getEditor().getText().trim());
            return Math.max(f.getMin(), Math.min(f.getMax(), v));
        } catch (NumberFormatException e) {
            return f.getValue();
        }
    }

    /** Al salir del campo se confirma el valor escrito (o se corrige si no era un numero). */
    private static <T> void confirmarAlEscribir(Spinner<T> s) {
        s.focusedProperty().addListener((o, antes, ahora) -> {
            if (!ahora) {
                try {
                    T valor = s.getValueFactory().getConverter().fromString(s.getEditor().getText());
                    if (valor != null) {
                        s.getValueFactory().setValue(valor);
                    }
                } catch (RuntimeException ignorado) {
                    // no era un numero: se deja el valor anterior
                }
                s.getEditor().setText(s.getValueFactory().getConverter().toString(s.getValue()));
            }
        });
    }
}
