package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.AnalizadorFotos.Resultado;
import com.ejemplo.pantallasled.camara.DetectorMarcas.Marca;
import com.ejemplo.pantallasled.camara.PlanNumeracion.Numeracion;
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
class FotosRealesPrueba8Test {

    static final Path DIR = Path.of("src", "test", "resources", "fotos-reales");
    static Numeracion numeracion;
    /** id de marca de P:01 #00N (N = 1..4). */
    static final Map<Integer, Integer> ID = new HashMap<>();

    @BeforeAll
    static void cargar() {
        OpenCvLocal.cargar();
        numeracion = PlanNumeracion.crear(FotoSimulada.info(4, 0), 1920, 1080);
        numeracion.casillas().forEach(c -> ID.put(c.indice() + 1, c.idMarca()));
    }

    static List<Marca> leer(String archivo) {
        return DetectorMarcas.detectar(DetectorMarcas.leer(DIR.resolve(archivo)));
    }

    static Resultado analizar(String... archivos) {
        return AnalizadorFotos.analizar(java.util.Arrays.stream(archivos).map(FotosRealesPrueba8Test::leer).toList(),
                numeracion.porMarca());
    }

    /** El 2 × 2 real: #002 (0,0), #003 (1,0), #001 (0,1), #004 (1,1). */
    static void esElDosPorDosReal(Resultado r) {
        assertThat(r.completo()).isTrue();
        assertThat(r.sinEnlace()).isEmpty();
        assertThat(r.celdas().get(ID.get(2))).containsExactly(0, 0);
        assertThat(r.celdas().get(ID.get(3))).containsExactly(1, 0);
        assertThat(r.celdas().get(ID.get(1))).containsExactly(0, 1);
        assertThat(r.celdas().get(ID.get(4))).containsExactly(1, 1);
    }

    @Test
    void fotoGeneralDaElDosPorDosQueSeGuardoEnHardware() {
        Resultado r = analizar("p8-general-2x2.jpg");
        esElDosPorDosReal(r);
        assertThat(r.avisos()).isEmpty();
    }

    @Test
    void cuatroAcercamientosSinGabinetesEnComunNoSePuedenSetear() {
        // En hardware daba «4 de 4» en una fila inventada y habilitaba Setear mapa (registro L242-252)
        Resultado r = analizar("p8-cerca-001.jpg", "p8-cerca-002.jpg", "p8-cerca-003.jpg", "p8-cerca-004.jpg");
        assertThat(r.celdas()).hasSize(4);
        assertThat(r.faltantes()).isEmpty();
        assertThat(r.sinEnlace()).hasSize(3);
        assertThat(r.completo()).isFalse();
    }

    @Test
    void elParOblicuoDaElDosPorDosReal() {
        // Antes: #002 y #003 reales se descartaban (proporción 0,35 y 0,39) y el par daba un 2 × 2 EQUIVOCADO
        esElDosPorDosReal(analizar("p8-oblicua-a.jpg", "p8-oblicua-b.jpg"));
    }

    @Test
    void todasLasFotosJuntasDanElDosPorDosReal() {
        esElDosPorDosReal(analizar("p8-cerca-004.jpg", "p8-cerca-003.jpg", "p8-cerca-001.jpg", "p8-cerca-002.jpg",
                "p8-oblicua-a.jpg", "p8-oblicua-b.jpg", "p8-general-2x2.jpg"));
    }

    @Test
    void lasMarcasDeCostadoRealesSeUsanYLasFalsasNo() {
        Set<Integer> ids = numeracion.porMarca().keySet();
        AnalizadorFotos.Filtrado a = AnalizadorFotos.filtrar(leer("p8-oblicua-a.jpg"), ids);
        assertThat(a.usadas()).extracting(Marca::id).containsExactlyInAnyOrder(ID.get(1), ID.get(2), ID.get(3));

        AnalizadorFotos.Filtrado b = AnalizadorFotos.filtrar(leer("p8-oblicua-b.jpg"), ids);
        assertThat(b.usadas()).extracting(Marca::id).containsExactlyInAnyOrder(ID.get(2), ID.get(3), ID.get(4));
        // 106: falsa grande (459 px) encima de #003; 190: diminuta
        assertThat(b.descartadas()).extracting(d -> d.marca().id()).contains(106, 190);
        assertThat(b.descartadas()).filteredOn(d -> d.marca().id() == 106)
                .extracting(AnalizadorFotos.Descartada::motivo).containsOnly(AnalizadorFotos.Descarte.ENCIMA);
    }

    @ParameterizedTest
    @ValueSource(strings = {"p8-cerca-003.jpg", "p8-cerca-002.jpg"})
    void lasFalsasDeLosAcercamientosNoSeUsan(String archivo) {
        // 109 y 128 (forma), 199 (diminuta: 38 px junto a una de 835 px)
        AnalizadorFotos.Filtrado f = AnalizadorFotos.filtrar(leer(archivo), Set.of(0, 1, 2, 3, 109, 128, 199));
        assertThat(f.usadas()).extracting(Marca::id).doesNotContain(109, 128, 199);
        assertThat(f.usadas()).hasSize(1);
    }

    @Test
    void colocarAManoLosQueNoTienenLugarPermiteSetear() {
        Resultado r = analizar("p8-cerca-001.jpg", "p8-cerca-002.jpg", "p8-cerca-003.jpg", "p8-cerca-004.jpg");
        int ancla = r.celdas().keySet().stream().filter(id -> !r.sinEnlace().contains(id)).findFirst().orElseThrow();
        int[] a = r.celdas().get(ancla);
        // el usuario dice dónde va cada uno respecto del ancla (aquí, el 2 × 2 real relativo a #001 en 0,1)
        Map<Integer, int[]> real = Map.of(ID.get(2), new int[]{0, 0}, ID.get(3), new int[]{1, 0},
                ID.get(1), new int[]{0, 1}, ID.get(4), new int[]{1, 1});
        int[] ra = real.get(ancla);
        Resultado x = r;
        for (int id : r.sinEnlace()) {
            int[] c = real.get(id);
            x = x.conCelda(id, a[0] + c[0] - ra[0] + 100, a[1] + c[1] - ra[1] + 100);   // lejos primero: sin choques
        }
        for (int id : r.sinEnlace()) {
            int[] c = real.get(id);
            int[] actualAncla = x.celdas().get(ancla);
            x = x.conCelda(id, actualAncla[0] + c[0] - ra[0], actualAncla[1] + c[1] - ra[1]);
        }
        assertThat(x.sinEnlace()).isEmpty();
        esElDosPorDosReal(x);
    }
}
