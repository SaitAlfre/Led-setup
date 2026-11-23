package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.model.ResultadoPantalla;
import com.ejemplo.pantallasled.novastar.PuertoSerial;
import com.ejemplo.pantallasled.service.TarjetaNovastarService;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.ui.EstadoSesion;
import com.ejemplo.pantallasled.ui.Notificador;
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
public class ConexionTarjetaController {

    private static final Logger LOG = LoggerFactory.getLogger(ConexionTarjetaController.class);

    private final TarjetaNovastarService tarjetas;
    private final EstadoSesion estado;
    private final Notificador notificador;

    @FXML private Label lblEstadoConexion;
    @FXML private ComboBox<PuertoSerial.Info> cbPuerto;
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
        actualizarPuertos();
        estado.resultadoSeteoProperty().addListener((o, a, r) -> comparar());
        estado.tarjetaProperty().addListener((o, a, t) -> mostrar(t));
        estado.proyectoActualProperty().addListener((o, a, p) -> comparar());
    }

    @FXML
    void actualizarPuertos() {
        List<PuertoSerial.Info> puertos;
        try {
            puertos = tarjetas.listarPuertos();
        } catch (RuntimeException | UnsatisfiedLinkError e) {
            lblEstadoConexion.setText("No se pudieron listar los puertos USB: " + e.getMessage());
            return;
        }
        PuertoSerial.Info elegido = cbPuerto.getValue();
        cbPuerto.getItems().setAll(puertos);
        puertos.stream().filter(p -> elegido != null && p.nombre().equals(elegido.nombre())).findFirst()
                .or(() -> puertos.stream().findFirst())
                .ifPresent(cbPuerto::setValue);
        btnBuscar.setDisable(puertos.isEmpty());
    }

    @FXML
    void buscar() {
        PuertoSerial.Info puerto = cbPuerto.getValue();
        if (puerto == null) {
            notificador.error("Elige el puerto USB de la tarjeta.");
            return;
        }
        LOG.info("[Interfaz] Botón {} pulsado ({}): solo lee", btnBuscar.getText(), puerto.nombre());
        ocupado(true);
        fallo(null, null, null);
        lblEstadoConexion.setText("Leyendo la tarjeta en " + puerto.nombre() + "… (unos segundos)");
        Task<InfoTarjeta> tarea = new Task<>() {
            @Override
            protected InfoTarjeta call() {
                return tarjetas.buscar(puerto.nombre(), m -> Platform.runLater(() -> lblEstadoConexion.setText(m)));
            }
        };
        tarea.setOnSucceeded(e -> {
            ocupado(false);
            InfoTarjeta antes = estado.tarjetaProperty().get();
            estado.tarjetaProperty().set(tarea.getValue());
            // Con el mismo resultado que antes JavaFX no avisa del cambio (InfoTarjeta es un record): sin esto
            // quedaba el último mensaje de progreso («Puerto 2: 0 receptoras») en vez del resumen (Prueba 9, T28).
            if (tarea.getValue().equals(antes)) {
                mostrar(tarea.getValue());
            }
            LOG.info("[Interfaz] Buscar tarjeta terminó: {}", tarea.getValue().resumen().replace('\n', ' '));
            notificador.exito("Tarjeta encontrada: " + tarea.getValue().nombre());
        });
        tarea.setOnFailed(e -> {
            ocupado(false);
            estado.tarjetaProperty().set(null);
            String msg = tarea.getException().getMessage();
            LOG.warn("[Interfaz] Buscar tarjeta falló: {}", msg);
            lblEstadoConexion.setText("");
            falloDeBusqueda(puerto.nombre(), msg);
        });
        Thread hilo = new Thread(tarea, "buscar-tarjeta");
        hilo.setDaemon(true);
        hilo.start();
    }

    /** La tarjeta de «Ups…» según lo que falló, con los pasos para arreglarlo. */
    private void falloDeBusqueda(String puerto, String msg) {
        if (msg != null && msg.startsWith("No se pudo abrir")) {
            fallo("El puerto " + puerto + " está ocupado", "Otro programa lo está usando, casi siempre NovaLCT.",
                    List.of("Cierra NovaLCT.", "Revisa el cable USB.", "Vuelve a pulsar Buscar."));
        } else if (msg != null && msg.startsWith("No respondió ninguna emisora")) {
            fallo("Ups, no se encuentra el procesador", "Nadie respondió en " + puerto + ".",
                    List.of("Revisa que el cable USB esté bien conectado.", "Revisa que el procesador esté encendido.",
                            "Prueba otro puerto en la lista."));
        } else {
            fallo("Ups, no se pudo leer el procesador", msg, List.of("Revisa el cable USB.", "Vuelve a pulsar Buscar."));
        }
    }

    private void fallo(String titulo, String texto, List<String> pasos) {
        boolean hay = titulo != null;
        boxFallo.setVisible(hay);
        boxFallo.setManaged(hay);
        if (!hay) {
            return;
        }
        lblFalloTitulo.setText(titulo);
        lblFalloTitulo.setGraphic(new FontIcon(Feather.ALERT_CIRCLE));
        lblFalloTexto.setText(texto);
        boxFalloPasos.getChildren().setAll(pasos.stream().map(p -> {
            Label l = new Label("•  " + p);
            l.setWrapText(true);
            return l;
        }).toList());
    }

    private void ocupado(boolean si) {
        btnBuscar.setDisable(si);
        btnReintentar.setDisable(si);
        btnActualizar.setDisable(si);
        cbPuerto.setDisable(si);
        progresoBuscar.setVisible(si);
        progresoBuscar.setManaged(si);
    }

    private void mostrar(InfoTarjeta t) {
        boxResultado.setVisible(t != null);
        boxResultado.setManaged(t != null);
        if (t == null) {
            btnBuscar.setText("Buscar");
            return;
        }
        LOG.info("[Interfaz] Buscar no cambió la pantalla: envió la orden de descubrimiento (0x01000000 = 00) y leyó.");
        lblEstadoConexion.setText("Buscar no cambió la pantalla.");
        btnBuscar.setText("Actualizar");
        lblDetalle.setText(t.nombre() + " encontrada");
        lblDonde.setText("USB en " + t.puertoSerie() + " · datos leídos del procesador");
        // Lo que respondió el procesador, como en NovaLCT (nada inventado: lo que no se lee no se muestra).
        List<Node> datos = new ArrayList<>();
        int[] porPuerto = t.receptorasPorPuerto();
        StringBuilder enPuertos = new StringBuilder();
        for (int p = 0; p < porPuerto.length; p++) {
            if (porPuerto[p] > 0) {
                enPuertos.append(enPuertos.isEmpty() ? "" : " · ").append(porPuerto[p]).append(" en P").append(p + 1);
            }
        }
        datos.add(dato("Gabinetes", t.totalReceptoras() == 0 ? "0" : enPuertos.toString(), t.totalReceptoras() == 0 ? "malo" : null));
        var tamanos = t.detalle().stream().flatMap(p -> p.receptoras().stream())
                .map(r -> r.ancho() + "×" + r.alto()).distinct().toList();
        if (!tamanos.isEmpty()) {
            datos.add(dato("Cada gabinete", String.join(" / ", tamanos), null));
            long px = t.detalle().stream().flatMap(p -> p.receptoras().stream()).mapToLong(r -> (long) r.ancho() * r.alto()).sum();
            datos.add(dato("Píxeles en total", String.format("%,d", px).replace(',', '.'), null));
        }
        if (t.brillo() >= 0) {
            datos.add(dato("Brillo", t.brillo() + " %", null));
        }
        if (t.senal() != null) {
            datos.add(dato("Cable de video (HDMI/DVI)", t.senal() ? "✓ Con señal" : "✗ Sin señal", t.senal() ? "bueno" : "malo"));
        }
        boxDatos.getChildren().setAll(datos);
        lblConsejo.setVisible(!Boolean.FALSE.equals(t.senal()));
        lblConsejo.setManaged(!Boolean.FALSE.equals(t.senal()));
        if (t.totalReceptoras() == 0) {
            fallo("El procesador no ve ningún gabinete", t.nombre() + " respondió, pero no hay receptoras en ningún puerto.",
                    List.of("Revisa el cable de red del procesador al primer gabinete.", "Revisa que los gabinetes tengan energía."));
        } else if (Boolean.FALSE.equals(t.senal())) {
            fallo("El procesador no recibe imagen", "El USB está bien, pero no llega señal por el cable HDMI/DVI de la PC al"
                    + " procesador. La pantalla LED se verá negra.", List.of("Revisa el cable HDMI/DVI entre la PC y el procesador.",
                    "En Windows, activa la segunda pantalla (Windows + P → Extender).", "Pulsa Actualizar para comprobar."));
        } else {
            fallo(null, null, null);
        }
        equipos(t);
        comparar();
    }

    /** Compara lo que respondio con lo que espera el proyecto, puerto por puerto. */
    private void comparar() {
        boxComparacion.getChildren().clear();
        InfoTarjeta t = estado.tarjetaProperty().get();
        // Se compara con la pantalla que se va a setear (el rango de «Setear a mano» o el proyecto enviado desde
        // Modo completo); la emisora del proyecto solo se revisa cuando viene de un proyecto.
        ResultadoPantalla r = estado.resultadoSeteoProperty().get();
        if (t == null || r == null) {
            return;
        }
        var proyecto = estado.origenSeteoProperty().get() == null ? null : estado.proyectoActualProperty().get();
        if (proyecto != null && proyecto.getEmisora() != null) {
            String enProyecto = proyecto.getEmisora().getNombre();
            boolean igual = enProyecto != null && t.nombre() != null
                    && enProyecto.replace(" ", "").toUpperCase().contains(t.nombre().replace(" ", "").toUpperCase());
            if (!igual) {
                boxComparacion.getChildren().add(aviso("El proyecto dice " + enProyecto + " y la tarjeta conectada es "
                        + t.nombre() + " (" + t.puertos() + " puertos). Elige la emisora correcta en el proyecto (Modo completo)."));
            }
        }
        int[] esperado = r.gabinetesPorPuerto();
        int[] hay = t.receptorasPorPuerto();
        if (esperado.length > hay.length) {
            boxComparacion.getChildren().add(alerta("El proyecto usa " + esperado.length + " puertos y la emisora tiene "
                    + hay.length + ".", false));
        }
        for (int p = 0; p < Math.max(esperado.length, hay.length); p++) {
            int e = p < esperado.length ? esperado[p] : 0;
            int h = p < hay.length ? hay[p] : 0;
            if (e == 0 && h == 0) {
                continue;
            }
            boolean ok = e == h;
            if (ok) {
                continue;     // solo se muestran los problemas
            }
            boxComparacion.getChildren().add(alerta("Puerto " + (p + 1) + ": lo que vas a setear tiene " + e
                    + (e == 1 ? " gabinete" : " gabinetes") + " y " + (h == 1 ? "respondió 1 receptora" : "respondieron " + h + " receptoras")
                    + (ok ? "." : ". Revisa cables y energía, o ajusta el mapa."), ok));
        }
        sugerirSimulacion(t, r);
    }

    private void sugerirSimulacion(InfoTarjeta t, ResultadoPantalla r) {
        if (estado.origenSeteoProperty().get() != null && t.totalReceptoras() == 1 && r.recorrido().size() > 1) {
            boxComparacion.getChildren().add(aviso("Solo hay 1 gabinete conectado. En «3 Setear a mano» puedes simular la figura:"
                    + " eliges cuál gabinete de la figura es el real y la app setea solo ese."));
        }
    }

    private static VBox dato(String titulo, String valor, String estilo) {
        Label t = new Label(titulo);
        t.getStyleClass().add("dato-titulo");
        Label v = new Label(valor);
        v.getStyleClass().add("dato-valor");
        VBox b = new VBox(2, t, v);
        b.getStyleClass().add("dato");
        if (estilo != null) {
            b.getStyleClass().add(estilo);
        }
        return b;
    }

    /** «Equipos encontrados»: la emisora y cada receptora que respondió (solo lectura). */
    private void equipos(InfoTarjeta t) {
        paneEquipos.setText("Equipos encontrados · 1 emisora, " + t.totalReceptoras()
                + (t.totalReceptoras() == 1 ? " receptora" : " receptoras"));
        tablaEquipos.getChildren().clear();
        String[] cab = {"Equipo", "Dónde", "Modelo", "Píxeles", "X, Y"};
        for (int c = 0; c < cab.length; c++) {
            Label l = new Label(cab[c]);
            l.getStyleClass().add("dato-titulo");
            tablaEquipos.add(l, c, 0);
        }
        int fila = 1;
        tablaEquipos.addRow(fila++, new Label("Emisora"), mono(t.puertoSerie()), new Label(t.nombre()),
                new Label(t.puertos() + " puertos"), new Label(""));
        for (InfoTarjeta.PuertoDetectado p : t.detalle()) {
            for (InfoTarjeta.ReceptoraDetectada r : p.receptoras()) {
                tablaEquipos.addRow(fila++, new Label("Receptora " + String.format("#%03d", r.indice() + 1)),
                        mono("Puerto " + p.numero()), mono("código " + r.modelo()), mono(r.ancho() + "×" + r.alto()),
                        mono(r.x() + ", " + r.y()));
            }
        }
    }

    private static Label mono(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("mono");
        return l;
    }

    static Label alerta(String texto, boolean ok) {
        Label l = new Label(texto, new FontIcon(ok ? Feather.CHECK_CIRCLE : Feather.ALERT_TRIANGLE));
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        l.getStyleClass().addAll("alerta", ok ? "alerta-ok" : "alerta-error");
        return l;
    }

    static Label aviso(String texto) {
        Label l = new Label(texto, new FontIcon(Feather.INFO));
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        l.getStyleClass().addAll("alerta", "alerta-aviso");
        return l;
    }
}
