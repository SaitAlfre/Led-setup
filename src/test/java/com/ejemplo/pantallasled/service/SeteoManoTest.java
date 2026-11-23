package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.mano.MapaMano;
import com.ejemplo.pantallasled.mano.SeteoMano;

import com.ejemplo.pantallasled.mano.MapaMano.Celda;
import com.ejemplo.pantallasled.mano.MapaMano.Modo;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
import com.ejemplo.pantallasled.novastar.TarjetaSimulada;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;
import com.ejemplo.pantallasled.tarjeta.ResultadoSeteo;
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
class SeteoManoTest {

    @TempDir
    Path carpeta;

    private final List<String> log = new ArrayList<>();

    private TarjetaNovastarService servicio(TarjetaSimulada t) {
        TarjetaNovastarService s = new TarjetaNovastarService(nombre -> t, carpeta.resolve("respaldos"));
        s.setTiempos(100, 300, 0);
        return s;
    }

    @Test
    void elMapa2x2SeVuelveElRecorridoDeSiempre() {
        ResultadoPantalla r = SeteoMano.aResultado(new MapaMano());
        assertThat(r.recorrido()).hasSize(4);
        assertThat(r.recorrido().get(0)).satisfies(g -> {
            assertThat(g.columna()).isZero();
            assertThat(g.fila()).isEqualTo(1);
            assertThat(g.puerto()).isEqualTo(1);
            assertThat(g.orden()).isEqualTo(1);
            assertThat(g.x()).isZero();
            assertThat(g.y()).isEqualTo(128);
        });
        assertThat(r.tieneErrores()).isFalse();
    }

    @Test
    void planDe2x2EnPuerto1ConCuatroReceptoras() {
        TarjetaSimulada t = new TarjetaSimulada(4, 0);
        TarjetaNovastarService s = servicio(t);
        InfoTarjeta info = s.buscar("COM3", log::add);
        PlanSeteo plan = s.planificar(SeteoMano.aResultado(new MapaMano()), info);
        assertThat(plan.errores()).isEmpty();
        assertThat(plan.probado()).isFalse();          // solo el 1×1 está marcado como probado
        PlanSeteo.PlanPuerto p1 = plan.puertos().get(0);
        assertThat(p1.ancho()).isEqualTo(256);
        assertThat(p1.alto()).isEqualTo(256);
        assertThat(p1.receptoras()).extracting(PlanSeteo.PlanReceptora::x).containsExactly(0, 0, 128, 128);
        assertThat(p1.receptoras()).extracting(PlanSeteo.PlanReceptora::y).containsExactly(128, 0, 0, 128);
        assertThat(plan.puertos().get(1).receptoras()).isEmpty();
    }

    @Test
    void siLaTarjetaTieneOtraCantidadElPlanNoSePuedeSetear() {
        TarjetaSimulada t = new TarjetaSimulada(3, 0);
        TarjetaNovastarService s = servicio(t);
        PlanSeteo plan = s.planificar(SeteoMano.aResultado(new MapaMano()), s.buscar("COM3", log::add));
        assertThat(plan.sePuedeSetear()).isFalse();
    }

    @Test
    void dosPuertosConElMouse() {
        MapaMano m = new MapaMano();
        m.modo(Modo.MOUSE);
        m.numerar(new Celda(0, 1));
        m.numerar(new Celda(0, 0));
        m.elegirPuerto(2);
        m.numerar(new Celda(1, 0));
        m.numerar(new Celda(1, 1));
        TarjetaSimulada t = new TarjetaSimulada(2, 2);
        TarjetaNovastarService s = servicio(t);
        PlanSeteo plan = s.planificar(SeteoMano.aResultado(m), s.buscar("COM3", log::add));
        assertThat(plan.errores()).isEmpty();
        PlanSeteo.PlanPuerto p2 = plan.puertos().get(1);
        assertThat(p2.x()).isEqualTo(128);
        assertThat(p2.y()).isZero();
        assertThat(p2.ancho()).isEqualTo(128);
        assertThat(p2.alto()).isEqualTo(256);
        assertThat(p2.receptoras()).extracting(PlanSeteo.PlanReceptora::y).containsExactly(0, 128);
    }

    @Test
    void setearEnRamLeerYComprobarDaTodoBien() {
        TarjetaSimulada t = new TarjetaSimulada(4, 0);
        TarjetaNovastarService s = servicio(t);
        PlanSeteo plan = s.planificar(SeteoMano.aResultado(new MapaMano()), s.buscar("COM3", log::add));
        ResultadoSeteo res = s.setear("COM3", plan, false, true, log::add);
        assertThat(res.correcto()).as(res.mensaje()).isTrue();
        assertThat(t.guardadosEmisora).isZero();       // solo RAM
        List<SeteoMano.Comprobacion> c = SeteoMano.comparar(plan, s.buscar("COM3", log::add));
        assertThat(c).allMatch(SeteoMano.Comprobacion::ok);
        assertThat(c).extracting(SeteoMano.Comprobacion::texto)
                .contains("Responden 4 de 4 receptoras", "Puerto 1: 65.536 px (máximo 650.000)");
    }

    @Test
    void compararMuestraLasDiferencias() {
        TarjetaSimulada t = new TarjetaSimulada(4, 0);
        TarjetaNovastarService s = servicio(t);
        InfoTarjeta sinSetear = s.buscar("COM3", log::add);
        PlanSeteo plan = s.planificar(SeteoMano.aResultado(new MapaMano()), sinSetear);
        List<SeteoMano.Comprobacion> c = SeteoMano.comparar(plan, sinSetear);
        assertThat(c.get(0).ok()).isTrue();
        assertThat(c).anyMatch(x -> !x.ok() && x.texto().startsWith("puerto 1: área"));
        assertThat(c).anyMatch(x -> !x.ok() && x.texto().contains("#001 se leyó"));
    }

    @Test
    void archivoIdaYVuelta() throws IOException {
        MapaMano m = new MapaMano();
        m.tamano(3, 2, 160, 90);
        m.vacioEnAutomatico(new Celda(1, 0), true);
        m.autocompletar();
        m.elegirPuerto(2);
        Path f = carpeta.resolve("mapa.ledmapa");
        SeteoMano.guardarArchivo(f, m);

        MapaMano n = new MapaMano();
        SeteoMano.abrirArchivo(f, n);
        assertThat(n.columnas()).isEqualTo(3);
        assertThat(n.filas()).isEqualTo(2);
        assertThat(n.pxAncho()).isEqualTo(160);
        assertThat(n.pxAlto()).isEqualTo(90);
        assertThat(n.esVacia(new Celda(1, 0))).isTrue();
        assertThat(n.cadenaPuerto1()).isEqualTo(m.cadenaPuerto1());
        assertThat(n.cadenaPuerto2()).isEqualTo(m.cadenaPuerto2());
        assertThat(n.revisar().listo()).isTrue();
    }

    @Test
    void archivoAjenoOMalArmadoSeRechaza() throws IOException {
        Path f = carpeta.resolve("otro.txt");
        Files.writeString(f, "hola=1\n");
        assertThatThrownBy(() -> SeteoMano.abrirArchivo(f, new MapaMano())).hasMessageContaining("no es un mapa");
        Files.writeString(f, "app=LED Setup\ncolumnas=2\nfilas=2\npixelesAncho=128\npixelesAlto=128\n"
                + "puerto1=0,0 0,0\n");
        assertThatThrownBy(() -> SeteoMano.abrirArchivo(f, new MapaMano())).hasMessageContaining("repite");
        Files.writeString(f, "app=LED Setup\ncolumnas=2\nfilas=2\npixelesAncho=128\npixelesAlto=128\n"
                + "puerto1=5,0\n");
        assertThatThrownBy(() -> SeteoMano.abrirArchivo(f, new MapaMano())).hasMessageContaining("fuera");
    }
}
