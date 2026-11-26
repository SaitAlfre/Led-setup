package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.SaDuJoErGabinete;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
import com.ejemplo.pantallasled.novastar.SaDuJoErDirecciones;
import com.ejemplo.pantallasled.novastar.SaDuJoErTarjetaSimulada;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo.SaDuJoErPlanPuerto;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo.SaDuJoErPlanReceptora;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErRespaldoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErResultadoSeteo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SaDuJoErTarjetaNovastarServiceTest {

    @TempDir
    Path carpeta;

    private final List<String> log = new ArrayList<>();

    private SaDuJoErTarjetaNovastarService saDuJoErServicio(SaDuJoErTarjetaSimulada saDuJoErT) {
        SaDuJoErTarjetaNovastarService saDuJoErS = new SaDuJoErTarjetaNovastarService(saDuJoErNombre -> saDuJoErT, carpeta);
        saDuJoErS.saDuJoErSetTiempos(100, 300, 0);
        return saDuJoErS;
    }

    /** Estado parecido al que tenia la tarjeta real antes de la prueba (mapa grande, otra posicion). */
    private static SaDuJoErTarjetaSimulada saDuJoErTarjetaConEstadoAnterior(int... saDuJoErReceptoras) {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(saDuJoErReceptoras);
        saDuJoErT.saDuJoErPoner("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(0), 0x00, 0x05);   // 1280
        saDuJoErT.saDuJoErPoner("E", SaDuJoErDirecciones.saDuJoErAltoPuerto(0), 0x80, 0x03);    // 896
        saDuJoErT.saDuJoErPoner("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0), 128, 4, 128, 1);
        return saDuJoErT;
    }

    private static SaDuJoErResultadoPantalla saDuJoErResultado(List<SaDuJoErGabinete> saDuJoErRecorrido) {
        return new SaDuJoErResultadoPantalla(1, 1, 128, 128, 640, 640, 128, 128, 16384, 0.64, 0.64, 0.4, saDuJoErRecorrido.size(), 4,
                1, 2, 1, 0.1, 0, 0, 0, 1, 1, 1, 0, 0, 0, saDuJoErRecorrido, List.of(), List.of());
    }

    private static SaDuJoErResultadoPantalla saDuJoErUnoPorUno() {
        return saDuJoErResultado(List.of(new SaDuJoErGabinete(0, 0, 1, 1, 0, 0, 128, 128)));
    }

    @Test
    void saDuJoErBuscarLeeEmisoraYReceptoras() {
        SaDuJoErTarjetaSimulada saDuJoErT = saDuJoErTarjetaConEstadoAnterior(1, 0);
        SaDuJoErInfoTarjeta saDuJoErInfo = saDuJoErServicio(saDuJoErT).saDuJoErBuscar("COM3", log::add);
        assertThat(saDuJoErInfo.nombre()).isEqualTo("MCTRL300");
        assertThat(saDuJoErInfo.puertos()).isEqualTo(2);
        assertThat(saDuJoErInfo.saDuJoErReceptorasPorPuerto()).containsExactly(1, 0);
        assertThat(saDuJoErInfo.detalle().get(0).receptoras().get(0)).satisfies(saDuJoErR -> {
            assertThat(saDuJoErR.modelo()).isEqualTo(16641);
            assertThat(saDuJoErR.ancho()).isEqualTo(128);
            assertThat(saDuJoErR.x()).isEqualTo(1152);
            assertThat(saDuJoErR.y()).isEqualTo(384);
        });
        assertThat(saDuJoErInfo.brillo()).isEqualTo(25.88);
        assertThat(saDuJoErInfo.senal()).isTrue();
        // buscar no escribe configuracion: solo la difusion de orden, que va a destino 255 y la simulada ignora
        assertThat(saDuJoErT.escrituras).isEmpty();
        assertThat(saDuJoErT.cerrada).isTrue();
    }

    @Test
    void saDuJoErPlanUnoPorUnoEsElProbado() {
        SaDuJoErTarjetaSimulada saDuJoErT = saDuJoErTarjetaConEstadoAnterior(1, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(saDuJoErUnoPorUno(), saDuJoErS.saDuJoErBuscar("COM3", log::add));
        assertThat(saDuJoErPlan.errores()).isEmpty();
        assertThat(saDuJoErPlan.probado()).isTrue();
        assertThat(saDuJoErPlan.puertos()).hasSize(2);
        assertThat(saDuJoErPlan.puertos().get(0)).satisfies(saDuJoErP -> {
            assertThat(saDuJoErP.ancho()).isEqualTo(128);
            assertThat(saDuJoErP.alto()).isEqualTo(128);
        });
        assertThat(saDuJoErPlan.puertos().get(1).ancho()).isZero();
        assertThat(saDuJoErPlan.saDuJoErDescribir()).contains("Puerto 2: sin uso");
    }

    @Test
    void saDuJoErNombreComercialSeRecuperaAunqueElBloqueDeNombreNoEsteDisponible() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(1, 0);
        saDuJoErT.saDuJoErPoner("E", SaDuJoErDirecciones.NOMBRE_EMISORA, 0); // el hardware real no devolvió el marcador A8
        assertThat(saDuJoErServicio(saDuJoErT).saDuJoErBuscar("COM3", log::add).nombre()).isEqualTo("MCTRL300");
        assertThat(saDuJoErT.escrituras).isEmpty();
    }

    @Test
    void saDuJoErUnaSolaReceptoraConOtroTamanoNoSePresentaComoProbada() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(1, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(saDuJoErResultado(List.of(new SaDuJoErGabinete(0, 0, 1, 1, 0, 0, 256, 128))),
                saDuJoErS.saDuJoErBuscar("COM3", log::add));
        assertThat(saDuJoErPlan.probado()).isFalse();
        assertThat(saDuJoErS.saDuJoErSetear("COM3", saDuJoErPlan, false, false, log::add).correcto()).isFalse();
        assertThat(saDuJoErT.escrituras).isEmpty();
    }

    @Test
    void saDuJoErUnaReceptoraDesplazadaNoEsElCasoUnoPorUnoDeOrigenCero() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(1, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(saDuJoErResultado(List.of(new SaDuJoErGabinete(0, 0, 1, 1, 128, 0, 128, 128))),
                saDuJoErS.saDuJoErBuscar("COM3", log::add));
        assertThat(saDuJoErPlan.probado()).isFalse();
        assertThat(saDuJoErPlan.puertos().get(0).x()).isEqualTo(128);
    }

    @Test
    void saDuJoErOtraEmisoraNoSePresentaComoElMctrl300Probado() {
        SaDuJoErInfoTarjeta saDuJoErBase = saDuJoErServicio(new SaDuJoErTarjetaSimulada(1, 0)).saDuJoErBuscar("COM3", log::add);
        SaDuJoErInfoTarjeta saDuJoErOtra = new SaDuJoErInfoTarjeta("COM3", 4353, "MCTRL600", 2, 256, true, 25.88, saDuJoErBase.detalle());
        assertThat(saDuJoErServicio(new SaDuJoErTarjetaSimulada(1, 0)).saDuJoErPlanificar(saDuJoErUnoPorUno(), saDuJoErOtra).probado()).isFalse();
    }

    @Test
    void saDuJoErSetearUnoPorUnoEscribeEnElOrdenProbadoYVerifica() throws Exception {
        SaDuJoErTarjetaSimulada saDuJoErT = saDuJoErTarjetaConEstadoAnterior(1, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(saDuJoErUnoPorUno(), saDuJoErS.saDuJoErBuscar("COM3", log::add));

        SaDuJoErResultadoSeteo saDuJoErR = saDuJoErS.saDuJoErSetear("COM3", saDuJoErPlan, false, false, log::add);

        assertThat(saDuJoErR.correcto()).as(String.join("\n", log)).isTrue();
        assertThat(saDuJoErR.guardadoEmisora()).isNull();
        assertThat(saDuJoErT.guardadosEmisora).isZero();
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(0))).isEqualTo(128);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAltoPuerto(0))).isEqualTo(128);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0))).isZero();
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0) + 2)).isZero();
        // la carga ya era 128x128: no se reescribe. Areas de los 2 puertos y luego la tabla X/Y.
        assertThat(saDuJoErT.escrituras).noneMatch(saDuJoErE -> saDuJoErE.startsWith("R"));
        assertThat(saDuJoErT.escrituras.get(saDuJoErT.escrituras.size() - 1)).isEqualTo("E 0x03000000");
        assertThat(saDuJoErT.escrituras).hasSize(9);
        // respaldo con el estado anterior
        SaDuJoErInfoTarjeta saDuJoErRespaldo = SaDuJoErRespaldoTarjeta.saDuJoErLeer(saDuJoErR.respaldo());
        assertThat(saDuJoErRespaldo.detalle().get(0).ancho()).isEqualTo(1280);
        assertThat(saDuJoErRespaldo.detalle().get(0).receptoras().get(0).x()).isEqualTo(1152);
    }

    @Test
    void saDuJoErGuardadoSinAcuseQuedaComoInciertoYNoSeReintenta() {
        SaDuJoErTarjetaSimulada saDuJoErT = saDuJoErTarjetaConEstadoAnterior(1, 0);
        saDuJoErT.guardadoSinAcuse = true;
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(saDuJoErUnoPorUno(), saDuJoErS.saDuJoErBuscar("COM3", log::add));

        SaDuJoErResultadoSeteo saDuJoErR = saDuJoErS.saDuJoErSetear("COM3", saDuJoErPlan, true, false, log::add);

        assertThat(saDuJoErR.correcto()).isTrue();
        assertThat(saDuJoErR.guardadoEmisora()).isFalse();
        assertThat(saDuJoErR.mensaje()).contains("INCIERTO");
        assertThat(saDuJoErT.guardadosEmisora).isEqualTo(1);
        assertThat(saDuJoErT.guardadosReceptora).isEqualTo(1);
        assertThat(log).anyMatch(saDuJoErL -> saDuJoErL.contains("No se repite"));
    }

    @Test
    void saDuJoErGuardadoConAcuse() {
        SaDuJoErTarjetaSimulada saDuJoErT = saDuJoErTarjetaConEstadoAnterior(1, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErResultadoSeteo saDuJoErR = saDuJoErS.saDuJoErSetear("COM3", saDuJoErS.saDuJoErPlanificar(saDuJoErUnoPorUno(), saDuJoErS.saDuJoErBuscar("COM3", log::add)), true, false, log::add);
        assertThat(saDuJoErR.guardadoEmisora()).isTrue();
        assertThat(saDuJoErR.mensaje()).isEqualTo("Seteo aplicado, comprobado y guardado.");
    }

    @Test
    void saDuJoErSiLaRelecturaNoCoincideVuelveAlEstadoAnterior() {
        SaDuJoErTarjetaSimulada saDuJoErT = saDuJoErTarjetaConEstadoAnterior(1, 0);
        saDuJoErT.ignorarEscrituras.add(SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0));   // la tabla X/Y "no se queda"
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErResultadoSeteo saDuJoErR = saDuJoErS.saDuJoErSetear("COM3", saDuJoErS.saDuJoErPlanificar(saDuJoErUnoPorUno(), saDuJoErS.saDuJoErBuscar("COM3", log::add)), true, false, log::add);

        assertThat(saDuJoErR.correcto()).isFalse();
        assertThat(saDuJoErR.revertido()).isTrue();
        assertThat(saDuJoErT.guardadosEmisora).isZero();
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(0))).isEqualTo(1280);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAltoPuerto(0))).isEqualTo(896);
    }

    @Test
    void saDuJoErVariasReceptorasNoProbadasNecesitanPermisoExplicito() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(2, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        // dos gabinetes en columna, el cable sube: 1 abajo, 2 arriba
        SaDuJoErResultadoPantalla saDuJoErDos = saDuJoErResultado(List.of(
                new SaDuJoErGabinete(0, 1, 1, 1, 0, 128, 128, 128),
                new SaDuJoErGabinete(0, 0, 1, 2, 0, 0, 128, 128)));
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(saDuJoErDos, saDuJoErS.saDuJoErBuscar("COM3", log::add));
        assertThat(saDuJoErPlan.probado()).isFalse();
        assertThat(saDuJoErPlan.avisos()).anyMatch(saDuJoErA -> saDuJoErA.contains("NO probada"));
        assertThat(saDuJoErPlan.puertos().get(0).receptoras()).extracting(saDuJoErPr -> saDuJoErPr.x() + "," + saDuJoErPr.y())
                .containsExactly("0,128", "0,0");

        SaDuJoErResultadoSeteo saDuJoErSinPermiso = saDuJoErS.saDuJoErSetear("COM3", saDuJoErPlan, false, false, log::add);
        assertThat(saDuJoErSinPermiso.correcto()).isFalse();
        assertThat(saDuJoErT.escrituras).isEmpty();

        SaDuJoErResultadoSeteo saDuJoErConPermiso = saDuJoErS.saDuJoErSetear("COM3", saDuJoErPlan, false, true, log::add);
        assertThat(saDuJoErConPermiso.correcto()).isTrue();
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0) + 2)).isEqualTo(128);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 1) + 2)).isZero();
    }

    @Test
    void saDuJoErSiNoCoincideLaCantidadDeReceptorasNoSePuedeSetear() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(0, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(saDuJoErUnoPorUno(), saDuJoErS.saDuJoErBuscar("COM3", log::add));
        assertThat(saDuJoErPlan.saDuJoErSePuedeSetear()).isFalse();
        assertThat(saDuJoErPlan.errores()).anyMatch(saDuJoErE -> saDuJoErE.contains("respondieron 0"));
        assertThat(saDuJoErS.saDuJoErSetear("COM3", saDuJoErPlan, true, true, log::add).correcto()).isFalse();
        assertThat(saDuJoErT.escrituras).isEmpty();
    }

    @Test
    void saDuJoErRestaurarRespaldoDejaLaTarjetaComoEstaba() throws Exception {
        SaDuJoErTarjetaSimulada saDuJoErT = saDuJoErTarjetaConEstadoAnterior(1, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErResultadoSeteo saDuJoErR = saDuJoErS.saDuJoErSetear("COM3", saDuJoErS.saDuJoErPlanificar(saDuJoErUnoPorUno(), saDuJoErS.saDuJoErBuscar("COM3", log::add)), false, false, log::add);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(0))).isEqualTo(128);

        SaDuJoErResultadoSeteo saDuJoErVuelta = saDuJoErS.saDuJoErRestaurar("COM3", saDuJoErR.respaldo(), false, log::add);
        assertThat(saDuJoErVuelta.correcto()).as(String.join("\n", log)).isTrue();
        assertThat(saDuJoErVuelta.mensaje()).startsWith("Respaldo restaurado y comprobado.");
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(0))).isEqualTo(1280);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0))).isEqualTo(1152);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0) + 2)).isEqualTo(384);
        assertThat(Files.list(carpeta).count()).isEqualTo(2);   // restaurar tambien respalda antes
    }

    /** Figura: lingote izquierdo 1x2 (sube), cuadrado central 1x1 abajo, lingote derecho 1x2 (baja). */
    private static SaDuJoErResultadoPantalla saDuJoErFigura() {
        return saDuJoErResultado(List.of(
                new SaDuJoErGabinete(0, 1, 1, 1, 0, 128, 128, 128, "Lingote izq"),
                new SaDuJoErGabinete(0, 0, 1, 2, 0, 0, 128, 128, "Lingote izq"),
                new SaDuJoErGabinete(1, 1, 1, 3, 128, 128, 128, 128, "Centro"),
                new SaDuJoErGabinete(2, 0, 1, 4, 256, 0, 128, 128, "Lingote der"),
                new SaDuJoErGabinete(2, 1, 1, 5, 256, 128, 128, 128, "Lingote der")));
    }

    @Test
    void saDuJoErSinSimulacionUnaFiguraConUnSoloGabineteNoSePuedeSetear() {
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(new SaDuJoErTarjetaSimulada(1, 0));
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(saDuJoErFigura(), saDuJoErS.saDuJoErBuscar("COM3", log::add));
        assertThat(saDuJoErPlan.saDuJoErSePuedeSetear()).isFalse();
    }

    @Test
    void saDuJoErSimulacionSeteaSoloElGabineteRealEnSuLugarDeLaFigura() {
        SaDuJoErTarjetaSimulada saDuJoErT = saDuJoErTarjetaConEstadoAnterior(1, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErInfoTarjeta saDuJoErInfo = saDuJoErS.saDuJoErBuscar("COM3", log::add);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificarSimulado(saDuJoErFigura(), saDuJoErInfo, 2);   // el real hace de "Centro"
        assertThat(saDuJoErPlan.errores()).isEmpty();
        assertThat(saDuJoErPlan.probado()).isFalse();
        assertThat(saDuJoErPlan.saDuJoErTotalReceptoras()).isEqualTo(1);
        assertThat(saDuJoErPlan.avisos()).anyMatch(saDuJoErA -> saDuJoErA.startsWith("SIMULACIÓN"));

        assertThat(saDuJoErS.saDuJoErSetear("COM3", saDuJoErPlan, false, false, log::add).correcto()).isFalse();   // falta el permiso
        SaDuJoErResultadoSeteo saDuJoErR = saDuJoErS.saDuJoErSetear("COM3", saDuJoErPlan, false, true, log::add);
        assertThat(saDuJoErR.correcto()).as(String.join("\n", log)).isTrue();
        // Solo se transmite hasta el borde del gabinete real; su posicion en la figura no cambia.
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(0))).isEqualTo(256);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAltoPuerto(0))).isEqualTo(256);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0))).isEqualTo(128);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0) + 2)).isEqualTo(128);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(1))).isZero();
    }

    @Test
    void saDuJoErSimulacionExigeUnaSolaReceptora() {
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(new SaDuJoErTarjetaSimulada(2, 0));
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificarSimulado(saDuJoErFigura(), saDuJoErS.saDuJoErBuscar("COM3", log::add), 0);
        assertThat(saDuJoErPlan.saDuJoErSePuedeSetear()).isFalse();
    }

    /** Extremos y posiciones de la figura de 1280x640 usada en la prueba fisica del 15/11. */
    private static SaDuJoErResultadoPantalla saDuJoErFiguraGrande() {
        return saDuJoErResultado(List.of(
                new SaDuJoErGabinete(3, 2, 1, 13, 384, 256, 128, 128, "Main"),
                new SaDuJoErGabinete(0, 4, 1, 34, 0, 512, 128, 128, "LO"),
                new SaDuJoErGabinete(0, 0, 1, 30, 0, 0, 128, 128, "LO"),
                new SaDuJoErGabinete(9, 4, 1, 1, 1152, 512, 128, 128, "RI")));
    }

    private static SaDuJoErPlanSeteo saDuJoErPlanSobrecargado() {
        return new SaDuJoErPlanSeteo(List.of(
                new SaDuJoErPlanPuerto(0, 1280, 640, 0, 0,
                        List.of(new SaDuJoErPlanReceptora(0, 0, 512, 128, 128, "Gabinete real"))),
                new SaDuJoErPlanPuerto(1, 0, 0, 0, 0, List.of())), List.of(), List.of(), false);
    }

    @Test
    void saDuJoErSimulacionConservaLasPosicionesRealesSinTransmitirGabinetesInexistentes() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(1, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErInfoTarjeta saDuJoErInfo = saDuJoErS.saDuJoErBuscar("COM3", log::add);
        SaDuJoErPlanSeteo saDuJoErCentro = saDuJoErS.saDuJoErPlanificarSimulado(saDuJoErFiguraGrande(), saDuJoErInfo, 0);
        assertThat(saDuJoErCentro.errores()).isEmpty();
        assertThat(saDuJoErCentro.puertos().get(0).ancho()).isEqualTo(512);
        assertThat(saDuJoErCentro.puertos().get(0).alto()).isEqualTo(384);
        assertThat(saDuJoErS.saDuJoErSetear("COM3", saDuJoErCentro, false, true, log::add).correcto()).isTrue();
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0))).isEqualTo(384);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0) + 2)).isEqualTo(256);

        SaDuJoErPlanSeteo saDuJoErIzquierdo = saDuJoErS.saDuJoErPlanificarSimulado(saDuJoErFiguraGrande(), saDuJoErInfo, 1);
        assertThat(saDuJoErIzquierdo.errores()).isEmpty();
        assertThat(saDuJoErIzquierdo.puertos().get(0).ancho()).isEqualTo(128);
        assertThat(saDuJoErIzquierdo.puertos().get(0).alto()).isEqualTo(640);
        assertThat(saDuJoErS.saDuJoErSetear("COM3", saDuJoErIzquierdo, false, true, log::add).correcto()).isTrue();
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(0))).isEqualTo(128);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAltoPuerto(0))).isEqualTo(640);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0))).isZero();
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0) + 2)).isEqualTo(512);
        assertThat(saDuJoErT.guardadosEmisora).isZero();
        assertThat(saDuJoErT.escrituras).noneMatch(saDuJoErE -> saDuJoErE.startsWith("R"));
    }

    @Test
    void saDuJoErSimulacionFueraDeCapacidadNoEscribeAunqueSeAutoriceUnaConfiguracionNoProbada() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(1, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificarSimulado(saDuJoErFiguraGrande(), saDuJoErS.saDuJoErBuscar("COM3", log::add), 3);
        assertThat(saDuJoErPlan.saDuJoErSePuedeSetear()).isFalse();
        assertThat(saDuJoErPlan.errores()).anyMatch(saDuJoErE -> saDuJoErE.contains("819200") && saDuJoErE.contains("650000"));
        assertThat(saDuJoErS.saDuJoErSetear("COM3", saDuJoErPlan, false, true, log::add).correcto()).isFalse();
        assertThat(saDuJoErT.escrituras).isEmpty();
    }

    @Test
    void saDuJoErPlanNormalTambienRechazaUnAreaDePuertoQueSuperaLaCapacidad() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(4, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErS.saDuJoErPlanificar(saDuJoErFiguraGrande(), saDuJoErS.saDuJoErBuscar("COM3", log::add));
        assertThat(saDuJoErPlan.saDuJoErSePuedeSetear()).isFalse();
        assertThat(saDuJoErPlan.errores()).anyMatch(saDuJoErE -> saDuJoErE.contains("819200") && saDuJoErE.contains("650000"));
        assertThat(saDuJoErT.escrituras).isEmpty();
    }

    @Test
    void saDuJoErSetearRevalidaLaCapacidadAunqueElPlanNoVengaDelPlanificador() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(1, 0);
        SaDuJoErResultadoSeteo saDuJoErR = saDuJoErServicio(saDuJoErT).saDuJoErSetear("COM3", saDuJoErPlanSobrecargado(), false, true, log::add);
        assertThat(saDuJoErR.correcto()).isFalse();
        assertThat(saDuJoErR.mensaje()).contains("650000");
        assertThat(saDuJoErT.escrituras).isEmpty();
    }

    @Test
    void saDuJoErGuardarNoPersisteUnAreaSobrecargadaAunqueLaRelecturaCoincida() {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(1, 0);
        saDuJoErT.saDuJoErPoner("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(0), 0, 5);
        saDuJoErT.saDuJoErPoner("E", SaDuJoErDirecciones.saDuJoErAltoPuerto(0), 128, 2);
        saDuJoErT.saDuJoErPoner("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0), 0, 0, 0, 2);
        SaDuJoErResultadoSeteo saDuJoErR = saDuJoErServicio(saDuJoErT).saDuJoErGuardar("COM3", saDuJoErPlanSobrecargado(), null, log::add);
        assertThat(saDuJoErR.correcto()).isFalse();
        assertThat(saDuJoErR.mensaje()).contains("650000");
        assertThat(saDuJoErT.guardadosEmisora).isZero();
        assertThat(saDuJoErT.guardadosReceptora).isZero();
        assertThat(saDuJoErT.escrituras).isEmpty();
    }

    @Test
    void saDuJoErRestaurarConGuardadoTambienRechazaUnRespaldoFueraDeCapacidad() {
        SaDuJoErTarjetaSimulada saDuJoErT = saDuJoErTarjetaConEstadoAnterior(1, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        var saDuJoErArchivo = SaDuJoErRespaldoTarjeta.saDuJoErGuardar(saDuJoErS.saDuJoErBuscar("COM3", log::add), carpeta.resolve("origen"));

        SaDuJoErResultadoSeteo saDuJoErR = saDuJoErS.saDuJoErRestaurar("COM3", saDuJoErArchivo, true, log::add);

        assertThat(saDuJoErR.correcto()).isFalse();
        assertThat(saDuJoErR.mensaje()).contains("650000");
        assertThat(saDuJoErT.guardadosEmisora).isZero();
        assertThat(saDuJoErT.guardadosReceptora).isZero();
        assertThat(saDuJoErT.escrituras).isEmpty();
    }
}
