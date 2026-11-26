package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.*;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SaDuJoErExportadorServiceTest {

    private final SaDuJoErCalculadoraPantalla calc =
            new SaDuJoErCalculadoraPantalla(new SaDuJoErParametrosTecnicos(650_000, 200), new SaDuJoErGuiaNovaLct());
    private final SaDuJoErExportadorService exportador = new SaDuJoErExportadorService();

    private SaDuJoErProyecto saDuJoErProyecto() {
        SaDuJoErModulo saDuJoErP10 = SaDuJoErModulo.builder().nombre("P10 <exterior>").ambiente(SaDuJoErAmbiente.EXTERIOR).pitch(10).anchoMm(320)
                .altoMm(160).pixelesX(32).pixelesY(16).escaneo("1/2").chip("MBI5124").consumoMaxW(45)
                .consumoPromW(18).pesoKg(0.6).build();
        return SaDuJoErProyecto.builder().nombre("Fachada").cliente("Muni").modulo(saDuJoErP10)
                .emisora(SaDuJoErTarjetaEmisora.builder().nombre("MCTRL300").puertos(2).capacidadPixeles(1_300_000)
                        .anchoMax(3840).altoMax(1920).build())
                .receptora(SaDuJoErTarjetaReceptora.builder().nombre("A5s Plus").anchoMax(512).altoMax(384).build())
                .anchoDeseadoM(6.4).altoDeseadoM(3.2).modulosAncho(2).modulosAlto(4)
                .sentido(SaDuJoErSentidoCableado.HORIZONTAL).esquina(SaDuJoErEsquina.ABAJO_DERECHA).voltaje(220).build();
    }

    @Test
    void saDuJoErCsvTieneUnaFilaPorGabinete() {
        SaDuJoErProyecto saDuJoErP = saDuJoErProyecto();
        SaDuJoErResultadoPantalla saDuJoErR = calc.saDuJoErCalcular(saDuJoErP);
        assertThat(saDuJoErR.gabinetes()).isEqualTo(50);   // 10 x 5 gabinetes de 640 x 640 mm
        String saDuJoErCsv = exportador.saDuJoErCsvReceptoras(saDuJoErP, saDuJoErR);
        assertThat(saDuJoErCsv.lines()).hasSize(51);
        // empieza abajo a la derecha: columna 10, fila 5, X = 9 x 64
        assertThat(saDuJoErCsv.lines().skip(1).findFirst().orElseThrow()).isEqualTo("1;;1;1;10;5;576;256;64;64");
    }

    @Test
    void saDuJoErInformeEscapaHtmlEIncluyeLosDatos() {
        SaDuJoErProyecto saDuJoErP = saDuJoErProyecto();
        String saDuJoErHtml = exportador.saDuJoErInformeHtml(saDuJoErP, calc.saDuJoErCalcular(saDuJoErP), new byte[]{1, 2, 3});
        assertThat(saDuJoErHtml).contains("640 x 320 px", "P10 &lt;exterior&gt;", "data:image/png;base64,AQID", "NovaLCT");
        assertThat(saDuJoErHtml).doesNotContain("<exterior>");
    }

    @Test
    void saDuJoErUnSlicePorPiezaConLasMismasCoordenadasQueNovaLct() {
        SaDuJoErProyecto saDuJoErP = saDuJoErProyecto().toBuilder().piezas(new java.util.ArrayList<>(SaDuJoErRecorridoPiezasTest.saDuJoErEscenario())).build();
        SaDuJoErResultadoPantalla saDuJoErR = calc.saDuJoErCalcular(saDuJoErP);
        var saDuJoErSlices = exportador.saDuJoErSlices(saDuJoErP, saDuJoErR);
        assertThat(saDuJoErSlices).extracting(SaDuJoErExportadorService.SaDuJoErSlice::nombre).containsExactly("RI", "Main", "LO");
        // gabinete de 64 x 64 px: Main empieza en la columna 2 y mide 6 x 4 gabinetes
        assertThat(saDuJoErSlices.get(1)).extracting(SaDuJoErExportadorService.SaDuJoErSlice::x, SaDuJoErExportadorService.SaDuJoErSlice::y,
                SaDuJoErExportadorService.SaDuJoErSlice::ancho, SaDuJoErExportadorService.SaDuJoErSlice::alto).containsExactly(128, 0, 384, 256);
        assertThat(exportador.saDuJoErGuiaSlices(saDuJoErP, saDuJoErR)).contains("Advanced Output", "Main", "RI", "LO");
    }

    @Test
    void saDuJoErPantallaRectangularEsUnSoloSlice() {
        SaDuJoErProyecto saDuJoErP = saDuJoErProyecto();
        SaDuJoErResultadoPantalla saDuJoErR = calc.saDuJoErCalcular(saDuJoErP);
        assertThat(exportador.saDuJoErSlices(saDuJoErP, saDuJoErR)).singleElement()
                .extracting(SaDuJoErExportadorService.SaDuJoErSlice::ancho, SaDuJoErExportadorService.SaDuJoErSlice::alto).containsExactly(640, 320);
    }
}
