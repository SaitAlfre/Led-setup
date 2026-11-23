package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.model.Alerta;
import com.ejemplo.pantallasled.model.EstadoGabinete;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
import com.ejemplo.pantallasled.service.DiagnosticoFallas;
import com.ejemplo.pantallasled.ui.EstadoSesion;
import com.ejemplo.pantallasled.ui.MapaCableado;
import com.ejemplo.pantallasled.ui.VentanaPatron;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.util.StringConverter;
import lombok.RequiredArgsConstructor;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Prueba de fallas: muestra un patron en la pantalla LED y, con lo que el tecnico marca,
 * dice si la falla es de red, de energia o de configuracion.
 */
@Component
@RequiredArgsConstructor
public class PruebaFallasController {

    private final EstadoSesion estado;
    private final VentanaPatron patron;
    private final DiagnosticoFallas diagnostico;

    @FXML private CheckBox chkNovaLct;
    @FXML private CheckBox chkEncendida;
    @FXML private CheckBox chkCableado;
    @FXML private CheckBox chkVideo;
    @FXML private Label lblRequisitos;
    @FXML private ComboBox<Screen> cbMonitor;
    @FXML private VBox boxControles;
    @FXML private ToggleButton tgAuto;
    @FXML private Label lblPatron;
    @FXML private MapaCableado mapaFallas;
    @FXML private VBox boxDiagnostico;

    private final Map<String, EstadoGabinete> marcas = new HashMap<>();
    private ResultadoPantalla resultado;

    @FXML
    public void initialize() {
        // Requisitos: hasta que la persona confirme todo, no se muestra el patron
        var todo = Bindings.and(chkNovaLct.selectedProperty(), chkEncendida.selectedProperty())
                .and(chkCableado.selectedProperty()).and(chkVideo.selectedProperty());
        boxControles.disableProperty().bind(todo.not());
        lblRequisitos.textProperty().bind(Bindings.when(todo)
                .then("Listo, ya puedes mostrar el patrón.")
                .otherwise("Marca los 4 puntos para habilitar la prueba."));

        cargarMonitores();
        patron.setAlCambiar(lblPatron::setText);
        lblPatron.setText("El patrón se abre en la esquina superior izquierda del monitor elegido, "
                + "del tamaño exacto de la pantalla LED. Esc lo cierra; flechas para moverte.");
        tgAuto.selectedProperty().addListener((o, a, si) -> patron.automatico(si ? 1500 : 0));

        mapaFallas.setModoFallas(DiagnosticoFallas.desdeMapa(marcas), g -> {
            String k = DiagnosticoFallas.clave(g);
            EstadoGabinete nuevo = marcas.getOrDefault(k, EstadoGabinete.BIEN).siguiente();
            if (nuevo == EstadoGabinete.BIEN) {
                marcas.remove(k);
            } else {
                marcas.put(k, nuevo);
            }
            actualizarDiagnostico();
        });

        estado.resultadoActualProperty().addListener((o, a, r) -> cargar(r));
        cargar(estado.resultadoActualProperty().get());
    }

    private void cargarMonitores() {
        List<Screen> monitores = Screen.getScreens();
        cbMonitor.getItems().setAll(monitores);
        cbMonitor.setConverter(new StringConverter<>() {
            @Override
            public String toString(Screen s) {
                if (s == null) {
                    return "";
                }
                int n = cbMonitor.getItems().indexOf(s) + 1;
                int w = (int) Math.round(s.getBounds().getWidth() * s.getOutputScaleX());
                int h = (int) Math.round(s.getBounds().getHeight() * s.getOutputScaleY());
                return "Monitor " + n + " (" + w + "x" + h + ")" + (s.equals(Screen.getPrimary()) ? " - principal" : "");
            }

            @Override
            public Screen fromString(String t) {
                return null;
            }
        });
        // Si hay 2 monitores, el segundo suele ser la salida a la emisora
        cbMonitor.setValue(monitores.stream().filter(s -> !s.equals(Screen.getPrimary())).findFirst()
                .orElse(Screen.getPrimary()));
    }

    private void cargar(ResultadoPantalla r) {
        if (r == null) {
            return;
        }
        boolean cambioTamano = resultado == null || resultado.columnas() != r.columnas() || resultado.filas() != r.filas();
        resultado = r;
        if (cambioTamano) {
            marcas.clear();
        }
        chkVideo.setText("La PC envía video a la emisora en " + r.resolucionX() + "x" + r.resolucionY()
                + " (o más), desde X=0, Y=0");
        mapaFallas.mostrar(r, 1, 1, false);
        actualizarDiagnostico();
    }

    private void actualizarDiagnostico() {
        if (resultado == null) {
            return;
        }
        mapaFallas.redibujar();
        boxDiagnostico.getChildren().clear();
        for (Alerta a : diagnostico.diagnosticar(resultado.recorrido(), DiagnosticoFallas.desdeMapa(marcas))) {
            Feather icono = switch (a.nivel()) {
                case OK -> Feather.CHECK_CIRCLE;
                case AVISO -> Feather.ZAP_OFF;
                case ERROR -> Feather.ALERT_OCTAGON;
            };
            Label l = new Label(a.mensaje(), new FontIcon(icono));
            l.setWrapText(true);
            l.setMaxWidth(Double.MAX_VALUE);
            l.getStyleClass().addAll("alerta", "alerta-" + a.nivel().name().toLowerCase());
            boxDiagnostico.getChildren().add(l);
        }
    }

    private void mostrar(VentanaPatron.Modo modo) {
        if (resultado != null && cbMonitor.getValue() != null) {
            patron.mostrar(cbMonitor.getValue(), resultado, modo);
        }
    }

    @FXML private void patronNumeros() { mostrar(VentanaPatron.Modo.NUMEROS); }
    @FXML private void patronRecorrido() { mostrar(VentanaPatron.Modo.RECORRIDO); }
    @FXML private void rojo() { mostrar(VentanaPatron.Modo.ROJO); }
    @FXML private void verde() { mostrar(VentanaPatron.Modo.VERDE); }
    @FXML private void azul() { mostrar(VentanaPatron.Modo.AZUL); }
    @FXML private void blanco() { mostrar(VentanaPatron.Modo.BLANCO); }

    @FXML
    private void anterior() {
        if (!patron.estaAbierta()) {
            mostrar(VentanaPatron.Modo.RECORRIDO);
        }
        patron.mover(-1);
    }

    @FXML
    private void siguiente() {
        if (!patron.estaAbierta()) {
            mostrar(VentanaPatron.Modo.RECORRIDO);
            return;
        }
        patron.mover(1);
    }

    @FXML
    private void cerrarPatron() {
        tgAuto.setSelected(false);
        patron.cerrar();
    }

    @FXML
    private void limpiar() {
        marcas.clear();
        actualizarDiagnostico();
    }
}
