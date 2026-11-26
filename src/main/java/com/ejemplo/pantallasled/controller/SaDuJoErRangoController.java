package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.model.SaDuJoErAmbiente;
import com.ejemplo.pantallasled.model.SaDuJoErEsquina;
import com.ejemplo.pantallasled.model.SaDuJoErModulo;
import com.ejemplo.pantallasled.model.SaDuJoErProyecto;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
import com.ejemplo.pantallasled.model.SaDuJoErSentidoCableado;
import com.ejemplo.pantallasled.model.SaDuJoErTarjetaEmisora;
import com.ejemplo.pantallasled.model.SaDuJoErTarjetaReceptora;
import com.ejemplo.pantallasled.service.SaDuJoErCalculadoraPantalla;
import com.ejemplo.pantallasled.service.SaDuJoErCatalogoService;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.ui.SaDuJoErEstadoSesion;
import com.ejemplo.pantallasled.ui.SaDuJoErMapaCableado;
import com.ejemplo.pantallasled.ui.SaDuJoErSpinners;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.layout.HBox;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * «Setear a mano»: el usuario escribe el rango de su pantalla (cuántos gabinetes de ancho y alto, de cuántos
 * píxeles, por dónde entra el cable) y la app arma el mapa. El seteo en sí lo hace la misma vista y el mismo
 * servicio de siempre ({@code tarjeta-seteo-view.fxml} + {@code TarjetaNovastarService}): respaldo, RAM,
 * relectura, vuelta atrás y límite de 650 000 px por puerto. Aquí no se escribe nada en la tarjeta.
 */
@Component
@RequiredArgsConstructor
public class SaDuJoErRangoController {

    private static final Logger LOG = LoggerFactory.getLogger(SaDuJoErRangoController.class);

    private final SaDuJoErCalculadoraPantalla calculadora;
    private final SaDuJoErCatalogoService catalogo;
    private final SaDuJoErEstadoSesion estado;

    @FXML private Spinner<Integer> spColumnas;
    @FXML private Spinner<Integer> spFilas;
    @FXML private Spinner<Integer> spPxAncho;
    @FXML private Spinner<Integer> spPxAlto;
    @FXML private ComboBox<SaDuJoErSentidoCableado> cbSentidoRango;
    @FXML private ComboBox<SaDuJoErEsquina> cbEsquinaRango;
    @FXML private Label lblRango;
    @FXML private SaDuJoErMapaCableado mapaRango;
    @FXML private HBox boxOrigen;
    @FXML private Label lblOrigen;
    @FXML private Button btnTomarDeTarjeta;

    private boolean cargando;

    @FXML
    public void initialize() {
        cargando = true;
        SaDuJoErSpinners.saDuJoErEntero(spColumnas, 1, 60, 1);
        SaDuJoErSpinners.saDuJoErEntero(spFilas, 1, 60, 1);
        SaDuJoErSpinners.saDuJoErEntero(spPxAncho, 16, 1024, 128);
        SaDuJoErSpinners.saDuJoErEntero(spPxAlto, 16, 1024, 128);
        cbSentidoRango.getItems().setAll(SaDuJoErSentidoCableado.values());
        cbSentidoRango.setValue(SaDuJoErSentidoCableado.HORIZONTAL);
        cbEsquinaRango.getItems().setAll(SaDuJoErEsquina.values());
        cbEsquinaRango.setValue(SaDuJoErEsquina.ARRIBA_IZQUIERDA);
        cargando = false;
        for (Spinner<Integer> saDuJoErS : List.of(spColumnas, spFilas, spPxAncho, spPxAlto)) {
            saDuJoErS.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErUsarRango());
        }
        cbSentidoRango.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErUsarRango());
        cbEsquinaRango.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErUsarRango());
        estado.saDuJoErTarjetaProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErT) -> {
            btnTomarDeTarjeta.setDisable(saDuJoErT == null);
            // La emisora del rango es la que respondió: se vuelve a armar (solo si se está usando el rango).
            if (estado.saDuJoErOrigenSeteoProperty().get() == null) {
                if (saDuJoErT != null) {
                    saDuJoErTomarDeTarjeta();      // ya viene lleno con lo que leyó Buscar
                } else {
                    saDuJoErUsarRango();
                }
            }
        });
        btnTomarDeTarjeta.setDisable(estado.saDuJoErTarjetaProperty().get() == null);
        estado.saDuJoErOrigenSeteoProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErN) -> saDuJoErMostrarOrigen());
        estado.saDuJoErResultadoSeteoProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErR) -> saDuJoErDibujar(saDuJoErR));
        mapaRango.widthProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> mapaRango.saDuJoErRedibujar());
        saDuJoErUsarRango();
    }

    /** Arma la pantalla con lo escrito y la pasa al seteo. */
    @FXML
    void saDuJoErUsarRango() {
        if (cargando) {
            return;
        }
        estado.saDuJoErOrigenSeteoProperty().set(null);
        estado.saDuJoErResultadoSeteoProperty().set(saDuJoErCalcular(spColumnas.getValue(), spFilas.getValue(), spPxAncho.getValue(),
                spPxAlto.getValue(), cbSentidoRango.getValue(), cbEsquinaRango.getValue(), estado.saDuJoErTarjetaProperty().get()));
    }

    /** Copia el tamaño de la receptora leída por Buscar (la carga) y pone tantos gabinetes como receptoras haya. */
    @FXML
    void saDuJoErTomarDeTarjeta() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        if (saDuJoErT == null || saDuJoErT.saDuJoErTotalReceptoras() == 0) {
            return;
        }
        var saDuJoErR = saDuJoErT.detalle().stream().flatMap(saDuJoErP -> saDuJoErP.receptoras().stream()).findFirst().orElseThrow();
        cargando = true;
        spPxAncho.getValueFactory().setValue(saDuJoErR.ancho());
        spPxAlto.getValueFactory().setValue(saDuJoErR.alto());
        if (spColumnas.getValue() * spFilas.getValue() != saDuJoErT.saDuJoErTotalReceptoras()) {
            spColumnas.getValueFactory().setValue(saDuJoErT.saDuJoErTotalReceptoras());
            spFilas.getValueFactory().setValue(1);
        }
        cargando = false;
        LOG.info("[Interfaz] Rango tomado de la tarjeta: {} receptoras de {}x{} px", saDuJoErT.saDuJoErTotalReceptoras(), saDuJoErR.ancho(), saDuJoErR.alto());
        saDuJoErUsarRango();
    }

    /**
     * Pantalla rectangular de {@code columnas × filas} gabinetes de {@code pxAncho × pxAlto}. Usa la misma
     * calculadora del diseñador (mismo recorrido del cable y mismo reparto por puertos) con un módulo que mide
     * exactamente un gabinete. No se guarda en la base de datos.
     */
    SaDuJoErResultadoPantalla saDuJoErCalcular(int saDuJoErColumnas, int saDuJoErFilas, int saDuJoErPxAncho, int saDuJoErPxAlto, SaDuJoErSentidoCableado saDuJoErSentido,
                               SaDuJoErEsquina saDuJoErEsquina, SaDuJoErInfoTarjeta saDuJoErTarjeta) {
        SaDuJoErModulo saDuJoErGabinete = SaDuJoErModulo.builder().nombre("Gabinete " + saDuJoErPxAncho + "x" + saDuJoErPxAlto).ambiente(SaDuJoErAmbiente.EXTERIOR)
                .pitch(5).anchoMm(saDuJoErPxAncho * 5).altoMm(saDuJoErPxAlto * 5).pixelesX(saDuJoErPxAncho).pixelesY(saDuJoErPxAlto)
                .escaneo("-").chip("-").build();
        SaDuJoErProyecto saDuJoErP = SaDuJoErProyecto.builder().nombre("Rango a mano").modulo(saDuJoErGabinete).modulosAncho(1).modulosAlto(1)
                .anchoDeseadoM(saDuJoErColumnas * saDuJoErPxAncho * 5 / 1000.0).altoDeseadoM(saDuJoErFilas * saDuJoErPxAlto * 5 / 1000.0)
                .sentido(saDuJoErSentido).esquina(saDuJoErEsquina).emisora(saDuJoErEmisora(saDuJoErTarjeta)).receptora(saDuJoErReceptora()).voltaje(220)
                .build();
        return calculadora.saDuJoErCalcular(saDuJoErP);
    }

    private SaDuJoErTarjetaEmisora saDuJoErEmisora(SaDuJoErInfoTarjeta saDuJoErT) {
        List<SaDuJoErTarjetaEmisora> saDuJoErTodas = catalogo.saDuJoErListarEmisoras();
        if (saDuJoErT != null) {
            for (SaDuJoErTarjetaEmisora saDuJoErE : saDuJoErTodas) {
                if (saDuJoErE.getNombre() != null && saDuJoErE.getNombre().toUpperCase().contains(saDuJoErT.nombre().toUpperCase())) {
                    return saDuJoErE;
                }
            }
        }
        return saDuJoErTodas.stream().filter(saDuJoErE -> saDuJoErE.getNombre() != null && saDuJoErE.getNombre().toUpperCase().contains("MCTRL300"))
                .findFirst().orElseGet(() -> SaDuJoErTarjetaEmisora.builder().nombre("MCTRL300")
                        .puertos(saDuJoErT == null ? 2 : saDuJoErT.puertos()).capacidadPixeles(1_300_000).anchoMax(1920).altoMax(1200)
                        .build());
    }

    private SaDuJoErTarjetaReceptora saDuJoErReceptora() {
        return catalogo.saDuJoErListarReceptoras().stream()
                .filter(saDuJoErR -> saDuJoErR.getNombre() != null && saDuJoErR.getNombre().toUpperCase().contains("MRV210")).findFirst()
                .orElseGet(() -> SaDuJoErTarjetaReceptora.builder().nombre("Receptora").anchoMax(512).altoMax(512).build());
    }

    private void saDuJoErDibujar(SaDuJoErResultadoPantalla saDuJoErR) {
        if (saDuJoErR == null) {
            lblRango.setText("");
            return;
        }
        int[] saDuJoErPorPuerto = saDuJoErR.saDuJoErGabinetesPorPuerto();
        StringBuilder saDuJoErSb = new StringBuilder(saDuJoErR.columnas() + " × " + saDuJoErR.filas() + " gabinetes = " + saDuJoErR.resolucionX()
                + " × " + saDuJoErR.resolucionY() + " px");
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErPorPuerto.length; saDuJoErI++) {
            saDuJoErSb.append("   ·   Puerto ").append(saDuJoErI + 1).append(": ").append(saDuJoErPorPuerto[saDuJoErI]).append(saDuJoErPorPuerto[saDuJoErI] == 1 ? " gabinete" : " gabinetes");
        }
        lblRango.setText(saDuJoErSb.toString());
        mapaRango.saDuJoErMostrar(saDuJoErR, 1, 1, false);
    }

    private void saDuJoErMostrarOrigen() {
        String saDuJoErOrigen = estado.saDuJoErOrigenSeteoProperty().get();
        boolean saDuJoErHay = saDuJoErOrigen != null;
        boxOrigen.setVisible(saDuJoErHay);
        boxOrigen.setManaged(saDuJoErHay);
        lblOrigen.setText(saDuJoErHay ? "Se setea el proyecto «" + saDuJoErOrigen + "», no este rango." : "");
    }
}
