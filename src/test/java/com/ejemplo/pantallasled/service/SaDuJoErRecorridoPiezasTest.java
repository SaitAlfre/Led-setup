package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SaDuJoErRecorridoPiezasTest {

    /** El dibujo del técnico: PC → lingote derecho (sube) → pantalla general (zigzag) → lingote izquierdo (baja). */
    static List<SaDuJoErPieza> saDuJoErEscenario() {
        return List.of(
                SaDuJoErPieza.builder().nombre("RI").columna(9).fila(0).ancho(1).alto(5)
                        .entrada(SaDuJoErEsquina.ABAJO_IZQUIERDA).sentido(SaDuJoErSentidoCableado.VERTICAL).build(),
                SaDuJoErPieza.builder().nombre("Main").columna(2).fila(0).ancho(6).alto(4)
                        .entrada(SaDuJoErEsquina.ABAJO_DERECHA).sentido(SaDuJoErSentidoCableado.HORIZONTAL).build(),
                SaDuJoErPieza.builder().nombre("LO").columna(0).fila(0).ancho(1).alto(5)
                        .entrada(SaDuJoErEsquina.ARRIBA_IZQUIERDA).sentido(SaDuJoErSentidoCableado.VERTICAL).build());
    }

    @Test
    void saDuJoErSigueElOrdenDeLasPiezasYSubeOBajaSegunLaEntrada() {
        List<SaDuJoErGabinete> saDuJoErR = SaDuJoErRecorridoPiezas.saDuJoErCalcular(saDuJoErEscenario(), 128, 128, 100);
        assertThat(saDuJoErR).hasSize(5 + 24 + 5);
        assertThat(saDuJoErR).allMatch(saDuJoErG -> saDuJoErG.puerto() == 1);
        // lingote derecho: entra abajo y sube
        assertThat(saDuJoErR.get(0)).extracting(SaDuJoErGabinete::columna, SaDuJoErGabinete::fila, SaDuJoErGabinete::pieza).containsExactly(9, 4, "RI");
        assertThat(saDuJoErR.get(4).fila()).isZero();
        // pantalla general: entra abajo a la derecha, primera fila de derecha a izquierda
        assertThat(saDuJoErR.get(5)).extracting(SaDuJoErGabinete::columna, SaDuJoErGabinete::fila).containsExactly(7, 3);
        assertThat(saDuJoErR.get(10)).extracting(SaDuJoErGabinete::columna, SaDuJoErGabinete::fila).containsExactly(2, 3);
        assertThat(saDuJoErR.get(11)).extracting(SaDuJoErGabinete::columna, SaDuJoErGabinete::fila).containsExactly(2, 2);
        // termina arriba a la derecha (4 filas) y el lingote izquierdo baja
        assertThat(saDuJoErR.get(28)).extracting(SaDuJoErGabinete::columna, SaDuJoErGabinete::fila).containsExactly(7, 0);
        assertThat(saDuJoErR.get(29)).extracting(SaDuJoErGabinete::columna, SaDuJoErGabinete::fila, SaDuJoErGabinete::pieza).containsExactly(0, 0, "LO");
        assertThat(saDuJoErR.get(33).fila()).isEqualTo(4);
        assertThat(saDuJoErR.get(33).orden()).isEqualTo(34);
        assertThat(saDuJoErR.get(33).x()).isZero();
        assertThat(saDuJoErR.get(5).x()).isEqualTo(7 * 128);
    }

    @Test
    void saDuJoErCambiaDePuertoEnPiezasCompletas() {
        // máximo 25 por puerto: RI (5) + Main (24) no entran juntos → Main empieza el puerto 2; LO entra con Main? 24+5 > 25 → puerto 3
        List<SaDuJoErGabinete> saDuJoErR = SaDuJoErRecorridoPiezas.saDuJoErCalcular(saDuJoErEscenario(), 128, 128, 25);
        assertThat(saDuJoErR.stream().filter(saDuJoErG -> saDuJoErG.pieza().equals("RI"))).allMatch(saDuJoErG -> saDuJoErG.puerto() == 1);
        assertThat(saDuJoErR.stream().filter(saDuJoErG -> saDuJoErG.pieza().equals("Main"))).allMatch(saDuJoErG -> saDuJoErG.puerto() == 2);
        assertThat(saDuJoErR.stream().filter(saDuJoErG -> saDuJoErG.pieza().equals("LO"))).allMatch(saDuJoErG -> saDuJoErG.puerto() == 3);
        assertThat(saDuJoErR.stream().filter(saDuJoErG -> saDuJoErG.pieza().equals("Main")).findFirst().orElseThrow().orden()).isEqualTo(1);
    }

    @Test
    void saDuJoErUnaPiezaMasGrandeQueUnPuertoSeCortaParejo() {
        List<SaDuJoErGabinete> saDuJoErR = SaDuJoErRecorridoPiezas.saDuJoErCalcular(saDuJoErEscenario(), 128, 128, 10);
        long saDuJoErPuertosMain = saDuJoErR.stream().filter(saDuJoErG -> saDuJoErG.pieza().equals("Main")).mapToInt(SaDuJoErGabinete::puerto).distinct().count();
        assertThat(saDuJoErPuertosMain).isEqualTo(3);   // 24 gabinetes / 10 → 3 partes de 8
        assertThat(saDuJoErR.stream().filter(saDuJoErG -> saDuJoErG.pieza().equals("Main") && saDuJoErG.puerto() == 2)).hasSize(8);
    }

    @Test
    void saDuJoErLaCalculadoraUsaLaCuadriculaQueEnvuelveLasPiezasYDetectaEncimadas() {
        SaDuJoErCalculadoraPantalla saDuJoErCalc = new SaDuJoErCalculadoraPantalla(new SaDuJoErParametrosTecnicos(650_000, 200), new SaDuJoErGuiaNovaLct());
        SaDuJoErModulo saDuJoErP5 = SaDuJoErModulo.builder().nombre("P5").ambiente(SaDuJoErAmbiente.EXTERIOR).pitch(5).anchoMm(320).altoMm(160)
                .pixelesX(64).pixelesY(32).escaneo("1/8").chip("MBI5124").consumoMaxW(40).consumoPromW(15).build();
        SaDuJoErProyecto saDuJoErP = SaDuJoErProyecto.builder().nombre("Escenario").modulo(saDuJoErP5)
                .emisora(SaDuJoErTarjetaEmisora.builder().nombre("VX600").puertos(6).capacidadPixeles(3_900_000).anchoMax(10240).altoMax(8192).build())
                .receptora(SaDuJoErTarjetaReceptora.builder().nombre("A5s Plus").anchoMax(512).altoMax(384).build())
                .anchoDeseadoM(1).altoDeseadoM(1).modulosAncho(2).modulosAlto(4)
                .sentido(SaDuJoErSentidoCableado.VERTICAL).esquina(SaDuJoErEsquina.ABAJO_IZQUIERDA).voltaje(220)
                .piezas(new java.util.ArrayList<>(saDuJoErEscenario())).build();
        SaDuJoErResultadoPantalla saDuJoErR = saDuJoErCalc.saDuJoErCalcular(saDuJoErP);
        assertThat(saDuJoErR.columnas()).isEqualTo(10);
        assertThat(saDuJoErR.filas()).isEqualTo(5);
        assertThat(saDuJoErR.resolucionX()).isEqualTo(1280);
        assertThat(saDuJoErR.gabinetes()).isEqualTo(34);
        assertThat(saDuJoErR.saDuJoErTieneErrores()).isFalse();

        saDuJoErP.getPiezas().get(2).setColumna(2);   // LO encima de Main
        assertThat(saDuJoErCalc.saDuJoErCalcular(saDuJoErP).alertas()).anyMatch(saDuJoErA -> saDuJoErA.mensaje().contains("se enciman"));
    }
}
