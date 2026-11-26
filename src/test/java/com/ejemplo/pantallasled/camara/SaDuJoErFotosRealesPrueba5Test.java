package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.SaDuJoErAnalizadorFotos.SaDuJoErResultado;
import com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca;
import com.ejemplo.pantallasled.camara.SaDuJoErPlanNumeracion.SaDuJoErNumeracion;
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
class SaDuJoErFotosRealesPrueba5Test {

    static final Path DIR = Path.of("src", "test", "resources", "fotos-reales");
    static SaDuJoErNumeracion numeracion;
    static int idReal;

    @BeforeAll
    static void saDuJoErCargar() {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        numeracion = SaDuJoErPlanNumeracion.saDuJoErCrear(SaDuJoErFotoSimulada.saDuJoErInfo(1, 0), 1920, 1080);
        idReal = numeracion.casillas().get(0).idMarca();
    }

    static List<SaDuJoErMarca> saDuJoErLeer(String saDuJoErArchivo) {
        return SaDuJoErDetectorMarcas.saDuJoErDetectar(SaDuJoErDetectorMarcas.saDuJoErLeer(DIR.resolve(saDuJoErArchivo)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"p5-numerado-gris90.jpg", "p5-numerado-gris170.jpg", "p5-numerado-gris255.jpg",
            "p5-numerado-gris170-whatsapp.jpg", "gabinete-p5-numerado-2026-11-19.png"})
    void saDuJoErGabineteNumeradoDaUnoDeUnoConCualquierGris(String saDuJoErArchivo) {
        List<SaDuJoErMarca> saDuJoErMarcas = saDuJoErLeer(saDuJoErArchivo);
        assertThat(saDuJoErMarcas).extracting(SaDuJoErMarca::id).contains(idReal);
        SaDuJoErMarca saDuJoErReal = saDuJoErMarcas.stream().filter(saDuJoErM -> saDuJoErM.id() == idReal).findFirst().orElseThrow();
        assertThat(saDuJoErReal.saDuJoErProporcionLados()).isGreaterThan(0.7);
        assertThat(SaDuJoErDetectorMarcas.saDuJoErFormaPlausible(saDuJoErReal)).isTrue();

        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(saDuJoErMarcas), numeracion.saDuJoErPorMarca());
        assertThat(saDuJoErR.saDuJoErCompleto()).as(saDuJoErArchivo).isTrue();
        assertThat(saDuJoErR.celdas()).containsOnlyKeys(idReal);
    }

    @Test
    void saDuJoErMarcaFalsa167EnLaFotoDeWhatsappSeDescartaPorForma() {
        List<SaDuJoErMarca> saDuJoErMarcas = saDuJoErLeer("p5-numerado-gris170-whatsapp.jpg");
        SaDuJoErMarca saDuJoErFalsa = saDuJoErMarcas.stream().filter(saDuJoErM -> saDuJoErM.id() == 167).findFirst().orElseThrow();
        assertThat(SaDuJoErDetectorMarcas.saDuJoErFormaPlausible(saDuJoErFalsa)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"p4-comprobacion-sin-marca.jpg", "p5-comprobacion-5B-sin-marca.jpg"})
    void saDuJoErFotoSinMarcaNoDaNingunaMarcaUtil(String saDuJoErArchivo) {
        List<SaDuJoErMarca> saDuJoErMarcas = saDuJoErLeer(saDuJoErArchivo);
        // el detector puede leer basura (ids 22 y 190), pero toda con forma imposible
        assertThat(saDuJoErMarcas).allMatch(saDuJoErM -> !SaDuJoErDetectorMarcas.saDuJoErFormaPlausible(saDuJoErM));

        // aunque la basura coincidiera con un id de la numeración, el análisis no la usa
        SaDuJoErNumeracion saDuJoErGrande = SaDuJoErPlanNumeracion.saDuJoErCrear(SaDuJoErFotoSimulada.saDuJoErInfo(250, 0), 4096, 4096);
        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(saDuJoErMarcas), saDuJoErGrande.saDuJoErPorMarca());
        assertThat(saDuJoErR.celdas()).isEmpty();
        assertThat(saDuJoErR.errores()).isNotEmpty();
    }
}
