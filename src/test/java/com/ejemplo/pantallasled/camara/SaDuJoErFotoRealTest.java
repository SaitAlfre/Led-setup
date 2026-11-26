package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.SaDuJoErAnalizadorFotos.SaDuJoErResultado;
import com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca;
import com.ejemplo.pantallasled.camara.SaDuJoErPlanNumeracion.SaDuJoErNumeracion;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;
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
class SaDuJoErFotoRealTest {

    static final Path FOTO = Path.of("src", "test", "resources", "fotos-reales", "gabinete-p5-numerado-2026-11-19.png");

    static SaDuJoErInfoTarjeta info;
    static SaDuJoErNumeracion numeracion;
    static Mat foto;

    @BeforeAll
    static void saDuJoErCargar() {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        info = SaDuJoErFotoSimulada.saDuJoErInfo(1, 0);                     // lo que leyó Buscar: 1 MRV210 128×128 en P1
        numeracion = SaDuJoErPlanNumeracion.saDuJoErCrear(info, 1920, 1080);  // Monitor 3 de la prueba: 1920×1080
        foto = SaDuJoErDetectorMarcas.saDuJoErLeer(FOTO);
    }

    private static List<SaDuJoErMarca> saDuJoErDetectar(Mat saDuJoErM) {
        return SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErM);
    }

    @Test
    void saDuJoErLaFotoRealDaLaMarcaDelGabineteUnoYElMapaProbado() {
        assertThat(foto.width()).isEqualTo(1599);
        assertThat(foto.height()).isEqualTo(899);
        SaDuJoErCasilla saDuJoErUnica = numeracion.casillas().get(0);
        assertThat(saDuJoErUnica.saDuJoErEtiqueta()).isEqualTo("P:01 #001");

        List<SaDuJoErMarca> saDuJoErMarcas = saDuJoErDetectar(foto);
        assertThat(saDuJoErMarcas).extracting(SaDuJoErMarca::id).containsExactly(saDuJoErUnica.idMarca());

        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(saDuJoErMarcas), numeracion.saDuJoErPorMarca());
        assertThat(saDuJoErR.errores()).isEmpty();
        assertThat(saDuJoErR.faltantes()).isEmpty();
        assertThat(saDuJoErR.saDuJoErCompleto()).isTrue();
        assertThat(saDuJoErR.celdas().get(saDuJoErUnica.idMarca())).containsExactly(0, 0);

        // el plan que sale es el original 1×1 (lo mismo que se escribió en 4D): P1 128×128 en 0,0, XY 0,0
        Map<String, int[]> saDuJoErPos = saDuJoErR.saDuJoErPosiciones(numeracion.saDuJoErPorMarca());
        SaDuJoErPlanSeteo saDuJoErPlan = SaDuJoErMapaDesdeCeldas.saDuJoErPlan(info, saDuJoErPos, "Cámara");
        assertThat(saDuJoErPlan.errores()).isEmpty();
        assertThat(saDuJoErPlan.probado()).isTrue();
        assertThat(saDuJoErPlan.puertos().get(0).ancho()).isEqualTo(128);
        assertThat(saDuJoErPlan.puertos().get(0).alto()).isEqualTo(128);
        assertThat(saDuJoErPlan.puertos().get(0).x()).isZero();
        assertThat(saDuJoErPlan.puertos().get(0).y()).isZero();
    }

    @Test
    void saDuJoErAnalisisDeLaFotoRealEsRapido() {
        saDuJoErDetectar(foto);                                     // calentar
        long saDuJoErT0 = System.nanoTime();
        saDuJoErDetectar(foto);
        long saDuJoErMs = (System.nanoTime() - saDuJoErT0) / 1_000_000;
        System.out.println("Foto real 1599×899: " + saDuJoErMs + " ms en este equipo");
        assertThat(saDuJoErMs).isLessThan(3000);
    }

    @Test
    void saDuJoErMargenDeLaFotoReal() {
        int saDuJoErId = numeracion.casillas().get(0).idMarca();

        // Lo que AGUANTA (medido el 19/11 con esta foto): más chica (como de más lejos), girada, desenfoque moderado
        for (double saDuJoErEscala : new double[]{0.5, 0.3, 0.15, 0.1}) {
            Mat saDuJoErChica = new Mat();
            Imgproc.resize(foto, saDuJoErChica, new Size(), saDuJoErEscala, saDuJoErEscala, Imgproc.INTER_AREA);
            assertThat(saDuJoErDetectar(saDuJoErChica)).as("escala " + saDuJoErEscala).extracting(SaDuJoErMarca::id).containsExactly(saDuJoErId);
        }
        for (double saDuJoErGrados : new double[]{-45, -20, 20, 45}) {
            Mat saDuJoErGirada = new Mat();
            Mat saDuJoErRot = Imgproc.getRotationMatrix2D(new Point(foto.width() / 2.0, foto.height() / 2.0), saDuJoErGrados, 1.0);
            Imgproc.warpAffine(foto, saDuJoErGirada, saDuJoErRot, foto.size());
            assertThat(saDuJoErDetectar(saDuJoErGirada)).as("girada " + saDuJoErGrados + "°").extracting(SaDuJoErMarca::id).containsExactly(saDuJoErId);
        }
        Mat saDuJoErBorrosa = new Mat();
        Imgproc.GaussianBlur(foto, saDuJoErBorrosa, new Size(0, 0), 6);
        assertThat(saDuJoErDetectar(saDuJoErBorrosa)).as("desenfocada").extracting(SaDuJoErMarca::id).containsExactly(saDuJoErId);
        Mat saDuJoErAlgoOscura = new Mat();
        foto.convertTo(saDuJoErAlgoOscura, -1, 0.65, 0);
        assertThat(saDuJoErDetectar(saDuJoErAlgoOscura)).as("algo oscura").extracting(SaDuJoErMarca::id).containsExactly(saDuJoErId);

        // Lo que NO aguanta: con un poco más de exposición el halo vuelve blancas las celdas negras (en la foto
        // real ya están en gris 100-135 en vez de negro). Se documenta como LÍMITE, no se oculta: la solución en
        // la app es bajar el «Gris de las marcas» y volver a Numerar (Prueba 5 lo mide con el LED real).
        Mat saDuJoErQuemada = new Mat();
        foto.convertTo(saDuJoErQuemada, -1, 1.2, 20);
        assertThat(saDuJoErDetectar(saDuJoErQuemada)).as("un poco más expuesta: límite conocido").isEmpty();
        // y nunca inventa una marca que no está
        Mat saDuJoErNegra = Mat.zeros(foto.size(), foto.type());
        assertThat(saDuJoErDetectar(saDuJoErNegra)).isEmpty();
    }
}
