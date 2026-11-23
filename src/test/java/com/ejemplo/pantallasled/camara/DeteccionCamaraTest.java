package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.AnalizadorFotos.Resultado;
import com.ejemplo.pantallasled.camara.DetectorMarcas.Marca;
import com.ejemplo.pantallasled.camara.PlanNumeracion.Numeracion;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo.PlanPuerto;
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
class DeteccionCamaraTest {

    static final Path SALIDA = Path.of("target", "fotos-simuladas");

    @BeforeAll
    static void cargar() throws Exception {
        OpenCvLocal.cargar();
        Files.createDirectories(SALIDA);
    }

    /** Pantalla de la foto del usuario: 8×3, puerto 1 = 16 gabinetes en zigzag (2 filas), puerto 2 = 8. */
    static Map<Integer, int[]> zigzag8x3() {
        Map<Integer, int[]> m = new LinkedHashMap<>();
        for (int i = 0; i < 8; i++) {
            m.put(i, new int[]{7 - i, 1});          // P:01 #001..#008 fila de abajo, de derecha a izquierda
            m.put(8 + i, new int[]{i, 0});          // P:01 #009..#016 fila de arriba, de izquierda a derecha
            m.put(16 + i, new int[]{7 - i, 2});     // P:02 #001..#008 ultima fila, de derecha a izquierda
        }
        return m;
    }

    static void guardar(String nombre, Mat foto) {
        Imgcodecs.imwrite(SALIDA.resolve(nombre).toString(), foto);
    }

    static void mismoMapa(Resultado r, Map<Integer, int[]> esperado) {
        assertThat(r.errores()).isEmpty();
        assertThat(r.faltantes()).isEmpty();
        assertThat(r.celdas()).hasSize(esperado.size());
        int minC = esperado.values().stream().mapToInt(c -> c[0]).min().orElse(0);
        int minF = esperado.values().stream().mapToInt(c -> c[1]).min().orElse(0);
        esperado.forEach((id, c) -> assertThat(r.celdas().get(id)).as("marca " + id)
                .containsExactly(c[0] - minC, c[1] - minF));
    }

    @Test
    void numeracionRepartePuertosYRespetaLimite() {
        InfoTarjeta info = FotoSimulada.info(16, 8);
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        assertThat(n.errores()).isEmpty();
        assertThat(n.casillas()).hasSize(24);
        assertThat(n.casillas().stream().map(Casilla::idMarca).distinct()).hasSize(24);
        PlanPuerto p1 = n.plan().puertos().get(0);
        PlanPuerto p2 = n.plan().puertos().get(1);
        assertThat(p1.ancho() * p1.alto()).isLessThanOrEqualTo(650_000);
        assertThat(p2.y()).isGreaterThanOrEqualTo(p1.y() + p1.alto());   // cada puerto en filas propias
        assertThat(n.plan().errores()).isEmpty();

        // 39 gabinetes de 128×128 (639 k px) caben en un puerto: la numeracion no debe pasar de 650 k
        Numeracion grande = PlanNumeracion.crear(FotoSimulada.info(39, 0), 1920, 1080);
        PlanPuerto g = grande.plan().puertos().get(0);
        assertThat((long) g.ancho() * g.alto()).isLessThanOrEqualTo(650_000L);
        assertThat(grande.plan().errores()).isEmpty();
    }

    @Test
    void numeracionDeUnSoloGabineteEsElCasoProbado() {
        Numeracion n = PlanNumeracion.crear(FotoSimulada.info(1, 0), 1920, 1080);
        assertThat(n.plan().probado()).isTrue();
        assertThat(n.plan().puertos().get(0).ancho()).isEqualTo(128);
    }

    @Test
    void zigzagDeFrenteDaElMapaExacto() {
        InfoTarjeta info = FotoSimulada.info(16, 8);
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        Map<Integer, int[]> fisico = zigzag8x3();
        Mat video = DibujoPatron.numeracion(1920, 1080, n.casillas(), 170);
        guardar("00-video-numeracion.png", video);
        Mat fis = FotoSimulada.pantallaFisica(video, n.porMarca(), fisico, List.of());
        Mat foto = FotoSimulada.ensuciar(FotoSimulada.proyectar(fis, new Size(1600, 900),
                FotoSimulada.rect(200, 180, 1400, 630), null), 1.2, 4, 1);
        guardar("01-zigzag-frente.jpg", foto);

        long t0 = System.nanoTime();
        List<Marca> marcas = DetectorMarcas.detectar(foto);
        Resultado r = AnalizadorFotos.analizar(List.of(marcas), n.porMarca());
        long ms = (System.nanoTime() - t0) / 1_000_000;
        mismoMapa(r, fisico);
        assertThat(ms).as("analizar una foto debe tardar menos de 2 s").isLessThan(2000);

        // Mapa final: P1 = 1024×256 arriba, P2 = 1024×128 debajo; P1 #001 en la esquina inferior derecha
        PlanSeteo plan = MapaDesdeCeldas.plan(info, r.posiciones(n.porMarca()), "Cámara");
        assertThat(plan.errores()).isEmpty();
        PlanPuerto p1 = plan.puertos().get(0);
        PlanPuerto p2 = plan.puertos().get(1);
        assertThat(new int[]{p1.ancho(), p1.alto(), p1.x(), p1.y()}).containsExactly(1024, 256, 0, 0);
        assertThat(new int[]{p2.ancho(), p2.alto(), p2.x(), p2.y()}).containsExactly(1024, 128, 0, 256);
        assertThat(new int[]{p1.receptoras().get(0).x(), p1.receptoras().get(0).y()}).containsExactly(896, 128);
        assertThat(new int[]{p1.receptoras().get(8).x(), p1.receptoras().get(8).y()}).containsExactly(0, 0);
        assertThat(new int[]{p2.receptoras().get(7).x(), p2.receptoras().get(7).y()}).containsExactly(0, 0);
    }

    @Test
    void fotoInclinadaBorrosaYConRuido() {
        InfoTarjeta info = FotoSimulada.info(16, 8);
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        Map<Integer, int[]> fisico = zigzag8x3();
        Mat video = DibujoPatron.numeracion(1920, 1080, n.casillas(), 170);
        Mat fis = FotoSimulada.pantallaFisica(video, n.porMarca(), fisico, List.of());
        // tomada de costado y girada: el lado derecho se ve mas chico
        Point[] destino = {new Point(260, 120), new Point(1330, 260), new Point(1290, 640), new Point(180, 700)};
        Mat foto = FotoSimulada.ensuciar(FotoSimulada.proyectar(fis, new Size(1600, 900), destino, null), 1.8, 8, 2);
        guardar("02-zigzag-inclinada.jpg", foto);
        Resultado r = AnalizadorFotos.analizar(List.of(DetectorMarcas.detectar(foto)), n.porMarca());
        mismoMapa(r, fisico);
    }

    @Test
    void reflejoDeSolSeResuelveConDestello() {
        InfoTarjeta info = FotoSimulada.info(16, 8);
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        Map<Integer, int[]> fisico = zigzag8x3();
        Mat video = DibujoPatron.numeracion(1920, 1080, n.casillas(), 170);
        Mat fis = FotoSimulada.pantallaFisica(video, n.porMarca(), fisico, List.of());
        Size tam = new Size(1600, 900);
        Point[] destino = FotoSimulada.rect(200, 180, 1400, 630);
        Mat limpia = FotoSimulada.proyectar(fis, tam, destino, null);
        // el sol tapa el gabinete P:01 #005 (celda 3,1)
        Point sol = new Point(200 + 3.5 * 150, 180 + 1.5 * 150);
        Mat foto = FotoSimulada.reflejo(limpia, sol, new Size(95, 80));
        guardar("03-reflejo-sol.jpg", foto);

        Resultado r = AnalizadorFotos.analizar(List.of(DetectorMarcas.detectar(foto)), n.porMarca());
        assertThat(r.faltantes()).contains(4);      // id 4 = P:01 #005
        assertThat(r.errores()).isEmpty();

        // destello: todo negro vs solo el #005 encendido, con el mismo sol encima
        Mat negro = FotoSimulada.reflejo(FotoSimulada.proyectar(FotoSimulada.pantallaFisica(
                DibujoPatron.destello(1920, 1080, null, 170), n.porMarca(), fisico, List.of()), tam, destino, null), sol, new Size(95, 80));
        Resultado actual = r;
        for (int id : r.faltantes()) {
            Mat luz = FotoSimulada.reflejo(FotoSimulada.proyectar(FotoSimulada.pantallaFisica(
                    DibujoPatron.destello(1920, 1080, n.porMarca().get(id), 255), n.porMarca(), fisico, List.of()),
                    tam, destino, null), sol, new Size(95, 80));
            Point p = Destello.ubicar(negro, luz);
            assertThat(p).as("destello de " + id).isNotNull();
            int[] celda = AnalizadorFotos.celdaDeDestello(actual, 0, p);
            assertThat(celda).as("celda de " + id).isNotNull();
            actual = actual.conCelda(id, celda[0], celda[1]);
        }
        mismoMapa(actual, fisico);
    }

    @Test
    void lingotesConHuecos() {
        // Pantalla general 4×3 al centro y dos lingotes de 1×4 separados por una columna vacia
        InfoTarjeta info = FotoSimulada.info(12, 8);
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        Map<Integer, int[]> fisico = new LinkedHashMap<>();
        int id = 0;
        for (int f = 0; f < 3; f++) {
            for (int c = 0; c < 4; c++) {
                fisico.put(id++, new int[]{2 + (f % 2 == 0 ? c : 3 - c), 1 + f});
            }
        }
        for (int f = 0; f < 4; f++) {
            fisico.put(id++, new int[]{0, f});      // lingote izquierdo
        }
        for (int f = 0; f < 4; f++) {
            fisico.put(id++, new int[]{7, 3 - f});  // lingote derecho
        }
        Mat video = DibujoPatron.numeracion(1920, 1080, n.casillas(), 170);
        Mat fis = FotoSimulada.pantallaFisica(video, n.porMarca(), fisico, List.of());
        Point[] destino = {new Point(150, 100), new Point(1450, 140), new Point(1430, 780), new Point(170, 760)};
        Mat foto = FotoSimulada.ensuciar(FotoSimulada.proyectar(fis, new Size(1600, 900), destino, null), 1.0, 5, 3);
        guardar("04-lingotes.jpg", foto);
        Resultado r = AnalizadorFotos.analizar(List.of(DetectorMarcas.detectar(foto)), n.porMarca());
        mismoMapa(r, fisico);
    }

    @Test
    void variasFotosQueSeCruzanSeUnen() {
        InfoTarjeta info = FotoSimulada.info(16, 8);
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        Map<Integer, int[]> fisico = zigzag8x3();
        Mat video = DibujoPatron.numeracion(1920, 1080, n.casillas(), 170);
        // foto 1: columnas 0..4 ; foto 2: columnas 3..7 (se cruzan en 3 y 4), con distinta perspectiva
        Map<Integer, int[]> izq = new HashMap<>();
        Map<Integer, int[]> der = new HashMap<>();
        fisico.forEach((k, c) -> {
            if (c[0] <= 4) {
                izq.put(k, c);
            }
            if (c[0] >= 3) {
                der.put(k, new int[]{c[0] - 3, c[1]});
            }
        });
        Mat f1 = FotoSimulada.ensuciar(FotoSimulada.proyectar(FotoSimulada.pantallaFisica(video, n.porMarca(), izq, List.of()),
                new Size(1400, 900), new Point[]{new Point(100, 150), new Point(1250, 200), new Point(1230, 720), new Point(120, 760)}, null), 1.0, 4, 4);
        Mat f2 = FotoSimulada.ensuciar(FotoSimulada.proyectar(FotoSimulada.pantallaFisica(video, n.porMarca(), der, List.of()),
                new Size(1400, 900), new Point[]{new Point(160, 220), new Point(1300, 160), new Point(1320, 780), new Point(140, 700)}, null), 1.0, 4, 5);
        guardar("05a-panoramica-izq.jpg", f1);
        guardar("05b-panoramica-der.jpg", f2);
        // se mandan en cualquier orden
        Resultado r = AnalizadorFotos.analizar(List.of(DetectorMarcas.detectar(f2), DetectorMarcas.detectar(f1)), n.porMarca());
        mismoMapa(r, fisico);
    }

    @Test
    void dosParedesEnAnguloEnUnaFoto() {
        // pared izquierda 4×2 (puerto 1) y pared derecha 4×2 (puerto 2), en esquina como la foto del usuario
        InfoTarjeta info = FotoSimulada.info(8, 8);
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        Map<Integer, int[]> izq = new LinkedHashMap<>();
        Map<Integer, int[]> der = new LinkedHashMap<>();
        for (int i = 0; i < 8; i++) {
            izq.put(i, new int[]{i % 4, i / 4});
            der.put(8 + i, new int[]{i % 4, i / 4});
        }
        Mat video = DibujoPatron.numeracion(1920, 1080, n.casillas(), 170);
        Size tam = new Size(1700, 900);
        Mat foto = FotoSimulada.proyectar(FotoSimulada.pantallaFisica(video, n.porMarca(), izq, List.of()), tam,
                new Point[]{new Point(80, 120), new Point(800, 260), new Point(800, 640), new Point(80, 760)}, null);
        foto = FotoSimulada.proyectar(FotoSimulada.pantallaFisica(video, n.porMarca(), der, List.of()), tam,
                new Point[]{new Point(860, 260), new Point(1620, 110), new Point(1620, 770), new Point(860, 640)}, foto);
        foto = FotoSimulada.ensuciar(foto, 1.0, 4, 6);
        guardar("06-dos-paredes.jpg", foto);
        Resultado r = AnalizadorFotos.analizar(List.of(DetectorMarcas.detectar(foto)), n.porMarca());
        Map<Integer, int[]> esperado = new LinkedHashMap<>(izq);
        der.forEach((k, c) -> esperado.put(k, new int[]{c[0] + 4, c[1]}));   // pared derecha a continuacion
        mismoMapa(r, esperado);
        assertThat(r.avisos()).anyMatch(a -> a.contains("a la derecha"));
    }

    @Test
    void gabineteGiradoSeAvisa() {
        InfoTarjeta info = FotoSimulada.info(8, 0);
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        Map<Integer, int[]> fisico = new LinkedHashMap<>();
        for (int i = 0; i < 8; i++) {
            fisico.put(i, new int[]{i % 4, i / 4});
        }
        Mat video = DibujoPatron.numeracion(1920, 1080, n.casillas(), 170);
        Mat foto = FotoSimulada.proyectar(FotoSimulada.pantallaFisica(video, n.porMarca(), fisico, List.of(5)),
                new Size(1200, 800), FotoSimulada.rect(100, 100, 1100, 600), null);
        guardar("07-girado.jpg", foto);
        Resultado r = AnalizadorFotos.analizar(List.of(DetectorMarcas.detectar(foto)), n.porMarca());
        assertThat(r.faltantes()).containsExactly(5);
        assertThat(r.avisos()).anyMatch(a -> a.contains("girado"));
        assertThat(r.conCelda(5, 1, 1).completo()).isTrue();    // se puede colocar a mano
    }

    @Test
    void pixelesLedPunteadosYDesdeLejos() {
        InfoTarjeta info = FotoSimulada.info(16, 8);
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        Map<Integer, int[]> fisico = zigzag8x3();
        Mat video = DibujoPatron.numeracion(1920, 1080, n.casillas(), 170);
        Mat fis = FotoSimulada.rejillaLed(FotoSimulada.pantallaFisica(video, n.porMarca(), fisico, List.of()));
        // desde lejos: cada gabinete ocupa unos 70 px de la foto, un poco inclinada
        Point[] destino = {new Point(420, 300), new Point(980, 330), new Point(975, 545), new Point(415, 520)};
        Mat foto = FotoSimulada.ensuciar(FotoSimulada.proyectar(fis, new Size(1400, 900), destino, null), 0.8, 6, 7);
        guardar("08-pixeles-led-lejos.jpg", foto);
        Resultado r = AnalizadorFotos.analizar(List.of(DetectorMarcas.detectar(foto)), n.porMarca());
        mismoMapa(r, fisico);
    }

    @Test
    void fotoSinMarcasDaErrorClaro() {
        Numeracion n = PlanNumeracion.crear(FotoSimulada.info(4, 0), 1920, 1080);
        Mat negra = Mat.zeros(600, 800, org.opencv.core.CvType.CV_8UC3);
        Resultado r = AnalizadorFotos.analizar(List.of(DetectorMarcas.detectar(negra)), n.porMarca());
        assertThat(r.errores()).anyMatch(e -> e.contains("No se encontró ninguna marca"));
        assertThat(r.faltantes()).hasSize(4);
    }

    @Test
    void puertoQuePasaElLimiteNoSePuedeSetear() {
        // 1 puerto con 40 gabinetes en una sola fila de 5120×128 = 655 360 px > 650 000
        InfoTarjeta info = FotoSimulada.info(40, 0);
        Map<String, int[]> pos = new HashMap<>();
        for (int i = 0; i < 40; i++) {
            pos.put(MapaDesdeCeldas.clave(0, i), new int[]{i * 128, 0});
        }
        PlanSeteo plan = MapaDesdeCeldas.plan(info, pos, "Cámara");
        assertThat(plan.sePuedeSetear()).isFalse();
        assertThat(plan.errores()).anyMatch(e -> e.contains("650000"));
        List<String> faltan = new ArrayList<>(MapaDesdeCeldas.plan(info, Map.of(), "x").errores());
        assertThat(faltan).anyMatch(e -> e.contains("Falta ubicar"));
    }
}
