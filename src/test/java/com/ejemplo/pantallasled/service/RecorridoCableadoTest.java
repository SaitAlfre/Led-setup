package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.Esquina;
import com.ejemplo.pantallasled.model.Gabinete;
import com.ejemplo.pantallasled.model.SentidoCableado;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RecorridoCableadoTest {

    @Test
    void zigzagVerticalDesdeAbajoIzquierda() {
        // 3 columnas x 2 filas, todo entra en un puerto
        List<Gabinete> r = RecorridoCableado.calcular(3, 2, 128, 128,
                SentidoCableado.VERTICAL, Esquina.ABAJO_IZQUIERDA, 100);
        assertThat(r).extracting(g -> g.columna() + "," + g.fila())
                .containsExactly("0,1", "0,0", "1,0", "1,1", "2,1", "2,0");
        assertThat(r).allMatch(g -> g.puerto() == 1);
        assertThat(r.get(5).orden()).isEqualTo(6);
    }

    @Test
    void zigzagHorizontalDesdeArribaDerecha() {
        List<Gabinete> r = RecorridoCableado.calcular(2, 2, 100, 50,
                SentidoCableado.HORIZONTAL, Esquina.ARRIBA_DERECHA, 100);
        assertThat(r).extracting(g -> g.columna() + "," + g.fila())
                .containsExactly("1,0", "0,0", "0,1", "1,1");
        assertThat(r.get(2).x()).isZero();
        assertThat(r.get(2).y()).isEqualTo(50);
    }

    @Test
    void repartePorColumnasCompletasYParejo() {
        // 12 columnas x 6 filas; 39 gabinetes por puerto -> 6 columnas por puerto -> 2 puertos de 36
        List<Gabinete> r = RecorridoCableado.calcular(12, 6, 128, 128,
                SentidoCableado.VERTICAL, Esquina.ABAJO_IZQUIERDA, 39);
        assertThat(r).hasSize(72);
        assertThat(r.stream().filter(g -> g.puerto() == 1)).hasSize(36);
        assertThat(r.stream().filter(g -> g.puerto() == 2)).hasSize(36);
        // el puerto 2 vuelve a empezar abajo
        Gabinete inicio2 = r.stream().filter(g -> g.puerto() == 2 && g.orden() == 1).findFirst().orElseThrow();
        assertThat(inicio2.columna()).isEqualTo(6);
        assertThat(inicio2.fila()).isEqualTo(5);
    }

    @Test
    void cortaLaLineaSiNoEntraEnUnPuerto() {
        List<Gabinete> r = RecorridoCableado.calcular(1, 10, 100, 100,
                SentidoCableado.VERTICAL, Esquina.ABAJO_IZQUIERDA, 4);
        // 10 gabinetes, maximo 4 -> 3 puertos parejos de 4, 4 y 2
        assertThat(r.stream().mapToInt(Gabinete::puerto).max().orElse(0)).isEqualTo(3);
        assertThat(r.stream().filter(g -> g.puerto() == 3)).hasSize(2);
    }

    @Test
    void cadaGabineteApareceUnaSolaVez() {
        for (Esquina e : Esquina.values()) {
            for (SentidoCableado s : SentidoCableado.values()) {
                List<Gabinete> r = RecorridoCableado.calcular(7, 5, 64, 64, s, e, 9);
                var celdas = new HashSet<String>();
                r.forEach(g -> celdas.add(g.columna() + "," + g.fila()));
                assertThat(celdas).hasSize(35);
            }
        }
    }
}
