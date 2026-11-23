package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.AnalizadorFotos.Resultado;
import com.ejemplo.pantallasled.camara.DetectorMarcas.Marca;
import com.ejemplo.pantallasled.camara.PlanNumeracion.Numeracion;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regresión con la FOTO REAL del 19/11/2026 (Prueba 4, paso 4C): el gabinete P5 128×128 numerado «P:01 #001»,
 * fotografiado con el celular (1599×899, de costado, con halo). En la app real dio 1 de 1 en 128 ms.
 *
 * Las variantes (más chica, girada, más oscura, desenfocada) se generan A PARTIR de esa misma foto: sirven para
 * ver el margen del detector, pero NO reemplazan fotos físicas tomadas de lejos, de costado o con sol.
 */
class FotoRealTest {

    static final Path FOTO = Path.of("src", "test", "resources", "fotos-reales", "gabinete-p5-numerado-2026-11-19.png");

    static InfoTarjeta info;
    static Numeracion numeracion;
    static Mat foto;

    @BeforeAll
    static void cargar() {
        OpenCvLocal.cargar();
        info = FotoSimulada.info(1, 0);                     // lo que leyó Buscar: 1 MRV210 128×128 en P1
        numeracion = PlanNumeracion.crear(info, 1920, 1080);  // Monitor 3 de la prueba: 1920×1080
        foto = DetectorMarcas.leer(FOTO);
    }

    private static List<Marca> detectar(Mat m) {
        return DetectorMarcas.detectar(m);
    }

    @Test
    void laFotoRealDaLaMarcaDelGabineteUnoYElMapaProbado() {
        assertThat(foto.width()).isEqualTo(1599);
        assertThat(foto.height()).isEqualTo(899);
        Casilla unica = numeracion.casillas().get(0);
        assertThat(unica.etiqueta()).isEqualTo("P:01 #001");

        List<Marca> marcas = detectar(foto);
        assertThat(marcas).extracting(Marca::id).containsExactly(unica.idMarca());

        Resultado r = AnalizadorFotos.analizar(List.of(marcas), numeracion.porMarca());
        assertThat(r.errores()).isEmpty();
        assertThat(r.faltantes()).isEmpty();
        assertThat(r.completo()).isTrue();
        assertThat(r.celdas().get(unica.idMarca())).containsExactly(0, 0);

        // el plan que sale es el original 1×1 (lo mismo que se escribió en 4D): P1 128×128 en 0,0, XY 0,0
        Map<String, int[]> pos = r.posiciones(numeracion.porMarca());
        PlanSeteo plan = MapaDesdeCeldas.plan(info, pos, "Cámara");
        assertThat(plan.errores()).isEmpty();
        assertThat(plan.probado()).isTrue();
        assertThat(plan.puertos().get(0).ancho()).isEqualTo(128);
        assertThat(plan.puertos().get(0).alto()).isEqualTo(128);
        assertThat(plan.puertos().get(0).x()).isZero();
        assertThat(plan.puertos().get(0).y()).isZero();
    }

    @Test
    void analisisDeLaFotoRealEsRapido() {
        detectar(foto);                                     // calentar
        long t0 = System.nanoTime();
        detectar(foto);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        System.out.println("Foto real 1599×899: " + ms + " ms en este equipo");
        assertThat(ms).isLessThan(3000);
    }

    @Test
    void margenDeLaFotoReal() {
        int id = numeracion.casillas().get(0).idMarca();

        // Lo que AGUANTA (medido el 19/11 con esta foto): más chica (como de más lejos), girada, desenfoque moderado
        for (double escala : new double[]{0.5, 0.3, 0.15, 0.1}) {
            Mat chica = new Mat();
            Imgproc.resize(foto, chica, new Size(), escala, escala, Imgproc.INTER_AREA);
            assertThat(detectar(chica)).as("escala " + escala).extracting(Marca::id).containsExactly(id);
        }
        for (double grados : new double[]{-45, -20, 20, 45}) {
            Mat girada = new Mat();
            Mat rot = Imgproc.getRotationMatrix2D(new Point(foto.width() / 2.0, foto.height() / 2.0), grados, 1.0);
            Imgproc.warpAffine(foto, girada, rot, foto.size());
            assertThat(detectar(girada)).as("girada " + grados + "°").extracting(Marca::id).containsExactly(id);
        }
        Mat borrosa = new Mat();
        Imgproc.GaussianBlur(foto, borrosa, new Size(0, 0), 6);
        assertThat(detectar(borrosa)).as("desenfocada").extracting(Marca::id).containsExactly(id);
        Mat algoOscura = new Mat();
        foto.convertTo(algoOscura, -1, 0.65, 0);
        assertThat(detectar(algoOscura)).as("algo oscura").extracting(Marca::id).containsExactly(id);

        // Lo que NO aguanta: con un poco más de exposición el halo vuelve blancas las celdas negras (en la foto
        // real ya están en gris 100-135 en vez de negro). Se documenta como LÍMITE, no se oculta: la solución en
        // la app es bajar el «Gris de las marcas» y volver a Numerar (Prueba 5 lo mide con el LED real).
        Mat quemada = new Mat();
        foto.convertTo(quemada, -1, 1.2, 20);
        assertThat(detectar(quemada)).as("un poco más expuesta: límite conocido").isEmpty();
        // y nunca inventa una marca que no está
        Mat negra = Mat.zeros(foto.size(), foto.type());
        assertThat(detectar(negra)).isEmpty();
    }
}
