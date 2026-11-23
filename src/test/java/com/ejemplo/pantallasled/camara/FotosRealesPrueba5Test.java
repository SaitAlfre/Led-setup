package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.AnalizadorFotos.Resultado;
import com.ejemplo.pantallasled.camara.DetectorMarcas.Marca;
import com.ejemplo.pantallasled.camara.PlanNumeracion.Numeracion;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fotos REALES de la Prueba 5 (19/11/2026), sin editar (mismos SHA-256 que la evidencia de Codex).
 * <p>
 * En hardware, la app leyó marcas falsas: id 167 en la foto de gris 170 (WhatsApp) y id 22 en la foto de
 * comprobación sin marca; aquí además aparece id 190 en la foto de 5B. Las tres son cuadriláteros diminutos y
 * muy deformados. Estos tests fijan que el detector las sigue leyendo (no se tocó), pero el análisis las
 * descarta por forma y nunca las usa para el mapa.
 */
class FotosRealesPrueba5Test {

    static final Path DIR = Path.of("src", "test", "resources", "fotos-reales");
    static Numeracion numeracion;
    static int idReal;

    @BeforeAll
    static void cargar() {
        OpenCvLocal.cargar();
        numeracion = PlanNumeracion.crear(FotoSimulada.info(1, 0), 1920, 1080);
        idReal = numeracion.casillas().get(0).idMarca();
    }

    static List<Marca> leer(String archivo) {
        return DetectorMarcas.detectar(DetectorMarcas.leer(DIR.resolve(archivo)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"p5-numerado-gris90.jpg", "p5-numerado-gris170.jpg", "p5-numerado-gris255.jpg",
            "p5-numerado-gris170-whatsapp.jpg", "gabinete-p5-numerado-2026-11-19.png"})
    void gabineteNumeradoDaUnoDeUnoConCualquierGris(String archivo) {
        List<Marca> marcas = leer(archivo);
        assertThat(marcas).extracting(Marca::id).contains(idReal);
        Marca real = marcas.stream().filter(m -> m.id() == idReal).findFirst().orElseThrow();
        assertThat(real.proporcionLados()).isGreaterThan(0.7);
        assertThat(DetectorMarcas.formaPlausible(real)).isTrue();

        Resultado r = AnalizadorFotos.analizar(List.of(marcas), numeracion.porMarca());
        assertThat(r.completo()).as(archivo).isTrue();
        assertThat(r.celdas()).containsOnlyKeys(idReal);
    }

    @Test
    void marcaFalsa167EnLaFotoDeWhatsappSeDescartaPorForma() {
        List<Marca> marcas = leer("p5-numerado-gris170-whatsapp.jpg");
        Marca falsa = marcas.stream().filter(m -> m.id() == 167).findFirst().orElseThrow();
        assertThat(DetectorMarcas.formaPlausible(falsa)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"p4-comprobacion-sin-marca.jpg", "p5-comprobacion-5B-sin-marca.jpg"})
    void fotoSinMarcaNoDaNingunaMarcaUtil(String archivo) {
        List<Marca> marcas = leer(archivo);
        // el detector puede leer basura (ids 22 y 190), pero toda con forma imposible
        assertThat(marcas).allMatch(m -> !DetectorMarcas.formaPlausible(m));

        // aunque la basura coincidiera con un id de la numeración, el análisis no la usa
        Numeracion grande = PlanNumeracion.crear(FotoSimulada.info(250, 0), 4096, 4096);
        Resultado r = AnalizadorFotos.analizar(List.of(marcas), grande.porMarca());
        assertThat(r.celdas()).isEmpty();
        assertThat(r.errores()).isNotEmpty();
    }
}
