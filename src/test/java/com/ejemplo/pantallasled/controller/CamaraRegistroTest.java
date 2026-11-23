package com.ejemplo.pantallasled.controller;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ejemplo.pantallasled.camara.AnalizadorFotos.Resultado;
import com.ejemplo.pantallasled.camara.Casilla;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Defecto de la Prueba 4 (19/11/2026): «foto.png: 1 marcas» y «Análisis de 1 foto(s): 128 ms» se veían en el
 * panel pero NO llegaban a led-setup.log. Estos tests comprueban que ahora el mismo mensaje va a los dos lados,
 * que los errores/avisos del análisis quedan en el registro y que los mensajes de la tarjeta no se duplican.
 */
class CamaraRegistroTest {

    private Logger logger;
    private ListAppender<ILoggingEvent> eventos;

    @BeforeEach
    void escuchar() {
        logger = (Logger) LoggerFactory.getLogger(CamaraController.class);
        eventos = new ListAppender<>();
        eventos.start();
        logger.addAppender(eventos);
        logger.setLevel(Level.DEBUG);
    }

    @AfterEach
    void soltar() {
        logger.detachAppender(eventos);
    }

    private List<String> lineas() {
        return eventos.list.stream().map(e -> e.getLevel() + " " + e.getFormattedMessage()).toList();
    }

    @Test
    void mensajesDelPanelDeCamaraQuedanEnElRegistro() {
        List<String> panel = new ArrayList<>();
        Consumer<String> log = CamaraController.consumidorConRegistro(panel::add, true);
        log.accept("  codex-clipboard-3c42.png: 1 marcas");
        log.accept("  Análisis de 1 foto(s): 128 ms");

        assertThat(panel).containsExactly("  codex-clipboard-3c42.png: 1 marcas", "  Análisis de 1 foto(s): 128 ms");
        assertThat(lineas()).containsExactly(
                "INFO [Cámara] codex-clipboard-3c42.png: 1 marcas",
                "INFO [Cámara] Análisis de 1 foto(s): 128 ms");
    }

    @Test
    void mensajesDeLaTarjetaNoSeDuplican() {
        // el servicio ya los registra como «[Servicio] …»; el controlador solo los pone en el panel
        List<String> panel = new ArrayList<>();
        CamaraController.consumidorConRegistro(panel::add, false).accept("Respaldo guardado");
        assertThat(panel).containsExactly("Respaldo guardado");
        assertThat(lineas()).isEmpty();
    }

    @Test
    void erroresAvisosYFaltantesDelAnalisisQuedanEnElRegistro() {
        Casilla k = new Casilla(0, 1, 1, 128, 0, 128, 128);
        Resultado r = new Resultado(Map.of(), List.of(1),
                List.of("No se encontró ninguna marca en las fotos."),
                List.of("Gabinete P:01 #002 parece girado."), List.of(), 128, 128);
        CamaraController.registrarResultado(r, Map.of(1, k));

        assertThat(lineas()).containsExactly(
                "INFO [Interfaz] Análisis: 0 ubicadas, 1 faltantes, 1 errores",
                "WARN [Cámara] Error de análisis: No se encontró ninguna marca en las fotos.",
                "INFO [Cámara] Aviso de análisis: Gabinete P:01 #002 parece girado.",
                "INFO [Cámara] Faltan: P:01 #002");
    }

    @Test
    void sinPosicionSeguraSeDistingueDeLasUbicadas() {
        // Prueba 9, L1557: «4 ubicadas, 0 faltantes, 0 errores, 3 sin posición segura» se leía como 4 bien ubicadas
        Map<Integer, int[]> celdas = new java.util.LinkedHashMap<>();
        for (int i = 0; i < 4; i++) {
            celdas.put(i, new int[]{i, 0});
        }
        Resultado r = new Resultado(celdas, List.of(), List.of(), List.of(), List.of(), 128, 128, List.of(1, 2, 3));
        CamaraController.registrarResultado(r, Map.of());

        assertThat(lineas()).first().isEqualTo(
                "INFO [Interfaz] Análisis: 4 vistas (1 con posición segura, 3 sin posición segura), 0 faltantes, 0 errores");
    }

    @Test
    void marcasAjenasSeNombranEnElRegistro() {
        org.opencv.core.Point[] e = {new org.opencv.core.Point(0, 0), new org.opencv.core.Point(1, 0),
                new org.opencv.core.Point(1, 1), new org.opencv.core.Point(0, 1)};
        // la ajena está en otro lugar de la foto (si cayera encima de la real se descartaría por «encima»)
        org.opencv.core.Point[] otra = {new org.opencv.core.Point(5, 0), new org.opencv.core.Point(6, 0),
                new org.opencv.core.Point(6, 1), new org.opencv.core.Point(5, 1)};
        List<com.ejemplo.pantallasled.camara.DetectorMarcas.Marca> marcas = List.of(
                new com.ejemplo.pantallasled.camara.DetectorMarcas.Marca(0, e),
                new com.ejemplo.pantallasled.camara.DetectorMarcas.Marca(190, otra));
        assertThat(CamaraController.describirMarcas(marcas.subList(0, 1), java.util.Set.of(0))).isEqualTo("1 marcas");
        assertThat(CamaraController.describirMarcas(marcas, java.util.Set.of(0)))
                .isEqualTo("2 marcas (1 de esta pantalla; ignoradas: 190)");
    }

    @Test
    void marcasDeformadasSeNombranAparte() {
        // como la id 22 de la Prueba 5: diminuta y aplastada (lados 5 a 43 px)
        org.opencv.core.Point[] deforme = {new org.opencv.core.Point(0, 0), new org.opencv.core.Point(43, 0),
                new org.opencv.core.Point(43, 5), new org.opencv.core.Point(0, 5)};
        org.opencv.core.Point[] cuadrada = {new org.opencv.core.Point(0, 0), new org.opencv.core.Point(400, 0),
                new org.opencv.core.Point(400, 400), new org.opencv.core.Point(0, 400)};
        var falsa = new com.ejemplo.pantallasled.camara.DetectorMarcas.Marca(22, deforme);
        var real = new com.ejemplo.pantallasled.camara.DetectorMarcas.Marca(0, cuadrada);
        assertThat(CamaraController.describirMarcas(List.of(falsa), java.util.Set.of(0)))
                .isEqualTo("1 marcas (0 de esta pantalla; descartadas por forma deformada: 22)");
        assertThat(CamaraController.describirMarcas(List.of(real, falsa), java.util.Set.of(0, 22)))
                .isEqualTo("2 marcas (1 de esta pantalla; descartadas por forma deformada: 22)");
    }

    @Test
    void errorSinMensajeNoQuedaVacio() {
        assertThat(CamaraController.mensajeDeError(new NullPointerException())).isEqualTo("NullPointerException");
        assertThat(CamaraController.mensajeDeError(new IllegalStateException("La foto no se pudo leer")))
                .isEqualTo("La foto no se pudo leer");
        assertThat(CamaraController.mensajeDeError(null)).isEqualTo("Error desconocido");
    }
}
