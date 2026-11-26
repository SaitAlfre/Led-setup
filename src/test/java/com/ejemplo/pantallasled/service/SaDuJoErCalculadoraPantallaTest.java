package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.*;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SaDuJoErCalculadoraPantallaTest {

    private final SaDuJoErCalculadoraPantalla calc =
            new SaDuJoErCalculadoraPantalla(new SaDuJoErParametrosTecnicos(650_000, 200), new SaDuJoErGuiaNovaLct());

    private SaDuJoErProyecto saDuJoErBase() {
        SaDuJoErModulo saDuJoErP3 = SaDuJoErModulo.builder().nombre("P3").ambiente(SaDuJoErAmbiente.INTERIOR).pitch(3).anchoMm(192).altoMm(192)
                .pixelesX(64).pixelesY(64).escaneo("1/32").chip("ICN2037").consumoMaxW(22).consumoPromW(8)
                .pesoKg(0.4).build();
        return SaDuJoErProyecto.builder().nombre("Prueba").modulo(saDuJoErP3)
                .emisora(SaDuJoErTarjetaEmisora.builder().nombre("MCTRL600").puertos(4).capacidadPixeles(2_300_000)
                        .anchoMax(3840).altoMax(1920).build())
                .receptora(SaDuJoErTarjetaReceptora.builder().nombre("A5s Plus").anchoMax(512).altoMax(384).build())
                .anchoDeseadoM(4.6).altoDeseadoM(2.3).modulosAncho(2).modulosAlto(2)
                .sentido(SaDuJoErSentidoCableado.VERTICAL).esquina(SaDuJoErEsquina.ABAJO_IZQUIERDA).voltaje(220).build();
    }

    @Test
    void saDuJoErCalculaResolucionMedidaYConsumo() {
        SaDuJoErResultadoPantalla saDuJoErR = calc.saDuJoErCalcular(saDuJoErBase());
        assertThat(saDuJoErR.columnas()).isEqualTo(12);   // 4.6 m / 0.384 m
        assertThat(saDuJoErR.filas()).isEqualTo(6);       // 2.3 m / 0.384 m
        assertThat(saDuJoErR.resolucionX()).isEqualTo(1536);
        assertThat(saDuJoErR.resolucionY()).isEqualTo(768);
        assertThat(saDuJoErR.gabinetes()).isEqualTo(72);
        assertThat(saDuJoErR.modulos()).isEqualTo(288);
        assertThat(saDuJoErR.anchoRealM()).isEqualTo(4.608);
        assertThat(saDuJoErR.consumoMaxW()).isEqualTo(288 * 22);
        assertThat(saDuJoErR.corrienteMaxA()).isEqualTo(288 * 22 / 220.0);
        assertThat(saDuJoErR.fuentesPorGabinete()).isEqualTo(1);   // 4 x 22 W = 88 W < 160 W
        assertThat(saDuJoErR.puertosUsados()).isEqualTo(2);        // 39 gabinetes max por puerto
        assertThat(saDuJoErR.saDuJoErTieneErrores()).isFalse();
        assertThat(saDuJoErR.pasos()).isNotEmpty();
    }

    @Test
    void saDuJoErAvisaSiFaltanPuertos() {
        SaDuJoErProyecto saDuJoErP = saDuJoErBase();
        saDuJoErP.setAnchoDeseadoM(12);
        saDuJoErP.setAltoDeseadoM(6);
        saDuJoErP.getEmisora().setPuertos(2);
        SaDuJoErResultadoPantalla saDuJoErR = calc.saDuJoErCalcular(saDuJoErP);
        assertThat(saDuJoErR.puertosUsados()).isGreaterThan(2);
        assertThat(saDuJoErR.saDuJoErTieneErrores()).isTrue();
        assertThat(saDuJoErR.alertas()).anyMatch(saDuJoErA -> saDuJoErA.mensaje().startsWith("Necesitas"));
    }

    @Test
    void saDuJoErAvisaSiElGabineteNoEntraEnLaReceptora() {
        SaDuJoErProyecto saDuJoErP = saDuJoErBase();
        saDuJoErP.setModulosAncho(10);   // 640 px de ancho > 512
        SaDuJoErResultadoPantalla saDuJoErR = calc.saDuJoErCalcular(saDuJoErP);
        assertThat(saDuJoErR.alertas()).anyMatch(saDuJoErA -> saDuJoErA.nivel() == SaDuJoErNivelAlerta.ERROR && saDuJoErA.mensaje().contains("receptora"));
    }

    @Test
    void saDuJoErNuncaDevuelveCeroGabinetes() {
        SaDuJoErProyecto saDuJoErP = saDuJoErBase();
        saDuJoErP.setAnchoDeseadoM(0.05);
        saDuJoErP.setAltoDeseadoM(0.05);
        SaDuJoErResultadoPantalla saDuJoErR = calc.saDuJoErCalcular(saDuJoErP);
        assertThat(saDuJoErR.gabinetes()).isEqualTo(1);
    }

    /** Figura de la prueba real del 15/11: dos lingotes y un centro, 34 gabinetes en un puerto (1280x640). */
    private SaDuJoErProyecto saDuJoErEscenarioConLingotes() {
        SaDuJoErModulo saDuJoErP5 = SaDuJoErModulo.builder().nombre("P5").ambiente(SaDuJoErAmbiente.EXTERIOR).pitch(5).anchoMm(320).altoMm(160)
                .pixelesX(64).pixelesY(32).escaneo("1/8").chip("MBI5124").consumoMaxW(30).consumoPromW(10)
                .pesoKg(0.5).build();
        SaDuJoErProyecto saDuJoErP = saDuJoErBase();
        saDuJoErP.setModulo(saDuJoErP5);
        saDuJoErP.setModulosAncho(2);
        saDuJoErP.setModulosAlto(4);
        saDuJoErP.getEmisora().setPuertos(2);
        saDuJoErP.getEmisora().setCapacidadPixeles(1_300_000);
        saDuJoErP.setPiezas(new java.util.ArrayList<>(java.util.List.of(
                SaDuJoErPieza.builder().nombre("RI").columna(9).fila(0).ancho(1).alto(5).entrada(SaDuJoErEsquina.ABAJO_IZQUIERDA)
                        .sentido(SaDuJoErSentidoCableado.VERTICAL).build(),
                SaDuJoErPieza.builder().nombre("Main").columna(2).fila(0).ancho(6).alto(4).entrada(SaDuJoErEsquina.ABAJO_DERECHA)
                        .sentido(SaDuJoErSentidoCableado.HORIZONTAL).build(),
                SaDuJoErPieza.builder().nombre("LO").columna(0).fila(0).ancho(1).alto(5).entrada(SaDuJoErEsquina.ARRIBA_IZQUIERDA)
                        .sentido(SaDuJoErSentidoCableado.VERTICAL).build())));
        return saDuJoErP;
    }

    @Test
    void saDuJoErAvisaSiElRectanguloDeUnPuertoPasaLaCapacidadAunqueLosGabinetesEntren() {
        SaDuJoErResultadoPantalla saDuJoErR = calc.saDuJoErCalcular(saDuJoErEscenarioConLingotes());
        assertThat(saDuJoErR.puertosUsados()).isEqualTo(1);              // 34 x 16 384 = 557 056 px: entran
        assertThat(saDuJoErR.alertas()).anyMatch(saDuJoErA -> saDuJoErA.nivel() == SaDuJoErNivelAlerta.AVISO
                && saDuJoErA.mensaje().contains("1280x640") && saDuJoErA.mensaje().contains("Setear directo no lo enviará"));
    }

    @Test
    void saDuJoErNoAvisaRectanguloEnUnaPantallaRectangularNormal() {
        SaDuJoErResultadoPantalla saDuJoErR = calc.saDuJoErCalcular(saDuJoErBase());
        assertThat(saDuJoErR.alertas()).noneMatch(saDuJoErA -> saDuJoErA.mensaje().contains("rectángulo que envía"));
    }
}
