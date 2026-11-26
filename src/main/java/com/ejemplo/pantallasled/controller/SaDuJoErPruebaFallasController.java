package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.model.SaDuJoErAlerta;
import com.ejemplo.pantallasled.model.SaDuJoErEstadoGabinete;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
import com.ejemplo.pantallasled.service.SaDuJoErDiagnosticoFallas;
import com.ejemplo.pantallasled.ui.SaDuJoErEstadoSesion;
import com.ejemplo.pantallasled.ui.SaDuJoErMapaCableado;
import com.ejemplo.pantallasled.ui.SaDuJoErVentanaPatron;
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
public class SaDuJoErPruebaFallasController {

    private final SaDuJoErEstadoSesion estado;
    private final SaDuJoErVentanaPatron patron;
    private final SaDuJoErDiagnosticoFallas diagnostico;

    @FXML private CheckBox chkNovaLct;
    @FXML private CheckBox chkEncendida;
    @FXML private CheckBox chkCableado;
    @FXML private CheckBox chkVideo;
    @FXML private Label lblRequisitos;
    @FXML private ComboBox<Screen> cbMonitor;
    @FXML private VBox boxControles;
    @FXML private ToggleButton tgAuto;
    @FXML private Label lblPatron;
    @FXML private SaDuJoErMapaCableado mapaFallas;
    @FXML private VBox boxDiagnostico;

    private final Map<String, SaDuJoErEstadoGabinete> marcas = new HashMap<>();
    private SaDuJoErResultadoPantalla resultado;

    @FXML
    public void initialize() {
        // Requisitos: hasta que la persona confirme todo, no se muestra el patron
        var saDuJoErTodo = Bindings.and(chkNovaLct.selectedProperty(), chkEncendida.selectedProperty())
                .and(chkCableado.selectedProperty()).and(chkVideo.selectedProperty());
        boxControles.disableProperty().bind(saDuJoErTodo.not());
        lblRequisitos.textProperty().bind(Bindings.when(saDuJoErTodo)
                .then("Listo, ya puedes mostrar el patrón.")
                .otherwise("Marca los 4 puntos para habilitar la prueba."));

        saDuJoErCargarMonitores();
        patron.saDuJoErSetAlCambiar(lblPatron::setText);
        lblPatron.setText("El patrón se abre en la esquina superior izquierda del monitor elegido, "
                + "del tamaño exacto de la pantalla LED. Esc lo cierra; flechas para moverte.");
        tgAuto.selectedProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErSi) -> patron.saDuJoErAutomatico(saDuJoErSi ? 1500 : 0));

        mapaFallas.saDuJoErSetModoFallas(SaDuJoErDiagnosticoFallas.saDuJoErDesdeMapa(marcas), saDuJoErG -> {
            String saDuJoErK = SaDuJoErDiagnosticoFallas.saDuJoErClave(saDuJoErG);
            SaDuJoErEstadoGabinete saDuJoErNuevo = marcas.getOrDefault(saDuJoErK, SaDuJoErEstadoGabinete.BIEN).saDuJoErSiguiente();
            if (saDuJoErNuevo == SaDuJoErEstadoGabinete.BIEN) {
                marcas.remove(saDuJoErK);
            } else {
                marcas.put(saDuJoErK, saDuJoErNuevo);
            }
            saDuJoErActualizarDiagnostico();
        });

        estado.saDuJoErResultadoActualProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErR) -> saDuJoErCargar(saDuJoErR));
        saDuJoErCargar(estado.saDuJoErResultadoActualProperty().get());
    }

    private void saDuJoErCargarMonitores() {
        List<Screen> saDuJoErMonitores = Screen.getScreens();
        cbMonitor.getItems().setAll(saDuJoErMonitores);
        cbMonitor.setConverter(new StringConverter<>() {
            @Override
            public String toString(Screen saDuJoErS) {
                if (saDuJoErS == null) {
                    return "";
                }
                int saDuJoErN = cbMonitor.getItems().indexOf(saDuJoErS) + 1;
                int saDuJoErW = (int) Math.round(saDuJoErS.getBounds().getWidth() * saDuJoErS.getOutputScaleX());
                int saDuJoErH = (int) Math.round(saDuJoErS.getBounds().getHeight() * saDuJoErS.getOutputScaleY());
                return "Monitor " + saDuJoErN + " (" + saDuJoErW + "x" + saDuJoErH + ")" + (saDuJoErS.equals(Screen.getPrimary()) ? " - principal" : "");
            }

            @Override
            public Screen fromString(String saDuJoErT) {
                return null;
            }
        });
        // Si hay 2 monitores, el segundo suele ser la salida a la emisora
        cbMonitor.setValue(saDuJoErMonitores.stream().filter(saDuJoErS -> !saDuJoErS.equals(Screen.getPrimary())).findFirst()
                .orElse(Screen.getPrimary()));
    }

    private void saDuJoErCargar(SaDuJoErResultadoPantalla saDuJoErR) {
        if (saDuJoErR == null) {
            return;
        }
        boolean saDuJoErCambioTamano = resultado == null || resultado.columnas() != saDuJoErR.columnas() || resultado.filas() != saDuJoErR.filas();
        resultado = saDuJoErR;
        if (saDuJoErCambioTamano) {
            marcas.clear();
        }
        chkVideo.setText("La PC envía video a la emisora en " + saDuJoErR.resolucionX() + "x" + saDuJoErR.resolucionY()
                + " (o más), desde X=0, Y=0");
        mapaFallas.saDuJoErMostrar(saDuJoErR, 1, 1, false);
        saDuJoErActualizarDiagnostico();
    }

    private void saDuJoErActualizarDiagnostico() {
        if (resultado == null) {
            return;
        }
        mapaFallas.saDuJoErRedibujar();
        boxDiagnostico.getChildren().clear();
        for (SaDuJoErAlerta saDuJoErA : diagnostico.saDuJoErDiagnosticar(resultado.recorrido(), SaDuJoErDiagnosticoFallas.saDuJoErDesdeMapa(marcas))) {
            Feather saDuJoErIcono = switch (saDuJoErA.nivel()) {
                case OK -> Feather.CHECK_CIRCLE;
                case AVISO -> Feather.ZAP_OFF;
                case ERROR -> Feather.ALERT_OCTAGON;
            };
            Label saDuJoErL = new Label(saDuJoErA.mensaje(), new FontIcon(saDuJoErIcono));
            saDuJoErL.setWrapText(true);
            saDuJoErL.setMaxWidth(Double.MAX_VALUE);
            saDuJoErL.getStyleClass().addAll("alerta", "alerta-" + saDuJoErA.nivel().name().toLowerCase());
            boxDiagnostico.getChildren().add(saDuJoErL);
        }
    }

    private void saDuJoErMostrar(SaDuJoErVentanaPatron.SaDuJoErModo saDuJoErModo) {
        if (resultado != null && cbMonitor.getValue() != null) {
            patron.saDuJoErMostrar(cbMonitor.getValue(), resultado, saDuJoErModo);
        }
    }

    @FXML private void saDuJoErPatronNumeros() { saDuJoErMostrar(SaDuJoErVentanaPatron.SaDuJoErModo.NUMEROS); }
    @FXML private void saDuJoErPatronRecorrido() { saDuJoErMostrar(SaDuJoErVentanaPatron.SaDuJoErModo.RECORRIDO); }
    @FXML private void saDuJoErRojo() { saDuJoErMostrar(SaDuJoErVentanaPatron.SaDuJoErModo.ROJO); }
    @FXML private void saDuJoErVerde() { saDuJoErMostrar(SaDuJoErVentanaPatron.SaDuJoErModo.VERDE); }
    @FXML private void saDuJoErAzul() { saDuJoErMostrar(SaDuJoErVentanaPatron.SaDuJoErModo.AZUL); }
    @FXML private void saDuJoErBlanco() { saDuJoErMostrar(SaDuJoErVentanaPatron.SaDuJoErModo.BLANCO); }

    @FXML
    private void saDuJoErAnterior() {
        if (!patron.saDuJoErEstaAbierta()) {
            saDuJoErMostrar(SaDuJoErVentanaPatron.SaDuJoErModo.RECORRIDO);
        }
        patron.saDuJoErMover(-1);
    }

    @FXML
    private void saDuJoErSiguiente() {
        if (!patron.saDuJoErEstaAbierta()) {
            saDuJoErMostrar(SaDuJoErVentanaPatron.SaDuJoErModo.RECORRIDO);
            return;
        }
        patron.saDuJoErMover(1);
    }

    @FXML
    private void saDuJoErCerrarPatron() {
        tgAuto.setSelected(false);
        patron.saDuJoErCerrar();
    }

    @FXML
    private void saDuJoErLimpiar() {
        marcas.clear();
        saDuJoErActualizarDiagnostico();
    }
}
