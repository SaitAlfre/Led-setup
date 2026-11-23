package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.exception.NegocioException;
import com.ejemplo.pantallasled.model.Proyecto;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
import com.ejemplo.pantallasled.service.CalculadoraPantalla;
import com.ejemplo.pantallasled.service.ProyectoService;
import com.ejemplo.pantallasled.ui.EstadoSesion;
import com.ejemplo.pantallasled.ui.Formatos;
import com.ejemplo.pantallasled.ui.Notificador;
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
public class ProyectosController {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ProyectoService proyectos;
    private final CalculadoraPantalla calculadora;
    private final EstadoSesion estado;
    private final Notificador notificador;

    @FXML private TextField txtBuscar;
    @FXML private TableView<Proyecto> tabla;
    @FXML private Button btnAbrir;
    @FXML private Button btnDuplicar;
    @FXML private Button btnEliminar;

    @FXML
    public void initialize() {
        tabla.getColumns().setAll(List.of(
                columna("Nombre", Proyecto::getNombre),
                columna("Cliente", p -> p.getCliente() == null ? "" : p.getCliente()),
                columna("Módulo", p -> p.getModulo().getNombre()),
                columna("Medida real", p -> {
                    ResultadoPantalla r = calculadora.calcular(p);
                    return Formatos.dos(r.anchoRealM()) + " x " + Formatos.dos(r.altoRealM()) + " m";
                }),
                columna("Resolución", p -> {
                    ResultadoPantalla r = calculadora.calcular(p);
                    return r.resolucionX() + " x " + r.resolucionY();
                }),
                columna("Emisora", p -> p.getEmisora().getNombre()),
                columna("Actualizado", p -> p.getActualizado() == null ? "" : p.getActualizado().format(FECHA))));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setRowFactory(t -> {
            TableRow<Proyecto> fila = new TableRow<>();
            fila.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !fila.isEmpty()) {
                    estado.abrir(fila.getItem());
                }
            });
            return fila;
        });
        var sinSeleccion = tabla.getSelectionModel().selectedItemProperty().isNull();
        btnAbrir.disableProperty().bind(sinSeleccion);
        btnDuplicar.disableProperty().bind(sinSeleccion);
        btnEliminar.disableProperty().bind(sinSeleccion);

        txtBuscar.textProperty().addListener((o, a, b) -> recargar());
        estado.versionProyectosProperty().addListener((o, a, b) -> recargar());
        estado.versionCatalogoProperty().addListener((o, a, b) -> recargar());
        recargar();
    }

    private void recargar() {
        tabla.getItems().setAll(proyectos.listar(txtBuscar.getText()));
    }

    private static TableColumn<Proyecto, String> columna(String titulo, Function<Proyecto, String> valor) {
        TableColumn<Proyecto, String> c = new TableColumn<>(titulo);
        c.setCellValueFactory(d -> new ReadOnlyStringWrapper(valor.apply(d.getValue())));
        return c;
    }

    @FXML
    private void abrir() {
        Proyecto p = tabla.getSelectionModel().getSelectedItem();
        if (p != null) {
            estado.abrir(p);
        }
    }

    @FXML
    private void duplicar() {
        Proyecto p = tabla.getSelectionModel().getSelectedItem();
        if (p == null) {
            return;
        }
        Proyecto copia = proyectos.duplicar(p);
        recargar();
        tabla.getSelectionModel().select(copia);
        notificador.exito("Se creó \"" + copia.getNombre() + "\"");
    }

    @FXML
    private void eliminar() {
        Proyecto p = tabla.getSelectionModel().getSelectedItem();
        if (p == null || !notificador.confirmar("Eliminar proyecto",
                "Se borrara \"" + p.getNombre() + "\". Esta acción no se puede deshacer.")) {
            return;
        }
        try {
            proyectos.eliminar(p);
            estado.proyectosCambio();
            notificador.exito("Proyecto eliminado");
        } catch (NegocioException e) {
            notificador.error(e.getMessage());
        }
    }
}
