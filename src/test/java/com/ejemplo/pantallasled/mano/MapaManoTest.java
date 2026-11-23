package com.ejemplo.pantallasled.mano;

import com.ejemplo.pantallasled.mano.MapaMano.Celda;
import com.ejemplo.pantallasled.mano.MapaMano.Modo;
import com.ejemplo.pantallasled.model.Esquina;
import com.ejemplo.pantallasled.model.SentidoCableado;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Las reglas del prototipo aprobado (v21), una por una. */
class MapaManoTest {

    private static Celda k(int c, int f) {
        return new Celda(c, f);
    }

    @Test
    void ordenPorDefectoEsAbajoIzquierdaVertical() {
        assertThat(MapaMano.orden(2, 2, Esquina.ABAJO_IZQUIERDA, SentidoCableado.VERTICAL))
                .containsExactly(k(0, 1), k(0, 0), k(1, 0), k(1, 1));
        assertThat(MapaMano.orden(3, 2, Esquina.ARRIBA_IZQUIERDA, SentidoCableado.HORIZONTAL))
                .containsExactly(k(0, 0), k(1, 0), k(2, 0), k(2, 1), k(1, 1), k(0, 1));
        assertThat(MapaMano.orden(2, 2, Esquina.ARRIBA_DERECHA, SentidoCableado.VERTICAL))
                .containsExactly(k(1, 0), k(1, 1), k(0, 1), k(0, 0));
    }

    @Test
    void automatico2x2QuedaListoEnPuerto1() {
        MapaMano m = new MapaMano();
        MapaMano.Revision r = m.revisar();
        assertThat(r.listo()).isTrue();
        assertThat(r.n1()).isEqualTo(4);
        assertThat(r.n2()).isZero();
        assertThat(r.px1()).isEqualTo(256L * 256);
        assertThat(r.saltos()).isEmpty();
        for (int i = 0; i < 4; i++) {
            assertThat(r.puertoDe(i)).isEqualTo(1);
            assertThat(r.ordenEnPuerto(i)).isEqualTo(i + 1);
        }
    }

    @Test
    void vacioEnAutomaticoCortaElCableYPasaAlMouse() {
        MapaMano m = new MapaMano();
        m.tamano(3, 2, 128, 128);
        // cable: (0,1) (0,0) (1,0) (1,1) (2,1) (2,0); el vacío en (1,0) lo corta tras el segundo
        boolean paso = m.vacioEnAutomatico(k(1, 0), true);
        assertThat(paso).isTrue();
        assertThat(m.modo()).isEqualTo(Modo.MOUSE);
        assertThat(m.cadenaPuerto1()).containsExactly(k(0, 1), k(0, 0));
        MapaMano.Revision r = m.revisar();
        assertThat(r.listo()).isFalse();
        assertThat(r.faltan()).containsExactlyInAnyOrder(k(1, 1), k(2, 1), k(2, 0));
    }

    @Test
    void vacioAlFinalNoCortaNada() {
        MapaMano m = new MapaMano();
        m.tamano(3, 1, 128, 128);
        m.patron(new MapaMano.Patron(Esquina.ARRIBA_IZQUIERDA, SentidoCableado.HORIZONTAL));
        assertThat(m.vacioEnAutomatico(k(2, 0), true)).isFalse();
        assertThat(m.modo()).isEqualTo(Modo.AUTOMATICO);
        assertThat(m.revisar().ruta()).containsExactly(k(0, 0), k(1, 0));
        assertThat(m.revisar().listo()).isTrue();
    }

    @Test
    void autocompletarTerminaElPatronSaltandoVaciosYLoMarcaEnPlomo() {
        MapaMano m = new MapaMano();
        m.tamano(3, 2, 128, 128);
        m.vacioEnAutomatico(k(1, 0), true);           // pasa al mouse con (0,1) (0,0)
        int[] res = m.autocompletar();
        assertThat(res).containsExactly(3, 0);
        assertThat(m.cadenaPuerto1()).containsExactly(k(0, 1), k(0, 0), k(1, 1), k(2, 1), k(2, 0));
        assertThat(m.esAutocompletada(k(1, 1))).isTrue();
        assertThat(m.esAutocompletada(k(0, 0))).isFalse();
        assertThat(m.autocompletadas()).isEqualTo(3);
        MapaMano.Revision r = m.revisar();
        assertThat(r.listo()).isTrue();
        assertThat(r.saltos()).containsExactly(2);     // (0,0) → (1,1) no están juntos: se avisa
    }

    @Test
    void autocompletarSinPatronSigueElZigzag() {
        MapaMano m = new MapaMano();
        m.tamano(3, 3, 128, 128);
        m.modo(Modo.MOUSE);
        m.numerar(k(1, 1));                            // empieza en el centro: no es inicio de ningún patrón
        m.autocompletar();
        assertThat(m.cadenaPuerto1()).hasSize(9).doesNotHaveDuplicates();
        assertThat(m.revisar().listo()).isTrue();
    }

    @Test
    void autocompletarNoHaceNadaSinPrimerClic() {
        MapaMano m = new MapaMano();
        m.modo(Modo.MOUSE);
        assertThat(m.autocompletar()).isNull();
    }

    @Test
    void automaticoRepartePorAreaEntreLosDosPuertos() {
        MapaMano m = new MapaMano();
        m.tamano(2, 2, 512, 512);                      // cada gabinete 262 144 px
        MapaMano.Revision r = m.revisar();
        // (0,1)+(0,0) = 512×1024 entra; con (1,0) el rectángulo sería 1024×1024 y no entra
        assertThat(r.n1()).isEqualTo(2);
        assertThat(r.n2()).isEqualTo(2);
        assertThat(r.px1()).isEqualTo(512L * 1024);
        assertThat(r.px2()).isEqualTo(512L * 1024);
        assertThat(r.listo()).isTrue();
        assertThat(r.puertoDe(2)).isEqualTo(2);
        assertThat(r.ordenEnPuerto(2)).isEqualTo(1);
        assertThat(r.saltos()).isEmpty();              // el paso de puerto no es un salto del cable
    }

    @Test
    void empezarEnPuerto2() {
        MapaMano m = new MapaMano();
        m.tamano(2, 2, 512, 512);
        m.elegirPuerto(2);
        MapaMano.Revision r = m.revisar();
        assertThat(r.prim()).isEqualTo(2);
        assertThat(r.n2()).isEqualTo(2);
        assertThat(r.n1()).isEqualTo(2);
        assertThat(r.puertoDe(0)).isEqualTo(2);
        assertThat(r.puertoDe(3)).isEqualTo(1);
    }

    @Test
    void siNoEntraEnDosPuertosNoEstaListo() {
        MapaMano m = new MapaMano();
        m.tamano(3, 2, 512, 512);
        MapaMano.Revision r = m.revisar();
        assertThat(r.exceso()).isTrue();
        assertThat(r.listo()).isFalse();
    }

    @Test
    void conElMouseCadaPuertoTieneSuCadena() {
        MapaMano m = new MapaMano();
        m.modo(Modo.MOUSE);
        m.numerar(k(0, 1));
        m.numerar(k(0, 0));
        m.elegirPuerto(2);
        m.numerar(k(1, 0));
        assertThat(m.numerar(k(0, 0))).isFalse();      // ya es del puerto 1
        assertThat(m.flecha(0, 1)).isNull();           // (1,1)
        assertThat(m.cadenaPuerto1()).containsExactly(k(0, 1), k(0, 0));
        assertThat(m.cadenaPuerto2()).containsExactly(k(1, 0), k(1, 1));
        MapaMano.Revision r = m.revisar();
        assertThat(r.listo()).isTrue();
        assertThat(r.n1()).isEqualTo(2);
        assertThat(r.n2()).isEqualTo(2);
        assertThat(r.ruta()).containsExactly(k(0, 1), k(0, 0), k(1, 0), k(1, 1));
        assertThat(r.puertoDe(2)).isEqualTo(2);
    }

    @Test
    void flechasAvisanCuandoNoSePuede() {
        MapaMano m = new MapaMano();
        m.modo(Modo.MOUSE);
        assertThat(m.flecha(1, 0)).contains("Primero haz clic");
        m.numerar(k(0, 0));
        assertThat(m.flecha(-1, 0)).isEqualTo("Ahí no hay gabinete.");
        m.clicDerecho(k(1, 0));                        // vacío
        assertThat(m.flecha(1, 0)).isEqualTo("Ese lugar está vacío.");
    }

    @Test
    void clicDerechoCortaElCableDesdeAhi() {
        MapaMano m = new MapaMano();
        m.tamano(3, 1, 128, 128);
        m.modo(Modo.MOUSE);
        m.numerar(k(0, 0));
        m.numerar(k(1, 0));
        m.numerar(k(2, 0));
        assertThat(m.clicDerecho(k(1, 0))).isEqualTo(2);
        assertThat(m.cadenaPuerto1()).containsExactly(k(0, 0));
        assertThat(m.clicDerecho(k(0, 0))).isEqualTo(1);  // cortar el #001 borra todo
        assertThat(m.cadenaPuerto1()).isEmpty();
        // sobre un lugar sin número: vacío; otra vez: lo quita
        assertThat(m.clicDerecho(k(2, 0))).isZero();
        assertThat(m.esVacia(k(2, 0))).isTrue();
        m.clicDerecho(k(2, 0));
        assertThat(m.esVacia(k(2, 0))).isFalse();
    }

    @Test
    void clicDerechoEnElOtroPuertoCortaEsePuerto() {
        MapaMano m = new MapaMano();
        m.modo(Modo.MOUSE);
        m.numerar(k(0, 0));
        m.elegirPuerto(2);
        m.numerar(k(1, 0));
        m.numerar(k(1, 1));
        m.elegirPuerto(1);
        assertThat(m.clicDerecho(k(1, 1))).isEqualTo(1);
        assertThat(m.puertoElegido()).isEqualTo(2);
        assertThat(m.cadenaPuerto2()).containsExactly(k(1, 0));
        assertThat(m.cadenaPuerto1()).containsExactly(k(0, 0));
    }

    @Test
    void deshacerVuelveAtrasPasoAPaso() {
        MapaMano m = new MapaMano();
        m.modo(Modo.MOUSE);
        m.numerar(k(0, 0));
        m.numerar(k(1, 0));
        m.quitarUltimo();
        assertThat(m.cadenaPuerto1()).containsExactly(k(0, 0));
        assertThat(m.deshacer()).isTrue();
        assertThat(m.cadenaPuerto1()).containsExactly(k(0, 0), k(1, 0));
        m.deshacer();
        m.deshacer();
        m.deshacer();
        assertThat(m.modo()).isEqualTo(Modo.AUTOMATICO);
        assertThat(m.deshacer()).isFalse();
    }

    @Test
    void conexionRapidaConElMouseSeCortaEnElPrimerVacioYReparte() {
        MapaMano m = new MapaMano();
        m.tamano(2, 2, 512, 512);
        m.modo(Modo.MOUSE);
        m.patron(new MapaMano.Patron(Esquina.ABAJO_IZQUIERDA, SentidoCableado.VERTICAL));
        assertThat(m.cadenaPuerto1()).containsExactly(k(0, 1), k(0, 0));
        assertThat(m.cadenaPuerto2()).containsExactly(k(1, 0), k(1, 1));

        MapaMano n = new MapaMano();
        n.tamano(3, 1, 128, 128);
        n.modo(Modo.MOUSE);
        n.clicDerecho(k(1, 0));
        n.patron(new MapaMano.Patron(Esquina.ARRIBA_IZQUIERDA, SentidoCableado.HORIZONTAL));
        assertThat(n.cadenaPuerto1()).containsExactly(k(0, 0));
    }

    @Test
    void achicarLaCuadriculaCortaElCable() {
        MapaMano m = new MapaMano();
        m.tamano(3, 1, 128, 128);
        m.modo(Modo.MOUSE);
        m.numerar(k(0, 0));
        m.numerar(k(2, 0));
        m.numerar(k(1, 0));
        m.tamano(2, 1, 128, 128);
        assertThat(m.cadenaPuerto1()).containsExactly(k(0, 0));
    }

    @Test
    void traerUsaLoQueLeyoLaTarjeta() {
        MapaMano m = new MapaMano();
        m.traer(4, 128, 128);                          // 2×2 ya tiene 4 lugares: se mantiene
        assertThat(m.columnas()).isEqualTo(2);
        assertThat(m.filas()).isEqualTo(2);
        m.traer(3, 160, 90);
        assertThat(m.columnas()).isEqualTo(3);
        assertThat(m.filas()).isEqualTo(1);
        assertThat(m.pxAncho()).isEqualTo(160);
        assertThat(m.revisar().listo()).isTrue();
    }

    @Test
    void bordeVacioSeAvisa() {
        MapaMano m = new MapaMano();
        m.tamano(2, 2, 128, 128);
        m.modo(Modo.MOUSE);
        m.clicDerecho(k(0, 0));
        m.clicDerecho(k(1, 0));
        assertThat(m.revisar().bordes()).containsExactly("la fila de arriba");
        assertThat(m.revisar().listo()).isFalse();     // faltan los de abajo
        assertThat(List.of(m.capacidadGabinetes())).containsExactly(39);
    }
}
