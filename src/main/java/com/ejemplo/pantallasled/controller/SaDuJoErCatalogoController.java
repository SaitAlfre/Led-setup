package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.exception.SaDuJoErNegocioException;
import com.ejemplo.pantallasled.model.SaDuJoErAmbiente;
import com.ejemplo.pantallasled.model.SaDuJoErModulo;
import com.ejemplo.pantallasled.model.SaDuJoErTarjetaEmisora;
import com.ejemplo.pantallasled.model.SaDuJoErTarjetaReceptora;
import com.ejemplo.pantallasled.service.SaDuJoErCatalogoService;
import com.ejemplo.pantallasled.service.SaDuJoErNovaLctService;
import com.ejemplo.pantallasled.ui.SaDuJoErEstadoSesion;
import com.ejemplo.pantallasled.ui.SaDuJoErFormatos;
import com.ejemplo.pantallasled.ui.SaDuJoErNotificador;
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
public class SaDuJoErCatalogoController {

    private final SaDuJoErCatalogoService catalogo;
    private final SaDuJoErEstadoSesion estado;
    private final SaDuJoErNotificador notificador;
    private final SaDuJoErNovaLctService novaLct;

    // modulos
    @FXML private TableView<SaDuJoErModulo> tablaModulo;
    @FXML private Label lblFormModulo;
    @FXML private Button btnEliminarModulo;
    @FXML private TextField mNombre, mPitch, mAncho, mAlto, mPxX, mPxY, mEscaneo, mChip, mMax, mProm, mPeso, mBrillo;
    @FXML private ComboBox<SaDuJoErAmbiente> mAmbiente;
    @FXML private TextField mArchivo;
    // emisoras
    @FXML private TableView<SaDuJoErTarjetaEmisora> tablaEmisora;
    @FXML private Label lblFormEmisora;
    @FXML private Button btnEliminarEmisora;
    @FXML private TextField eNombre, ePuertos, eCapacidad, eAncho, eAlto, eEntradas;
    // receptoras
    @FXML private TableView<SaDuJoErTarjetaReceptora> tablaReceptora;
    @FXML private Label lblFormReceptora;
    @FXML private Button btnEliminarReceptora;
    @FXML private TextField rNombre, rAncho, rAlto;

    private SaDuJoErModulo modulo;
    private SaDuJoErTarjetaEmisora emisora;
    private SaDuJoErTarjetaReceptora receptora;

    @FXML
    public void initialize() {
        mAmbiente.getItems().setAll(SaDuJoErAmbiente.values());

        tablaModulo.getColumns().setAll(List.of(
                saDuJoErCol("Nombre", SaDuJoErModulo::getNombre),
                saDuJoErCol("Pitch", saDuJoErM -> SaDuJoErFormatos.saDuJoErUno(saDuJoErM.getPitch()) + " mm"),
                saDuJoErCol("Medida", saDuJoErM -> saDuJoErM.getAnchoMm() + " x " + saDuJoErM.getAltoMm() + " mm"),
                saDuJoErCol("Píxeles", saDuJoErM -> saDuJoErM.getPixelesX() + " x " + saDuJoErM.getPixelesY()),
                saDuJoErCol("Escaneo", SaDuJoErModulo::getEscaneo),
                saDuJoErCol("Chip", SaDuJoErModulo::getChip),
                saDuJoErCol("Max / prom.", saDuJoErM -> SaDuJoErFormatos.saDuJoErUno(saDuJoErM.getConsumoMaxW()) + " / " + SaDuJoErFormatos.saDuJoErUno(saDuJoErM.getConsumoPromW()) + " W")));
        tablaEmisora.getColumns().setAll(List.of(
                saDuJoErCol("Nombre", SaDuJoErTarjetaEmisora::getNombre),
                saDuJoErCol("Puertos", saDuJoErT -> String.valueOf(saDuJoErT.getPuertos())),
                saDuJoErCol("Capacidad", saDuJoErT -> SaDuJoErFormatos.saDuJoErEntero(saDuJoErT.getCapacidadPixeles()) + " px"),
                saDuJoErCol("Máximo", saDuJoErT -> saDuJoErT.getAnchoMax() + " x " + saDuJoErT.getAltoMax()),
                saDuJoErCol("Entradas", saDuJoErT -> saDuJoErT.getEntradas() == null ? "" : saDuJoErT.getEntradas())));
        tablaReceptora.getColumns().setAll(List.of(
                saDuJoErCol("Nombre", SaDuJoErTarjetaReceptora::getNombre),
                saDuJoErCol("Ancho máximo", saDuJoErT -> saDuJoErT.getAnchoMax() + " px"),
                saDuJoErCol("Alto máximo", saDuJoErT -> saDuJoErT.getAltoMax() + " px")));
        for (TableView<?> saDuJoErT : List.of(tablaModulo, tablaEmisora, tablaReceptora)) {
            saDuJoErT.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        }

        tablaModulo.getSelectionModel().selectedItemProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErM) -> { if (saDuJoErM != null) saDuJoErMostrar(saDuJoErM); });
        tablaEmisora.getSelectionModel().selectedItemProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErT) -> { if (saDuJoErT != null) saDuJoErMostrar(saDuJoErT); });
        tablaReceptora.getSelectionModel().selectedItemProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErT) -> { if (saDuJoErT != null) saDuJoErMostrar(saDuJoErT); });

        saDuJoErRecargar();
        saDuJoErNuevoModulo();
        saDuJoErNuevoEmisora();
        saDuJoErNuevoReceptora();
    }

    private void saDuJoErRecargar() {
        tablaModulo.getItems().setAll(catalogo.saDuJoErListarModulos());
        tablaEmisora.getItems().setAll(catalogo.saDuJoErListarEmisoras());
        tablaReceptora.getItems().setAll(catalogo.saDuJoErListarReceptoras());
    }

    private static <T> TableColumn<T, String> saDuJoErCol(String saDuJoErTitulo, Function<T, String> saDuJoErValor) {
        TableColumn<T, String> saDuJoErC = new TableColumn<>(saDuJoErTitulo);
        saDuJoErC.setCellValueFactory(saDuJoErD -> new ReadOnlyStringWrapper(saDuJoErValor.apply(saDuJoErD.getValue())));
        return saDuJoErC;
    }

    // ------------------------------------------------------------ modulos

    private void saDuJoErMostrar(SaDuJoErModulo saDuJoErM) {
        modulo = saDuJoErM;
        lblFormModulo.setText("Editar " + saDuJoErM.getNombre());
        btnEliminarModulo.setDisable(false);
        mNombre.setText(saDuJoErM.getNombre());
        mAmbiente.setValue(saDuJoErM.getAmbiente());
        mPitch.setText(saDuJoErNum(saDuJoErM.getPitch()));
        mAncho.setText(String.valueOf(saDuJoErM.getAnchoMm()));
        mAlto.setText(String.valueOf(saDuJoErM.getAltoMm()));
        mPxX.setText(String.valueOf(saDuJoErM.getPixelesX()));
        mPxY.setText(String.valueOf(saDuJoErM.getPixelesY()));
        mEscaneo.setText(saDuJoErM.getEscaneo());
        mChip.setText(saDuJoErM.getChip());
        mMax.setText(saDuJoErNum(saDuJoErM.getConsumoMaxW()));
        mProm.setText(saDuJoErNum(saDuJoErM.getConsumoPromW()));
        mPeso.setText(saDuJoErNum(saDuJoErM.getPesoKg()));
        mBrillo.setText(String.valueOf(saDuJoErM.getBrilloNits()));
        mArchivo.setText(saDuJoErM.getArchivoNovaLct() == null ? "" : saDuJoErM.getArchivoNovaLct());
    }

    @FXML
    private void saDuJoErNuevoModulo() {
        modulo = null;
        tablaModulo.getSelectionModel().clearSelection();
        lblFormModulo.setText("Nuevo módulo");
        btnEliminarModulo.setDisable(true);
        for (TextField saDuJoErT : List.of(mNombre, mPitch, mAncho, mAlto, mPxX, mPxY, mEscaneo, mChip, mMax, mProm, mPeso, mBrillo, mArchivo)) {
            saDuJoErT.clear();
        }
        mAmbiente.setValue(SaDuJoErAmbiente.INTERIOR);
    }

    @FXML
    private void saDuJoErGuardarModulo() {
        try {
            SaDuJoErModulo saDuJoErM = SaDuJoErModulo.builder()
                    .id(modulo == null ? null : modulo.getId())
                    .nombre(mNombre.getText())
                    .ambiente(mAmbiente.getValue())
                    .pitch(saDuJoErDecimal(mPitch, "El pitch"))
                    .anchoMm(saDuJoErEntero(mAncho, "El ancho"))
                    .altoMm(saDuJoErEntero(mAlto, "El alto"))
                    .pixelesX(saDuJoErEntero(mPxX, "Píxeles en X"))
                    .pixelesY(saDuJoErEntero(mPxY, "Píxeles en Y"))
                    .escaneo(mEscaneo.getText())
                    .chip(mChip.getText())
                    .consumoMaxW(saDuJoErDecimal(mMax, "El consumo máximo"))
                    .consumoPromW(saDuJoErDecimal(mProm, "El consumo promedio"))
                    .pesoKg(saDuJoErDecimal(mPeso, "El peso"))
                    .brilloNits(saDuJoErEntero(mBrillo, "El brillo"))
                    .archivoNovaLct(mArchivo.getText().isBlank() ? null : mArchivo.getText())
                    .build();
            SaDuJoErModulo saDuJoErGuardado = catalogo.saDuJoErGuardar(saDuJoErM);
            saDuJoErDespuesDeGuardar(saDuJoErGuardado.getNombre());
            tablaModulo.getItems().stream().filter(saDuJoErGuardado::equals).findFirst()
                    .ifPresent(saDuJoErX -> tablaModulo.getSelectionModel().select(saDuJoErX));
        } catch (SaDuJoErNegocioException saDuJoErE) {
            notificador.saDuJoErError(saDuJoErE.getMessage());
        }
    }

    @FXML
    private void saDuJoErElegirArchivoModulo() {
        FileChooser saDuJoErFc = new FileChooser();
        saDuJoErFc.setTitle("Archivo de configuración de NovaLCT");
        saDuJoErFc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Configuración de receptora (*.rcfgx, *.rcfg)", "*.rcfgx", "*.rcfg"),
                new FileChooser.ExtensionFilter("Todos los archivos", "*.*"));
        File saDuJoErF = saDuJoErFc.showOpenDialog(mArchivo.getScene().getWindow());
        if (saDuJoErF == null) {
            return;
        }
        try {
            String saDuJoErNombre = mNombre.getText().isBlank() ? "modulo" : mNombre.getText();
            mArchivo.setText(novaLct.saDuJoErGuardarArchivo(saDuJoErF, saDuJoErNombre));
            notificador.saDuJoErInfo("Archivo copiado. Pulsa Guardar para asociarlo al módulo.");
        } catch (SaDuJoErNegocioException saDuJoErE) {
            notificador.saDuJoErError(saDuJoErE.getMessage());
        }
    }

    @FXML
    private void saDuJoErQuitarArchivoModulo() {
        mArchivo.clear();
    }

    @FXML
    private void saDuJoErEliminarModulo() {
        if (modulo != null && saDuJoErConfirmar(modulo.getNombre())) {
            saDuJoErBorrar(() -> catalogo.saDuJoErEliminar(modulo), this::saDuJoErNuevoModulo);
        }
    }

    // ------------------------------------------------------------ emisoras

    private void saDuJoErMostrar(SaDuJoErTarjetaEmisora saDuJoErT) {
        emisora = saDuJoErT;
        lblFormEmisora.setText("Editar " + saDuJoErT.getNombre());
        btnEliminarEmisora.setDisable(false);
        eNombre.setText(saDuJoErT.getNombre());
        ePuertos.setText(String.valueOf(saDuJoErT.getPuertos()));
        eCapacidad.setText(String.valueOf(saDuJoErT.getCapacidadPixeles()));
        eAncho.setText(String.valueOf(saDuJoErT.getAnchoMax()));
        eAlto.setText(String.valueOf(saDuJoErT.getAltoMax()));
        eEntradas.setText(saDuJoErT.getEntradas());
    }

    @FXML
    private void saDuJoErNuevoEmisora() {
        emisora = null;
        tablaEmisora.getSelectionModel().clearSelection();
        lblFormEmisora.setText("Nueva tarjeta emisora");
        btnEliminarEmisora.setDisable(true);
        for (TextField saDuJoErT : List.of(eNombre, ePuertos, eCapacidad, eAncho, eAlto, eEntradas)) {
            saDuJoErT.clear();
        }
    }

    @FXML
    private void saDuJoErGuardarEmisora() {
        try {
            SaDuJoErTarjetaEmisora saDuJoErT = SaDuJoErTarjetaEmisora.builder()
                    .id(emisora == null ? null : emisora.getId())
                    .nombre(eNombre.getText())
                    .puertos(saDuJoErEntero(ePuertos, "Los puertos"))
                    .capacidadPixeles(saDuJoErEntero(eCapacidad, "La capacidad"))
                    .anchoMax(saDuJoErEntero(eAncho, "El ancho máximo"))
                    .altoMax(saDuJoErEntero(eAlto, "El alto máximo"))
                    .entradas(eEntradas.getText())
                    .build();
            SaDuJoErTarjetaEmisora saDuJoErGuardada = catalogo.saDuJoErGuardar(saDuJoErT);
            saDuJoErDespuesDeGuardar(saDuJoErGuardada.getNombre());
            tablaEmisora.getItems().stream().filter(saDuJoErGuardada::equals).findFirst()
                    .ifPresent(saDuJoErX -> tablaEmisora.getSelectionModel().select(saDuJoErX));
        } catch (SaDuJoErNegocioException saDuJoErE) {
            notificador.saDuJoErError(saDuJoErE.getMessage());
        }
    }

    @FXML
    private void saDuJoErEliminarEmisora() {
        if (emisora != null && saDuJoErConfirmar(emisora.getNombre())) {
            saDuJoErBorrar(() -> catalogo.saDuJoErEliminar(emisora), this::saDuJoErNuevoEmisora);
        }
    }

    // ------------------------------------------------------------ receptoras

    private void saDuJoErMostrar(SaDuJoErTarjetaReceptora saDuJoErT) {
        receptora = saDuJoErT;
        lblFormReceptora.setText("Editar " + saDuJoErT.getNombre());
        btnEliminarReceptora.setDisable(false);
        rNombre.setText(saDuJoErT.getNombre());
        rAncho.setText(String.valueOf(saDuJoErT.getAnchoMax()));
        rAlto.setText(String.valueOf(saDuJoErT.getAltoMax()));
    }

    @FXML
    private void saDuJoErNuevoReceptora() {
        receptora = null;
        tablaReceptora.getSelectionModel().clearSelection();
        lblFormReceptora.setText("Nueva tarjeta receptora");
        btnEliminarReceptora.setDisable(true);
        for (TextField saDuJoErT : List.of(rNombre, rAncho, rAlto)) {
            saDuJoErT.clear();
        }
    }

    @FXML
    private void saDuJoErGuardarReceptora() {
        try {
            SaDuJoErTarjetaReceptora saDuJoErT = SaDuJoErTarjetaReceptora.builder()
                    .id(receptora == null ? null : receptora.getId())
                    .nombre(rNombre.getText())
                    .anchoMax(saDuJoErEntero(rAncho, "El ancho máximo"))
                    .altoMax(saDuJoErEntero(rAlto, "El alto máximo"))
                    .build();
            SaDuJoErTarjetaReceptora saDuJoErGuardada = catalogo.saDuJoErGuardar(saDuJoErT);
            saDuJoErDespuesDeGuardar(saDuJoErGuardada.getNombre());
            tablaReceptora.getItems().stream().filter(saDuJoErGuardada::equals).findFirst()
                    .ifPresent(saDuJoErX -> tablaReceptora.getSelectionModel().select(saDuJoErX));
        } catch (SaDuJoErNegocioException saDuJoErE) {
            notificador.saDuJoErError(saDuJoErE.getMessage());
        }
    }

    @FXML
    private void saDuJoErEliminarReceptora() {
        if (receptora != null && saDuJoErConfirmar(receptora.getNombre())) {
            saDuJoErBorrar(() -> catalogo.saDuJoErEliminar(receptora), this::saDuJoErNuevoReceptora);
        }
    }

    // ------------------------------------------------------------ comunes

    private void saDuJoErDespuesDeGuardar(String saDuJoErNombre) {
        saDuJoErRecargar();
        estado.saDuJoErCatalogoCambio();
        notificador.saDuJoErExito(saDuJoErNombre + " guardado en el catálogo");
    }

    private boolean saDuJoErConfirmar(String saDuJoErNombre) {
        return notificador.saDuJoErConfirmar("Eliminar del catálogo", "Se borrara " + saDuJoErNombre + " del catálogo.");
    }

    private void saDuJoErBorrar(Runnable saDuJoErAccion, Runnable saDuJoErDespues) {
        try {
            saDuJoErAccion.run();
            saDuJoErRecargar();
            saDuJoErDespues.run();
            estado.saDuJoErCatalogoCambio();
            notificador.saDuJoErExito("Eliminado del catálogo");
        } catch (SaDuJoErNegocioException saDuJoErE) {
            notificador.saDuJoErError(saDuJoErE.getMessage());
        }
    }

    private static String saDuJoErNum(double saDuJoErV) {
        return saDuJoErV == Math.rint(saDuJoErV) ? String.valueOf((long) saDuJoErV) : String.valueOf(saDuJoErV);
    }

    private static double saDuJoErDecimal(TextField saDuJoErT, String saDuJoErCampo) {
        try {
            return Double.parseDouble(saDuJoErT.getText().trim().replace(',', '.'));
        } catch (NumberFormatException saDuJoErE) {
            throw new SaDuJoErNegocioException(saDuJoErCampo + " debe ser un número");
        }
    }

    private static int saDuJoErEntero(TextField saDuJoErT, String saDuJoErCampo) {
        try {
            return Integer.parseInt(saDuJoErT.getText().trim().replace(".", "").replace(" ", ""));
        } catch (NumberFormatException saDuJoErE) {
            throw new SaDuJoErNegocioException(saDuJoErCampo + " debe ser un número entero");
        }
    }
}
