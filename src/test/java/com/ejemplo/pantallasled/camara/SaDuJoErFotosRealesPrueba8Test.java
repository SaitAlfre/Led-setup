package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.SaDuJoErAnalizadorFotos.SaDuJoErResultado;
import com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca;
import com.ejemplo.pantallasled.camara.SaDuJoErPlanNumeracion.SaDuJoErNumeracion;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fotos REALES de la Prueba 8 (19/11/2026): 4 gabinetes de 128×128 en 2 × 2, todos en P1, sin editar (mismos
 * SHA-256 que la evidencia de Codex). De frente: arriba #002/#003, abajo #001/#004.
 * <ul>
 *   <li>p8-general-2x2.jpg = 1795096475776.jpg (la que se usó para setear y guardar)</li>
 *   <li>p8-cerca-00N.jpg = 1795096475690/707/721/736.jpg (un gabinete por foto)</li>
 *   <li>p8-oblicua-a/b.jpg = 1795096475748/762.jpg (muy de costado)</li>
 * </ul>
 */
class SaDuJoErFotosRealesPrueba8Test {

    static final Path DIR = Path.of("src", "test", "resources", "fotos-reales");
    static SaDuJoErNumeracion numeracion;
    /** id de marca de P:01 #00N (N = 1..4). */
    static final Map<Integer, Integer> ID = new HashMap<>();

    @BeforeAll
    static void saDuJoErCargar() {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        numeracion = SaDuJoErPlanNumeracion.saDuJoErCrear(SaDuJoErFotoSimulada.saDuJoErInfo(4, 0), 1920, 1080);
        numeracion.casillas().forEach(saDuJoErC -> ID.put(saDuJoErC.indice() + 1, saDuJoErC.idMarca()));
    }

    static List<SaDuJoErMarca> saDuJoErLeer(String saDuJoErArchivo) {
        return SaDuJoErDetectorMarcas.saDuJoErDetectar(SaDuJoErDetectorMarcas.saDuJoErLeer(DIR.resolve(saDuJoErArchivo)));
    }

    static SaDuJoErResultado saDuJoErAnalizar(String... saDuJoErArchivos) {
        return SaDuJoErAnalizadorFotos.saDuJoErAnalizar(java.util.Arrays.stream(saDuJoErArchivos).map(SaDuJoErFotosRealesPrueba8Test::saDuJoErLeer).toList(),
                numeracion.saDuJoErPorMarca());
    }

    /** El 2 × 2 real: #002 (0,0), #003 (1,0), #001 (0,1), #004 (1,1). */
    static void saDuJoErEsElDosPorDosReal(SaDuJoErResultado saDuJoErR) {
        assertThat(saDuJoErR.saDuJoErCompleto()).isTrue();
        assertThat(saDuJoErR.sinEnlace()).isEmpty();
        assertThat(saDuJoErR.celdas().get(ID.get(2))).containsExactly(0, 0);
        assertThat(saDuJoErR.celdas().get(ID.get(3))).containsExactly(1, 0);
        assertThat(saDuJoErR.celdas().get(ID.get(1))).containsExactly(0, 1);
        assertThat(saDuJoErR.celdas().get(ID.get(4))).containsExactly(1, 1);
    }

    @Test
    void saDuJoErFotoGeneralDaElDosPorDosQueSeGuardoEnHardware() {
        SaDuJoErResultado saDuJoErR = saDuJoErAnalizar("p8-general-2x2.jpg");
        saDuJoErEsElDosPorDosReal(saDuJoErR);
        assertThat(saDuJoErR.avisos()).isEmpty();
    }

    @Test
    void saDuJoErCuatroAcercamientosSinGabinetesEnComunNoSePuedenSetear() {
        // En hardware daba «4 de 4» en una fila inventada y habilitaba Setear mapa (registro L242-252)
        SaDuJoErResultado saDuJoErR = saDuJoErAnalizar("p8-cerca-001.jpg", "p8-cerca-002.jpg", "p8-cerca-003.jpg", "p8-cerca-004.jpg");
        assertThat(saDuJoErR.celdas()).hasSize(4);
        assertThat(saDuJoErR.faltantes()).isEmpty();
        assertThat(saDuJoErR.sinEnlace()).hasSize(3);
        assertThat(saDuJoErR.saDuJoErCompleto()).isFalse();
    }

    @Test
    void saDuJoErElParOblicuoDaElDosPorDosReal() {
        // Antes: #002 y #003 reales se descartaban (proporción 0,35 y 0,39) y el par daba un 2 × 2 EQUIVOCADO
        saDuJoErEsElDosPorDosReal(saDuJoErAnalizar("p8-oblicua-a.jpg", "p8-oblicua-b.jpg"));
    }

    @Test
    void saDuJoErTodasLasFotosJuntasDanElDosPorDosReal() {
        saDuJoErEsElDosPorDosReal(saDuJoErAnalizar("p8-cerca-004.jpg", "p8-cerca-003.jpg", "p8-cerca-001.jpg", "p8-cerca-002.jpg",
                "p8-oblicua-a.jpg", "p8-oblicua-b.jpg", "p8-general-2x2.jpg"));
    }

    @Test
    void saDuJoErLasMarcasDeCostadoRealesSeUsanYLasFalsasNo() {
        Set<Integer> saDuJoErIds = numeracion.saDuJoErPorMarca().keySet();
        SaDuJoErAnalizadorFotos.SaDuJoErFiltrado saDuJoErA = SaDuJoErAnalizadorFotos.saDuJoErFiltrar(saDuJoErLeer("p8-oblicua-a.jpg"), saDuJoErIds);
        assertThat(saDuJoErA.usadas()).extracting(SaDuJoErMarca::id).containsExactlyInAnyOrder(ID.get(1), ID.get(2), ID.get(3));

        SaDuJoErAnalizadorFotos.SaDuJoErFiltrado saDuJoErB = SaDuJoErAnalizadorFotos.saDuJoErFiltrar(saDuJoErLeer("p8-oblicua-b.jpg"), saDuJoErIds);
        assertThat(saDuJoErB.usadas()).extracting(SaDuJoErMarca::id).containsExactlyInAnyOrder(ID.get(2), ID.get(3), ID.get(4));
        // 106: falsa grande (459 px) encima de #003; 190: diminuta
        assertThat(saDuJoErB.descartadas()).extracting(saDuJoErD -> saDuJoErD.marca().id()).contains(106, 190);
        assertThat(saDuJoErB.descartadas()).filteredOn(saDuJoErD -> saDuJoErD.marca().id() == 106)
                .extracting(SaDuJoErAnalizadorFotos.SaDuJoErDescartada::motivo).containsOnly(SaDuJoErAnalizadorFotos.SaDuJoErDescarte.ENCIMA);
    }

    @ParameterizedTest
    @ValueSource(strings = {"p8-cerca-003.jpg", "p8-cerca-002.jpg"})
    void saDuJoErLasFalsasDeLosAcercamientosNoSeUsan(String saDuJoErArchivo) {
        // 109 y 128 (forma), 199 (diminuta: 38 px junto a una de 835 px)
        SaDuJoErAnalizadorFotos.SaDuJoErFiltrado saDuJoErF = SaDuJoErAnalizadorFotos.saDuJoErFiltrar(saDuJoErLeer(saDuJoErArchivo), Set.of(0, 1, 2, 3, 109, 128, 199));
        assertThat(saDuJoErF.usadas()).extracting(SaDuJoErMarca::id).doesNotContain(109, 128, 199);
        assertThat(saDuJoErF.usadas()).hasSize(1);
    }

    @Test
    void saDuJoErColocarAManoLosQueNoTienenLugarPermiteSetear() {
        SaDuJoErResultado saDuJoErR = saDuJoErAnalizar("p8-cerca-001.jpg", "p8-cerca-002.jpg", "p8-cerca-003.jpg", "p8-cerca-004.jpg");
        int saDuJoErAncla = saDuJoErR.celdas().keySet().stream().filter(saDuJoErId -> !saDuJoErR.sinEnlace().contains(saDuJoErId)).findFirst().orElseThrow();
        int[] saDuJoErA = saDuJoErR.celdas().get(saDuJoErAncla);
        // el usuario dice dónde va cada uno respecto del ancla (aquí, el 2 × 2 real relativo a #001 en 0,1)
        Map<Integer, int[]> saDuJoErReal = Map.of(ID.get(2), new int[]{0, 0}, ID.get(3), new int[]{1, 0},
                ID.get(1), new int[]{0, 1}, ID.get(4), new int[]{1, 1});
        int[] saDuJoErRa = saDuJoErReal.get(saDuJoErAncla);
        SaDuJoErResultado saDuJoErX = saDuJoErR;
        for (int saDuJoErId : saDuJoErR.sinEnlace()) {
            int[] saDuJoErC = saDuJoErReal.get(saDuJoErId);
            saDuJoErX = saDuJoErX.saDuJoErConCelda(saDuJoErId, saDuJoErA[0] + saDuJoErC[0] - saDuJoErRa[0] + 100, saDuJoErA[1] + saDuJoErC[1] - saDuJoErRa[1] + 100);   // lejos primero: sin choques
        }
        for (int saDuJoErId : saDuJoErR.sinEnlace()) {
            int[] saDuJoErC = saDuJoErReal.get(saDuJoErId);
            int[] saDuJoErActualAncla = saDuJoErX.celdas().get(saDuJoErAncla);
            saDuJoErX = saDuJoErX.saDuJoErConCelda(saDuJoErId, saDuJoErActualAncla[0] + saDuJoErC[0] - saDuJoErRa[0], saDuJoErActualAncla[1] + saDuJoErC[1] - saDuJoErRa[1]);
        }
        assertThat(saDuJoErX.sinEnlace()).isEmpty();
        saDuJoErEsElDosPorDosReal(saDuJoErX);
    }
}
