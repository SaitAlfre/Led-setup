package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.*;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ExportadorServiceTest {

    private final CalculadoraPantalla calc =
            new CalculadoraPantalla(new ParametrosTecnicos(650_000, 200), new GuiaNovaLct());
    private final ExportadorService exportador = new ExportadorService();

    private Proyecto proyecto() {
        Modulo p10 = Modulo.builder().nombre("P10 <exterior>").ambiente(Ambiente.EXTERIOR).pitch(10).anchoMm(320)
                .altoMm(160).pixelesX(32).pixelesY(16).escaneo("1/2").chip("MBI5124").consumoMaxW(45)
                .consumoPromW(18).pesoKg(0.6).build();
        return Proyecto.builder().nombre("Fachada").cliente("Muni").modulo(p10)
                .emisora(TarjetaEmisora.builder().nombre("MCTRL300").puertos(2).capacidadPixeles(1_300_000)
                        .anchoMax(3840).altoMax(1920).build())
                .receptora(TarjetaReceptora.builder().nombre("A5s Plus").anchoMax(512).altoMax(384).build())
                .anchoDeseadoM(6.4).altoDeseadoM(3.2).modulosAncho(2).modulosAlto(4)
                .sentido(SentidoCableado.HORIZONTAL).esquina(Esquina.ABAJO_DERECHA).voltaje(220).build();
    }

    @Test
    void csvTieneUnaFilaPorGabinete() {
        Proyecto p = proyecto();
        ResultadoPantalla r = calc.calcular(p);
        assertThat(r.gabinetes()).isEqualTo(50);   // 10 x 5 gabinetes de 640 x 640 mm
        String csv = exportador.csvReceptoras(p, r);
        assertThat(csv.lines()).hasSize(51);
        // empieza abajo a la derecha: columna 10, fila 5, X = 9 x 64
        assertThat(csv.lines().skip(1).findFirst().orElseThrow()).isEqualTo("1;;1;1;10;5;576;256;64;64");
    }

    @Test
    void informeEscapaHtmlEIncluyeLosDatos() {
        Proyecto p = proyecto();
        String html = exportador.informeHtml(p, calc.calcular(p), new byte[]{1, 2, 3});
        assertThat(html).contains("640 x 320 px", "P10 &lt;exterior&gt;", "data:image/png;base64,AQID", "NovaLCT");
        assertThat(html).doesNotContain("<exterior>");
    }

    @Test
    void unSlicePorPiezaConLasMismasCoordenadasQueNovaLct() {
        Proyecto p = proyecto().toBuilder().piezas(new java.util.ArrayList<>(RecorridoPiezasTest.escenario())).build();
        ResultadoPantalla r = calc.calcular(p);
        var slices = exportador.slices(p, r);
        assertThat(slices).extracting(ExportadorService.Slice::nombre).containsExactly("RI", "Main", "LO");
        // gabinete de 64 x 64 px: Main empieza en la columna 2 y mide 6 x 4 gabinetes
        assertThat(slices.get(1)).extracting(ExportadorService.Slice::x, ExportadorService.Slice::y,
                ExportadorService.Slice::ancho, ExportadorService.Slice::alto).containsExactly(128, 0, 384, 256);
        assertThat(exportador.guiaSlices(p, r)).contains("Advanced Output", "Main", "RI", "LO");
    }

    @Test
    void pantallaRectangularEsUnSoloSlice() {
        Proyecto p = proyecto();
        ResultadoPantalla r = calc.calcular(p);
        assertThat(exportador.slices(p, r)).singleElement()
                .extracting(ExportadorService.Slice::ancho, ExportadorService.Slice::alto).containsExactly(640, 320);
    }
}
