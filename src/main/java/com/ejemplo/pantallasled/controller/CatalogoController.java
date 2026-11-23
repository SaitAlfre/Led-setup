package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.exception.NegocioException;
import com.ejemplo.pantallasled.model.Ambiente;
import com.ejemplo.pantallasled.model.Modulo;
import com.ejemplo.pantallasled.model.TarjetaEmisora;
import com.ejemplo.pantallasled.model.TarjetaReceptora;
import com.ejemplo.pantallasled.service.CatalogoService;
import com.ejemplo.pantallasled.service.NovaLctService;
import com.ejemplo.pantallasled.ui.EstadoSesion;
import com.ejemplo.pantallasled.ui.Formatos;
import com.ejemplo.pantallasled.ui.Notificador;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.List;
import java.util.function.Function;

/** CRUD del catalogo (modulos, emisoras y receptoras) con tabla + formulario. */
@Component
@RequiredArgsConstructor
public class CatalogoController {

    private final CatalogoService catalogo;
    private final EstadoSesion estado;
    private final Notificador notificador;
    private final NovaLctService novaLct;

    // modulos
    @FXML private TableView<Modulo> tablaModulo;
    @FXML private Label lblFormModulo;
    @FXML private Button btnEliminarModulo;
    @FXML private TextField mNombre, mPitch, mAncho, mAlto, mPxX, mPxY, mEscaneo, mChip, mMax, mProm, mPeso, mBrillo;
    @FXML private ComboBox<Ambiente> mAmbiente;
    @FXML private TextField mArchivo;
    // emisoras
    @FXML private TableView<TarjetaEmisora> tablaEmisora;
    @FXML private Label lblFormEmisora;
    @FXML private Button btnEliminarEmisora;
    @FXML private TextField eNombre, ePuertos, eCapacidad, eAncho, eAlto, eEntradas;
    // receptoras
    @FXML private TableView<TarjetaReceptora> tablaReceptora;
    @FXML private Label lblFormReceptora;
    @FXML private Button btnEliminarReceptora;
    @FXML private TextField rNombre, rAncho, rAlto;

    private Modulo modulo;
    private TarjetaEmisora emisora;
    private TarjetaReceptora receptora;

    @FXML
    public void initialize() {
        mAmbiente.getItems().setAll(Ambiente.values());

        tablaModulo.getColumns().setAll(List.of(
                col("Nombre", Modulo::getNombre),
                col("Pitch", m -> Formatos.uno(m.getPitch()) + " mm"),
                col("Medida", m -> m.getAnchoMm() + " x " + m.getAltoMm() + " mm"),
                col("Píxeles", m -> m.getPixelesX() + " x " + m.getPixelesY()),
                col("Escaneo", Modulo::getEscaneo),
                col("Chip", Modulo::getChip),
                col("Max / prom.", m -> Formatos.uno(m.getConsumoMaxW()) + " / " + Formatos.uno(m.getConsumoPromW()) + " W")));
        tablaEmisora.getColumns().setAll(List.of(
                col("Nombre", TarjetaEmisora::getNombre),
                col("Puertos", t -> String.valueOf(t.getPuertos())),
                col("Capacidad", t -> Formatos.entero(t.getCapacidadPixeles()) + " px"),
                col("Máximo", t -> t.getAnchoMax() + " x " + t.getAltoMax()),
                col("Entradas", t -> t.getEntradas() == null ? "" : t.getEntradas())));
        tablaReceptora.getColumns().setAll(List.of(
                col("Nombre", TarjetaReceptora::getNombre),
                col("Ancho máximo", t -> t.getAnchoMax() + " px"),
                col("Alto máximo", t -> t.getAltoMax() + " px")));
        for (TableView<?> t : List.of(tablaModulo, tablaEmisora, tablaReceptora)) {
            t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        }

        tablaModulo.getSelectionModel().selectedItemProperty().addListener((o, a, m) -> { if (m != null) mostrar(m); });
        tablaEmisora.getSelectionModel().selectedItemProperty().addListener((o, a, t) -> { if (t != null) mostrar(t); });
        tablaReceptora.getSelectionModel().selectedItemProperty().addListener((o, a, t) -> { if (t != null) mostrar(t); });

        recargar();
        nuevoModulo();
        nuevoEmisora();
        nuevoReceptora();
    }

    private void recargar() {
        tablaModulo.getItems().setAll(catalogo.listarModulos());
        tablaEmisora.getItems().setAll(catalogo.listarEmisoras());
        tablaReceptora.getItems().setAll(catalogo.listarReceptoras());
    }

    private static <T> TableColumn<T, String> col(String titulo, Function<T, String> valor) {
        TableColumn<T, String> c = new TableColumn<>(titulo);
        c.setCellValueFactory(d -> new ReadOnlyStringWrapper(valor.apply(d.getValue())));
        return c;
    }

    // ------------------------------------------------------------ modulos

    private void mostrar(Modulo m) {
        modulo = m;
        lblFormModulo.setText("Editar " + m.getNombre());
        btnEliminarModulo.setDisable(false);
        mNombre.setText(m.getNombre());
        mAmbiente.setValue(m.getAmbiente());
        mPitch.setText(num(m.getPitch()));
        mAncho.setText(String.valueOf(m.getAnchoMm()));
        mAlto.setText(String.valueOf(m.getAltoMm()));
        mPxX.setText(String.valueOf(m.getPixelesX()));
        mPxY.setText(String.valueOf(m.getPixelesY()));
        mEscaneo.setText(m.getEscaneo());
        mChip.setText(m.getChip());
        mMax.setText(num(m.getConsumoMaxW()));
        mProm.setText(num(m.getConsumoPromW()));
        mPeso.setText(num(m.getPesoKg()));
        mBrillo.setText(String.valueOf(m.getBrilloNits()));
        mArchivo.setText(m.getArchivoNovaLct() == null ? "" : m.getArchivoNovaLct());
    }

    @FXML
    private void nuevoModulo() {
        modulo = null;
        tablaModulo.getSelectionModel().clearSelection();
        lblFormModulo.setText("Nuevo módulo");
        btnEliminarModulo.setDisable(true);
        for (TextField t : List.of(mNombre, mPitch, mAncho, mAlto, mPxX, mPxY, mEscaneo, mChip, mMax, mProm, mPeso, mBrillo, mArchivo)) {
            t.clear();
        }
        mAmbiente.setValue(Ambiente.INTERIOR);
    }

    @FXML
    private void guardarModulo() {
        try {
            Modulo m = Modulo.builder()
                    .id(modulo == null ? null : modulo.getId())
                    .nombre(mNombre.getText())
                    .ambiente(mAmbiente.getValue())
                    .pitch(decimal(mPitch, "El pitch"))
                    .anchoMm(entero(mAncho, "El ancho"))
                    .altoMm(entero(mAlto, "El alto"))
                    .pixelesX(entero(mPxX, "Píxeles en X"))
                    .pixelesY(entero(mPxY, "Píxeles en Y"))
                    .escaneo(mEscaneo.getText())
                    .chip(mChip.getText())
                    .consumoMaxW(decimal(mMax, "El consumo máximo"))
                    .consumoPromW(decimal(mProm, "El consumo promedio"))
                    .pesoKg(decimal(mPeso, "El peso"))
                    .brilloNits(entero(mBrillo, "El brillo"))
                    .archivoNovaLct(mArchivo.getText().isBlank() ? null : mArchivo.getText())
                    .build();
            Modulo guardado = catalogo.guardar(m);
            despuesDeGuardar(guardado.getNombre());
            tablaModulo.getItems().stream().filter(guardado::equals).findFirst()
                    .ifPresent(x -> tablaModulo.getSelectionModel().select(x));
        } catch (NegocioException e) {
            notificador.error(e.getMessage());
        }
    }

    @FXML
    private void elegirArchivoModulo() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Archivo de configuración de NovaLCT");
        fc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Configuración de receptora (*.rcfgx, *.rcfg)", "*.rcfgx", "*.rcfg"),
                new FileChooser.ExtensionFilter("Todos los archivos", "*.*"));
        File f = fc.showOpenDialog(mArchivo.getScene().getWindow());
        if (f == null) {
            return;
        }
        try {
            String nombre = mNombre.getText().isBlank() ? "modulo" : mNombre.getText();
            mArchivo.setText(novaLct.guardarArchivo(f, nombre));
            notificador.info("Archivo copiado. Pulsa Guardar para asociarlo al módulo.");
        } catch (NegocioException e) {
            notificador.error(e.getMessage());
        }
    }

    @FXML
    private void quitarArchivoModulo() {
        mArchivo.clear();
    }

    @FXML
    private void eliminarModulo() {
        if (modulo != null && confirmar(modulo.getNombre())) {
            borrar(() -> catalogo.eliminar(modulo), this::nuevoModulo);
        }
    }

    // ------------------------------------------------------------ emisoras

    private void mostrar(TarjetaEmisora t) {
        emisora = t;
        lblFormEmisora.setText("Editar " + t.getNombre());
        btnEliminarEmisora.setDisable(false);
        eNombre.setText(t.getNombre());
        ePuertos.setText(String.valueOf(t.getPuertos()));
        eCapacidad.setText(String.valueOf(t.getCapacidadPixeles()));
        eAncho.setText(String.valueOf(t.getAnchoMax()));
        eAlto.setText(String.valueOf(t.getAltoMax()));
        eEntradas.setText(t.getEntradas());
    }

    @FXML
    private void nuevoEmisora() {
        emisora = null;
        tablaEmisora.getSelectionModel().clearSelection();
        lblFormEmisora.setText("Nueva tarjeta emisora");
        btnEliminarEmisora.setDisable(true);
        for (TextField t : List.of(eNombre, ePuertos, eCapacidad, eAncho, eAlto, eEntradas)) {
            t.clear();
        }
    }

    @FXML
    private void guardarEmisora() {
        try {
            TarjetaEmisora t = TarjetaEmisora.builder()
                    .id(emisora == null ? null : emisora.getId())
                    .nombre(eNombre.getText())
                    .puertos(entero(ePuertos, "Los puertos"))
                    .capacidadPixeles(entero(eCapacidad, "La capacidad"))
                    .anchoMax(entero(eAncho, "El ancho máximo"))
                    .altoMax(entero(eAlto, "El alto máximo"))
                    .entradas(eEntradas.getText())
                    .build();
            TarjetaEmisora guardada = catalogo.guardar(t);
            despuesDeGuardar(guardada.getNombre());
            tablaEmisora.getItems().stream().filter(guardada::equals).findFirst()
                    .ifPresent(x -> tablaEmisora.getSelectionModel().select(x));
        } catch (NegocioException e) {
            notificador.error(e.getMessage());
        }
    }

    @FXML
    private void eliminarEmisora() {
        if (emisora != null && confirmar(emisora.getNombre())) {
            borrar(() -> catalogo.eliminar(emisora), this::nuevoEmisora);
        }
    }

    // ------------------------------------------------------------ receptoras

    private void mostrar(TarjetaReceptora t) {
        receptora = t;
        lblFormReceptora.setText("Editar " + t.getNombre());
        btnEliminarReceptora.setDisable(false);
        rNombre.setText(t.getNombre());
        rAncho.setText(String.valueOf(t.getAnchoMax()));
        rAlto.setText(String.valueOf(t.getAltoMax()));
    }

    @FXML
    private void nuevoReceptora() {
        receptora = null;
        tablaReceptora.getSelectionModel().clearSelection();
        lblFormReceptora.setText("Nueva tarjeta receptora");
        btnEliminarReceptora.setDisable(true);
        for (TextField t : List.of(rNombre, rAncho, rAlto)) {
            t.clear();
        }
    }

    @FXML
    private void guardarReceptora() {
        try {
            TarjetaReceptora t = TarjetaReceptora.builder()
                    .id(receptora == null ? null : receptora.getId())
                    .nombre(rNombre.getText())
                    .anchoMax(entero(rAncho, "El ancho máximo"))
                    .altoMax(entero(rAlto, "El alto máximo"))
                    .build();
            TarjetaReceptora guardada = catalogo.guardar(t);
            despuesDeGuardar(guardada.getNombre());
            tablaReceptora.getItems().stream().filter(guardada::equals).findFirst()
                    .ifPresent(x -> tablaReceptora.getSelectionModel().select(x));
        } catch (NegocioException e) {
            notificador.error(e.getMessage());
        }
    }

    @FXML
    private void eliminarReceptora() {
        if (receptora != null && confirmar(receptora.getNombre())) {
            borrar(() -> catalogo.eliminar(receptora), this::nuevoReceptora);
        }
    }

    // ------------------------------------------------------------ comunes

    private void despuesDeGuardar(String nombre) {
        recargar();
        estado.catalogoCambio();
        notificador.exito(nombre + " guardado en el catálogo");
    }

    private boolean confirmar(String nombre) {
        return notificador.confirmar("Eliminar del catálogo", "Se borrara " + nombre + " del catálogo.");
    }

    private void borrar(Runnable accion, Runnable despues) {
        try {
            accion.run();
            recargar();
            despues.run();
            estado.catalogoCambio();
            notificador.exito("Eliminado del catálogo");
        } catch (NegocioException e) {
            notificador.error(e.getMessage());
        }
    }

    private static String num(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    private static double decimal(TextField t, String campo) {
        try {
            return Double.parseDouble(t.getText().trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new NegocioException(campo + " debe ser un número");
        }
    }

    private static int entero(TextField t, String campo) {
        try {
            return Integer.parseInt(t.getText().trim().replace(".", "").replace(" ", ""));
        } catch (NumberFormatException e) {
            throw new NegocioException(campo + " debe ser un número entero");
        }
    }
}
