package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.exception.NegocioException;
import com.ejemplo.pantallasled.model.Proyecto;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
import com.ejemplo.pantallasled.service.NovaLctService;
import com.ejemplo.pantallasled.ui.AbridorArchivos;
import com.ejemplo.pantallasled.ui.EscritorTeclado;
import com.ejemplo.pantallasled.ui.EstadoSesion;
import com.ejemplo.pantallasled.ui.Notificador;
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
public class NovaLctController {

    private static final int SEGUNDOS = 5;

    private final NovaLctService novaLct;
    private final EstadoSesion estado;
    private final EscritorTeclado escritor;
    private final Notificador notificador;
    private final AbridorArchivos abridor;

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
        Task<Optional<Path>> busqueda = new Task<>() {
            @Override
            protected Optional<Path> call() {
                return novaLct.ruta();
            }
        };
        busqueda.setOnSucceeded(e -> mostrarRuta(busqueda.getValue()));
        busqueda.setOnFailed(e -> mostrarRuta(Optional.empty()));
        Thread hilo = new Thread(busqueda, "buscar-novalct");
        hilo.setDaemon(true);
        hilo.start();

        lblCuenta.setText("Listo para escribir.");
        estado.resultadoActualProperty().addListener((o, a, r) -> cargarGrupos());
        cargarGrupos();
    }

    private void mostrarRuta(Optional<Path> ruta) {
        btnAbrir.setDisable(ruta.isEmpty());
        lblRuta.setText(ruta.map(p -> "Instalado: " + p)
                .orElse("No lo encontré en Archivos de programa. Si está instalado, usa \"Buscar NovaLCT.exe\"."));
    }

    private void cargarGrupos() {
        ResultadoPantalla r = estado.resultadoActualProperty().get();
        Proyecto p = estado.proyectoActualProperty().get();
        if (r == null || p == null) {
            return;
        }
        String elegido = cbGrupo.getValue();
        grupos.clear();
        grupos.put("Tamaño de la receptora: ancho " + r.gabinetePxX() + ", alto " + r.gabinetePxY(),
                List.of(String.valueOf(r.gabinetePxX()), String.valueOf(r.gabinetePxY())));
        grupos.put("Conexión de pantalla: columnas " + r.columnas() + ", filas " + r.filas(),
                List.of(String.valueOf(r.columnas()), String.valueOf(r.filas())));
        grupos.put("Resolución de la emisora: ancho " + r.resolucionX() + ", alto " + r.resolucionY(),
                List.of(String.valueOf(r.resolucionX()), String.valueOf(r.resolucionY())));
        grupos.put("Píxeles del módulo: X " + p.getModulo().getPixelesX() + ", Y " + p.getModulo().getPixelesY(),
                List.of(String.valueOf(p.getModulo().getPixelesX()), String.valueOf(p.getModulo().getPixelesY())));
        int indice = elegido == null ? 0 : List.copyOf(cbGrupo.getItems()).indexOf(elegido);
        cbGrupo.getItems().setAll(grupos.keySet());
        cbGrupo.getSelectionModel().select(Math.max(0, indice));
    }

    @FXML
    private void abrir() {
        try {
            novaLct.abrir();
            notificador.info("Abriendo NovaLCT...");
        } catch (NegocioException e) {
            notificador.error(e.getMessage());
        }
    }

    @FXML
    private void buscar() {
        FileChooser fc = new FileChooser();
        fc.setTitle("¿Dónde está NovaLCT.exe?");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Programa (*.exe)", "*.exe"));
        File f = fc.showOpenDialog(lblRuta.getScene().getWindow());
        if (f != null) {
            novaLct.guardarRuta(f.toPath());
            mostrarRuta(Optional.of(f.toPath()));
            notificador.exito("Ruta de NovaLCT guardada");
        }
    }

    @FXML
    private void carpeta() {
        abridor.abrir(novaLct.carpeta());
    }

    @FXML
    private void escribir() {
        List<String> valores = grupos.get(cbGrupo.getValue());
        if (valores == null) {
            return;
        }
        List<String> orden = new ArrayList<>(valores);
        if (chkInvertir.isSelected()) {
            java.util.Collections.reverse(orden);
        }
        btnEscribir.setDisable(true);
        int[] restante = {SEGUNDOS};
        lblCuenta.setText("Haz clic en el primer campo de NovaLCT... " + restante[0]);
        cuenta = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            restante[0]--;
            lblCuenta.setText(restante[0] > 0
                    ? "Haz clic en el primer campo de NovaLCT... " + restante[0]
                    : "Escribiendo " + String.join(", ", orden) + "...");
        }));
        cuenta.setCycleCount(SEGUNDOS);
        cuenta.setOnFinished(e -> escritor.escribir(orden, () -> {
            btnEscribir.setDisable(false);
            lblCuenta.setText("Listo: se escribieron " + String.join(", ", orden)
                    + ". Revisa los valores en NovaLCT y pulsa Enviar.");
        }));
        cuenta.play();
    }
}
