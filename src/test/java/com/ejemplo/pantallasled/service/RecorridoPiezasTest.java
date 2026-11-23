package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RecorridoPiezasTest {

    /** El dibujo del técnico: PC → lingote derecho (sube) → pantalla general (zigzag) → lingote izquierdo (baja). */
    static List<Pieza> escenario() {
        return List.of(
                Pieza.builder().nombre("RI").columna(9).fila(0).ancho(1).alto(5)
                        .entrada(Esquina.ABAJO_IZQUIERDA).sentido(SentidoCableado.VERTICAL).build(),
                Pieza.builder().nombre("Main").columna(2).fila(0).ancho(6).alto(4)
                        .entrada(Esquina.ABAJO_DERECHA).sentido(SentidoCableado.HORIZONTAL).build(),
                Pieza.builder().nombre("LO").columna(0).fila(0).ancho(1).alto(5)
                        .entrada(Esquina.ARRIBA_IZQUIERDA).sentido(SentidoCableado.VERTICAL).build());
    }

    @Test
    void sigueElOrdenDeLasPiezasYSubeOBajaSegunLaEntrada() {
        List<Gabinete> r = RecorridoPiezas.calcular(escenario(), 128, 128, 100);
        assertThat(r).hasSize(5 + 24 + 5);
        assertThat(r).allMatch(g -> g.puerto() == 1);
        // lingote derecho: entra abajo y sube
        assertThat(r.get(0)).extracting(Gabinete::columna, Gabinete::fila, Gabinete::pieza).containsExactly(9, 4, "RI");
        assertThat(r.get(4).fila()).isZero();
        // pantalla general: entra abajo a la derecha, primera fila de derecha a izquierda
        assertThat(r.get(5)).extracting(Gabinete::columna, Gabinete::fila).containsExactly(7, 3);
        assertThat(r.get(10)).extracting(Gabinete::columna, Gabinete::fila).containsExactly(2, 3);
        assertThat(r.get(11)).extracting(Gabinete::columna, Gabinete::fila).containsExactly(2, 2);
        // termina arriba a la derecha (4 filas) y el lingote izquierdo baja
        assertThat(r.get(28)).extracting(Gabinete::columna, Gabinete::fila).containsExactly(7, 0);
        assertThat(r.get(29)).extracting(Gabinete::columna, Gabinete::fila, Gabinete::pieza).containsExactly(0, 0, "LO");
        assertThat(r.get(33).fila()).isEqualTo(4);
        assertThat(r.get(33).orden()).isEqualTo(34);
        assertThat(r.get(33).x()).isZero();
        assertThat(r.get(5).x()).isEqualTo(7 * 128);
    }

    @Test
    void cambiaDePuertoEnPiezasCompletas() {
        // máximo 25 por puerto: RI (5) + Main (24) no entran juntos → Main empieza el puerto 2; LO entra con Main? 24+5 > 25 → puerto 3
        List<Gabinete> r = RecorridoPiezas.calcular(escenario(), 128, 128, 25);
        assertThat(r.stream().filter(g -> g.pieza().equals("RI"))).allMatch(g -> g.puerto() == 1);
        assertThat(r.stream().filter(g -> g.pieza().equals("Main"))).allMatch(g -> g.puerto() == 2);
        assertThat(r.stream().filter(g -> g.pieza().equals("LO"))).allMatch(g -> g.puerto() == 3);
        assertThat(r.stream().filter(g -> g.pieza().equals("Main")).findFirst().orElseThrow().orden()).isEqualTo(1);
    }

    @Test
    void unaPiezaMasGrandeQueUnPuertoSeCortaParejo() {
        List<Gabinete> r = RecorridoPiezas.calcular(escenario(), 128, 128, 10);
        long puertosMain = r.stream().filter(g -> g.pieza().equals("Main")).mapToInt(Gabinete::puerto).distinct().count();
        assertThat(puertosMain).isEqualTo(3);   // 24 gabinetes / 10 → 3 partes de 8
        assertThat(r.stream().filter(g -> g.pieza().equals("Main") && g.puerto() == 2)).hasSize(8);
    }

    @Test
    void laCalculadoraUsaLaCuadriculaQueEnvuelveLasPiezasYDetectaEncimadas() {
        CalculadoraPantalla calc = new CalculadoraPantalla(new ParametrosTecnicos(650_000, 200), new GuiaNovaLct());
        Modulo p5 = Modulo.builder().nombre("P5").ambiente(Ambiente.EXTERIOR).pitch(5).anchoMm(320).altoMm(160)
                .pixelesX(64).pixelesY(32).escaneo("1/8").chip("MBI5124").consumoMaxW(40).consumoPromW(15).build();
        Proyecto p = Proyecto.builder().nombre("Escenario").modulo(p5)
                .emisora(TarjetaEmisora.builder().nombre("VX600").puertos(6).capacidadPixeles(3_900_000).anchoMax(10240).altoMax(8192).build())
                .receptora(TarjetaReceptora.builder().nombre("A5s Plus").anchoMax(512).altoMax(384).build())
                .anchoDeseadoM(1).altoDeseadoM(1).modulosAncho(2).modulosAlto(4)
                .sentido(SentidoCableado.VERTICAL).esquina(Esquina.ABAJO_IZQUIERDA).voltaje(220)
                .piezas(new java.util.ArrayList<>(escenario())).build();
        ResultadoPantalla r = calc.calcular(p);
        assertThat(r.columnas()).isEqualTo(10);
        assertThat(r.filas()).isEqualTo(5);
        assertThat(r.resolucionX()).isEqualTo(1280);
        assertThat(r.gabinetes()).isEqualTo(34);
        assertThat(r.tieneErrores()).isFalse();

        p.getPiezas().get(2).setColumna(2);   // LO encima de Main
        assertThat(calc.calcular(p).alertas()).anyMatch(a -> a.mensaje().contains("se enciman"));
    }
}
