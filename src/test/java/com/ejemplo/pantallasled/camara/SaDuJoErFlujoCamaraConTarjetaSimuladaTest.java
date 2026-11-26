package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.SaDuJoErAnalizadorFotos.SaDuJoErResultado;
import com.ejemplo.pantallasled.camara.SaDuJoErPlanNumeracion.SaDuJoErNumeracion;
import com.ejemplo.pantallasled.model.SaDuJoErPantallaGuardada;
import com.ejemplo.pantallasled.novastar.SaDuJoErDirecciones;
import com.ejemplo.pantallasled.novastar.SaDuJoErTarjetaSimulada;
import com.ejemplo.pantallasled.service.SaDuJoErTarjetaNovastarService;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErResultadoSeteo;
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
class SaDuJoErFlujoCamaraConTarjetaSimuladaTest {

    @TempDir
    Path carpeta;

    @BeforeAll
    static void saDuJoErCargar() {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
    }

    private SaDuJoErTarjetaNovastarService saDuJoErServicio(SaDuJoErTarjetaSimulada saDuJoErT) throws Exception {
        SaDuJoErTarjetaNovastarService saDuJoErS = new SaDuJoErTarjetaNovastarService(saDuJoErNombre -> saDuJoErT, carpeta);
        Method saDuJoErM = SaDuJoErTarjetaNovastarService.class.getDeclaredMethod("saDuJoErSetTiempos", int.class, int.class, int.class);
        saDuJoErM.setAccessible(true);
        saDuJoErM.invoke(saDuJoErS, 100, 300, 0);
        return saDuJoErS;
    }

    @Test
    void saDuJoErNumerarFotografiarSetearYGuardar() throws Exception {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(16, 8);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        List<String> saDuJoErLog = new ArrayList<>();
        SaDuJoErInfoTarjeta saDuJoErInfo = saDuJoErS.saDuJoErBuscar("COM3", saDuJoErLog::add);
        assertThat(saDuJoErInfo.saDuJoErReceptorasPorPuerto()).containsExactly(16, 8);

        // 1. numerar: plan temporal en RAM, sin guardar
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        SaDuJoErResultadoSeteo saDuJoErNum = saDuJoErS.saDuJoErSetear("COM3", saDuJoErN.plan(), false, true, saDuJoErLog::add);
        assertThat(saDuJoErNum.correcto()).as(saDuJoErNum.mensaje()).isTrue();
        assertThat(saDuJoErT.guardadosEmisora).isZero();
        Path saDuJoErRespaldoOriginal = saDuJoErNum.respaldo();
        assertThat(saDuJoErRespaldoOriginal).exists();

        // 2. la "foto" de la pantalla real (zigzag 8×3) mientras muestra la numeracion
        Map<Integer, int[]> saDuJoErFisico = SaDuJoErDeteccionCamaraTest.saDuJoErZigzag8x3();
        Mat saDuJoErVideo = SaDuJoErDibujoPatron.saDuJoErNumeracion(1920, 1080, saDuJoErN.casillas(), 170);
        Mat saDuJoErFoto = SaDuJoErFotoSimulada.saDuJoErEnsuciar(SaDuJoErFotoSimulada.saDuJoErProyectar(SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErFisico,
                List.of()), new Size(1600, 900), SaDuJoErFotoSimulada.saDuJoErRect(200, 180, 1400, 630), null), 1.2, 4, 9);
        SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErFoto)), saDuJoErN.saDuJoErPorMarca());
        assertThat(saDuJoErR.saDuJoErCompleto()).isTrue();

        // 3. setear el mapa en RAM
        Map<String, int[]> saDuJoErPos = saDuJoErR.saDuJoErPosiciones(saDuJoErN.saDuJoErPorMarca());
        SaDuJoErPlanSeteo saDuJoErPlan = SaDuJoErMapaDesdeCeldas.saDuJoErPlan(saDuJoErInfo, saDuJoErPos, "Cámara");
        SaDuJoErResultadoSeteo saDuJoErSet = saDuJoErS.saDuJoErSetear("COM3", saDuJoErPlan, false, true, saDuJoErLog::add);
        assertThat(saDuJoErSet.correcto()).as(saDuJoErSet.mensaje()).isTrue();
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(0))).isEqualTo(1024);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAltoPuerto(0))).isEqualTo(256);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(1))).isEqualTo(1024);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAltoPuerto(1))).isEqualTo(128);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErYPuerto(1))).isEqualTo(256);
        // P:01 #001 abajo a la derecha (896,128); #009 arriba a la izquierda (0,0); P:02 #001 (896,0) de su puerto
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0))).isEqualTo(896);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 0) + 2)).isEqualTo(128);
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 8))).isZero();
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(0, 8) + 2)).isZero();
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErPosicionReceptora(1, 0))).isEqualTo(896);
        assertThat(saDuJoErT.guardadosEmisora).isZero();

        // 4. guardar: una sola orden a la emisora
        SaDuJoErResultadoSeteo saDuJoErG = saDuJoErS.saDuJoErGuardar("COM3", saDuJoErPlan, saDuJoErSet.respaldo(), saDuJoErLog::add);
        assertThat(saDuJoErG.correcto()).as(saDuJoErG.mensaje()).isTrue();
        assertThat(saDuJoErT.guardadosEmisora).isEqualTo(1);

        // 5. la proxima vez: se reconoce por la huella, sin camara
        SaDuJoErPantallaGuardada saDuJoErP = SaDuJoErPantallaGuardada.builder().nombre("Escenario").huella(SaDuJoErPantallasGuardadasService.saDuJoErHuella(saDuJoErInfo))
                .mapa(SaDuJoErPantallasGuardadasService.saDuJoErMapaATexto(saDuJoErPos)).build();
        SaDuJoErPlanSeteo saDuJoErOtraVez = SaDuJoErPantallasGuardadasService.saDuJoErPlan(saDuJoErP, saDuJoErS.saDuJoErBuscar("COM3", saDuJoErLog::add));
        assertThat(saDuJoErOtraVez.errores()).isEmpty();
        assertThat(saDuJoErOtraVez.puertos()).isEqualTo(saDuJoErPlan.puertos().stream()
                .map(saDuJoErPp -> new SaDuJoErPlanSeteo.SaDuJoErPlanPuerto(saDuJoErPp.puerto(), saDuJoErPp.ancho(), saDuJoErPp.alto(), saDuJoErPp.x(), saDuJoErPp.y(),
                        saDuJoErPp.receptoras().stream().map(saDuJoErRr -> new SaDuJoErPlanSeteo.SaDuJoErPlanReceptora(saDuJoErRr.indice(), saDuJoErRr.x(), saDuJoErRr.y(),
                                saDuJoErRr.ancho(), saDuJoErRr.alto(), saDuJoErRr.etiqueta().replace("Cámara", "Escenario"))).toList()))
                .toList());
    }

    @Test
    void saDuJoErCancelarVuelveAlRespaldoOriginal() throws Exception {
        SaDuJoErTarjetaSimulada saDuJoErT = new SaDuJoErTarjetaSimulada(1, 0);
        SaDuJoErTarjetaNovastarService saDuJoErS = saDuJoErServicio(saDuJoErT);
        SaDuJoErInfoTarjeta saDuJoErInfo = saDuJoErS.saDuJoErBuscar("COM3", saDuJoErM -> { });
        int saDuJoErAnchoAntes = saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(0));
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        SaDuJoErResultadoSeteo saDuJoErNum = saDuJoErS.saDuJoErSetear("COM3", saDuJoErN.plan(), false, false, saDuJoErM -> { });
        assertThat(saDuJoErNum.correcto()).as(saDuJoErNum.mensaje()).isTrue();     // 1 gabinete = caso probado
        SaDuJoErResultadoSeteo saDuJoErVuelta = saDuJoErS.saDuJoErRestaurar("COM3", saDuJoErNum.respaldo(), false, saDuJoErM -> { });
        assertThat(saDuJoErVuelta.correcto()).isTrue();
        assertThat(saDuJoErT.saDuJoErLeer16("E", SaDuJoErDirecciones.saDuJoErAnchoPuerto(0))).isEqualTo(saDuJoErAnchoAntes);
        assertThat(saDuJoErT.guardadosEmisora).isZero();
    }

    @Test
    void saDuJoErHuellaIgualSeDesempataConFotoParcial() {
        SaDuJoErInfoTarjeta saDuJoErInfo = SaDuJoErFotoSimulada.saDuJoErInfo(8, 0);
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErInfo, 1920, 1080);
        Map<String, int[]> saDuJoErA4x2 = new LinkedHashMap<>();
        Map<String, int[]> saDuJoErA8x1 = new LinkedHashMap<>();
        Map<Integer, int[]> saDuJoErFisico = new LinkedHashMap<>();
        for (int saDuJoErI = 0; saDuJoErI < 8; saDuJoErI++) {
            saDuJoErA4x2.put(SaDuJoErMapaDesdeCeldas.saDuJoErClave(0, saDuJoErI), new int[]{(saDuJoErI % 4) * 128, (saDuJoErI / 4) * 128});
            saDuJoErA8x1.put(SaDuJoErMapaDesdeCeldas.saDuJoErClave(0, saDuJoErI), new int[]{saDuJoErI * 128, 0});
            saDuJoErFisico.put(saDuJoErI, new int[]{saDuJoErI % 4, saDuJoErI / 4});
        }
        String saDuJoErH = SaDuJoErPantallasGuardadasService.saDuJoErHuella(saDuJoErInfo);
        SaDuJoErPantallaGuardada saDuJoErP1 = SaDuJoErPantallaGuardada.builder().nombre("4x2").huella(saDuJoErH).mapa(SaDuJoErPantallasGuardadasService.saDuJoErMapaATexto(saDuJoErA4x2)).build();
        SaDuJoErPantallaGuardada saDuJoErP2 = SaDuJoErPantallaGuardada.builder().nombre("8x1").huella(saDuJoErH).mapa(SaDuJoErPantallasGuardadasService.saDuJoErMapaATexto(saDuJoErA8x1)).build();
        // foto borrosa donde solo se leen algunas marcas: igual alcanza para saber que es la 4×2
        Mat saDuJoErVideo = SaDuJoErDibujoPatron.saDuJoErNumeracion(1920, 1080, saDuJoErN.casillas(), 170);
        Mat saDuJoErFoto = SaDuJoErFotoSimulada.saDuJoErProyectar(SaDuJoErFotoSimulada.saDuJoErPantallaFisica(saDuJoErVideo, saDuJoErN.saDuJoErPorMarca(), saDuJoErFisico, List.of()),
                new Size(1000, 700), SaDuJoErFotoSimulada.saDuJoErRect(100, 100, 900, 500), null);
        List<SaDuJoErDetectorMarcas.SaDuJoErMarca> saDuJoErTodas = SaDuJoErDetectorMarcas.saDuJoErDetectar(saDuJoErFoto);
        List<SaDuJoErDetectorMarcas.SaDuJoErMarca> saDuJoErPocas = saDuJoErTodas.stream().filter(saDuJoErM -> saDuJoErM.id() == 0 || saDuJoErM.id() == 5 || saDuJoErM.id() == 2).toList();
        assertThat(saDuJoErPocas).hasSize(3);
        List<SaDuJoErPantallaGuardada> saDuJoErEncajan = SaDuJoErPantallasGuardadasService.saDuJoErElegirConFoto(List.of(saDuJoErP1, saDuJoErP2), saDuJoErPocas, saDuJoErN.saDuJoErPorMarca());
        assertThat(saDuJoErEncajan).extracting(SaDuJoErPantallaGuardada::getNombre).containsExactly("4x2");
    }
}
