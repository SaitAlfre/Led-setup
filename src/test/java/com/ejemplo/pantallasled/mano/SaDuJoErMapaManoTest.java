package com.ejemplo.pantallasled.mano;

import com.ejemplo.pantallasled.mano.SaDuJoErMapaMano.SaDuJoErCelda;
import com.ejemplo.pantallasled.mano.SaDuJoErMapaMano.SaDuJoErModo;
import com.ejemplo.pantallasled.model.SaDuJoErEsquina;
import com.ejemplo.pantallasled.model.SaDuJoErSentidoCableado;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Las reglas del prototipo aprobado (v21), una por una. */
class SaDuJoErMapaManoTest {

    private static SaDuJoErCelda saDuJoErK(int saDuJoErC, int saDuJoErF) {
        return new SaDuJoErCelda(saDuJoErC, saDuJoErF);
    }

    @Test
    void saDuJoErOrdenPorDefectoEsAbajoIzquierdaVertical() {
        assertThat(SaDuJoErMapaMano.saDuJoErOrden(2, 2, SaDuJoErEsquina.ABAJO_IZQUIERDA, SaDuJoErSentidoCableado.VERTICAL))
                .containsExactly(saDuJoErK(0, 1), saDuJoErK(0, 0), saDuJoErK(1, 0), saDuJoErK(1, 1));
        assertThat(SaDuJoErMapaMano.saDuJoErOrden(3, 2, SaDuJoErEsquina.ARRIBA_IZQUIERDA, SaDuJoErSentidoCableado.HORIZONTAL))
                .containsExactly(saDuJoErK(0, 0), saDuJoErK(1, 0), saDuJoErK(2, 0), saDuJoErK(2, 1), saDuJoErK(1, 1), saDuJoErK(0, 1));
        assertThat(SaDuJoErMapaMano.saDuJoErOrden(2, 2, SaDuJoErEsquina.ARRIBA_DERECHA, SaDuJoErSentidoCableado.VERTICAL))
                .containsExactly(saDuJoErK(1, 0), saDuJoErK(1, 1), saDuJoErK(0, 1), saDuJoErK(0, 0));
    }

    @Test
    void saDuJoErAutomatico2x2QuedaListoEnPuerto1() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = saDuJoErM.saDuJoErRevisar();
        assertThat(saDuJoErR.listo()).isTrue();
        assertThat(saDuJoErR.n1()).isEqualTo(4);
        assertThat(saDuJoErR.n2()).isZero();
        assertThat(saDuJoErR.px1()).isEqualTo(256L * 256);
        assertThat(saDuJoErR.saltos()).isEmpty();
        for (int saDuJoErI = 0; saDuJoErI < 4; saDuJoErI++) {
            assertThat(saDuJoErR.saDuJoErPuertoDe(saDuJoErI)).isEqualTo(1);
            assertThat(saDuJoErR.saDuJoErOrdenEnPuerto(saDuJoErI)).isEqualTo(saDuJoErI + 1);
        }
    }

    @Test
    void saDuJoErVacioEnAutomaticoCortaElCableYPasaAlMouse() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(3, 2, 128, 128);
        // cable: (0,1) (0,0) (1,0) (1,1) (2,1) (2,0); el vacío en (1,0) lo corta tras el segundo
        boolean saDuJoErPaso = saDuJoErM.saDuJoErVacioEnAutomatico(saDuJoErK(1, 0), true);
        assertThat(saDuJoErPaso).isTrue();
        assertThat(saDuJoErM.saDuJoErModo()).isEqualTo(SaDuJoErModo.MOUSE);
        assertThat(saDuJoErM.saDuJoErCadenaPuerto1()).containsExactly(saDuJoErK(0, 1), saDuJoErK(0, 0));
        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = saDuJoErM.saDuJoErRevisar();
        assertThat(saDuJoErR.listo()).isFalse();
        assertThat(saDuJoErR.faltan()).containsExactlyInAnyOrder(saDuJoErK(1, 1), saDuJoErK(2, 1), saDuJoErK(2, 0));
    }

    @Test
    void saDuJoErVacioAlFinalNoCortaNada() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(3, 1, 128, 128);
        saDuJoErM.saDuJoErPatron(new SaDuJoErMapaMano.SaDuJoErPatron(SaDuJoErEsquina.ARRIBA_IZQUIERDA, SaDuJoErSentidoCableado.HORIZONTAL));
        assertThat(saDuJoErM.saDuJoErVacioEnAutomatico(saDuJoErK(2, 0), true)).isFalse();
        assertThat(saDuJoErM.saDuJoErModo()).isEqualTo(SaDuJoErModo.AUTOMATICO);
        assertThat(saDuJoErM.saDuJoErRevisar().ruta()).containsExactly(saDuJoErK(0, 0), saDuJoErK(1, 0));
        assertThat(saDuJoErM.saDuJoErRevisar().listo()).isTrue();
    }

    @Test
    void saDuJoErAutocompletarTerminaElPatronSaltandoVaciosYLoMarcaEnPlomo() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(3, 2, 128, 128);
        saDuJoErM.saDuJoErVacioEnAutomatico(saDuJoErK(1, 0), true);           // pasa al mouse con (0,1) (0,0)
        int[] saDuJoErRes = saDuJoErM.saDuJoErAutocompletar();
        assertThat(saDuJoErRes).containsExactly(3, 0);
        assertThat(saDuJoErM.saDuJoErCadenaPuerto1()).containsExactly(saDuJoErK(0, 1), saDuJoErK(0, 0), saDuJoErK(1, 1), saDuJoErK(2, 1), saDuJoErK(2, 0));
        assertThat(saDuJoErM.saDuJoErEsAutocompletada(saDuJoErK(1, 1))).isTrue();
        assertThat(saDuJoErM.saDuJoErEsAutocompletada(saDuJoErK(0, 0))).isFalse();
        assertThat(saDuJoErM.saDuJoErAutocompletadas()).isEqualTo(3);
        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = saDuJoErM.saDuJoErRevisar();
        assertThat(saDuJoErR.listo()).isTrue();
        assertThat(saDuJoErR.saltos()).containsExactly(2);     // (0,0) → (1,1) no están juntos: se avisa
    }

    @Test
    void saDuJoErAutocompletarSinPatronSigueElZigzag() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(3, 3, 128, 128);
        saDuJoErM.saDuJoErModo(SaDuJoErModo.MOUSE);
        saDuJoErM.saDuJoErNumerar(saDuJoErK(1, 1));                            // empieza en el centro: no es inicio de ningún patrón
        saDuJoErM.saDuJoErAutocompletar();
        assertThat(saDuJoErM.saDuJoErCadenaPuerto1()).hasSize(9).doesNotHaveDuplicates();
        assertThat(saDuJoErM.saDuJoErRevisar().listo()).isTrue();
    }

    @Test
    void saDuJoErAutocompletarNoHaceNadaSinPrimerClic() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErModo(SaDuJoErModo.MOUSE);
        assertThat(saDuJoErM.saDuJoErAutocompletar()).isNull();
    }

    @Test
    void saDuJoErAutomaticoRepartePorAreaEntreLosDosPuertos() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(2, 2, 512, 512);                      // cada gabinete 262 144 px
        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = saDuJoErM.saDuJoErRevisar();
        // (0,1)+(0,0) = 512×1024 entra; con (1,0) el rectángulo sería 1024×1024 y no entra
        assertThat(saDuJoErR.n1()).isEqualTo(2);
        assertThat(saDuJoErR.n2()).isEqualTo(2);
        assertThat(saDuJoErR.px1()).isEqualTo(512L * 1024);
        assertThat(saDuJoErR.px2()).isEqualTo(512L * 1024);
        assertThat(saDuJoErR.listo()).isTrue();
        assertThat(saDuJoErR.saDuJoErPuertoDe(2)).isEqualTo(2);
        assertThat(saDuJoErR.saDuJoErOrdenEnPuerto(2)).isEqualTo(1);
        assertThat(saDuJoErR.saltos()).isEmpty();              // el paso de puerto no es un salto del cable
    }

    @Test
    void saDuJoErEmpezarEnPuerto2() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(2, 2, 512, 512);
        saDuJoErM.saDuJoErElegirPuerto(2);
        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = saDuJoErM.saDuJoErRevisar();
        assertThat(saDuJoErR.prim()).isEqualTo(2);
        assertThat(saDuJoErR.n2()).isEqualTo(2);
        assertThat(saDuJoErR.n1()).isEqualTo(2);
        assertThat(saDuJoErR.saDuJoErPuertoDe(0)).isEqualTo(2);
        assertThat(saDuJoErR.saDuJoErPuertoDe(3)).isEqualTo(1);
    }

    @Test
    void saDuJoErSiNoEntraEnDosPuertosNoEstaListo() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(3, 2, 512, 512);
        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = saDuJoErM.saDuJoErRevisar();
        assertThat(saDuJoErR.exceso()).isTrue();
        assertThat(saDuJoErR.listo()).isFalse();
    }

    @Test
    void saDuJoErConElMouseCadaPuertoTieneSuCadena() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErModo(SaDuJoErModo.MOUSE);
        saDuJoErM.saDuJoErNumerar(saDuJoErK(0, 1));
        saDuJoErM.saDuJoErNumerar(saDuJoErK(0, 0));
        saDuJoErM.saDuJoErElegirPuerto(2);
        saDuJoErM.saDuJoErNumerar(saDuJoErK(1, 0));
        assertThat(saDuJoErM.saDuJoErNumerar(saDuJoErK(0, 0))).isFalse();      // ya es del puerto 1
        assertThat(saDuJoErM.saDuJoErFlecha(0, 1)).isNull();           // (1,1)
        assertThat(saDuJoErM.saDuJoErCadenaPuerto1()).containsExactly(saDuJoErK(0, 1), saDuJoErK(0, 0));
        assertThat(saDuJoErM.saDuJoErCadenaPuerto2()).containsExactly(saDuJoErK(1, 0), saDuJoErK(1, 1));
        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = saDuJoErM.saDuJoErRevisar();
        assertThat(saDuJoErR.listo()).isTrue();
        assertThat(saDuJoErR.n1()).isEqualTo(2);
        assertThat(saDuJoErR.n2()).isEqualTo(2);
        assertThat(saDuJoErR.ruta()).containsExactly(saDuJoErK(0, 1), saDuJoErK(0, 0), saDuJoErK(1, 0), saDuJoErK(1, 1));
        assertThat(saDuJoErR.saDuJoErPuertoDe(2)).isEqualTo(2);
    }

    @Test
    void saDuJoErFlechasAvisanCuandoNoSePuede() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErModo(SaDuJoErModo.MOUSE);
        assertThat(saDuJoErM.saDuJoErFlecha(1, 0)).contains("Primero haz clic");
        saDuJoErM.saDuJoErNumerar(saDuJoErK(0, 0));
        assertThat(saDuJoErM.saDuJoErFlecha(-1, 0)).isEqualTo("Ahí no hay gabinete.");
        saDuJoErM.saDuJoErClicDerecho(saDuJoErK(1, 0));                        // vacío
        assertThat(saDuJoErM.saDuJoErFlecha(1, 0)).isEqualTo("Ese lugar está vacío.");
    }

    @Test
    void saDuJoErClicDerechoCortaElCableDesdeAhi() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(3, 1, 128, 128);
        saDuJoErM.saDuJoErModo(SaDuJoErModo.MOUSE);
        saDuJoErM.saDuJoErNumerar(saDuJoErK(0, 0));
        saDuJoErM.saDuJoErNumerar(saDuJoErK(1, 0));
        saDuJoErM.saDuJoErNumerar(saDuJoErK(2, 0));
        assertThat(saDuJoErM.saDuJoErClicDerecho(saDuJoErK(1, 0))).isEqualTo(2);
        assertThat(saDuJoErM.saDuJoErCadenaPuerto1()).containsExactly(saDuJoErK(0, 0));
        assertThat(saDuJoErM.saDuJoErClicDerecho(saDuJoErK(0, 0))).isEqualTo(1);  // cortar el #001 borra todo
        assertThat(saDuJoErM.saDuJoErCadenaPuerto1()).isEmpty();
        // sobre un lugar sin número: vacío; otra vez: lo quita
        assertThat(saDuJoErM.saDuJoErClicDerecho(saDuJoErK(2, 0))).isZero();
        assertThat(saDuJoErM.saDuJoErEsVacia(saDuJoErK(2, 0))).isTrue();
        saDuJoErM.saDuJoErClicDerecho(saDuJoErK(2, 0));
        assertThat(saDuJoErM.saDuJoErEsVacia(saDuJoErK(2, 0))).isFalse();
    }

    @Test
    void saDuJoErClicDerechoEnElOtroPuertoCortaEsePuerto() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErModo(SaDuJoErModo.MOUSE);
        saDuJoErM.saDuJoErNumerar(saDuJoErK(0, 0));
        saDuJoErM.saDuJoErElegirPuerto(2);
        saDuJoErM.saDuJoErNumerar(saDuJoErK(1, 0));
        saDuJoErM.saDuJoErNumerar(saDuJoErK(1, 1));
        saDuJoErM.saDuJoErElegirPuerto(1);
        assertThat(saDuJoErM.saDuJoErClicDerecho(saDuJoErK(1, 1))).isEqualTo(1);
        assertThat(saDuJoErM.saDuJoErPuertoElegido()).isEqualTo(2);
        assertThat(saDuJoErM.saDuJoErCadenaPuerto2()).containsExactly(saDuJoErK(1, 0));
        assertThat(saDuJoErM.saDuJoErCadenaPuerto1()).containsExactly(saDuJoErK(0, 0));
    }

    @Test
    void saDuJoErDeshacerVuelveAtrasPasoAPaso() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErModo(SaDuJoErModo.MOUSE);
        saDuJoErM.saDuJoErNumerar(saDuJoErK(0, 0));
        saDuJoErM.saDuJoErNumerar(saDuJoErK(1, 0));
        saDuJoErM.saDuJoErQuitarUltimo();
        assertThat(saDuJoErM.saDuJoErCadenaPuerto1()).containsExactly(saDuJoErK(0, 0));
        assertThat(saDuJoErM.saDuJoErDeshacer()).isTrue();
        assertThat(saDuJoErM.saDuJoErCadenaPuerto1()).containsExactly(saDuJoErK(0, 0), saDuJoErK(1, 0));
        saDuJoErM.saDuJoErDeshacer();
        saDuJoErM.saDuJoErDeshacer();
        saDuJoErM.saDuJoErDeshacer();
        assertThat(saDuJoErM.saDuJoErModo()).isEqualTo(SaDuJoErModo.AUTOMATICO);
        assertThat(saDuJoErM.saDuJoErDeshacer()).isFalse();
    }

    @Test
    void saDuJoErConexionRapidaConElMouseSeCortaEnElPrimerVacioYReparte() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(2, 2, 512, 512);
        saDuJoErM.saDuJoErModo(SaDuJoErModo.MOUSE);
        saDuJoErM.saDuJoErPatron(new SaDuJoErMapaMano.SaDuJoErPatron(SaDuJoErEsquina.ABAJO_IZQUIERDA, SaDuJoErSentidoCableado.VERTICAL));
        assertThat(saDuJoErM.saDuJoErCadenaPuerto1()).containsExactly(saDuJoErK(0, 1), saDuJoErK(0, 0));
        assertThat(saDuJoErM.saDuJoErCadenaPuerto2()).containsExactly(saDuJoErK(1, 0), saDuJoErK(1, 1));

        SaDuJoErMapaMano saDuJoErN = new SaDuJoErMapaMano();
        saDuJoErN.saDuJoErTamano(3, 1, 128, 128);
        saDuJoErN.saDuJoErModo(SaDuJoErModo.MOUSE);
        saDuJoErN.saDuJoErClicDerecho(saDuJoErK(1, 0));
        saDuJoErN.saDuJoErPatron(new SaDuJoErMapaMano.SaDuJoErPatron(SaDuJoErEsquina.ARRIBA_IZQUIERDA, SaDuJoErSentidoCableado.HORIZONTAL));
        assertThat(saDuJoErN.saDuJoErCadenaPuerto1()).containsExactly(saDuJoErK(0, 0));
    }

    @Test
    void saDuJoErAchicarLaCuadriculaCortaElCable() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(3, 1, 128, 128);
        saDuJoErM.saDuJoErModo(SaDuJoErModo.MOUSE);
        saDuJoErM.saDuJoErNumerar(saDuJoErK(0, 0));
        saDuJoErM.saDuJoErNumerar(saDuJoErK(2, 0));
        saDuJoErM.saDuJoErNumerar(saDuJoErK(1, 0));
        saDuJoErM.saDuJoErTamano(2, 1, 128, 128);
        assertThat(saDuJoErM.saDuJoErCadenaPuerto1()).containsExactly(saDuJoErK(0, 0));
    }

    @Test
    void saDuJoErTraerUsaLoQueLeyoLaTarjeta() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTraer(4, 128, 128);                          // 2×2 ya tiene 4 lugares: se mantiene
        assertThat(saDuJoErM.saDuJoErColumnas()).isEqualTo(2);
        assertThat(saDuJoErM.saDuJoErFilas()).isEqualTo(2);
        saDuJoErM.saDuJoErTraer(3, 160, 90);
        assertThat(saDuJoErM.saDuJoErColumnas()).isEqualTo(3);
        assertThat(saDuJoErM.saDuJoErFilas()).isEqualTo(1);
        assertThat(saDuJoErM.saDuJoErPxAncho()).isEqualTo(160);
        assertThat(saDuJoErM.saDuJoErRevisar().listo()).isTrue();
    }

    @Test
    void saDuJoErBordeVacioSeAvisa() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(2, 2, 128, 128);
        saDuJoErM.saDuJoErModo(SaDuJoErModo.MOUSE);
        saDuJoErM.saDuJoErClicDerecho(saDuJoErK(0, 0));
        saDuJoErM.saDuJoErClicDerecho(saDuJoErK(1, 0));
        assertThat(saDuJoErM.saDuJoErRevisar().bordes()).containsExactly("la fila de arriba");
        assertThat(saDuJoErM.saDuJoErRevisar().listo()).isFalse();     // faltan los de abajo
        assertThat(List.of(saDuJoErM.saDuJoErCapacidadGabinetes())).containsExactly(39);
    }
}
