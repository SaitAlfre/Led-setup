package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.Gabinete;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
import com.ejemplo.pantallasled.novastar.Direcciones;
import com.ejemplo.pantallasled.novastar.TarjetaSimulada;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo.PlanPuerto;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo.PlanReceptora;
import com.ejemplo.pantallasled.tarjeta.RespaldoTarjeta;
import com.ejemplo.pantallasled.tarjeta.ResultadoSeteo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TarjetaNovastarServiceTest {

    @TempDir
    Path carpeta;

    private final List<String> log = new ArrayList<>();

    private TarjetaNovastarService servicio(TarjetaSimulada t) {
        TarjetaNovastarService s = new TarjetaNovastarService(nombre -> t, carpeta);
        s.setTiempos(100, 300, 0);
        return s;
    }

    /** Estado parecido al que tenia la tarjeta real antes de la prueba (mapa grande, otra posicion). */
    private static TarjetaSimulada tarjetaConEstadoAnterior(int... receptoras) {
        TarjetaSimulada t = new TarjetaSimulada(receptoras);
        t.poner("E", Direcciones.anchoPuerto(0), 0x00, 0x05);   // 1280
        t.poner("E", Direcciones.altoPuerto(0), 0x80, 0x03);    // 896
        t.poner("E", Direcciones.posicionReceptora(0, 0), 128, 4, 128, 1);
        return t;
    }

    private static ResultadoPantalla resultado(List<Gabinete> recorrido) {
        return new ResultadoPantalla(1, 1, 128, 128, 640, 640, 128, 128, 16384, 0.64, 0.64, 0.4, recorrido.size(), 4,
                1, 2, 1, 0.1, 0, 0, 0, 1, 1, 1, 0, 0, 0, recorrido, List.of(), List.of());
    }

    private static ResultadoPantalla unoPorUno() {
        return resultado(List.of(new Gabinete(0, 0, 1, 1, 0, 0, 128, 128)));
    }

    @Test
    void buscarLeeEmisoraYReceptoras() {
        TarjetaSimulada t = tarjetaConEstadoAnterior(1, 0);
        InfoTarjeta info = servicio(t).buscar("COM3", log::add);
        assertThat(info.nombre()).isEqualTo("MCTRL300");
        assertThat(info.puertos()).isEqualTo(2);
        assertThat(info.receptorasPorPuerto()).containsExactly(1, 0);
        assertThat(info.detalle().get(0).receptoras().get(0)).satisfies(r -> {
            assertThat(r.modelo()).isEqualTo(16641);
            assertThat(r.ancho()).isEqualTo(128);
            assertThat(r.x()).isEqualTo(1152);
            assertThat(r.y()).isEqualTo(384);
        });
        assertThat(info.brillo()).isEqualTo(25.88);
        assertThat(info.senal()).isTrue();
        // buscar no escribe configuracion: solo la difusion de orden, que va a destino 255 y la simulada ignora
        assertThat(t.escrituras).isEmpty();
        assertThat(t.cerrada).isTrue();
    }

    @Test
    void planUnoPorUnoEsElProbado() {
        TarjetaSimulada t = tarjetaConEstadoAnterior(1, 0);
        TarjetaNovastarService s = servicio(t);
        PlanSeteo plan = s.planificar(unoPorUno(), s.buscar("COM3", log::add));
        assertThat(plan.errores()).isEmpty();
        assertThat(plan.probado()).isTrue();
        assertThat(plan.puertos()).hasSize(2);
        assertThat(plan.puertos().get(0)).satisfies(p -> {
            assertThat(p.ancho()).isEqualTo(128);
            assertThat(p.alto()).isEqualTo(128);
        });
        assertThat(plan.puertos().get(1).ancho()).isZero();
        assertThat(plan.describir()).contains("Puerto 2: sin uso");
    }

    @Test
    void nombreComercialSeRecuperaAunqueElBloqueDeNombreNoEsteDisponible() {
        TarjetaSimulada t = new TarjetaSimulada(1, 0);
        t.poner("E", Direcciones.NOMBRE_EMISORA, 0); // el hardware real no devolvió el marcador A8
        assertThat(servicio(t).buscar("COM3", log::add).nombre()).isEqualTo("MCTRL300");
        assertThat(t.escrituras).isEmpty();
    }

    @Test
    void unaSolaReceptoraConOtroTamanoNoSePresentaComoProbada() {
        TarjetaSimulada t = new TarjetaSimulada(1, 0);
        TarjetaNovastarService s = servicio(t);
        PlanSeteo plan = s.planificar(resultado(List.of(new Gabinete(0, 0, 1, 1, 0, 0, 256, 128))),
                s.buscar("COM3", log::add));
        assertThat(plan.probado()).isFalse();
        assertThat(s.setear("COM3", plan, false, false, log::add).correcto()).isFalse();
        assertThat(t.escrituras).isEmpty();
    }

    @Test
    void unaReceptoraDesplazadaNoEsElCasoUnoPorUnoDeOrigenCero() {
        TarjetaSimulada t = new TarjetaSimulada(1, 0);
        TarjetaNovastarService s = servicio(t);
        PlanSeteo plan = s.planificar(resultado(List.of(new Gabinete(0, 0, 1, 1, 128, 0, 128, 128))),
                s.buscar("COM3", log::add));
        assertThat(plan.probado()).isFalse();
        assertThat(plan.puertos().get(0).x()).isEqualTo(128);
    }

    @Test
    void otraEmisoraNoSePresentaComoElMctrl300Probado() {
        InfoTarjeta base = servicio(new TarjetaSimulada(1, 0)).buscar("COM3", log::add);
        InfoTarjeta otra = new InfoTarjeta("COM3", 4353, "MCTRL600", 2, 256, true, 25.88, base.detalle());
        assertThat(servicio(new TarjetaSimulada(1, 0)).planificar(unoPorUno(), otra).probado()).isFalse();
    }

    @Test
    void setearUnoPorUnoEscribeEnElOrdenProbadoYVerifica() throws Exception {
        TarjetaSimulada t = tarjetaConEstadoAnterior(1, 0);
        TarjetaNovastarService s = servicio(t);
        PlanSeteo plan = s.planificar(unoPorUno(), s.buscar("COM3", log::add));

        ResultadoSeteo r = s.setear("COM3", plan, false, false, log::add);

        assertThat(r.correcto()).as(String.join("\n", log)).isTrue();
        assertThat(r.guardadoEmisora()).isNull();
        assertThat(t.guardadosEmisora).isZero();
        assertThat(t.leer16("E", Direcciones.anchoPuerto(0))).isEqualTo(128);
        assertThat(t.leer16("E", Direcciones.altoPuerto(0))).isEqualTo(128);
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0))).isZero();
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0) + 2)).isZero();
        // la carga ya era 128x128: no se reescribe. Areas de los 2 puertos y luego la tabla X/Y.
        assertThat(t.escrituras).noneMatch(e -> e.startsWith("R"));
        assertThat(t.escrituras.get(t.escrituras.size() - 1)).isEqualTo("E 0x03000000");
        assertThat(t.escrituras).hasSize(9);
        // respaldo con el estado anterior
        InfoTarjeta respaldo = RespaldoTarjeta.leer(r.respaldo());
        assertThat(respaldo.detalle().get(0).ancho()).isEqualTo(1280);
        assertThat(respaldo.detalle().get(0).receptoras().get(0).x()).isEqualTo(1152);
    }

    @Test
    void guardadoSinAcuseQuedaComoInciertoYNoSeReintenta() {
        TarjetaSimulada t = tarjetaConEstadoAnterior(1, 0);
        t.guardadoSinAcuse = true;
        TarjetaNovastarService s = servicio(t);
        PlanSeteo plan = s.planificar(unoPorUno(), s.buscar("COM3", log::add));

        ResultadoSeteo r = s.setear("COM3", plan, true, false, log::add);

        assertThat(r.correcto()).isTrue();
        assertThat(r.guardadoEmisora()).isFalse();
        assertThat(r.mensaje()).contains("INCIERTO");
        assertThat(t.guardadosEmisora).isEqualTo(1);
        assertThat(t.guardadosReceptora).isEqualTo(1);
        assertThat(log).anyMatch(l -> l.contains("No se repite"));
    }

    @Test
    void guardadoConAcuse() {
        TarjetaSimulada t = tarjetaConEstadoAnterior(1, 0);
        TarjetaNovastarService s = servicio(t);
        ResultadoSeteo r = s.setear("COM3", s.planificar(unoPorUno(), s.buscar("COM3", log::add)), true, false, log::add);
        assertThat(r.guardadoEmisora()).isTrue();
        assertThat(r.mensaje()).isEqualTo("Seteo aplicado, comprobado y guardado.");
    }

    @Test
    void siLaRelecturaNoCoincideVuelveAlEstadoAnterior() {
        TarjetaSimulada t = tarjetaConEstadoAnterior(1, 0);
        t.ignorarEscrituras.add(Direcciones.posicionReceptora(0, 0));   // la tabla X/Y "no se queda"
        TarjetaNovastarService s = servicio(t);
        ResultadoSeteo r = s.setear("COM3", s.planificar(unoPorUno(), s.buscar("COM3", log::add)), true, false, log::add);

        assertThat(r.correcto()).isFalse();
        assertThat(r.revertido()).isTrue();
        assertThat(t.guardadosEmisora).isZero();
        assertThat(t.leer16("E", Direcciones.anchoPuerto(0))).isEqualTo(1280);
        assertThat(t.leer16("E", Direcciones.altoPuerto(0))).isEqualTo(896);
    }

    @Test
    void variasReceptorasNoProbadasNecesitanPermisoExplicito() {
        TarjetaSimulada t = new TarjetaSimulada(2, 0);
        TarjetaNovastarService s = servicio(t);
        // dos gabinetes en columna, el cable sube: 1 abajo, 2 arriba
        ResultadoPantalla dos = resultado(List.of(
                new Gabinete(0, 1, 1, 1, 0, 128, 128, 128),
                new Gabinete(0, 0, 1, 2, 0, 0, 128, 128)));
        PlanSeteo plan = s.planificar(dos, s.buscar("COM3", log::add));
        assertThat(plan.probado()).isFalse();
        assertThat(plan.avisos()).anyMatch(a -> a.contains("NO probada"));
        assertThat(plan.puertos().get(0).receptoras()).extracting(pr -> pr.x() + "," + pr.y())
                .containsExactly("0,128", "0,0");

        ResultadoSeteo sinPermiso = s.setear("COM3", plan, false, false, log::add);
        assertThat(sinPermiso.correcto()).isFalse();
        assertThat(t.escrituras).isEmpty();

        ResultadoSeteo conPermiso = s.setear("COM3", plan, false, true, log::add);
        assertThat(conPermiso.correcto()).isTrue();
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0) + 2)).isEqualTo(128);
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 1) + 2)).isZero();
    }

    @Test
    void siNoCoincideLaCantidadDeReceptorasNoSePuedeSetear() {
        TarjetaSimulada t = new TarjetaSimulada(0, 0);
        TarjetaNovastarService s = servicio(t);
        PlanSeteo plan = s.planificar(unoPorUno(), s.buscar("COM3", log::add));
        assertThat(plan.sePuedeSetear()).isFalse();
        assertThat(plan.errores()).anyMatch(e -> e.contains("respondieron 0"));
        assertThat(s.setear("COM3", plan, true, true, log::add).correcto()).isFalse();
        assertThat(t.escrituras).isEmpty();
    }

    @Test
    void restaurarRespaldoDejaLaTarjetaComoEstaba() throws Exception {
        TarjetaSimulada t = tarjetaConEstadoAnterior(1, 0);
        TarjetaNovastarService s = servicio(t);
        ResultadoSeteo r = s.setear("COM3", s.planificar(unoPorUno(), s.buscar("COM3", log::add)), false, false, log::add);
        assertThat(t.leer16("E", Direcciones.anchoPuerto(0))).isEqualTo(128);

        ResultadoSeteo vuelta = s.restaurar("COM3", r.respaldo(), false, log::add);
        assertThat(vuelta.correcto()).as(String.join("\n", log)).isTrue();
        assertThat(vuelta.mensaje()).startsWith("Respaldo restaurado y comprobado.");
        assertThat(t.leer16("E", Direcciones.anchoPuerto(0))).isEqualTo(1280);
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0))).isEqualTo(1152);
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0) + 2)).isEqualTo(384);
        assertThat(Files.list(carpeta).count()).isEqualTo(2);   // restaurar tambien respalda antes
    }

    /** Figura: lingote izquierdo 1x2 (sube), cuadrado central 1x1 abajo, lingote derecho 1x2 (baja). */
    private static ResultadoPantalla figura() {
        return resultado(List.of(
                new Gabinete(0, 1, 1, 1, 0, 128, 128, 128, "Lingote izq"),
                new Gabinete(0, 0, 1, 2, 0, 0, 128, 128, "Lingote izq"),
                new Gabinete(1, 1, 1, 3, 128, 128, 128, 128, "Centro"),
                new Gabinete(2, 0, 1, 4, 256, 0, 128, 128, "Lingote der"),
                new Gabinete(2, 1, 1, 5, 256, 128, 128, 128, "Lingote der")));
    }

    @Test
    void sinSimulacionUnaFiguraConUnSoloGabineteNoSePuedeSetear() {
        TarjetaNovastarService s = servicio(new TarjetaSimulada(1, 0));
        PlanSeteo plan = s.planificar(figura(), s.buscar("COM3", log::add));
        assertThat(plan.sePuedeSetear()).isFalse();
    }

    @Test
    void simulacionSeteaSoloElGabineteRealEnSuLugarDeLaFigura() {
        TarjetaSimulada t = tarjetaConEstadoAnterior(1, 0);
        TarjetaNovastarService s = servicio(t);
        InfoTarjeta info = s.buscar("COM3", log::add);
        PlanSeteo plan = s.planificarSimulado(figura(), info, 2);   // el real hace de "Centro"
        assertThat(plan.errores()).isEmpty();
        assertThat(plan.probado()).isFalse();
        assertThat(plan.totalReceptoras()).isEqualTo(1);
        assertThat(plan.avisos()).anyMatch(a -> a.startsWith("SIMULACIÓN"));

        assertThat(s.setear("COM3", plan, false, false, log::add).correcto()).isFalse();   // falta el permiso
        ResultadoSeteo r = s.setear("COM3", plan, false, true, log::add);
        assertThat(r.correcto()).as(String.join("\n", log)).isTrue();
        // Solo se transmite hasta el borde del gabinete real; su posicion en la figura no cambia.
        assertThat(t.leer16("E", Direcciones.anchoPuerto(0))).isEqualTo(256);
        assertThat(t.leer16("E", Direcciones.altoPuerto(0))).isEqualTo(256);
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0))).isEqualTo(128);
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0) + 2)).isEqualTo(128);
        assertThat(t.leer16("E", Direcciones.anchoPuerto(1))).isZero();
    }

    @Test
    void simulacionExigeUnaSolaReceptora() {
        TarjetaNovastarService s = servicio(new TarjetaSimulada(2, 0));
        PlanSeteo plan = s.planificarSimulado(figura(), s.buscar("COM3", log::add), 0);
        assertThat(plan.sePuedeSetear()).isFalse();
    }

    /** Extremos y posiciones de la figura de 1280x640 usada en la prueba fisica del 15/11. */
    private static ResultadoPantalla figuraGrande() {
        return resultado(List.of(
                new Gabinete(3, 2, 1, 13, 384, 256, 128, 128, "Main"),
                new Gabinete(0, 4, 1, 34, 0, 512, 128, 128, "LO"),
                new Gabinete(0, 0, 1, 30, 0, 0, 128, 128, "LO"),
                new Gabinete(9, 4, 1, 1, 1152, 512, 128, 128, "RI")));
    }

    private static PlanSeteo planSobrecargado() {
        return new PlanSeteo(List.of(
                new PlanPuerto(0, 1280, 640, 0, 0,
                        List.of(new PlanReceptora(0, 0, 512, 128, 128, "Gabinete real"))),
                new PlanPuerto(1, 0, 0, 0, 0, List.of())), List.of(), List.of(), false);
    }

    @Test
    void simulacionConservaLasPosicionesRealesSinTransmitirGabinetesInexistentes() {
        TarjetaSimulada t = new TarjetaSimulada(1, 0);
        TarjetaNovastarService s = servicio(t);
        InfoTarjeta info = s.buscar("COM3", log::add);
        PlanSeteo centro = s.planificarSimulado(figuraGrande(), info, 0);
        assertThat(centro.errores()).isEmpty();
        assertThat(centro.puertos().get(0).ancho()).isEqualTo(512);
        assertThat(centro.puertos().get(0).alto()).isEqualTo(384);
        assertThat(s.setear("COM3", centro, false, true, log::add).correcto()).isTrue();
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0))).isEqualTo(384);
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0) + 2)).isEqualTo(256);

        PlanSeteo izquierdo = s.planificarSimulado(figuraGrande(), info, 1);
        assertThat(izquierdo.errores()).isEmpty();
        assertThat(izquierdo.puertos().get(0).ancho()).isEqualTo(128);
        assertThat(izquierdo.puertos().get(0).alto()).isEqualTo(640);
        assertThat(s.setear("COM3", izquierdo, false, true, log::add).correcto()).isTrue();
        assertThat(t.leer16("E", Direcciones.anchoPuerto(0))).isEqualTo(128);
        assertThat(t.leer16("E", Direcciones.altoPuerto(0))).isEqualTo(640);
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0))).isZero();
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0) + 2)).isEqualTo(512);
        assertThat(t.guardadosEmisora).isZero();
        assertThat(t.escrituras).noneMatch(e -> e.startsWith("R"));
    }

    @Test
    void simulacionFueraDeCapacidadNoEscribeAunqueSeAutoriceUnaConfiguracionNoProbada() {
        TarjetaSimulada t = new TarjetaSimulada(1, 0);
        TarjetaNovastarService s = servicio(t);
        PlanSeteo plan = s.planificarSimulado(figuraGrande(), s.buscar("COM3", log::add), 3);
        assertThat(plan.sePuedeSetear()).isFalse();
        assertThat(plan.errores()).anyMatch(e -> e.contains("819200") && e.contains("650000"));
        assertThat(s.setear("COM3", plan, false, true, log::add).correcto()).isFalse();
        assertThat(t.escrituras).isEmpty();
    }

    @Test
    void planNormalTambienRechazaUnAreaDePuertoQueSuperaLaCapacidad() {
        TarjetaSimulada t = new TarjetaSimulada(4, 0);
        TarjetaNovastarService s = servicio(t);
        PlanSeteo plan = s.planificar(figuraGrande(), s.buscar("COM3", log::add));
        assertThat(plan.sePuedeSetear()).isFalse();
        assertThat(plan.errores()).anyMatch(e -> e.contains("819200") && e.contains("650000"));
        assertThat(t.escrituras).isEmpty();
    }

    @Test
    void setearRevalidaLaCapacidadAunqueElPlanNoVengaDelPlanificador() {
        TarjetaSimulada t = new TarjetaSimulada(1, 0);
        ResultadoSeteo r = servicio(t).setear("COM3", planSobrecargado(), false, true, log::add);
        assertThat(r.correcto()).isFalse();
        assertThat(r.mensaje()).contains("650000");
        assertThat(t.escrituras).isEmpty();
    }

    @Test
    void guardarNoPersisteUnAreaSobrecargadaAunqueLaRelecturaCoincida() {
        TarjetaSimulada t = new TarjetaSimulada(1, 0);
        t.poner("E", Direcciones.anchoPuerto(0), 0, 5);
        t.poner("E", Direcciones.altoPuerto(0), 128, 2);
        t.poner("E", Direcciones.posicionReceptora(0, 0), 0, 0, 0, 2);
        ResultadoSeteo r = servicio(t).guardar("COM3", planSobrecargado(), null, log::add);
        assertThat(r.correcto()).isFalse();
        assertThat(r.mensaje()).contains("650000");
        assertThat(t.guardadosEmisora).isZero();
        assertThat(t.guardadosReceptora).isZero();
        assertThat(t.escrituras).isEmpty();
    }

    @Test
    void restaurarConGuardadoTambienRechazaUnRespaldoFueraDeCapacidad() {
        TarjetaSimulada t = tarjetaConEstadoAnterior(1, 0);
        TarjetaNovastarService s = servicio(t);
        var archivo = RespaldoTarjeta.guardar(s.buscar("COM3", log::add), carpeta.resolve("origen"));

        ResultadoSeteo r = s.restaurar("COM3", archivo, true, log::add);

        assertThat(r.correcto()).isFalse();
        assertThat(r.mensaje()).contains("650000");
        assertThat(t.guardadosEmisora).isZero();
        assertThat(t.guardadosReceptora).isZero();
        assertThat(t.escrituras).isEmpty();
    }
}
