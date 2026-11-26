package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.exception.SaDuJoErNegocioException;
import com.ejemplo.pantallasled.model.SaDuJoErProyecto;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
import com.ejemplo.pantallasled.service.SaDuJoErNovaLctService;
import com.ejemplo.pantallasled.ui.SaDuJoErAbridorArchivos;
import com.ejemplo.pantallasled.ui.SaDuJoErEscritorTeclado;
import com.ejemplo.pantallasled.ui.SaDuJoErEstadoSesion;
import com.ejemplo.pantallasled.ui.SaDuJoErNotificador;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Barra de NovaLCT en la pestaña de pasos: abrir el programa y el robot que rellena valores. */
@Component
@RequiredArgsConstructor
public class SaDuJoErNovaLctController {

    private static final int SEGUNDOS = 5;

    private final SaDuJoErNovaLctService novaLct;
    private final SaDuJoErEstadoSesion estado;
    private final SaDuJoErEscritorTeclado escritor;
    private final SaDuJoErNotificador notificador;
    private final SaDuJoErAbridorArchivos abridor;

    @FXML private Label lblRuta;
    @FXML private Button btnAbrir;
    @FXML private ComboBox<String> cbGrupo;
    @FXML private CheckBox chkInvertir;
    @FXML private Button btnEscribir;
    @FXML private Label lblCuenta;

    private final Map<String, List<String>> grupos = new LinkedHashMap<>();
    private Timeline cuenta;

    @FXML
    public void initialize() {
        lblRuta.setText("Buscando NovaLCT...");
        btnAbrir.setDisable(true);
        // La busqueda revisa carpetas del disco: se hace en segundo plano para no trabar la ventana
        Task<Optional<Path>> saDuJoErBusqueda = new Task<>() {
            @Override
            protected Optional<Path> call() {
                return novaLct.saDuJoErRuta();
            }
        };
        saDuJoErBusqueda.setOnSucceeded(saDuJoErE -> saDuJoErMostrarRuta(saDuJoErBusqueda.getValue()));
        saDuJoErBusqueda.setOnFailed(saDuJoErE -> saDuJoErMostrarRuta(Optional.empty()));
        Thread saDuJoErHilo = new Thread(saDuJoErBusqueda, "buscar-novalct");
        saDuJoErHilo.setDaemon(true);
        saDuJoErHilo.start();

        lblCuenta.setText("Listo para escribir.");
        estado.saDuJoErResultadoActualProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErR) -> saDuJoErCargarGrupos());
        saDuJoErCargarGrupos();
    }

    private void saDuJoErMostrarRuta(Optional<Path> saDuJoErRuta) {
        btnAbrir.setDisable(saDuJoErRuta.isEmpty());
        lblRuta.setText(saDuJoErRuta.map(saDuJoErP -> "Instalado: " + saDuJoErP)
                .orElse("No lo encontré en Archivos de programa. Si está instalado, usa \"Buscar NovaLCT.exe\"."));
    }

    private void saDuJoErCargarGrupos() {
        SaDuJoErResultadoPantalla saDuJoErR = estado.saDuJoErResultadoActualProperty().get();
        SaDuJoErProyecto saDuJoErP = estado.saDuJoErProyectoActualProperty().get();
        if (saDuJoErR == null || saDuJoErP == null) {
            return;
        }
        String saDuJoErElegido = cbGrupo.getValue();
        grupos.clear();
        grupos.put("Tamaño de la receptora: ancho " + saDuJoErR.gabinetePxX() + ", alto " + saDuJoErR.gabinetePxY(),
                List.of(String.valueOf(saDuJoErR.gabinetePxX()), String.valueOf(saDuJoErR.gabinetePxY())));
        grupos.put("Conexión de pantalla: columnas " + saDuJoErR.columnas() + ", filas " + saDuJoErR.filas(),
                List.of(String.valueOf(saDuJoErR.columnas()), String.valueOf(saDuJoErR.filas())));
        grupos.put("Resolución de la emisora: ancho " + saDuJoErR.resolucionX() + ", alto " + saDuJoErR.resolucionY(),
                List.of(String.valueOf(saDuJoErR.resolucionX()), String.valueOf(saDuJoErR.resolucionY())));
        grupos.put("Píxeles del módulo: X " + saDuJoErP.getModulo().getPixelesX() + ", Y " + saDuJoErP.getModulo().getPixelesY(),
                List.of(String.valueOf(saDuJoErP.getModulo().getPixelesX()), String.valueOf(saDuJoErP.getModulo().getPixelesY())));
        int saDuJoErIndice = saDuJoErElegido == null ? 0 : List.copyOf(cbGrupo.getItems()).indexOf(saDuJoErElegido);
        cbGrupo.getItems().setAll(grupos.keySet());
        cbGrupo.getSelectionModel().select(Math.max(0, saDuJoErIndice));
    }

    @FXML
    private void saDuJoErAbrir() {
        try {
            novaLct.saDuJoErAbrir();
            notificador.saDuJoErInfo("Abriendo NovaLCT...");
        } catch (SaDuJoErNegocioException saDuJoErE) {
            notificador.saDuJoErError(saDuJoErE.getMessage());
        }
    }

    @FXML
    private void saDuJoErBuscar() {
        FileChooser saDuJoErFc = new FileChooser();
        saDuJoErFc.setTitle("¿Dónde está NovaLCT.exe?");
        saDuJoErFc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Programa (*.exe)", "*.exe"));
        File saDuJoErF = saDuJoErFc.showOpenDialog(lblRuta.getScene().getWindow());
        if (saDuJoErF != null) {
            novaLct.saDuJoErGuardarRuta(saDuJoErF.toPath());
            saDuJoErMostrarRuta(Optional.of(saDuJoErF.toPath()));
            notificador.saDuJoErExito("Ruta de NovaLCT guardada");
        }
    }

    @FXML
    private void saDuJoErCarpeta() {
        abridor.saDuJoErAbrir(novaLct.saDuJoErCarpeta());
    }

    @FXML
    private void saDuJoErEscribir() {
        List<String> saDuJoErValores = grupos.get(cbGrupo.getValue());
        if (saDuJoErValores == null) {
            return;
        }
        List<String> saDuJoErOrden = new ArrayList<>(saDuJoErValores);
        if (chkInvertir.isSelected()) {
            java.util.Collections.reverse(saDuJoErOrden);
        }
        btnEscribir.setDisable(true);
        int[] saDuJoErRestante = {SEGUNDOS};
        lblCuenta.setText("Haz clic en el primer campo de NovaLCT... " + saDuJoErRestante[0]);
        cuenta = new Timeline(new KeyFrame(Duration.seconds(1), saDuJoErE -> {
            saDuJoErRestante[0]--;
            lblCuenta.setText(saDuJoErRestante[0] > 0
                    ? "Haz clic en el primer campo de NovaLCT... " + saDuJoErRestante[0]
                    : "Escribiendo " + String.join(", ", saDuJoErOrden) + "...");
        }));
        cuenta.setCycleCount(SEGUNDOS);
        cuenta.setOnFinished(saDuJoErE -> escritor.saDuJoErEscribir(saDuJoErOrden, () -> {
            btnEscribir.setDisable(false);
            lblCuenta.setText("Listo: se escribieron " + String.join(", ", saDuJoErOrden)
                    + ". Revisa los valores en NovaLCT y pulsa Enviar.");
        }));
        cuenta.play();
    }
}
