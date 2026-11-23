package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.AnalizadorFotos.Resultado;
import com.ejemplo.pantallasled.camara.PlanNumeracion.Numeracion;
import com.ejemplo.pantallasled.model.PantallaGuardada;
import com.ejemplo.pantallasled.novastar.Direcciones;
import com.ejemplo.pantallasled.novastar.TarjetaSimulada;
import com.ejemplo.pantallasled.service.TarjetaNovastarService;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;
import com.ejemplo.pantallasled.tarjeta.ResultadoSeteo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opencv.core.Mat;
import org.opencv.core.Size;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Flujo completo de "Detectar con cámara" contra la MCTRL300 simulada (sin hardware): buscar → numerar (RAM)
 * → foto → mapa → setear (RAM) → guardar, y luego reconocer la pantalla guardada sin camara.
 */
class FlujoCamaraConTarjetaSimuladaTest {

    @TempDir
    Path carpeta;

    @BeforeAll
    static void cargar() {
        OpenCvLocal.cargar();
    }

    private TarjetaNovastarService servicio(TarjetaSimulada t) throws Exception {
        TarjetaNovastarService s = new TarjetaNovastarService(nombre -> t, carpeta);
        Method m = TarjetaNovastarService.class.getDeclaredMethod("setTiempos", int.class, int.class, int.class);
        m.setAccessible(true);
        m.invoke(s, 100, 300, 0);
        return s;
    }

    @Test
    void numerarFotografiarSetearYGuardar() throws Exception {
        TarjetaSimulada t = new TarjetaSimulada(16, 8);
        TarjetaNovastarService s = servicio(t);
        List<String> log = new ArrayList<>();
        InfoTarjeta info = s.buscar("COM3", log::add);
        assertThat(info.receptorasPorPuerto()).containsExactly(16, 8);

        // 1. numerar: plan temporal en RAM, sin guardar
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        ResultadoSeteo num = s.setear("COM3", n.plan(), false, true, log::add);
        assertThat(num.correcto()).as(num.mensaje()).isTrue();
        assertThat(t.guardadosEmisora).isZero();
        Path respaldoOriginal = num.respaldo();
        assertThat(respaldoOriginal).exists();

        // 2. la "foto" de la pantalla real (zigzag 8×3) mientras muestra la numeracion
        Map<Integer, int[]> fisico = DeteccionCamaraTest.zigzag8x3();
        Mat video = DibujoPatron.numeracion(1920, 1080, n.casillas(), 170);
        Mat foto = FotoSimulada.ensuciar(FotoSimulada.proyectar(FotoSimulada.pantallaFisica(video, n.porMarca(), fisico,
                List.of()), new Size(1600, 900), FotoSimulada.rect(200, 180, 1400, 630), null), 1.2, 4, 9);
        Resultado r = AnalizadorFotos.analizar(List.of(DetectorMarcas.detectar(foto)), n.porMarca());
        assertThat(r.completo()).isTrue();

        // 3. setear el mapa en RAM
        Map<String, int[]> pos = r.posiciones(n.porMarca());
        PlanSeteo plan = MapaDesdeCeldas.plan(info, pos, "Cámara");
        ResultadoSeteo set = s.setear("COM3", plan, false, true, log::add);
        assertThat(set.correcto()).as(set.mensaje()).isTrue();
        assertThat(t.leer16("E", Direcciones.anchoPuerto(0))).isEqualTo(1024);
        assertThat(t.leer16("E", Direcciones.altoPuerto(0))).isEqualTo(256);
        assertThat(t.leer16("E", Direcciones.anchoPuerto(1))).isEqualTo(1024);
        assertThat(t.leer16("E", Direcciones.altoPuerto(1))).isEqualTo(128);
        assertThat(t.leer16("E", Direcciones.yPuerto(1))).isEqualTo(256);
        // P:01 #001 abajo a la derecha (896,128); #009 arriba a la izquierda (0,0); P:02 #001 (896,0) de su puerto
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0))).isEqualTo(896);
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 0) + 2)).isEqualTo(128);
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 8))).isZero();
        assertThat(t.leer16("E", Direcciones.posicionReceptora(0, 8) + 2)).isZero();
        assertThat(t.leer16("E", Direcciones.posicionReceptora(1, 0))).isEqualTo(896);
        assertThat(t.guardadosEmisora).isZero();

        // 4. guardar: una sola orden a la emisora
        ResultadoSeteo g = s.guardar("COM3", plan, set.respaldo(), log::add);
        assertThat(g.correcto()).as(g.mensaje()).isTrue();
        assertThat(t.guardadosEmisora).isEqualTo(1);

        // 5. la proxima vez: se reconoce por la huella, sin camara
        PantallaGuardada p = PantallaGuardada.builder().nombre("Escenario").huella(PantallasGuardadasService.huella(info))
                .mapa(PantallasGuardadasService.mapaATexto(pos)).build();
        PlanSeteo otraVez = PantallasGuardadasService.plan(p, s.buscar("COM3", log::add));
        assertThat(otraVez.errores()).isEmpty();
        assertThat(otraVez.puertos()).isEqualTo(plan.puertos().stream()
                .map(pp -> new PlanSeteo.PlanPuerto(pp.puerto(), pp.ancho(), pp.alto(), pp.x(), pp.y(),
                        pp.receptoras().stream().map(rr -> new PlanSeteo.PlanReceptora(rr.indice(), rr.x(), rr.y(),
                                rr.ancho(), rr.alto(), rr.etiqueta().replace("Cámara", "Escenario"))).toList()))
                .toList());
    }

    @Test
    void cancelarVuelveAlRespaldoOriginal() throws Exception {
        TarjetaSimulada t = new TarjetaSimulada(1, 0);
        TarjetaNovastarService s = servicio(t);
        InfoTarjeta info = s.buscar("COM3", m -> { });
        int anchoAntes = t.leer16("E", Direcciones.anchoPuerto(0));
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        ResultadoSeteo num = s.setear("COM3", n.plan(), false, false, m -> { });
        assertThat(num.correcto()).as(num.mensaje()).isTrue();     // 1 gabinete = caso probado
        ResultadoSeteo vuelta = s.restaurar("COM3", num.respaldo(), false, m -> { });
        assertThat(vuelta.correcto()).isTrue();
        assertThat(t.leer16("E", Direcciones.anchoPuerto(0))).isEqualTo(anchoAntes);
        assertThat(t.guardadosEmisora).isZero();
    }

    @Test
    void huellaIgualSeDesempataConFotoParcial() {
        InfoTarjeta info = FotoSimulada.info(8, 0);
        Numeracion n = PlanNumeracion.crear(info, 1920, 1080);
        Map<String, int[]> a4x2 = new LinkedHashMap<>();
        Map<String, int[]> a8x1 = new LinkedHashMap<>();
        Map<Integer, int[]> fisico = new LinkedHashMap<>();
        for (int i = 0; i < 8; i++) {
            a4x2.put(MapaDesdeCeldas.clave(0, i), new int[]{(i % 4) * 128, (i / 4) * 128});
            a8x1.put(MapaDesdeCeldas.clave(0, i), new int[]{i * 128, 0});
            fisico.put(i, new int[]{i % 4, i / 4});
        }
        String h = PantallasGuardadasService.huella(info);
        PantallaGuardada p1 = PantallaGuardada.builder().nombre("4x2").huella(h).mapa(PantallasGuardadasService.mapaATexto(a4x2)).build();
        PantallaGuardada p2 = PantallaGuardada.builder().nombre("8x1").huella(h).mapa(PantallasGuardadasService.mapaATexto(a8x1)).build();
        // foto borrosa donde solo se leen algunas marcas: igual alcanza para saber que es la 4×2
        Mat video = DibujoPatron.numeracion(1920, 1080, n.casillas(), 170);
        Mat foto = FotoSimulada.proyectar(FotoSimulada.pantallaFisica(video, n.porMarca(), fisico, List.of()),
                new Size(1000, 700), FotoSimulada.rect(100, 100, 900, 500), null);
        List<DetectorMarcas.Marca> todas = DetectorMarcas.detectar(foto);
        List<DetectorMarcas.Marca> pocas = todas.stream().filter(m -> m.id() == 0 || m.id() == 5 || m.id() == 2).toList();
        assertThat(pocas).hasSize(3);
        List<PantallaGuardada> encajan = PantallasGuardadasService.elegirConFoto(List.of(p1, p2), pocas, n.porMarca());
        assertThat(encajan).extracting(PantallaGuardada::getNombre).containsExactly("4x2");
    }
}
