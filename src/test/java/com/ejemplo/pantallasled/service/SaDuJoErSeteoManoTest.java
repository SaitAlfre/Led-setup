package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.mano.SaDuJoErMapaMano;
import com.ejemplo.pantallasled.mano.SaDuJoErSeteoMano;

import com.ejemplo.pantallasled.mano.SaDuJoErMapaMano.SaDuJoErCelda;
import com.ejemplo.pantallasled.mano.SaDuJoErMapaMano.SaDuJoErModo;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
import com.ejemplo.pantallasled.novastar.SaDuJoErTarjetaSimulada;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErResultadoSeteo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** El mapa de «Setear a mano» pasa por el mismo seteo seguro de siempre (con tarjeta simulada). */
class SaDuJoErSeteoManoTest {

    @TempDir
    Path carpeta;

    private final List<String> log = new ArrayList<>();

    private SaDuJoErTarjetaNovastarService saDuJoErServicio(SaDuJoErTarjetaSimulada saDuJoErT) {
        SaDuJoErTarjetaNovastarService saDuJoErS = new SaDuJoErTarjetaNovastarService(saDuJoErNombre -> saDuJoErT, carpeta.resolve("respaldos"));
        saDuJoErS.saDuJoErSetTiempos(100, 300, 0);
        return saDuJoErS;
    }

    @Test
    void saDuJoErElMapa2x2SeVuelveElRecorridoDeSiempre() {
        SaDuJoErResultadoPantalla saDuJoErR = SaDuJoErSeteoMano.saDuJoErAResultado(new SaDuJoErMapaMano());
        assertThat(saDuJoErR.recorrido()).hasSize(4);
        assertThat(saDuJoErR.recorrido().get(0)).satisfies(saDuJoErG -> {
            assertThat(saDuJoErG.columna()).isZero();
            assertThat(saDuJoErG.fila()).isEqualTo(1);
            assertThat(saDuJoErG.puerto()).isEqualTo(1);
            assertThat(saDuJoErG.orden()).isEqualTo(1);
            assertThat(saDuJoErG.x()).isZero();
            assertThat(saDuJoErG.y()).isEqualTo(128);
        });
        assertThat(saDuJoErR.saDuJoErTieneErrores()).isFalse();
    }

    @Test
    void saDuJoErPlanDe2x2EnPuerto1ConCuatroReceptoras() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(4, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErInfoTarjeta saDuJoErInfo = saDuJoErS.saDuJoErBuscar("COM3", log::add);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(SaDuJoErSeteoMano.saDuJoErAResultado(new SaDuJoErMapaMano()), saDuJoErInfo);
        assertThat(saDuJoErPlan.errores()).isEmpty();
        assertThat(saDuJoErPlan.probado()).isFalse();          // solo el 1×1 está marcado como probado
        SaDuJoErPlanSeteo.SaDuJoErPlanPuerto saDuJoErP1 = saDuJoErPlan.puertos().get(0);
        assertThat(saDuJoErP1.ancho()).isEqualTo(256);
        assertThat(saDuJoErP1.alto()).isEqualTo(256);
        assertThat(saDuJoErP1.receptoras()).extracting(SaDuJoErPlanSeteo.SaDuJoErPlanReceptora::x).containsExactly(0, 0, 128, 128);
        assertThat(saDuJoErP1.receptoras()).extracting(SaDuJoErPlanSeteo.SaDuJoErPlanReceptora::y).containsExactly(128, 0, 0, 128);
        assertThat(saDuJoErPlan.puertos().get(1).receptoras()).isEmpty();
    }

    @Test
    void saDuJoErSiLaTarjetaTieneOtraCantidadElPlanNoSePuedeSetear() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(3, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(SaDuJoErSeteoMano.saDuJoErAResultado(new SaDuJoErMapaMano()), saDuJoErS.saDuJoErBuscar("COM3", log::add));
        assertThat(saDuJoErPlan.saDuJoErSePuedeSetear()).isFalse();
    }

    @Test
    void saDuJoErDosPuertosConElMouse() {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErModo(SaDuJoErModo.MOUSE);
        saDuJoErM.saDuJoErNumerar(new SaDuJoErCelda(0, 1));
        saDuJoErM.saDuJoErNumerar(new SaDuJoErCelda(0, 0));
        saDuJoErM.saDuJoErElegirPuerto(2);
        saDuJoErM.saDuJoErNumerar(new SaDuJoErCelda(1, 0));
        saDuJoErM.saDuJoErNumerar(new SaDuJoErCelda(1, 1));
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(2, 2);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(SaDuJoErSeteoMano.saDuJoErAResultado(saDuJoErM), saDuJoErS.saDuJoErBuscar("COM3", log::add));
        assertThat(saDuJoErPlan.errores()).isEmpty();
        SaDuJoErPlanSeteo.SaDuJoErPlanPuerto saDuJoErP2 = saDuJoErPlan.puertos().get(1);
        assertThat(saDuJoErP2.x()).isEqualTo(128);
        assertThat(saDuJoErP2.y()).isZero();
        assertThat(saDuJoErP2.ancho()).isEqualTo(128);
        assertThat(saDuJoErP2.alto()).isEqualTo(256);
        assertThat(saDuJoErP2.receptoras()).extracting(SaDuJoErPlanSeteo.SaDuJoErPlanReceptora::y).containsExactly(0, 128);
    }

    @Test
    void saDuJoErSetearEnRamLeerYComprobarDaTodoBien() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(4, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(SaDuJoErSeteoMano.saDuJoErAResultado(new SaDuJoErMapaMano()), saDuJoErS.saDuJoErBuscar("COM3", log::add));
        SaDuJoErResultadoSeteo saDuJoErRes = saDuJoErS.saDuJoErSetear("COM3", saDuJoErPlan, false, true, log::add);
        assertThat(saDuJoErRes.correcto()).as(saDuJoErRes.mensaje()).isTrue();
        assertThat(saDuJoErT.guardadosEmisora).isZero();       // solo RAM
        List<SaDuJoErSeteoMano.SaDuJoErComprobacion> saDuJoErC = SaDuJoErSeteoMano.saDuJoErComparar(saDuJoErPlan, saDuJoErS.saDuJoErBuscar("COM3", log::add));
        assertThat(saDuJoErC).allMatch(SaDuJoErSeteoMano.SaDuJoErComprobacion::ok);
        assertThat(saDuJoErC).extracting(SaDuJoErSeteoMano.SaDuJoErComprobacion::texto)
                .contains("Responden 4 de 4 receptoras", "Puerto 1: 65.536 px (máximo 650.000)");
    }

    @Test
    void saDuJoErCompararMuestraLasDiferencias() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(4, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErInfoTarjeta saDuJoErSinSetear = saDuJoErS.saDuJoErBuscar("COM3", log::add);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(SaDuJoErSeteoMano.saDuJoErAResultado(new SaDuJoErMapaMano()), saDuJoErSinSetear);
        List<SaDuJoErSeteoMano.SaDuJoErComprobacion> saDuJoErC = SaDuJoErSeteoMano.saDuJoErComparar(saDuJoErPlan, saDuJoErSinSetear);
        assertThat(saDuJoErC.get(0).ok()).isTrue();
        assertThat(saDuJoErC).anyMatch(saDuJoErX -> !saDuJoErX.ok() && saDuJoErX.texto().startsWith("puerto 1: área"));
        assertThat(saDuJoErC).anyMatch(saDuJoErX -> !saDuJoErX.ok() && saDuJoErX.texto().contains("#001 se leyó"));
    }

    @Test
    void saDuJoErArchivoIdaYVuelta() throws IOException {
        SaDuJoErMapaMano saDuJoErM = new SaDuJoErMapaMano();
        saDuJoErM.saDuJoErTamano(3, 2, 160, 90);
        saDuJoErM.saDuJoErVacioEnAutomatico(new SaDuJoErCelda(1, 0), true);
        saDuJoErM.saDuJoErAutocompletar();
        saDuJoErM.saDuJoErElegirPuerto(2);
        Path saDuJoErF = carpeta.resolve("mapa.ledmapa");
        SaDuJoErSeteoMano.saDuJoErGuardarArchivo(saDuJoErF, saDuJoErM);

        SaDuJoErMapaMano saDuJoErN = new SaDuJoErMapaMano();
        SaDuJoErSeteoMano.saDuJoErAbrirArchivo(saDuJoErF, saDuJoErN);
        assertThat(saDuJoErN.saDuJoErColumnas()).isEqualTo(3);
        assertThat(saDuJoErN.saDuJoErFilas()).isEqualTo(2);
        assertThat(saDuJoErN.saDuJoErPxAncho()).isEqualTo(160);
        assertThat(saDuJoErN.saDuJoErPxAlto()).isEqualTo(90);
        assertThat(saDuJoErN.saDuJoErEsVacia(new SaDuJoErCelda(1, 0))).isTrue();
        assertThat(saDuJoErN.saDuJoErCadenaPuerto1()).isEqualTo(saDuJoErM.saDuJoErCadenaPuerto1());
        assertThat(saDuJoErN.saDuJoErCadenaPuerto2()).isEqualTo(saDuJoErM.saDuJoErCadenaPuerto2());
        assertThat(saDuJoErN.saDuJoErRevisar().listo()).isTrue();
    }

    @Test
    void saDuJoErArchivoAjenoOMalArmadoSeRechaza() throws IOException {
        Path saDuJoErF = carpeta.resolve("otro.txt");
        Files.writeString(saDuJoErF, "hola=1\n");
        assertThatThrownBy(() -> SaDuJoErSeteoMano.saDuJoErAbrirArchivo(saDuJoErF, new SaDuJoErMapaMano())).hasMessageContaining("no es un mapa");
        Files.writeString(saDuJoErF, "app=LED Setup\ncolumnas=2\nfilas=2\npixelesAncho=128\npixelesAlto=128\n"
                + "puerto1=0,0 0,0\n");
        assertThatThrownBy(() -> SaDuJoErSeteoMano.saDuJoErAbrirArchivo(saDuJoErF, new SaDuJoErMapaMano())).hasMessageContaining("repite");
        Files.writeString(saDuJoErF, "app=LED Setup\ncolumnas=2\nfilas=2\npixelesAncho=128\npixelesAlto=128\n"
                + "puerto1=5,0\n");
        assertThatThrownBy(() -> SaDuJoErSeteoMano.saDuJoErAbrirArchivo(saDuJoErF, new SaDuJoErMapaMano())).hasMessageContaining("fuera");
    }
}
