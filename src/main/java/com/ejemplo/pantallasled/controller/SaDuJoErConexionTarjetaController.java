package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
import com.ejemplo.pantallasled.novastar.SaDuJoErPuertoSerial;
import com.ejemplo.pantallasled.service.SaDuJoErTarjetaNovastarService;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.ui.SaDuJoErEstadoSesion;
import com.ejemplo.pantallasled.ui.SaDuJoErNotificador;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.Node;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import lombok.RequiredArgsConstructor;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** Paso 1: buscar la tarjeta Novastar por USB. No cambia la configuracion: solo envia la orden de descubrimiento (0x01000000 = 00) y lee. */
@Component
@RequiredArgsConstructor
public class SaDuJoErConexionTarjetaController {

    private static final Logger LOG = LoggerFactory.getLogger(SaDuJoErConexionTarjetaController.class);

    private final SaDuJoErTarjetaNovastarService tarjetas;
    private final SaDuJoErEstadoSesion estado;
    private final SaDuJoErNotificador notificador;

    @FXML private Label lblEstadoConexion;
    @FXML private ComboBox<SaDuJoErPuertoSerial.SaDuJoErInfo> cbPuerto;
    @FXML private Button btnActualizar;
    @FXML private Button btnBuscar;
    @FXML private ProgressIndicator progresoBuscar;
    @FXML private VBox boxResultado;
    @FXML private Label lblDetalle;
    @FXML private Label lblDonde;
    @FXML private FlowPane boxDatos;
    @FXML private Label lblConsejo;
    @FXML private VBox boxComparacion;
    @FXML private VBox boxFallo;
    @FXML private Label lblFalloTitulo;
    @FXML private Label lblFalloTexto;
    @FXML private VBox boxFalloPasos;
    @FXML private Button btnReintentar;
    @FXML private TitledPane paneEquipos;
    @FXML private GridPane tablaEquipos;

    @FXML
    public void initialize() {
        saDuJoErActualizarPuertos();
        estado.saDuJoErResultadoSeteoProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErR) -> saDuJoErComparar());
        estado.saDuJoErTarjetaProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErT) -> saDuJoErMostrar(saDuJoErT));
        estado.saDuJoErProyectoActualProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErP) -> saDuJoErComparar());
    }

    @FXML
    void saDuJoErActualizarPuertos() {
        List<SaDuJoErPuertoSerial.SaDuJoErInfo> saDuJoErPuertos;
        try {
            saDuJoErPuertos = tarjetas.saDuJoErListarPuertos();
        } catch (RuntimeException | UnsatisfiedLinkError saDuJoErE) {
            lblEstadoConexion.setText("No se pudieron listar los puertos USB: " + saDuJoErE.getMessage());
            return;
        }
        SaDuJoErPuertoSerial.SaDuJoErInfo saDuJoErElegido = cbPuerto.getValue();
        cbPuerto.getItems().setAll(saDuJoErPuertos);
        saDuJoErPuertos.stream().filter(saDuJoErP -> saDuJoErElegido != null && saDuJoErP.nombre().equals(saDuJoErElegido.nombre())).findFirst()
                .or(() -> saDuJoErPuertos.stream().findFirst())
                .ifPresent(cbPuerto::setValue);
        btnBuscar.setDisable(saDuJoErPuertos.isEmpty());
    }

    @FXML
    void saDuJoErBuscar() {
        SaDuJoErPuertoSerial.SaDuJoErInfo saDuJoErPuerto = cbPuerto.getValue();
        if (saDuJoErPuerto == null) {
            notificador.saDuJoErError("Elige el puerto USB de la tarjeta.");
            return;
        }
        LOG.info("[Interfaz] Botón {} pulsado ({}): solo lee", btnBuscar.getText(), saDuJoErPuerto.nombre());
        saDuJoErOcupado(true);
        saDuJoErFallo(null, null, null);
        lblEstadoConexion.setText("Leyendo la tarjeta en " + saDuJoErPuerto.nombre() + "… (unos segundos)");
        Task<SaDuJoErInfoTarjeta> saDuJoErTarea = new Task<>() {
            @Override
            protected SaDuJoErInfoTarjeta call() {
                return tarjetas.saDuJoErBuscar(saDuJoErPuerto.nombre(), saDuJoErM -> Platform.runLater(() -> lblEstadoConexion.setText(saDuJoErM)));
            }
        };
        saDuJoErTarea.setOnSucceeded(saDuJoErE -> {
            saDuJoErOcupado(false);
            SaDuJoErInfoTarjeta saDuJoErAntes = estado.saDuJoErTarjetaProperty().get();
            estado.saDuJoErTarjetaProperty().set(saDuJoErTarea.getValue());
            // Con el mismo resultado que antes JavaFX no avisa del cambio (InfoTarjeta es un record): sin esto
            // quedaba el último mensaje de progreso («Puerto 2: 0 receptoras») en vez del resumen (Prueba 9, T28).
            if (saDuJoErTarea.getValue().equals(saDuJoErAntes)) {
                saDuJoErMostrar(saDuJoErTarea.getValue());
            }
            LOG.info("[Interfaz] Buscar tarjeta terminó: {}", saDuJoErTarea.getValue().saDuJoErResumen().replace('\n', ' '));
            notificador.saDuJoErExito("Tarjeta encontrada: " + saDuJoErTarea.getValue().nombre());
        });
        saDuJoErTarea.setOnFailed(saDuJoErE -> {
            saDuJoErOcupado(false);
            estado.saDuJoErTarjetaProperty().set(null);
            String saDuJoErMsg = saDuJoErTarea.getException().getMessage();
            LOG.warn("[Interfaz] Buscar tarjeta falló: {}", saDuJoErMsg);
            lblEstadoConexion.setText("");
            saDuJoErFalloDeBusqueda(saDuJoErPuerto.nombre(), saDuJoErMsg);
        });
        Thread saDuJoErHilo = new Thread(saDuJoErTarea, "buscar-tarjeta");
        saDuJoErHilo.setDaemon(true);
        saDuJoErHilo.start();
    }

    /** La tarjeta de «Ups…» según lo que falló, con los pasos para arreglarlo. */
    private void saDuJoErFalloDeBusqueda(String saDuJoErPuerto, String saDuJoErMsg) {
        if (saDuJoErMsg != null && saDuJoErMsg.startsWith("No se pudo abrir")) {
            saDuJoErFallo("El puerto " + saDuJoErPuerto + " está ocupado", "Otro programa lo está usando, casi siempre NovaLCT.",
                    List.of("Cierra NovaLCT.", "Revisa el cable USB.", "Vuelve a pulsar Buscar."));
        } else if (saDuJoErMsg != null && saDuJoErMsg.startsWith("No respondió ninguna emisora")) {
            saDuJoErFallo("Ups, no se encuentra el procesador", "Nadie respondió en " + saDuJoErPuerto + ".",
                    List.of("Revisa que el cable USB esté bien conectado.", "Revisa que el procesador esté encendido.",
                            "Prueba otro puerto en la lista."));
        } else {
            saDuJoErFallo("Ups, no se pudo leer el procesador", saDuJoErMsg, List.of("Revisa el cable USB.", "Vuelve a pulsar Buscar."));
        }
    }

    private void saDuJoErFallo(String saDuJoErTitulo, String saDuJoErTexto, List<String> saDuJoErPasos) {
        boolean saDuJoErHay = saDuJoErTitulo != null;
        boxFallo.setVisible(saDuJoErHay);
        boxFallo.setManaged(saDuJoErHay);
        if (!saDuJoErHay) {
            return;
        }
        lblFalloTitulo.setText(saDuJoErTitulo);
        lblFalloTitulo.setGraphic(new FontIcon(Feather.ALERT_CIRCLE));
        lblFalloTexto.setText(saDuJoErTexto);
        boxFalloPasos.getChildren().setAll(saDuJoErPasos.stream().map(saDuJoErP -> {
            Label saDuJoErL = new Label("•  " + saDuJoErP);
            saDuJoErL.setWrapText(true);
            return saDuJoErL;
        }).toList());
    }

    private void saDuJoErOcupado(boolean saDuJoErSi) {
        btnBuscar.setDisable(saDuJoErSi);
        btnReintentar.setDisable(saDuJoErSi);
        btnActualizar.setDisable(saDuJoErSi);
        cbPuerto.setDisable(saDuJoErSi);
        progresoBuscar.setVisible(saDuJoErSi);
        progresoBuscar.setManaged(saDuJoErSi);
    }

    private void saDuJoErMostrar(SaDuJoErInfoTarjeta saDuJoErT) {
        boxResultado.setVisible(saDuJoErT != null);
        boxResultado.setManaged(saDuJoErT != null);
        if (saDuJoErT == null) {
            btnBuscar.setText("Buscar");
            return;
        }
        LOG.info("[Interfaz] Buscar no cambió la pantalla: envió la orden de descubrimiento (0x01000000 = 00) y leyó.");
        lblEstadoConexion.setText("Buscar no cambió la pantalla.");
        btnBuscar.setText("Actualizar");
        lblDetalle.setText(saDuJoErT.nombre() + " encontrada");
        lblDonde.setText("USB en " + saDuJoErT.puertoSerie() + " · datos leídos del procesador");
        // Lo que respondió el procesador, como en NovaLCT (nada inventado: lo que no se lee no se muestra).
        List<Node> saDuJoErDatos = new ArrayList<>();
        int[] saDuJoErPorPuerto = saDuJoErT.saDuJoErReceptorasPorPuerto();
        StringBuilder saDuJoErEnPuertos = new StringBuilder();
        for (int saDuJoErP = 0; saDuJoErP < saDuJoErPorPuerto.length; saDuJoErP++) {
            if (saDuJoErPorPuerto[saDuJoErP] > 0) {
                saDuJoErEnPuertos.append(saDuJoErEnPuertos.isEmpty() ? "" : " · ").append(saDuJoErPorPuerto[saDuJoErP]).append(" en P").append(saDuJoErP + 1);
            }
        }
        saDuJoErDatos.add(saDuJoErDato("Gabinetes", saDuJoErT.saDuJoErTotalReceptoras() == 0 ? "0" : saDuJoErEnPuertos.toString(), saDuJoErT.saDuJoErTotalReceptoras() == 0 ? "malo" : null));
        var saDuJoErTamanos = saDuJoErT.detalle().stream().flatMap(saDuJoErP -> saDuJoErP.receptoras().stream())
                .map(saDuJoErR -> saDuJoErR.ancho() + "×" + saDuJoErR.alto()).distinct().toList();
        if (!saDuJoErTamanos.isEmpty()) {
            saDuJoErDatos.add(saDuJoErDato("Cada gabinete", String.join(" / ", saDuJoErTamanos), null));
            long saDuJoErPx = saDuJoErT.detalle().stream().flatMap(saDuJoErP -> saDuJoErP.receptoras().stream()).mapToLong(saDuJoErR -> (long) saDuJoErR.ancho() * saDuJoErR.alto()).sum();
            saDuJoErDatos.add(saDuJoErDato("Píxeles en total", String.format("%,d", saDuJoErPx).replace(',', '.'), null));
        }
        if (saDuJoErT.brillo() >= 0) {
            saDuJoErDatos.add(saDuJoErDato("Brillo", saDuJoErT.brillo() + " %", null));
        }
        if (saDuJoErT.senal() != null) {
            saDuJoErDatos.add(saDuJoErDato("Cable de video (HDMI/DVI)", saDuJoErT.senal() ? "✓ Con señal" : "✗ Sin señal", saDuJoErT.senal() ? "bueno" : "malo"));
        }
        boxDatos.getChildren().setAll(saDuJoErDatos);
        lblConsejo.setVisible(!Boolean.FALSE.equals(saDuJoErT.senal()));
        lblConsejo.setManaged(!Boolean.FALSE.equals(saDuJoErT.senal()));
        if (saDuJoErT.saDuJoErTotalReceptoras() == 0) {
            saDuJoErFallo("El procesador no ve ningún gabinete", saDuJoErT.nombre() + " respondió, pero no hay receptoras en ningún puerto.",
                    List.of("Revisa el cable de red del procesador al primer gabinete.", "Revisa que los gabinetes tengan energía."));
        } else if (Boolean.FALSE.equals(saDuJoErT.senal())) {
            saDuJoErFallo("El procesador no recibe imagen", "El USB está bien, pero no llega señal por el cable HDMI/DVI de la PC al"
                    + " procesador. La pantalla LED se verá negra.", List.of("Revisa el cable HDMI/DVI entre la PC y el procesador.",
                    "En Windows, activa la segunda pantalla (Windows + P → Extender).", "Pulsa Actualizar para comprobar."));
        } else {
            saDuJoErFallo(null, null, null);
        }
        saDuJoErEquipos(saDuJoErT);
        saDuJoErComparar();
    }

    /** Compara lo que respondio con lo que espera el proyecto, puerto por puerto. */
    private void saDuJoErComparar() {
        boxComparacion.getChildren().clear();
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        // Se compara con la pantalla que se va a setear (el rango de «Setear a mano» o el proyecto enviado desde
        // Modo completo); la emisora del proyecto solo se revisa cuando viene de un proyecto.
        SaDuJoErResultadoPantalla saDuJoErR = estado.saDuJoErResultadoSeteoProperty().get();
        if (saDuJoErT == null || saDuJoErR == null) {
            return;
        }
        var saDuJoErProyecto = estado.saDuJoErOrigenSeteoProperty().get() == null ? null : estado.saDuJoErProyectoActualProperty().get();
        if (saDuJoErProyecto != null && saDuJoErProyecto.getEmisora() != null) {
            String saDuJoErEnProyecto = saDuJoErProyecto.getEmisora().getNombre();
            boolean saDuJoErIgual = saDuJoErEnProyecto != null && saDuJoErT.nombre() != null
                    && saDuJoErEnProyecto.replace(" ", "").toUpperCase().contains(saDuJoErT.nombre().replace(" ", "").toUpperCase());
            if (!saDuJoErIgual) {
                boxComparacion.getChildren().add(saDuJoErAviso("El proyecto dice " + saDuJoErEnProyecto + " y la tarjeta conectada es "
                        + saDuJoErT.nombre() + " (" + saDuJoErT.puertos() + " puertos). Elige la emisora correcta en el proyecto (Modo completo)."));
            }
        }
        int[] saDuJoErEsperado = saDuJoErR.saDuJoErGabinetesPorPuerto();
        int[] saDuJoErHay = saDuJoErT.saDuJoErReceptorasPorPuerto();
        if (saDuJoErEsperado.length > saDuJoErHay.length) {
            boxComparacion.getChildren().add(saDuJoErAlerta("El proyecto usa " + saDuJoErEsperado.length + " puertos y la emisora tiene "
                    + saDuJoErHay.length + ".", false));
        }
        for (int saDuJoErP = 0; saDuJoErP < Math.max(saDuJoErEsperado.length, saDuJoErHay.length); saDuJoErP++) {
            int saDuJoErE = saDuJoErP < saDuJoErEsperado.length ? saDuJoErEsperado[saDuJoErP] : 0;
            int saDuJoErH = saDuJoErP < saDuJoErHay.length ? saDuJoErHay[saDuJoErP] : 0;
            if (saDuJoErE == 0 && saDuJoErH == 0) {
                continue;
            }
            boolean saDuJoErOk = saDuJoErE == saDuJoErH;
            if (saDuJoErOk) {
                continue;     // solo se muestran los problemas
            }
            boxComparacion.getChildren().add(saDuJoErAlerta("Puerto " + (saDuJoErP + 1) + ": lo que vas a setear tiene " + saDuJoErE
                    + (saDuJoErE == 1 ? " gabinete" : " gabinetes") + " y " + (saDuJoErH == 1 ? "respondió 1 receptora" : "respondieron " + saDuJoErH + " receptoras")
                    + (saDuJoErOk ? "." : ". Revisa cables y energía, o ajusta el mapa."), saDuJoErOk));
        }
        saDuJoErSugerirSimulacion(saDuJoErT, saDuJoErR);
    }

    private void saDuJoErSugerirSimulacion(SaDuJoErInfoTarjeta saDuJoErT, SaDuJoErResultadoPantalla saDuJoErR) {
        if (estado.saDuJoErOrigenSeteoProperty().get() != null && saDuJoErT.saDuJoErTotalReceptoras() == 1 && saDuJoErR.recorrido().size() > 1) {
            boxComparacion.getChildren().add(saDuJoErAviso("Solo hay 1 gabinete conectado. En «3 Setear a mano» puedes simular la figura:"
                    + " eliges cuál gabinete de la figura es el real y la app setea solo ese."));
        }
    }

    private static VBox saDuJoErDato(String saDuJoErTitulo, String saDuJoErValor, String saDuJoErEstilo) {
        Label saDuJoErT = new Label(saDuJoErTitulo);
        saDuJoErT.getStyleClass().add("dato-titulo");
        Label saDuJoErV = new Label(saDuJoErValor);
        saDuJoErV.getStyleClass().add("dato-valor");
        VBox saDuJoErB = new VBox(2, saDuJoErT, saDuJoErV);
        saDuJoErB.getStyleClass().add("dato");
        if (saDuJoErEstilo != null) {
            saDuJoErB.getStyleClass().add(saDuJoErEstilo);
        }
        return saDuJoErB;
    }

    /** «Equipos encontrados»: la emisora y cada receptora que respondió (solo lectura). */
    private void saDuJoErEquipos(SaDuJoErInfoTarjeta saDuJoErT) {
        paneEquipos.setText("Equipos encontrados · 1 emisora, " + saDuJoErT.saDuJoErTotalReceptoras()
                + (saDuJoErT.saDuJoErTotalReceptoras() == 1 ? " receptora" : " receptoras"));
        tablaEquipos.getChildren().clear();
        String[] saDuJoErCab = {"Equipo", "Dónde", "Modelo", "Píxeles", "X, Y"};
        for (int saDuJoErC = 0; saDuJoErC < saDuJoErCab.length; saDuJoErC++) {
            Label saDuJoErL = new Label(saDuJoErCab[saDuJoErC]);
            saDuJoErL.getStyleClass().add("dato-titulo");
            tablaEquipos.add(saDuJoErL, saDuJoErC, 0);
        }
        int saDuJoErFila = 1;
        tablaEquipos.addRow(saDuJoErFila++, new Label("Emisora"), saDuJoErMono(saDuJoErT.puertoSerie()), new Label(saDuJoErT.nombre()),
                new Label(saDuJoErT.puertos() + " puertos"), new Label(""));
        for (SaDuJoErInfoTarjeta.SaDuJoErPuertoDetectado saDuJoErP : saDuJoErT.detalle()) {
            for (SaDuJoErInfoTarjeta.SaDuJoErReceptoraDetectada saDuJoErR : saDuJoErP.receptoras()) {
                tablaEquipos.addRow(saDuJoErFila++, new Label("Receptora " + String.format("#%03d", saDuJoErR.indice() + 1)),
                        saDuJoErMono("Puerto " + saDuJoErP.saDuJoErNumero()), saDuJoErMono("código " + saDuJoErR.modelo()), saDuJoErMono(saDuJoErR.ancho() + "×" + saDuJoErR.alto()),
                        saDuJoErMono(saDuJoErR.x() + ", " + saDuJoErR.y()));
            }
        }
    }

    private static Label saDuJoErMono(String saDuJoErTexto) {
        Label saDuJoErL = new Label(saDuJoErTexto);
        saDuJoErL.getStyleClass().add("mono");
        return saDuJoErL;
    }

    static Label saDuJoErAlerta(String saDuJoErTexto, boolean saDuJoErOk) {
        Label saDuJoErL = new Label(saDuJoErTexto, new FontIcon(saDuJoErOk ? Feather.CHECK_CIRCLE : Feather.ALERT_TRIANGLE));
        saDuJoErL.setWrapText(true);
        saDuJoErL.setMaxWidth(Double.MAX_VALUE);
        saDuJoErL.getStyleClass().addAll("alerta", saDuJoErOk ? "alerta-ok" : "alerta-error");
        return saDuJoErL;
    }

    static Label saDuJoErAviso(String saDuJoErTexto) {
        Label saDuJoErL = new Label(saDuJoErTexto, new FontIcon(Feather.INFO));
        saDuJoErL.setWrapText(true);
        saDuJoErL.setMaxWidth(Double.MAX_VALUE);
        saDuJoErL.getStyleClass().addAll("alerta", "alerta-aviso");
        return saDuJoErL;
    }
}
