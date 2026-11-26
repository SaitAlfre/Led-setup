package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.exception.SaDuJoErNegocioException;
import com.ejemplo.pantallasled.model.SaDuJoErProyecto;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
import com.ejemplo.pantallasled.service.SaDuJoErCalculadoraPantalla;
import com.ejemplo.pantallasled.service.SaDuJoErProyectoService;
import com.ejemplo.pantallasled.ui.SaDuJoErEstadoSesion;
import com.ejemplo.pantallasled.ui.SaDuJoErFormatos;
import com.ejemplo.pantallasled.ui.SaDuJoErNotificador;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;

@Component
@RequiredArgsConstructor
public class SaDuJoErProyectosController {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final SaDuJoErProyectoService proyectos;
    private final SaDuJoErCalculadoraPantalla calculadora;
    private final SaDuJoErEstadoSesion estado;
    private final SaDuJoErNotificador notificador;

    @FXML private TextField txtBuscar;
    @FXML private TableView<SaDuJoErProyecto> tabla;
    @FXML private Button btnAbrir;
    @FXML private Button btnDuplicar;
    @FXML private Button btnEliminar;

    @FXML
    public void initialize() {
        tabla.getColumns().setAll(List.of(
                saDuJoErColumna("Nombre", SaDuJoErProyecto::getNombre),
                saDuJoErColumna("Cliente", saDuJoErP -> saDuJoErP.getCliente() == null ? "" : saDuJoErP.getCliente()),
                saDuJoErColumna("Módulo", saDuJoErP -> saDuJoErP.getModulo().getNombre()),
                saDuJoErColumna("Medida real", saDuJoErP -> {
                    SaDuJoErResultadoPantalla saDuJoErR = calculadora.saDuJoErCalcular(saDuJoErP);
                    return SaDuJoErFormatos.saDuJoErDos(saDuJoErR.anchoRealM()) + " x " + SaDuJoErFormatos.saDuJoErDos(saDuJoErR.altoRealM()) + " m";
                }),
                saDuJoErColumna("Resolución", saDuJoErP -> {
                    SaDuJoErResultadoPantalla saDuJoErR = calculadora.saDuJoErCalcular(saDuJoErP);
                    return saDuJoErR.resolucionX() + " x " + saDuJoErR.resolucionY();
                }),
                saDuJoErColumna("Emisora", saDuJoErP -> saDuJoErP.getEmisora().getNombre()),
                saDuJoErColumna("Actualizado", saDuJoErP -> saDuJoErP.getActualizado() == null ? "" : saDuJoErP.getActualizado().format(FECHA))));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setRowFactory(saDuJoErT -> {
            TableRow<SaDuJoErProyecto> saDuJoErFila = new TableRow<>();
            saDuJoErFila.setOnMouseClicked(saDuJoErE -> {
                if (saDuJoErE.getClickCount() == 2 && !saDuJoErFila.isEmpty()) {
                    estado.saDuJoErAbrir(saDuJoErFila.getItem());
                }
            });
            return saDuJoErFila;
        });
        var saDuJoErSinSeleccion = tabla.getSelectionModel().selectedItemProperty().isNull();
        btnAbrir.disableProperty().bind(saDuJoErSinSeleccion);
        btnDuplicar.disableProperty().bind(saDuJoErSinSeleccion);
        btnEliminar.disableProperty().bind(saDuJoErSinSeleccion);

        txtBuscar.textProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErRecargar());
        estado.saDuJoErVersionProyectosProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErRecargar());
        estado.saDuJoErVersionCatalogoProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErRecargar());
        saDuJoErRecargar();
    }

    private void saDuJoErRecargar() {
        tabla.getItems().setAll(proyectos.saDuJoErListar(txtBuscar.getText()));
    }

    private static TableColumn<SaDuJoErProyecto, String> saDuJoErColumna(String saDuJoErTitulo, Function<SaDuJoErProyecto, String> saDuJoErValor) {
        TableColumn<SaDuJoErProyecto, String> saDuJoErC = new TableColumn<>(saDuJoErTitulo);
        saDuJoErC.setCellValueFactory(saDuJoErD -> new ReadOnlyStringWrapper(saDuJoErValor.apply(saDuJoErD.getValue())));
        return saDuJoErC;
    }

    @FXML
    private void saDuJoErAbrir() {
        SaDuJoErProyecto saDuJoErP = tabla.getSelectionModel().getSelectedItem();
        if (saDuJoErP != null) {
            estado.saDuJoErAbrir(saDuJoErP);
        }
    }

    @FXML
    private void saDuJoErDuplicar() {
        SaDuJoErProyecto saDuJoErP = tabla.getSelectionModel().getSelectedItem();
        if (saDuJoErP == null) {
            return;
        }
        SaDuJoErProyecto saDuJoErCopia = proyectos.saDuJoErDuplicar(saDuJoErP);
        saDuJoErRecargar();
        tabla.getSelectionModel().select(saDuJoErCopia);
        notificador.saDuJoErExito("Se creó \"" + saDuJoErCopia.getNombre() + "\"");
    }

    @FXML
    private void saDuJoErEliminar() {
        SaDuJoErProyecto saDuJoErP = tabla.getSelectionModel().getSelectedItem();
        if (saDuJoErP == null || !notificador.saDuJoErConfirmar("Eliminar proyecto",
                "Se borrara \"" + saDuJoErP.getNombre() + "\". Esta acción no se puede deshacer.")) {
            return;
        }
        try {
            proyectos.saDuJoErEliminar(saDuJoErP);
            estado.saDuJoErProyectosCambio();
            notificador.saDuJoErExito("Proyecto eliminado");
        } catch (SaDuJoErNegocioException saDuJoErE) {
            notificador.saDuJoErError(saDuJoErE.getMessage());
        }
    }
}
