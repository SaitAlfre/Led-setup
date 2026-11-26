package com.ejemplo.pantallasled.controller;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.ejemplo.pantallasled.camara.SaDuJoErAnalizadorFotos.SaDuJoErResultado;
import com.ejemplo.pantallasled.camara.SaDuJoErCasilla;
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
class SaDuJoErCamaraRegistroTest {

    private Logger logger;
    private ListAppender<ILoggingEvent> eventos;

    @BeforeEach
    void saDuJoErEscuchar() {
        logger = (Logger) LoggerFactory.getLogger(SaDuJoErCamaraController.class);
        eventos = new ListAppender<>();
        eventos.start();
        logger.addAppender(eventos);
        logger.setLevel(Level.DEBUG);
    }

    @AfterEach
    void saDuJoErSoltar() {
        logger.detachAppender(eventos);
    }

    private List<String> saDuJoErLineas() {
        return eventos.list.stream().map(saDuJoErE -> saDuJoErE.getLevel() + " " + saDuJoErE.getFormattedMessage()).toList();
    }

    @Test
    void saDuJoErMensajesDelPanelDeCamaraQuedanEnElRegistro() {
        List<String> saDuJoErPanel = new ArrayList<>();
        Consumer<String> saDuJoErLog = SaDuJoErCamaraController.saDuJoErConsumidorConRegistro(saDuJoErPanel::add, true);
        saDuJoErLog.accept("  codex-clipboard-3c42.png: 1 marcas");
        saDuJoErLog.accept("  Análisis de 1 foto(s): 128 ms");

        assertThat(saDuJoErPanel).containsExactly("  codex-clipboard-3c42.png: 1 marcas", "  Análisis de 1 foto(s): 128 ms");
        assertThat(saDuJoErLineas()).containsExactly(
                "INFO [Cámara] codex-clipboard-3c42.png: 1 marcas",
                "INFO [Cámara] Análisis de 1 foto(s): 128 ms");
    }

    @Test
    void saDuJoErMensajesDeLaTarjetaNoSeDuplican() {
        // el servicio ya los registra como «[Servicio] …»; el controlador solo los pone en el panel
        List<String> saDuJoErPanel = new ArrayList<>();
        SaDuJoErCamaraController.saDuJoErConsumidorConRegistro(saDuJoErPanel::add, false).accept("Respaldo guardado");
        assertThat(saDuJoErPanel).containsExactly("Respaldo guardado");
        assertThat(saDuJoErLineas()).isEmpty();
    }

    @Test
    void saDuJoErErroresAvisosYFaltantesDelAnalisisQuedanEnElRegistro() {
        SaDuJoErCasilla saDuJoErK = new SaDuJoErCasilla(0, 1, 1, 128, 0, 128, 128);
        SaDuJoErResultado saDuJoErR = new SaDuJoErResultado(Map.of(), List.of(1),
                List.of("No se encontró ninguna marca en las fotos."),
                List.of("Gabinete P:01 #002 parece girado."), List.of(), 128, 128);
        SaDuJoErCamaraController.saDuJoErRegistrarResultado(saDuJoErR, Map.of(1, saDuJoErK));

        assertThat(saDuJoErLineas()).containsExactly(
                "INFO [Interfaz] Análisis: 0 ubicadas, 1 faltantes, 1 errores",
                "WARN [Cámara] Error de análisis: No se encontró ninguna marca en las fotos.",
                "INFO [Cámara] Aviso de análisis: Gabinete P:01 #002 parece girado.",
                "INFO [Cámara] Faltan: P:01 #002");
    }

    @Test
    void saDuJoErSinPosicionSeguraSeDistingueDeLasUbicadas() {
        // Prueba 9, L1557: «4 ubicadas, 0 faltantes, 0 errores, 3 sin posición segura» se leía como 4 bien ubicadas
        Map<Integer, int[]> saDuJoErCeldas = new java.util.LinkedHashMap<>();
        for (int saDuJoErI = 0; saDuJoErI < 4; saDuJoErI++) {
            saDuJoErCeldas.put(saDuJoErI, new int[]{saDuJoErI, 0});
        }
        SaDuJoErResultado saDuJoErR = new SaDuJoErResultado(saDuJoErCeldas, List.of(), List.of(), List.of(), List.of(), 128, 128, List.of(1, 2, 3));
        SaDuJoErCamaraController.saDuJoErRegistrarResultado(saDuJoErR, Map.of());

        assertThat(saDuJoErLineas()).first().isEqualTo(
                "INFO [Interfaz] Análisis: 4 vistas (1 con posición segura, 3 sin posición segura), 0 faltantes, 0 errores");
    }

    @Test
    void saDuJoErMarcasAjenasSeNombranEnElRegistro() {
        org.opencv.core.Point[] saDuJoErE = {new org.opencv.core.Point(0, 0), new org.opencv.core.Point(1, 0),
                new org.opencv.core.Point(1, 1), new org.opencv.core.Point(0, 1)};
        // la ajena está en otro lugar de la foto (si cayera encima de la real se descartaría por «encima»)
        org.opencv.core.Point[] saDuJoErOtra = {new org.opencv.core.Point(5, 0), new org.opencv.core.Point(6, 0),
                new org.opencv.core.Point(6, 1), new org.opencv.core.Point(5, 1)};
        List<com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca> saDuJoErMarcas = List.of(
                new com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca(0, saDuJoErE),
                new com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca(190, saDuJoErOtra));
        assertThat(SaDuJoErCamaraController.saDuJoErDescribirMarcas(saDuJoErMarcas.subList(0, 1), java.util.Set.of(0))).isEqualTo("1 marcas");
        assertThat(SaDuJoErCamaraController.saDuJoErDescribirMarcas(saDuJoErMarcas, java.util.Set.of(0)))
                .isEqualTo("2 marcas (1 de esta pantalla; ignoradas: 190)");
    }

    @Test
    void saDuJoErMarcasDeformadasSeNombranAparte() {
        // como la id 22 de la Prueba 5: diminuta y aplastada (lados 5 a 43 px)
        org.opencv.core.Point[] saDuJoErDeforme = {new org.opencv.core.Point(0, 0), new org.opencv.core.Point(43, 0),
                new org.opencv.core.Point(43, 5), new org.opencv.core.Point(0, 5)};
        org.opencv.core.Point[] saDuJoErCuadrada = {new org.opencv.core.Point(0, 0), new org.opencv.core.Point(400, 0),
                new org.opencv.core.Point(400, 400), new org.opencv.core.Point(0, 400)};
        var saDuJoErFalsa = new com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca(22, saDuJoErDeforme);
        var saDuJoErReal = new com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca(0, saDuJoErCuadrada);
        assertThat(SaDuJoErCamaraController.saDuJoErDescribirMarcas(List.of(saDuJoErFalsa), java.util.Set.of(0)))
                .isEqualTo("1 marcas (0 de esta pantalla; descartadas por forma deformada: 22)");
        assertThat(SaDuJoErCamaraController.saDuJoErDescribirMarcas(List.of(saDuJoErReal, saDuJoErFalsa), java.util.Set.of(0, 22)))
                .isEqualTo("2 marcas (1 de esta pantalla; descartadas por forma deformada: 22)");
    }

    @Test
    void saDuJoErErrorSinMensajeNoQuedaVacio() {
        assertThat(SaDuJoErCamaraController.saDuJoErMensajeDeError(new NullPointerException())).isEqualTo("NullPointerException");
        assertThat(SaDuJoErCamaraController.saDuJoErMensajeDeError(new IllegalStateException("La foto no se pudo leer")))
                .isEqualTo("La foto no se pudo leer");
        assertThat(SaDuJoErCamaraController.saDuJoErMensajeDeError(null)).isEqualTo("Error desconocido");
    }
}
