package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.*;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraPantallaTest {

    private final CalculadoraPantalla calc =
            new CalculadoraPantalla(new ParametrosTecnicos(650_000, 200), new GuiaNovaLct());

    private Proyecto base() {
        Modulo p3 = Modulo.builder().nombre("P3").ambiente(Ambiente.INTERIOR).pitch(3).anchoMm(192).altoMm(192)
                .pixelesX(64).pixelesY(64).escaneo("1/32").chip("ICN2037").consumoMaxW(22).consumoPromW(8)
                .pesoKg(0.4).build();
        return Proyecto.builder().nombre("Prueba").modulo(p3)
                .emisora(TarjetaEmisora.builder().nombre("MCTRL600").puertos(4).capacidadPixeles(2_300_000)
                        .anchoMax(3840).altoMax(1920).build())
                .receptora(TarjetaReceptora.builder().nombre("A5s Plus").anchoMax(512).altoMax(384).build())
                .anchoDeseadoM(4.6).altoDeseadoM(2.3).modulosAncho(2).modulosAlto(2)
                .sentido(SentidoCableado.VERTICAL).esquina(Esquina.ABAJO_IZQUIERDA).voltaje(220).build();
    }

    @Test
    void calculaResolucionMedidaYConsumo() {
        ResultadoPantalla r = calc.calcular(base());
        assertThat(r.columnas()).isEqualTo(12);   // 4.6 m / 0.384 m
        assertThat(r.filas()).isEqualTo(6);       // 2.3 m / 0.384 m
        assertThat(r.resolucionX()).isEqualTo(1536);
        assertThat(r.resolucionY()).isEqualTo(768);
        assertThat(r.gabinetes()).isEqualTo(72);
        assertThat(r.modulos()).isEqualTo(288);
        assertThat(r.anchoRealM()).isEqualTo(4.608);
        assertThat(r.consumoMaxW()).isEqualTo(288 * 22);
        assertThat(r.corrienteMaxA()).isEqualTo(288 * 22 / 220.0);
        assertThat(r.fuentesPorGabinete()).isEqualTo(1);   // 4 x 22 W = 88 W < 160 W
        assertThat(r.puertosUsados()).isEqualTo(2);        // 39 gabinetes max por puerto
        assertThat(r.tieneErrores()).isFalse();
        assertThat(r.pasos()).isNotEmpty();
    }

    @Test
    void avisaSiFaltanPuertos() {
        Proyecto p = base();
        p.setAnchoDeseadoM(12);
        p.setAltoDeseadoM(6);
        p.getEmisora().setPuertos(2);
        ResultadoPantalla r = calc.calcular(p);
        assertThat(r.puertosUsados()).isGreaterThan(2);
        assertThat(r.tieneErrores()).isTrue();
        assertThat(r.alertas()).anyMatch(a -> a.mensaje().startsWith("Necesitas"));
    }

    @Test
    void avisaSiElGabineteNoEntraEnLaReceptora() {
        Proyecto p = base();
        p.setModulosAncho(10);   // 640 px de ancho > 512
        ResultadoPantalla r = calc.calcular(p);
        assertThat(r.alertas()).anyMatch(a -> a.nivel() == NivelAlerta.ERROR && a.mensaje().contains("receptora"));
    }

    @Test
    void nuncaDevuelveCeroGabinetes() {
        Proyecto p = base();
        p.setAnchoDeseadoM(0.05);
        p.setAltoDeseadoM(0.05);
        ResultadoPantalla r = calc.calcular(p);
        assertThat(r.gabinetes()).isEqualTo(1);
    }

    /** Figura de la prueba real del 15/11: dos lingotes y un centro, 34 gabinetes en un puerto (1280x640). */
    private Proyecto escenarioConLingotes() {
        Modulo p5 = Modulo.builder().nombre("P5").ambiente(Ambiente.EXTERIOR).pitch(5).anchoMm(320).altoMm(160)
                .pixelesX(64).pixelesY(32).escaneo("1/8").chip("MBI5124").consumoMaxW(30).consumoPromW(10)
                .pesoKg(0.5).build();
        Proyecto p = base();
        p.setModulo(p5);
        p.setModulosAncho(2);
        p.setModulosAlto(4);
        p.getEmisora().setPuertos(2);
        p.getEmisora().setCapacidadPixeles(1_300_000);
        p.setPiezas(new java.util.ArrayList<>(java.util.List.of(
                Pieza.builder().nombre("RI").columna(9).fila(0).ancho(1).alto(5).entrada(Esquina.ABAJO_IZQUIERDA)
                        .sentido(SentidoCableado.VERTICAL).build(),
                Pieza.builder().nombre("Main").columna(2).fila(0).ancho(6).alto(4).entrada(Esquina.ABAJO_DERECHA)
                        .sentido(SentidoCableado.HORIZONTAL).build(),
                Pieza.builder().nombre("LO").columna(0).fila(0).ancho(1).alto(5).entrada(Esquina.ARRIBA_IZQUIERDA)
                        .sentido(SentidoCableado.VERTICAL).build())));
        return p;
    }

    @Test
    void avisaSiElRectanguloDeUnPuertoPasaLaCapacidadAunqueLosGabinetesEntren() {
        ResultadoPantalla r = calc.calcular(escenarioConLingotes());
        assertThat(r.puertosUsados()).isEqualTo(1);              // 34 x 16 384 = 557 056 px: entran
        assertThat(r.alertas()).anyMatch(a -> a.nivel() == NivelAlerta.AVISO
                && a.mensaje().contains("1280x640") && a.mensaje().contains("Setear directo no lo enviará"));
    }

    @Test
    void noAvisaRectanguloEnUnaPantallaRectangularNormal() {
        ResultadoPantalla r = calc.calcular(base());
        assertThat(r.alertas()).noneMatch(a -> a.mensaje().contains("rectángulo que envía"));
    }
}
