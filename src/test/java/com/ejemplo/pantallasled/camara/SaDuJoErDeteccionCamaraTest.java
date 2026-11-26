package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.SaDuJoErAnalizadorFotos.SaDuJoErResultado;
import com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca;
import com.ejemplo.pantallasled.camara.SaDuJoErPlanNumeracion.SaDuJoErNumeracion;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo.SaDuJoErPlanPuerto;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Size;
import org.opencv.imgcodecs.Imgcodecs;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pruebas de la deteccion por camara con fotos simuladas (sin camara ni tarjeta): pantallas en zigzag, con
 * perspectiva, borrosas, con reflejo de sol, por piezas con huecos, en varias fotos y en dos paredes.
 * Las fotos generadas quedan en target/fotos-simuladas para mirarlas.
 */
class SaDuJoErDeteccionCamaraTest {

    static final Path SALIDA = Path.of("target", "fotos-simuladas");

    @BeforeAll
    static void saDuJoErCargar() throws Exception {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        Files.createDirectories(SALIDA);
    }

    /** Pantalla de la foto del usuario: 8×3, puerto 1 = 16 gabinetes en zigzag (2 filas), puerto 2 = 8. */
    static Map<Integer, int[]> saDuJoErZigzag8x3() {
        Map<Integer, int[]> saDuJoErM = new LinkedHashMap<>();
        for (int saDuJoErI = 0; saDuJoErI < 8; saDuJoErI++) {
            saDuJoErM.put(saDuJoErI, new int[]{7 - saDuJoErI, 1});          // P:01 #001..#008 fila de abajo, de derecha a izquierda
            saDuJoErM.put(8 + saDuJoErI, new int[]{saDuJoErI, 0});          // P:01 #009..#016 fila de arriba, de izquierda a derecha
            saDuJoErM.put(16 + saDuJoErI, new int[]{7 - saDuJoErI, 2});     // P:02 #001..#008 ultima fila, de derecha a izquierda
        }
        return saDuJoErM;
    }

    static void saDuJoErGuardar(String saDuJoErNombre, Mat saDuJoErFoto) {
        Imgcodecs.imwrite(SALIDA.resolve(saDuJoErNombre).toString(), saDuJoErFoto);
    }

    static void saDuJoErMismoMapa(SaDuJoErResultado saDuJoErR, Map<Integer, int[]> saDuJoErEsperado) {
        assertThat(saDuJoErR.errores()).isEmpty();
        assertThat(saDuJoErR.faltantes()).isEmpty();
        assertThat(saDuJoErR.celdas()).hasSize(saDuJoErEsperado.size());
        int saDuJoErMinC = saDuJoErEsperado.values().stream().mapToInt(saDuJoErC -> saDuJoErC[0]).min().orElse(0);
        int saDuJoErMinF = saDuJoErEsperado.values().stream().mapToInt(saDuJoErC -> saDuJoErC[1]).min().orElse(0);
        saDuJoErEsperado.forEach((saDuJoErId, saDuJoErC) -> assertThat(saDuJoErR.celdas().get(saDuJoErId)).as("marca " + saDuJoErId)
                .containsExactly(saDuJoErC[0] - saDuJoErMinC, saDuJoErC[1] - saDuJoErMinF));
    }

    @Test
    void saDuJoErNumeracionRepartePuertosYRespetaLimite() {
        SaDuJoErInfoTarjeta saDuJoErInfo = SaDuJoErFotoSimulada.saDuJoErInfo(16, 8);
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        assertThat(saDuJoErN.errores()).isEmpty();
        assertThat(saDuJoErN.casillas()).hasSize(24);
        assertThat(saDuJoErN.casillas().stream().map(SaDuJoErCasilla::idMarca).distinct()).hasSize(24);
        SaDuJoErPlanPuerto saDuJoErP1 = saDuJoErN.plan().puertos().get(0);
        SaDuJoErPlanPuerto saDuJoErP2 = saDuJoErN.plan().puertos().get(1);
        assertThat(saDuJoErP1.ancho() * saDuJoErP1.alto()).isLessThanOrEqualTo(650_000);
        assertThat(saDuJoErP2.y()).isGreaterThanOrEqualTo(saDuJoErP1.y() + saDuJoErP1.alto());   // cada puerto en filas propias
        assertThat(saDuJoErN.plan().errores()).isEmpty();

        // 39 gabinetes de 128×128 (639 k px) caben en un puerto: la numeracion no debe pasar de 650 k
        SaDuJoErNumeracion saDuJoErGrande = SaDuJoErPlanNumeracion.saDuJoErCrear(SaDuJoErFotoSimulada.saDuJoErInfo(39, 0), 1920, 1080);
        SaDuJoErPlanPuerto saDuJoErG = saDuJoErGrande.plan().puertos().get(0);
        assertThat((long) saDuJoErG.ancho() * saDuJoErG.alto()).isLessThanOrEqualTo(650_000L);
        assertThat(saDuJoErGrande.plan().errores()).isEmpty();
    }

    @Test
    void saDuJoErNumeracionDeUnSoloGabineteEsElCasoProbado() {
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(SaDuJoErFotoSimulada.saDuJoErInfo(1, 0), 1920, 1080);
        assertThat(saDuJoErN.plan().probado()).isTrue();
        assertThat(saDuJoErN.plan().puertos().get(0).ancho()).isEqualTo(128);
    }

    @Test
    void saDuJoErZigzagDeFrenteDaElMapaExacto() {
        SaDuJoErInfoTarjeta saDuJoErInfo = SaDuJoErFotoSimulada.saDuJoErInfo(16, 8);
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        Map<Integer, int[]> saDuJoErFisico = saDuJoErZigzag8x3();
        Mat saDuJoErVideo = SaDuJoErDibujoPatron.saDuJoErNumeracion(1920, 1080, saDuJoErN.casillas(), 170);
        saDuJoErGuardar("00-video-numeracion.png", saDuJoErVideo);
        Mat saDuJoErFis = SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErFisico, List.of());
        Mat saDuJoErFoto = SaDuJoErFotoSimulada.saDuJoErEnsuciar(SaDuJoErFotoSimulada.saDuJoErProyectar(saDuJoErFis, new Size(1600, 900),
                SaDuJoErFotoSimulada.saDuJoErRect(200, 180, 1400, 630), null), 1.2, 4, 1);
        saDuJoErGuardar("01-zigzag-frente.jpg", saDuJoErFoto);

        long saDuJoErT0 = System.nanoTime();
        List<SaDuJoErMarca> saDuJoErMarcas = SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErFoto);
        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(saDuJoErMarcas), saDuJoErN.saDuJoErPorMarca());
        long saDuJoErMs = (System.nanoTime() - saDuJoErT0) / 1_000_000;
        saDuJoErMismoMapa(saDuJoErR, saDuJoErFisico);
        assertThat(saDuJoErMs).as("analizar una foto debe tardar menos de 2 s").isLessThan(2000);

        // Mapa final: P1 = 1024×256 arriba, P2 = 1024×128 debajo; P1 #001 en la esquina inferior derecha
        SaDuJoErPlanSeteo saDuJoErPlan = SaDuJoErMapaDesdeCeldas.saDuJoErPlan(saDuJoErInfo, saDuJoErR.saDuJoErPosiciones(saDuJoErN.saDuJoErPorMarca()), "Cámara");
        assertThat(saDuJoErPlan.errores()).isEmpty();
        SaDuJoErPlanPuerto saDuJoErP1 = saDuJoErPlan.puertos().get(0);
        SaDuJoErPlanPuerto saDuJoErP2 = saDuJoErPlan.puertos().get(1);
        assertThat(new int[]{saDuJoErP1.ancho(), saDuJoErP1.alto(), saDuJoErP1.x(), saDuJoErP1.y()}).containsExactly(1024, 256, 0, 0);
        assertThat(new int[]{saDuJoErP2.ancho(), saDuJoErP2.alto(), saDuJoErP2.x(), saDuJoErP2.y()}).containsExactly(1024, 128, 0, 256);
        assertThat(new int[]{saDuJoErP1.receptoras().get(0).x(), saDuJoErP1.receptoras().get(0).y()}).containsExactly(896, 128);
        assertThat(new int[]{saDuJoErP1.receptoras().get(8).x(), saDuJoErP1.receptoras().get(8).y()}).containsExactly(0, 0);
        assertThat(new int[]{saDuJoErP2.receptoras().get(7).x(), saDuJoErP2.receptoras().get(7).y()}).containsExactly(0, 0);
    }

    @Test
    void saDuJoErFotoInclinadaBorrosaYConRuido() {
        SaDuJoErInfoTarjeta saDuJoErInfo = SaDuJoErFotoSimulada.saDuJoErInfo(16, 8);
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        Map<Integer, int[]> saDuJoErFisico = saDuJoErZigzag8x3();
        Mat saDuJoErVideo = SaDuJoErDibujoPatron.saDuJoErNumeracion(1920, 1080, saDuJoErN.casillas(), 170);
        Mat saDuJoErFis = SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErFisico, List.of());
        // tomada de costado y girada: el lado derecho se ve mas chico
        Point[] saDuJoErDestino = {new Point(260, 120), new Point(1330, 260), new Point(1290, 640), new Point(180, 700)};
        Mat saDuJoErFoto = SaDuJoErFotoSimulada.saDuJoErEnsuciar(SaDuJoErFotoSimulada.saDuJoErProyectar(saDuJoErFis, new Size(1600, 900), saDuJoErDestino, null), 1.8, 8, 2);
        saDuJoErGuardar("02-zigzag-inclinada.jpg", saDuJoErFoto);
        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErFoto)), saDuJoErN.saDuJoErPorMarca());
        saDuJoErMismoMapa(saDuJoErR, saDuJoErFisico);
    }

    @Test
    void saDuJoErReflejoDeSolSeResuelveConDestello() {
        SaDuJoErInfoTarjeta saDuJoErInfo = SaDuJoErFotoSimulada.saDuJoErInfo(16, 8);
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        Map<Integer, int[]> saDuJoErFisico = saDuJoErZigzag8x3();
        Mat saDuJoErVideo = SaDuJoErDibujoPatron.saDuJoErNumeracion(1920, 1080, saDuJoErN.casillas(), 170);
        Mat saDuJoErFis = SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErFisico, List.of());
        Size saDuJoErTam = new Size(1600, 900);
        Point[] saDuJoErDestino = SaDuJoErFotoSimulada.saDuJoErRect(200, 180, 1400, 630);
        Mat saDuJoErLimpia = SaDuJoErFotoSimulada.saDuJoErProyectar(saDuJoErFis, saDuJoErTam, saDuJoErDestino, null);
        // el sol tapa el gabinete P:01 #005 (celda 3,1)
        Point saDuJoErSol = new Point(200 + 3.5 * 150, 180 + 1.5 * 150);
        Mat saDuJoErFoto = SaDuJoErFotoSimulada.saDuJoErReflejo(saDuJoErLimpia, saDuJoErSol, new Size(95, 80));
        saDuJoErGuardar("03-reflejo-sol.jpg", saDuJoErFoto);

        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErFoto)), saDuJoErN.saDuJoErPorMarca());
        assertThat(saDuJoErR.faltantes()).contains(4);      // id 4 = P:01 #005
        assertThat(saDuJoErR.errores()).isEmpty();

        // destello: todo negro vs solo el #005 encendido, con el mismo sol encima
        Mat saDuJoErNegro = SaDuJoErFotoSimulada.saDuJoErReflejo(SaDuJoErFotoSimulada.saDuJoErProyectar(SaDuJoErFotoSimulada.saDuJoErPantallaFisica(
                SaDuJoErDibujoPatron.saDuJoErDestello(1920, 1080, null, 170), saDuJoErN.saDuJoErPorMarca(), saDuJoErFisico, List.of()), saDuJoErTam, saDuJoErDestino, null), saDuJoErSol, new Size(95, 80));
        SaDuJoErResultado saDuJoErActual = saDuJoErR;
        for (int saDuJoErId : saDuJoErR.faltantes()) {
            Mat saDuJoErLuz = SaDuJoErFotoSimulada.saDuJoErReflejo(SaDuJoErFotoSimulada.saDuJoErProyectar(SaDuJoErFotoSimulada.saDuJoErPantallaFisica(
                    SaDuJoErDibujoPatron.saDuJoErDestello(1920, 1080, saDuJoErN.saDuJoErPorMarca().get(saDuJoErId), 255), saDuJoErN.saDuJoErPorMarca(), saDuJoErFisico, List.of()),
                    saDuJoErTam, saDuJoErDestino, null), saDuJoErSol, new Size(95, 80));
            Point saDuJoErP = SaDuJoErDestello.saDuJoErUbicar(saDuJoErNegro, saDuJoErLuz);
            assertThat(saDuJoErP).as("destello de " + saDuJoErId).isNotNull();
            int[] saDuJoErCelda = SaDuJoErAnalizadorFotos.saDuJoErCeldaDeDestello(saDuJoErActual, 0, saDuJoErP);
            assertThat(saDuJoErCelda).as("celda de " + saDuJoErId).isNotNull();
            saDuJoErActual = saDuJoErActual.saDuJoErConCelda(saDuJoErId, saDuJoErCelda[0], saDuJoErCelda[1]);
        }
        saDuJoErMismoMapa(saDuJoErActual, saDuJoErFisico);
    }

    @Test
    void saDuJoErLingotesConHuecos() {
        // Pantalla general 4×3 al centro y dos lingotes de 1×4 separados por una columna vacia
        SaDuJoErInfoTarjeta saDuJoErInfo = SaDuJoErFotoSimulada.saDuJoErInfo(12, 8);
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        Map<Integer, int[]> saDuJoErFisico = new LinkedHashMap<>();
        int saDuJoErId = 0;
        for (int saDuJoErF = 0; saDuJoErF < 3; saDuJoErF++) {
            for (int saDuJoErC = 0; saDuJoErC < 4; saDuJoErC++) {
                saDuJoErFisico.put(saDuJoErId++, new int[]{2 + (saDuJoErF % 2 == 0 ? saDuJoErC : 3 - saDuJoErC), 1 + saDuJoErF});
            }
        }
        for (int saDuJoErF = 0; saDuJoErF < 4; saDuJoErF++) {
            saDuJoErFisico.put(saDuJoErId++, new int[]{0, saDuJoErF});      // lingote izquierdo
        }
        for (int saDuJoErF = 0; saDuJoErF < 4; saDuJoErF++) {
            saDuJoErFisico.put(saDuJoErId++, new int[]{7, 3 - saDuJoErF});  // lingote derecho
        }
        Mat saDuJoErVideo = SaDuJoErDibujoPatron.saDuJoErNumeracion(1920, 1080, saDuJoErN.casillas(), 170);
        Mat saDuJoErFis = SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErFisico, List.of());
        Point[] saDuJoErDestino = {new Point(150, 100), new Point(1450, 140), new Point(1430, 780), new Point(170, 760)};
        Mat saDuJoErFoto = SaDuJoErFotoSimulada.saDuJoErEnsuciar(SaDuJoErFotoSimulada.saDuJoErProyectar(saDuJoErFis, new Size(1600, 900), saDuJoErDestino, null), 1.0, 5, 3);
        saDuJoErGuardar("04-lingotes.jpg", saDuJoErFoto);
        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErFoto)), saDuJoErN.saDuJoErPorMarca());
        saDuJoErMismoMapa(saDuJoErR, saDuJoErFisico);
    }

    @Test
    void saDuJoErVariasFotosQueSeCruzanSeUnen() {
        SaDuJoErInfoTarjeta saDuJoErInfo = SaDuJoErFotoSimulada.saDuJoErInfo(16, 8);
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        Map<Integer, int[]> saDuJoErFisico = saDuJoErZigzag8x3();
        Mat saDuJoErVideo = SaDuJoErDibujoPatron.saDuJoErNumeracion(1920, 1080, saDuJoErN.casillas(), 170);
        // foto 1: columnas 0..4 ; foto 2: columnas 3..7 (se cruzan en 3 y 4), con distinta perspectiva
        Map<Integer, int[]> saDuJoErIzq = new HashMap<>();
        Map<Integer, int[]> saDuJoErDer = new HashMap<>();
        saDuJoErFisico.forEach((saDuJoErK, saDuJoErC) -> {
            if (saDuJoErC[0] <= 4) {
                saDuJoErIzq.put(saDuJoErK, saDuJoErC);
            }
            if (saDuJoErC[0] >= 3) {
                saDuJoErDer.put(saDuJoErK, new int[]{saDuJoErC[0] - 3, saDuJoErC[1]});
            }
        });
        Mat saDuJoErF1 = SaDuJoErFotoSimulada.saDuJoErEnsuciar(SaDuJoErFotoSimulada.saDuJoErProyectar(SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErIzq, List.of()),
                new Size(1400, 900), new Point[]{new Point(100, 150), new Point(1250, 200), new Point(1230, 720), new Point(120, 760)}, null), 1.0, 4, 4);
        Mat saDuJoErF2 = SaDuJoErFotoSimulada.saDuJoErEnsuciar(SaDuJoErFotoSimulada.saDuJoErProyectar(SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErDer, List.of()),
                new Size(1400, 900), new Point[]{new Point(160, 220), new Point(1300, 160), new Point(1320, 780), new Point(140, 700)}, null), 1.0, 4, 5);
        saDuJoErGuardar("05a-panoramica-izq.jpg", saDuJoErF1);
        saDuJoErGuardar("05b-panoramica-der.jpg", saDuJoErF2);
        // se mandan en cualquier orden
        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErF2), SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErF1)), saDuJoErN.saDuJoErPorMarca());
        saDuJoErMismoMapa(saDuJoErR, saDuJoErFisico);
    }

    @Test
    void saDuJoErDosParedesEnAnguloEnUnaFoto() {
        // pared izquierda 4×2 (puerto 1) y pared derecha 4×2 (puerto 2), en esquina como la foto del usuario
        SaDuJoErInfoTarjeta saDuJoErInfo = SaDuJoErFotoSimulada.saDuJoErInfo(8, 8);
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        Map<Integer, int[]> saDuJoErIzq = new LinkedHashMap<>();
        Map<Integer, int[]> saDuJoErDer = new LinkedHashMap<>();
        for (int saDuJoErI = 0; saDuJoErI < 8; saDuJoErI++) {
            saDuJoErIzq.put(saDuJoErI, new int[]{saDuJoErI % 4, saDuJoErI / 4});
            saDuJoErDer.put(8 + saDuJoErI, new int[]{saDuJoErI % 4, saDuJoErI / 4});
        }
        Mat saDuJoErVideo = SaDuJoErDibujoPatron.saDuJoErNumeracion(1920, 1080, saDuJoErN.casillas(), 170);
        Size saDuJoErTam = new Size(1700, 900);
        Mat saDuJoErFoto = SaDuJoErFotoSimulada.saDuJoErProyectar(SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErIzq, List.of()), saDuJoErTam,
                new Point[]{new Point(80, 120), new Point(800, 260), new Point(800, 640), new Point(80, 760)}, null);
        saDuJoErFoto = SaDuJoErFotoSimulada.saDuJoErProyectar(SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErDer, List.of()), saDuJoErTam,
                new Point[]{new Point(860, 260), new Point(1620, 110), new Point(1620, 770), new Point(860, 640)}, saDuJoErFoto);
        saDuJoErFoto = SaDuJoErFotoSimulada.saDuJoErEnsuciar(saDuJoErFoto, 1.0, 4, 6);
        saDuJoErGuardar("06-dos-paredes.jpg", saDuJoErFoto);
        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErFoto)), saDuJoErN.saDuJoErPorMarca());
        Map<Integer, int[]> saDuJoErEsperado = new LinkedHashMap<>(saDuJoErIzq);
        saDuJoErDer.forEach((saDuJoErK, saDuJoErC) -> saDuJoErEsperado.put(saDuJoErK, new int[]{saDuJoErC[0] + 4, saDuJoErC[1]}));   // pared derecha a continuacion
        saDuJoErMismoMapa(saDuJoErR, saDuJoErEsperado);
        assertThat(saDuJoErR.avisos()).anyMatch(saDuJoErA -> saDuJoErA.contains("a la derecha"));
    }

    @Test
    void saDuJoErGabineteGiradoSeAvisa() {
        SaDuJoErInfoTarjeta saDuJoErInfo = SaDuJoErFotoSimulada.saDuJoErInfo(8, 0);
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        Map<Integer, int[]> saDuJoErFisico = new LinkedHashMap<>();
        for (int saDuJoErI = 0; saDuJoErI < 8; saDuJoErI++) {
            saDuJoErFisico.put(saDuJoErI, new int[]{saDuJoErI % 4, saDuJoErI / 4});
        }
        Mat saDuJoErVideo = SaDuJoErDibujoPatron.saDuJoErNumeracion(1920, 1080, saDuJoErN.casillas(), 170);
        Mat saDuJoErFoto = SaDuJoErFotoSimulada.saDuJoErProyectar(SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErFisico, List.of(5)),
                new Size(1200, 800), SaDuJoErFotoSimulada.saDuJoErRect(100, 100, 1100, 600), null);
        saDuJoErGuardar("07-girado.jpg", saDuJoErFoto);
        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErFoto)), saDuJoErN.saDuJoErPorMarca());
        assertThat(saDuJoErR.faltantes()).containsExactly(5);
        assertThat(saDuJoErR.avisos()).anyMatch(saDuJoErA -> saDuJoErA.contains("girado"));
        assertThat(saDuJoErR.saDuJoErConCelda(5, 1, 1).saDuJoErCompleto()).isTrue();    // se puede colocar a mano
    }

    @Test
    void saDuJoErPixelesLedPunteadosYDesdeLejos() {
        SaDuJoErInfoTarjeta saDuJoErInfo = SaDuJoErFotoSimulada.saDuJoErInfo(16, 8);
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        Map<Integer, int[]> saDuJoErFisico = saDuJoErZigzag8x3();
        Mat saDuJoErVideo = SaDuJoErDibujoPatron.saDuJoErNumeracion(1920, 1080, saDuJoErN.casillas(), 170);
        Mat saDuJoErFis = SaDuJoErFotoSimulada.saDuJoErRejillaLed(SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErFisico, List.of()));
        // desde lejos: cada gabinete ocupa unos 70 px de la foto, un poco inclinada
        Point[] saDuJoErDestino = {new Point(420, 300), new Point(980, 330), new Point(975, 545), new Point(415, 520)};
        Mat saDuJoErFoto = SaDuJoErFotoSimulada.saDuJoErEnsuciar(SaDuJoErFotoSimulada.saDuJoErProyectar(saDuJoErFis, new Size(1400, 900), saDuJoErDestino, null), 0.8, 6, 7);
        saDuJoErGuardar("08-pixeles-led-lejos.jpg", saDuJoErFoto);
        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErFoto)), saDuJoErN.saDuJoErPorMarca());
        saDuJoErMismoMapa(saDuJoErR, saDuJoErFisico);
    }

    @Test
    void saDuJoErFotoSinMarcasDaErrorClaro() {
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(SaDuJoErFotoSimulada.saDuJoErInfo(4, 0), 1920, 1080);
        Mat saDuJoErNegra = Mat.zeros(600, 800, org.opencv.core.CvType.CV_8UC3);
        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErNegra)), saDuJoErN.saDuJoErPorMarca());
        assertThat(saDuJoErR.errores()).anyMatch(saDuJoErE -> saDuJoErE.contains("No se encontró ninguna marca"));
        assertThat(saDuJoErR.faltantes()).hasSize(4);
    }

    @Test
    void saDuJoErPuertoQuePasaElLimiteNoSePuedeSetear() {
        // 1 puerto con 40 gabinetes en una sola fila de 5120×128 = 655 360 px > 650 000
        SaDuJoErInfoTarjeta saDuJoErInfo = SaDuJoErFotoSimulada.saDuJoErInfo(40, 0);
        Map<String, int[]> saDuJoErPos = new HashMap<>();
        for (int saDuJoErI = 0; saDuJoErI < 40; saDuJoErI++) {
            saDuJoErPos.put(SaDuJoErMapaDesdeCeldas.saDuJoErClave(0, saDuJoErI), new int[]{saDuJoErI * 128, 0});
        }
        SaDuJoErPlanSeteo saDuJoErPlan = SaDuJoErMapaDesdeCeldas.saDuJoErPlan(saDuJoErInfo, saDuJoErPos, "Cámara");
        assertThat(saDuJoErPlan.saDuJoErSePuedeSetear()).isFalse();
        assertThat(saDuJoErPlan.errores()).anyMatch(saDuJoErE -> saDuJoErE.contains("650000"));
        List<String> saDuJoErFaltan = new ArrayList<>(SaDuJoErMapaDesdeCeldas.saDuJoErPlan(saDuJoErInfo, Map.of(), "x").errores());
        assertThat(saDuJoErFaltan).anyMatch(saDuJoErE -> saDuJoErE.contains("Falta ubicar"));
    }
}
