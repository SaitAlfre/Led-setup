package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.SaDuJoErEsquina;
import com.ejemplo.pantallasled.model.SaDuJoErGabinete;
import com.ejemplo.pantallasled.model.SaDuJoErSentidoCableado;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SaDuJoErRecorridoCableadoTest {

    @Test
    void saDuJoErZigzagVerticalDesdeAbajoIzquierda() {
        // 3 columnas x 2 filas, todo entra en un puerto
        List<SaDuJoErGabinete> saDuJoErR = SaDuJoErRecorridoCableado.saDuJoErCalcular(3, 2, 128, 128,
                SaDuJoErSentidoCableado.VERTICAL, SaDuJoErEsquina.ABAJO_IZQUIERDA, 100);
        assertThat(saDuJoErR).extracting(saDuJoErG -> saDuJoErG.columna() + "," + saDuJoErG.fila())
                .containsExactly("0,1", "0,0", "1,0", "1,1", "2,1", "2,0");
        assertThat(saDuJoErR).allMatch(saDuJoErG -> saDuJoErG.puerto() == 1);
        assertThat(saDuJoErR.get(5).orden()).isEqualTo(6);
    }

    @Test
    void saDuJoErZigzagHorizontalDesdeArribaDerecha() {
        List<SaDuJoErGabinete> saDuJoErR = SaDuJoErRecorridoCableado.saDuJoErCalcular(2, 2, 100, 50,
                SaDuJoErSentidoCableado.HORIZONTAL, SaDuJoErEsquina.ARRIBA_DERECHA, 100);
        assertThat(saDuJoErR).extracting(saDuJoErG -> saDuJoErG.columna() + "," + saDuJoErG.fila())
                .containsExactly("1,0", "0,0", "0,1", "1,1");
        assertThat(saDuJoErR.get(2).x()).isZero();
        assertThat(saDuJoErR.get(2).y()).isEqualTo(50);
    }

    @Test
    void saDuJoErRepartePorColumnasCompletasYParejo() {
        // 12 columnas x 6 filas; 39 gabinetes por puerto -> 6 columnas por puerto -> 2 puertos de 36
        List<SaDuJoErGabinete> saDuJoErR = SaDuJoErRecorridoCableado.saDuJoErCalcular(12, 6, 128, 128,
                SaDuJoErSentidoCableado.VERTICAL, SaDuJoErEsquina.ABAJO_IZQUIERDA, 39);
        assertThat(saDuJoErR).hasSize(72);
        assertThat(saDuJoErR.stream().filter(saDuJoErG -> saDuJoErG.puerto() == 1)).hasSize(36);
        assertThat(saDuJoErR.stream().filter(saDuJoErG -> saDuJoErG.puerto() == 2)).hasSize(36);
        // el puerto 2 vuelve a empezar abajo
        SaDuJoErGabinete saDuJoErInicio2 = saDuJoErR.stream().filter(saDuJoErG -> saDuJoErG.puerto() == 2 && saDuJoErG.orden() == 1).findFirst().orElseThrow();
        assertThat(saDuJoErInicio2.columna()).isEqualTo(6);
        assertThat(saDuJoErInicio2.fila()).isEqualTo(5);
    }

    @Test
    void saDuJoErCortaLaLineaSiNoEntraEnUnPuerto() {
        List<SaDuJoErGabinete> saDuJoErR = SaDuJoErRecorridoCableado.saDuJoErCalcular(1, 10, 100, 100,
                SaDuJoErSentidoCableado.VERTICAL, SaDuJoErEsquina.ABAJO_IZQUIERDA, 4);
        // 10 gabinetes, maximo 4 -> 3 puertos parejos de 4, 4 y 2
        assertThat(saDuJoErR.stream().mapToInt(SaDuJoErGabinete::puerto).max().orElse(0)).isEqualTo(3);
        assertThat(saDuJoErR.stream().filter(saDuJoErG -> saDuJoErG.puerto() == 3)).hasSize(2);
    }

    @Test
    void saDuJoErCadaGabineteApareceUnaSolaVez() {
        for (SaDuJoErEsquina saDuJoErE : SaDuJoErEsquina.values()) {
            for (SaDuJoErSentidoCableado saDuJoErS : SaDuJoErSentidoCableado.values()) {
                List<SaDuJoErGabinete> saDuJoErR = SaDuJoErRecorridoCableado.saDuJoErCalcular(7, 5, 64, 64, saDuJoErS, saDuJoErE, 9);
                var saDuJoErCeldas = new HashSet<String>();
                saDuJoErR.forEach(saDuJoErG -> saDuJoErCeldas.add(saDuJoErG.columna() + "," + saDuJoErG.fila()));
                assertThat(saDuJoErCeldas).hasSize(35);
            }
        }
    }
}
