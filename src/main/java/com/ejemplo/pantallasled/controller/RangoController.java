package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.model.Ambiente;
import com.ejemplo.pantallasled.model.Esquina;
import com.ejemplo.pantallasled.model.Modulo;
import com.ejemplo.pantallasled.model.Proyecto;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
import com.ejemplo.pantallasled.model.SentidoCableado;
import com.ejemplo.pantallasled.model.TarjetaEmisora;
import com.ejemplo.pantallasled.model.TarjetaReceptora;
import com.ejemplo.pantallasled.service.CalculadoraPantalla;
import com.ejemplo.pantallasled.service.CatalogoService;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.ui.EstadoSesion;
import com.ejemplo.pantallasled.ui.MapaCableado;
import com.ejemplo.pantallasled.ui.Spinners;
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
public class RangoController {

    private static final Logger LOG = LoggerFactory.getLogger(RangoController.class);

    private final CalculadoraPantalla calculadora;
    private final CatalogoService catalogo;
    private final EstadoSesion estado;

    @FXML private Spinner<Integer> spColumnas;
    @FXML private Spinner<Integer> spFilas;
    @FXML private Spinner<Integer> spPxAncho;
    @FXML private Spinner<Integer> spPxAlto;
    @FXML private ComboBox<SentidoCableado> cbSentidoRango;
    @FXML private ComboBox<Esquina> cbEsquinaRango;
    @FXML private Label lblRango;
    @FXML private MapaCableado mapaRango;
    @FXML private HBox boxOrigen;
    @FXML private Label lblOrigen;
    @FXML private Button btnTomarDeTarjeta;

    private boolean cargando;

    @FXML
    public void initialize() {
        cargando = true;
        Spinners.entero(spColumnas, 1, 60, 1);
        Spinners.entero(spFilas, 1, 60, 1);
        Spinners.entero(spPxAncho, 16, 1024, 128);
        Spinners.entero(spPxAlto, 16, 1024, 128);
        cbSentidoRango.getItems().setAll(SentidoCableado.values());
        cbSentidoRango.setValue(SentidoCableado.HORIZONTAL);
        cbEsquinaRango.getItems().setAll(Esquina.values());
        cbEsquinaRango.setValue(Esquina.ARRIBA_IZQUIERDA);
        cargando = false;
        for (Spinner<Integer> s : List.of(spColumnas, spFilas, spPxAncho, spPxAlto)) {
            s.valueProperty().addListener((o, a, b) -> usarRango());
        }
        cbSentidoRango.valueProperty().addListener((o, a, b) -> usarRango());
        cbEsquinaRango.valueProperty().addListener((o, a, b) -> usarRango());
        estado.tarjetaProperty().addListener((o, a, t) -> {
            btnTomarDeTarjeta.setDisable(t == null);
            // La emisora del rango es la que respondió: se vuelve a armar (solo si se está usando el rango).
            if (estado.origenSeteoProperty().get() == null) {
                if (t != null) {
                    tomarDeTarjeta();      // ya viene lleno con lo que leyó Buscar
                } else {
                    usarRango();
                }
            }
        });
        btnTomarDeTarjeta.setDisable(estado.tarjetaProperty().get() == null);
        estado.origenSeteoProperty().addListener((o, a, n) -> mostrarOrigen());
        estado.resultadoSeteoProperty().addListener((o, a, r) -> dibujar(r));
        mapaRango.widthProperty().addListener((o, a, b) -> mapaRango.redibujar());
        usarRango();
    }

    /** Arma la pantalla con lo escrito y la pasa al seteo. */
    @FXML
    void usarRango() {
        if (cargando) {
            return;
        }
        estado.origenSeteoProperty().set(null);
        estado.resultadoSeteoProperty().set(calcular(spColumnas.getValue(), spFilas.getValue(), spPxAncho.getValue(),
                spPxAlto.getValue(), cbSentidoRango.getValue(), cbEsquinaRango.getValue(), estado.tarjetaProperty().get()));
    }

    /** Copia el tamaño de la receptora leída por Buscar (la carga) y pone tantos gabinetes como receptoras haya. */
    @FXML
    void tomarDeTarjeta() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        if (t == null || t.totalReceptoras() == 0) {
            return;
        }
        var r = t.detalle().stream().flatMap(p -> p.receptoras().stream()).findFirst().orElseThrow();
        cargando = true;
        spPxAncho.getValueFactory().setValue(r.ancho());
        spPxAlto.getValueFactory().setValue(r.alto());
        if (spColumnas.getValue() * spFilas.getValue() != t.totalReceptoras()) {
            spColumnas.getValueFactory().setValue(t.totalReceptoras());
            spFilas.getValueFactory().setValue(1);
        }
        cargando = false;
        LOG.info("[Interfaz] Rango tomado de la tarjeta: {} receptoras de {}x{} px", t.totalReceptoras(), r.ancho(), r.alto());
        usarRango();
    }

    /**
     * Pantalla rectangular de {@code columnas × filas} gabinetes de {@code pxAncho × pxAlto}. Usa la misma
     * calculadora del diseñador (mismo recorrido del cable y mismo reparto por puertos) con un módulo que mide
     * exactamente un gabinete. No se guarda en la base de datos.
     */
    ResultadoPantalla calcular(int columnas, int filas, int pxAncho, int pxAlto, SentidoCableado sentido,
                               Esquina esquina, InfoTarjeta tarjeta) {
        Modulo gabinete = Modulo.builder().nombre("Gabinete " + pxAncho + "x" + pxAlto).ambiente(Ambiente.EXTERIOR)
                .pitch(5).anchoMm(pxAncho * 5).altoMm(pxAlto * 5).pixelesX(pxAncho).pixelesY(pxAlto)
                .escaneo("-").chip("-").build();
        Proyecto p = Proyecto.builder().nombre("Rango a mano").modulo(gabinete).modulosAncho(1).modulosAlto(1)
                .anchoDeseadoM(columnas * pxAncho * 5 / 1000.0).altoDeseadoM(filas * pxAlto * 5 / 1000.0)
                .sentido(sentido).esquina(esquina).emisora(emisora(tarjeta)).receptora(receptora()).voltaje(220)
                .build();
        return calculadora.calcular(p);
    }

    private TarjetaEmisora emisora(InfoTarjeta t) {
        List<TarjetaEmisora> todas = catalogo.listarEmisoras();
        if (t != null) {
            for (TarjetaEmisora e : todas) {
                if (e.getNombre() != null && e.getNombre().toUpperCase().contains(t.nombre().toUpperCase())) {
                    return e;
                }
            }
        }
        return todas.stream().filter(e -> e.getNombre() != null && e.getNombre().toUpperCase().contains("MCTRL300"))
                .findFirst().orElseGet(() -> TarjetaEmisora.builder().nombre("MCTRL300")
                        .puertos(t == null ? 2 : t.puertos()).capacidadPixeles(1_300_000).anchoMax(1920).altoMax(1200)
                        .build());
    }

    private TarjetaReceptora receptora() {
        return catalogo.listarReceptoras().stream()
                .filter(r -> r.getNombre() != null && r.getNombre().toUpperCase().contains("MRV210")).findFirst()
                .orElseGet(() -> TarjetaReceptora.builder().nombre("Receptora").anchoMax(512).altoMax(512).build());
    }

    private void dibujar(ResultadoPantalla r) {
        if (r == null) {
            lblRango.setText("");
            return;
        }
        int[] porPuerto = r.gabinetesPorPuerto();
        StringBuilder sb = new StringBuilder(r.columnas() + " × " + r.filas() + " gabinetes = " + r.resolucionX()
                + " × " + r.resolucionY() + " px");
        for (int i = 0; i < porPuerto.length; i++) {
            sb.append("   ·   Puerto ").append(i + 1).append(": ").append(porPuerto[i]).append(porPuerto[i] == 1 ? " gabinete" : " gabinetes");
        }
        lblRango.setText(sb.toString());
        mapaRango.mostrar(r, 1, 1, false);
    }

    private void mostrarOrigen() {
        String origen = estado.origenSeteoProperty().get();
        boolean hay = origen != null;
        boxOrigen.setVisible(hay);
        boxOrigen.setManaged(hay);
        lblOrigen.setText(hay ? "Se setea el proyecto «" + origen + "», no este rango." : "");
    }
}
