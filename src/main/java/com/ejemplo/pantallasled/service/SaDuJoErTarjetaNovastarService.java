package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.SaDuJoErGabinete;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
import com.ejemplo.pantallasled.novastar.SaDuJoErConexionNovastar;
import com.ejemplo.pantallasled.novastar.SaDuJoErModelosEmisora;
import com.ejemplo.pantallasled.novastar.SaDuJoErNovastarException;
import com.ejemplo.pantallasled.novastar.SaDuJoErPuertoSerial;
import com.ejemplo.pantallasled.novastar.SaDuJoErSesionNovastar;
import com.ejemplo.pantallasled.novastar.SaDuJoErSesionNovastar.SaDuJoErAreaPuerto;
import com.ejemplo.pantallasled.novastar.SaDuJoErTransporte;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta.SaDuJoErPuertoDetectado;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta.SaDuJoErReceptoraDetectada;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo.SaDuJoErPlanPuerto;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo.SaDuJoErPlanReceptora;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErRespaldoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErResultadoSeteo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Comunicacion directa con la tarjeta Novastar por USB, sin NovaLCT, sin Node y sin internet.
 * <p>
 * Repite en Java la secuencia que se probo en hardware real el 13/11/2026 (MCTRL300 + una MRV210 de
 * 128×128): leer, respaldar, escribir carga / area de puerto / posiciones X-Y, releer y comparar, y si
 * algo no coincide volver al estado anterior. Nunca hace reset de fabrica ni actualiza firmware.
 */
@Service
public class SaDuJoErTarjetaNovastarService {

    private static final Logger LOG = LoggerFactory.getLogger(SaDuJoErTarjetaNovastarService.class);

    /** Limite de receptoras que se sondean por puerto. */
    static final int MAX_RECEPTORAS = 64;
    /** NovaStar MCTRL300 Specifications V2.4.1, pagina 2: hasta 650.000 pixeles por salida RJ45. */
    static final long MAX_PIXELES_PUERTO_MCTRL300 = 650_000L;

    private final Function<String, SaDuJoErTransporte> abrirPuerto;
    private final Path carpetaRespaldos;
    private int esperaGuardadoMs = 5000;
    private int pausaTrasGuardarMs = 1200;
    /** Espera por respuesta en lecturas/escrituras normales (1000 ms, como la libreria probada). */
    private int timeoutMs = 1000;

    @Autowired
    public SaDuJoErTarjetaNovastarService() {
        this(SaDuJoErPuertoSerial::new, Path.of("respaldos-tarjeta"));
    }

    /** Para pruebas: permite usar una tarjeta simulada y otra carpeta de respaldos. */
    public SaDuJoErTarjetaNovastarService(Function<String, SaDuJoErTransporte> saDuJoErAbrirPuerto, Path saDuJoErCarpetaRespaldos) {
        this.abrirPuerto = saDuJoErAbrirPuerto;
        this.carpetaRespaldos = saDuJoErCarpetaRespaldos;
    }

    void saDuJoErSetTiempos(int saDuJoErTimeoutMs, int saDuJoErEsperaGuardadoMs, int saDuJoErPausaTrasGuardarMs) {
        this.timeoutMs = saDuJoErTimeoutMs;
        this.esperaGuardadoMs = saDuJoErEsperaGuardadoMs;
        this.pausaTrasGuardarMs = saDuJoErPausaTrasGuardarMs;
    }

    public Path saDuJoErCarpetaRespaldos() {
        return carpetaRespaldos.toAbsolutePath();
    }

    /**
     * Copia cada linea que ve el usuario al archivo de registro (registros/led-setup.log), junto a las tramas
     * TX/RX. Asi el registro muestra que operacion se pidio y su resultado, aunque la app se abra sin argumentos.
     */
    private static Consumer<String> saDuJoErConRegistro(String saDuJoErOperacion, String saDuJoErPuerto, Consumer<String> saDuJoErLogUi) {
        LOG.info("[Servicio] Inicio: {} en {}", saDuJoErOperacion, saDuJoErPuerto);
        return saDuJoErM -> {
            LOG.info("[Servicio] {}", saDuJoErM);
            saDuJoErLogUi.accept(saDuJoErM);
        };
    }

    public List<SaDuJoErPuertoSerial.SaDuJoErInfo> saDuJoErListarPuertos() {
        return SaDuJoErPuertoSerial.saDuJoErListar();
    }

    // ================================================================== E1: buscar (descubrimiento 0x01000000=00 + lecturas; no cambia la pantalla)

    /** Paso E1: abre el puerto, lee la emisora y sus receptoras, y lo cierra. No escribe configuracion. */
    public synchronized SaDuJoErInfoTarjeta saDuJoErBuscar(String saDuJoErPuerto, Consumer<String> saDuJoErLogUi) {
        Consumer<String> saDuJoErLog = saDuJoErConRegistro("Buscar tarjeta", saDuJoErPuerto, saDuJoErLogUi);
        try (SaDuJoErSesionNovastar saDuJoErS = saDuJoErAbrir(saDuJoErPuerto)) {
            return saDuJoErDetectar(saDuJoErS, saDuJoErPuerto, saDuJoErLog);
        }
    }

    private SaDuJoErSesionNovastar saDuJoErAbrir(String saDuJoErPuerto) {
        if (saDuJoErPuerto == null || saDuJoErPuerto.isBlank()) {
            throw new SaDuJoErNovastarException("Elige el puerto USB de la tarjeta.");
        }
        SaDuJoErConexionNovastar saDuJoErC = new SaDuJoErConexionNovastar(abrirPuerto.apply(saDuJoErPuerto));
        saDuJoErC.saDuJoErSetTimeoutMs(timeoutMs);
        return new SaDuJoErSesionNovastar(saDuJoErC);
    }

    SaDuJoErInfoTarjeta saDuJoErDetectar(SaDuJoErSesionNovastar saDuJoErS, String saDuJoErPuerto, Consumer<String> saDuJoErLog) {
        saDuJoErLog.accept("Buscando emisora en " + saDuJoErPuerto + "…");
        saDuJoErS.saDuJoErOrdenarEmisoras();
        int saDuJoErModelo = saDuJoErS.saDuJoErModeloEmisora(0);
        if (saDuJoErModelo < 0) {
            throw new SaDuJoErNovastarException("No respondió ninguna emisora en " + saDuJoErPuerto
                    + ". Revisa que esté encendida, que el USB sea el de la emisora y que NovaLCT esté cerrado.");
        }
        int saDuJoErPaquete = saDuJoErS.saDuJoErPaqueteMaximo(0);
        saDuJoErS.saDuJoErConexion().saDuJoErSetMaxLongitud(saDuJoErPaquete);
        SaDuJoErModelosEmisora.SaDuJoErModelo saDuJoErCatalogo = SaDuJoErModelosEmisora.saDuJoErBuscar(saDuJoErModelo);
        String saDuJoErNombre = saDuJoErS.saDuJoErNombreEmisora(0);
        if (saDuJoErNombre == null || saDuJoErNombre.isBlank()) {
            saDuJoErNombre = saDuJoErCatalogo.nombre();
        }
        saDuJoErLog.accept("Emisora " + saDuJoErNombre + " (código " + saDuJoErModelo + "), " + saDuJoErCatalogo.puertos() + " puertos de red.");
        if (saDuJoErS.saDuJoErModeloEmisora(1) >= 0) {
            saDuJoErLog.accept("Aviso: hay más de una emisora en cascada. Por ahora la app solo usa la primera.");
        }
        Boolean saDuJoErSenal = saDuJoErS.saDuJoErHaySenal(0);

        List<SaDuJoErPuertoDetectado> saDuJoErDetalle = new ArrayList<>();
        double saDuJoErBrillo = -1;
        for (int saDuJoErP = 0; saDuJoErP < saDuJoErCatalogo.puertos(); saDuJoErP++) {
            SaDuJoErAreaPuerto saDuJoErArea = saDuJoErS.saDuJoErLeerAreaPuerto(0, saDuJoErP);
            List<int[]> saDuJoErEncontradas = new ArrayList<>();
            for (int saDuJoErI = 0; saDuJoErI < MAX_RECEPTORAS; saDuJoErI++) {
                int saDuJoErM = saDuJoErS.saDuJoErModeloReceptora(0, saDuJoErP, saDuJoErI);
                if (saDuJoErM == 0) {
                    saDuJoErM = saDuJoErS.saDuJoErModeloReceptora(0, saDuJoErP, saDuJoErI);   // segundo intento: un fallo suelto no corta la busqueda
                }
                if (saDuJoErM == 0) {
                    break;
                }
                int[] saDuJoErCarga = saDuJoErS.saDuJoErLeerCarga(0, saDuJoErP, saDuJoErI);
                saDuJoErEncontradas.add(new int[]{saDuJoErM, saDuJoErCarga[0], saDuJoErCarga[1]});
            }
            int[][] saDuJoErXy = saDuJoErS.saDuJoErLeerPosiciones(0, saDuJoErP, saDuJoErEncontradas.size());
            List<SaDuJoErReceptoraDetectada> saDuJoErReceptoras = new ArrayList<>();
            for (int saDuJoErI = 0; saDuJoErI < saDuJoErEncontradas.size(); saDuJoErI++) {
                int[] saDuJoErE = saDuJoErEncontradas.get(saDuJoErI);
                saDuJoErReceptoras.add(new SaDuJoErReceptoraDetectada(saDuJoErI, saDuJoErE[0], saDuJoErE[1], saDuJoErE[2], saDuJoErXy[saDuJoErI][0], saDuJoErXy[saDuJoErI][1]));
            }
            if (saDuJoErBrillo < 0 && !saDuJoErReceptoras.isEmpty()) {
                saDuJoErBrillo = Math.round((saDuJoErS.saDuJoErLeerBrillo(0, saDuJoErP, 0)[0] & 0xFF) * 10000.0 / 255) / 100.0;
            }
            saDuJoErLog.accept("Puerto " + (saDuJoErP + 1) + ": " + saDuJoErReceptoras.size() + (saDuJoErReceptoras.size() == 1 ? " receptora" : " receptoras")
                    + (saDuJoErReceptoras.isEmpty() ? "" : " de " + saDuJoErReceptoras.get(0).ancho() + "×" + saDuJoErReceptoras.get(0).alto() + " px"));
            saDuJoErDetalle.add(new SaDuJoErPuertoDetectado(saDuJoErP, saDuJoErArea.ancho(), saDuJoErArea.alto(), saDuJoErArea.x(), saDuJoErArea.y(), List.copyOf(saDuJoErReceptoras)));
        }
        return new SaDuJoErInfoTarjeta(saDuJoErPuerto, saDuJoErModelo, saDuJoErNombre, saDuJoErCatalogo.puertos(), saDuJoErPaquete, saDuJoErSenal, saDuJoErBrillo, List.copyOf(saDuJoErDetalle));
    }

    // ================================================================== E2: plan (no toca la tarjeta)

    /** Arma lo que se escribiria a partir del recorrido del proyecto y lo compara con lo detectado. */
    public SaDuJoErPlanSeteo saDuJoErPlanificar(SaDuJoErResultadoPantalla saDuJoErR, SaDuJoErInfoTarjeta saDuJoErInfo) {
        List<String> saDuJoErErrores = new ArrayList<>();
        List<String> saDuJoErAvisos = new ArrayList<>();
        Map<Integer, List<SaDuJoErGabinete>> saDuJoErPorPuerto = new TreeMap<>();
        for (SaDuJoErGabinete saDuJoErG : saDuJoErR.recorrido()) {
            saDuJoErPorPuerto.computeIfAbsent(saDuJoErG.puerto() - 1, saDuJoErK -> new ArrayList<>()).add(saDuJoErG);
        }
        int saDuJoErUltimoUsado = saDuJoErPorPuerto.isEmpty() ? 0 : ((TreeMap<Integer, List<SaDuJoErGabinete>>) saDuJoErPorPuerto).lastKey() + 1;
        int saDuJoErPuertos = saDuJoErInfo != null ? saDuJoErInfo.puertos() : Math.max(1, saDuJoErUltimoUsado);

        if (saDuJoErInfo == null) {
            saDuJoErErrores.add("Primero busca la tarjeta en el paso 1.");
        }
        if (saDuJoErR.saDuJoErTieneErrores()) {
            saDuJoErErrores.add("El proyecto tiene errores en la revisión. Corrígelos antes de setear.");
        }
        if (saDuJoErUltimoUsado > saDuJoErPuertos) {
            saDuJoErErrores.add("El proyecto usa " + saDuJoErUltimoUsado + " puertos y la emisora tiene " + saDuJoErPuertos + ".");
        }

        List<SaDuJoErPlanPuerto> saDuJoErPlan = new ArrayList<>();
        for (int saDuJoErP = 0; saDuJoErP < saDuJoErPuertos; saDuJoErP++) {
            List<SaDuJoErGabinete> saDuJoErGs = saDuJoErPorPuerto.getOrDefault(saDuJoErP, List.of());
            if (saDuJoErGs.isEmpty()) {
                saDuJoErPlan.add(new SaDuJoErPlanPuerto(saDuJoErP, 0, 0, 0, 0, List.of()));
                continue;
            }
            saDuJoErGs.sort(Comparator.comparingInt(SaDuJoErGabinete::orden));
            int saDuJoErOx = saDuJoErGs.stream().mapToInt(SaDuJoErGabinete::x).min().orElse(0);
            int saDuJoErOy = saDuJoErGs.stream().mapToInt(SaDuJoErGabinete::y).min().orElse(0);
            int saDuJoErFx = saDuJoErGs.stream().mapToInt(saDuJoErG -> saDuJoErG.x() + saDuJoErG.anchoPx()).max().orElse(0);
            int saDuJoErFy = saDuJoErGs.stream().mapToInt(saDuJoErG -> saDuJoErG.y() + saDuJoErG.altoPx()).max().orElse(0);
            List<SaDuJoErPlanReceptora> saDuJoErRs = new ArrayList<>();
            for (int saDuJoErI = 0; saDuJoErI < saDuJoErGs.size(); saDuJoErI++) {
                SaDuJoErGabinete saDuJoErG = saDuJoErGs.get(saDuJoErI);
                saDuJoErRs.add(new SaDuJoErPlanReceptora(saDuJoErI, saDuJoErG.x() - saDuJoErOx, saDuJoErG.y() - saDuJoErOy, saDuJoErG.anchoPx(), saDuJoErG.altoPx(),
                        saDuJoErG.saDuJoErEtiqueta() + " (" + saDuJoErG.saDuJoErUbicacion() + ")"));
            }
            if (saDuJoErFx > 0xFFFF || saDuJoErFy > 0xFFFF) {
                saDuJoErErrores.add("Puerto " + (saDuJoErP + 1) + ": la pantalla es demasiado grande para la emisora.");
            }
            saDuJoErPlan.add(new SaDuJoErPlanPuerto(saDuJoErP, saDuJoErFx - saDuJoErOx, saDuJoErFy - saDuJoErOy, saDuJoErOx, saDuJoErOy, List.copyOf(saDuJoErRs)));
        }

        if (saDuJoErInfo != null) {
            int[] saDuJoErDetectadas = saDuJoErInfo.saDuJoErReceptorasPorPuerto();
            for (SaDuJoErPlanPuerto saDuJoErPp : saDuJoErPlan) {
                int saDuJoErEsperadas = saDuJoErPp.receptoras().size();
                int saDuJoErHay = saDuJoErPp.puerto() < saDuJoErDetectadas.length ? saDuJoErDetectadas[saDuJoErPp.puerto()] : 0;
                if (saDuJoErHay < saDuJoErEsperadas) {
                    saDuJoErErrores.add("Puerto " + saDuJoErPp.saDuJoErNumero() + ": el proyecto tiene " + saDuJoErEsperadas + " gabinetes pero respondieron "
                            + saDuJoErHay + " receptoras. Revisa cables de red y energía, y vuelve a buscar la tarjeta.");
                } else if (saDuJoErHay > saDuJoErEsperadas) {
                    saDuJoErErrores.add("Puerto " + saDuJoErPp.saDuJoErNumero() + ": respondieron " + saDuJoErHay + " receptoras y el proyecto tiene "
                            + saDuJoErEsperadas + " gabinetes. Ajusta el proyecto para que coincida.");
                } else {
                    SaDuJoErPuertoDetectado saDuJoErD = saDuJoErInfo.detalle().get(saDuJoErPp.puerto());
                    for (SaDuJoErPlanReceptora saDuJoErPr : saDuJoErPp.receptoras()) {
                        SaDuJoErReceptoraDetectada saDuJoErRd = saDuJoErD.receptoras().get(saDuJoErPr.indice());
                        if (saDuJoErRd.ancho() != saDuJoErPr.ancho() || saDuJoErRd.alto() != saDuJoErPr.alto()) {
                            saDuJoErAvisos.add("Puerto " + saDuJoErPp.saDuJoErNumero() + ", receptora " + (saDuJoErPr.indice() + 1) + ": su carga cambiará de "
                                    + saDuJoErRd.ancho() + "×" + saDuJoErRd.alto() + " a " + saDuJoErPr.ancho() + "×" + saDuJoErPr.alto()
                                    + " px. Revisa que el gabinete del proyecto sea el correcto.");
                        }
                    }
                }
            }
        }

        if (saDuJoErInfo != null) {
            saDuJoErErrores.addAll(saDuJoErErroresCapacidad(saDuJoErPlan, saDuJoErInfo.modelo()));
        }
        boolean saDuJoErProbado = saDuJoErEsCasoProbado(saDuJoErPlan, saDuJoErInfo);
        if (!saDuJoErProbado) {
            saDuJoErAvisos.add("Configuración NO probada en hardware: el caso probado es MCTRL300, 1 receptora de 128×128"
                    + " en el puerto 1 y origen 0,0."
                    + " Varias receptoras, zigzag entre ellas y figuras están pendientes de prueba.");
        }
        saDuJoErAvisos.add("NovaLCT puede seguir mostrando el dibujo anterior en su pantalla de configuración:"
                + " la app cambia la imagen real de la tarjeta, no el dibujo de NovaLCT.");
        return new SaDuJoErPlanSeteo(List.copyOf(saDuJoErPlan), List.copyOf(saDuJoErErrores), List.copyOf(saDuJoErAvisos), saDuJoErProbado);
    }

    public static boolean saDuJoErEsCasoProbado(List<SaDuJoErPlanPuerto> saDuJoErPlan, SaDuJoErInfoTarjeta saDuJoErInfo) {
        if (saDuJoErInfo == null || saDuJoErInfo.modelo() != 1 || saDuJoErInfo.puertos() != 2 || saDuJoErPlan.size() != 2
                || saDuJoErPlan.get(0).receptoras().size() != 1 || !saDuJoErPlan.get(1).receptoras().isEmpty()) {
            return false;
        }
        SaDuJoErPlanPuerto saDuJoErP = saDuJoErPlan.get(0);
        SaDuJoErPlanReceptora saDuJoErR = saDuJoErP.receptoras().get(0);
        return saDuJoErP.puerto() == 0 && saDuJoErP.ancho() == 128 && saDuJoErP.alto() == 128 && saDuJoErP.x() == 0 && saDuJoErP.y() == 0
                && saDuJoErR.indice() == 0 && saDuJoErR.ancho() == 128 && saDuJoErR.alto() == 128 && saDuJoErR.x() == 0 && saDuJoErR.y() == 0
                && saDuJoErPlan.get(1).ancho() == 0 && saDuJoErPlan.get(1).alto() == 0;
    }

    /** Limita el rectangulo enviado por este protocolo, no solo la suma de gabinetes ocupados. */
    public static List<String> saDuJoErErroresCapacidad(List<SaDuJoErPlanPuerto> saDuJoErPuertos, int saDuJoErModelo) {
        if (saDuJoErModelo != 1) {
            return List.of();   // no se presupone la capacidad de otros modelos
        }
        List<String> saDuJoErErrores = new ArrayList<>();
        for (SaDuJoErPlanPuerto saDuJoErP : saDuJoErPuertos) {
            long saDuJoErPixeles = (long) saDuJoErP.ancho() * saDuJoErP.alto();
            if (saDuJoErPixeles > MAX_PIXELES_PUERTO_MCTRL300) {
                saDuJoErErrores.add("Puerto " + saDuJoErP.saDuJoErNumero() + ": el área enviada de " + saDuJoErP.ancho() + "×" + saDuJoErP.alto()
                        + " ocupa " + saDuJoErPixeles + " píxeles y supera los " + MAX_PIXELES_PUERTO_MCTRL300
                        + " por puerto de la MCTRL300. Reduce el área o reparte la pantalla entre puertos.");
            }
        }
        return List.copyOf(saDuJoErErrores);
    }

    /**
     * Modo simulacion: la figura tiene varios gabinetes pero solo hay UNA receptora conectada. Esa receptora
     * hace de "gabinete real" en la posicion elegida; los demas gabinetes solo existen en el proyecto y no se
     * escriben. El puerto donde respondio la receptora toma el area de toda la pantalla y la receptora recibe la
     * X/Y absoluta de su gabinete, asi muestra exactamente su parte del video de la figura.
     * <p>
     * Demuestra que la app calcula bien la posicion de cada gabinete dentro de la figura. NO demuestra la
     * cadena real de varias receptoras ni el orden del cable.
     *
     * @param indiceReal posicion en el recorrido (0 = P1-1) del gabinete que es real
     */
    public SaDuJoErPlanSeteo saDuJoErPlanificarSimulado(SaDuJoErResultadoPantalla saDuJoErR, SaDuJoErInfoTarjeta saDuJoErInfo, int saDuJoErIndiceReal) {
        List<String> saDuJoErErrores = new ArrayList<>();
        List<String> saDuJoErAvisos = new ArrayList<>();
        if (saDuJoErInfo == null) {
            return new SaDuJoErPlanSeteo(List.of(), List.of("Primero busca la tarjeta en el paso 1."), List.of(), false);
        }
        if (saDuJoErInfo.saDuJoErTotalReceptoras() != 1) {
            saDuJoErErrores.add("El modo simulación necesita exactamente 1 receptora conectada; respondieron "
                    + saDuJoErInfo.saDuJoErTotalReceptoras() + ".");
        }
        if (saDuJoErR.saDuJoErTieneErrores()) {
            saDuJoErErrores.add("El proyecto tiene errores en la revisión. Corrígelos antes de setear.");
        }
        List<SaDuJoErGabinete> saDuJoErRecorrido = saDuJoErR.recorrido();
        if (saDuJoErIndiceReal < 0 || saDuJoErIndiceReal >= saDuJoErRecorrido.size()) {
            saDuJoErErrores.add("Elige cuál gabinete de la figura es el real.");
            return new SaDuJoErPlanSeteo(List.of(), List.copyOf(saDuJoErErrores), List.of(), false);
        }
        int saDuJoErPuertoReal = 0;
        SaDuJoErReceptoraDetectada saDuJoErRd = null;
        for (SaDuJoErPuertoDetectado saDuJoErD : saDuJoErInfo.detalle()) {
            if (!saDuJoErD.receptoras().isEmpty()) {
                saDuJoErPuertoReal = saDuJoErD.puerto();
                saDuJoErRd = saDuJoErD.receptoras().get(0);
                break;
            }
        }
        SaDuJoErGabinete saDuJoErG = saDuJoErRecorrido.get(saDuJoErIndiceReal);
        int saDuJoErOx = saDuJoErRecorrido.stream().mapToInt(SaDuJoErGabinete::x).min().orElse(0);
        int saDuJoErOy = saDuJoErRecorrido.stream().mapToInt(SaDuJoErGabinete::y).min().orElse(0);
        // Los gabinetes irreales posteriores no deben ampliar lo enviado por el unico puerto real.
        // Se conserva el origen de la figura y las X/Y: solo se recorta el borde derecho e inferior.
        int saDuJoErFx = saDuJoErG.x() + saDuJoErG.anchoPx();
        int saDuJoErFy = saDuJoErG.y() + saDuJoErG.altoPx();
        if (saDuJoErFx > 0xFFFF || saDuJoErFy > 0xFFFF) {
            saDuJoErErrores.add("La pantalla es demasiado grande para la emisora.");
        }
        List<SaDuJoErPlanPuerto> saDuJoErPlan = new ArrayList<>();
        for (int saDuJoErP = 0; saDuJoErP < saDuJoErInfo.puertos(); saDuJoErP++) {
            if (saDuJoErP == saDuJoErPuertoReal) {
                saDuJoErPlan.add(new SaDuJoErPlanPuerto(saDuJoErP, saDuJoErFx - saDuJoErOx, saDuJoErFy - saDuJoErOy, saDuJoErOx, saDuJoErOy, List.of(new SaDuJoErPlanReceptora(0, saDuJoErG.x() - saDuJoErOx, saDuJoErG.y() - saDuJoErOy,
                        saDuJoErG.anchoPx(), saDuJoErG.altoPx(), saDuJoErG.saDuJoErEtiqueta() + " (" + saDuJoErG.saDuJoErUbicacion() + ") = gabinete REAL"))));
            } else {
                saDuJoErPlan.add(new SaDuJoErPlanPuerto(saDuJoErP, 0, 0, 0, 0, List.of()));
            }
        }
        if (saDuJoErRd != null && (saDuJoErRd.ancho() != saDuJoErG.anchoPx() || saDuJoErRd.alto() != saDuJoErG.altoPx())) {
            saDuJoErAvisos.add("La carga de la receptora real cambiará de " + saDuJoErRd.ancho() + "×" + saDuJoErRd.alto() + " a "
                    + saDuJoErG.anchoPx() + "×" + saDuJoErG.altoPx() + " px. Revisa que el gabinete del proyecto sea el correcto.");
        }
        saDuJoErErrores.addAll(saDuJoErErroresCapacidad(saDuJoErPlan, saDuJoErInfo.modelo()));
        saDuJoErAvisos.add("SIMULACIÓN: solo " + saDuJoErG.saDuJoErEtiqueta() + " es real; los otros " + (saDuJoErRecorrido.size() - 1)
                + " gabinetes no existen y no se escriben. El gabinete real debe mostrar SU parte de la figura."
                + " El área enviada se limita hasta el borde del gabinete real."
                + " Esto comprueba la posición X/Y dentro de la figura, no la cadena real de varias receptoras.");
        saDuJoErAvisos.add("NovaLCT puede seguir mostrando el dibujo anterior en su pantalla de configuración:"
                + " la app cambia la imagen real de la tarjeta, no el dibujo de NovaLCT.");
        return new SaDuJoErPlanSeteo(List.copyOf(saDuJoErPlan), List.copyOf(saDuJoErErrores), List.copyOf(saDuJoErAvisos), false);
    }

    /** Plan que deja la tarjeta como estaba cuando se hizo el respaldo. */
    public static SaDuJoErPlanSeteo saDuJoErPlanDesde(SaDuJoErInfoTarjeta saDuJoErInfo) {
        List<SaDuJoErPlanPuerto> saDuJoErPuertos = new ArrayList<>();
        for (SaDuJoErPuertoDetectado saDuJoErD : saDuJoErInfo.detalle()) {
            List<SaDuJoErPlanReceptora> saDuJoErRs = saDuJoErD.receptoras().stream()
                    .map(saDuJoErR -> new SaDuJoErPlanReceptora(saDuJoErR.indice(), saDuJoErR.x(), saDuJoErR.y(), saDuJoErR.ancho(), saDuJoErR.alto(), "Receptora " + (saDuJoErR.indice() + 1)))
                    .toList();
            saDuJoErPuertos.add(new SaDuJoErPlanPuerto(saDuJoErD.puerto(), saDuJoErD.ancho(), saDuJoErD.alto(), saDuJoErD.x(), saDuJoErD.y(), saDuJoErRs));
        }
        return new SaDuJoErPlanSeteo(List.copyOf(saDuJoErPuertos), List.of(), List.of(), true);
    }

    // ================================================================== E2: setear

    /**
     * Paso E2. Vuelve a leer la tarjeta, guarda un respaldo, escribe el plan y lo comprueba releyendo.
     * Si algo falla antes de guardar, restaura el respaldo. Guardar en la memoria de la tarjeta es opcional.
     */
    public synchronized SaDuJoErResultadoSeteo saDuJoErSetear(String saDuJoErPuerto, SaDuJoErPlanSeteo saDuJoErPlan, boolean saDuJoErGuardar,
                                              boolean saDuJoErPermitirNoProbado, Consumer<String> saDuJoErLogUi) {
        Consumer<String> saDuJoErLog = saDuJoErConRegistro("Setear" + (saDuJoErGuardar ? " y guardar" : ""), saDuJoErPuerto, saDuJoErLogUi);
        LOG.info("[Servicio] Plan a escribir:\n{}", saDuJoErPlan.saDuJoErDescribir());
        if (!saDuJoErPlan.saDuJoErSePuedeSetear()) {
            return new SaDuJoErResultadoSeteo(false, "No se escribió nada: " + String.join(" ", saDuJoErPlan.errores()), null, null, false);
        }
        if (!saDuJoErPlan.probado() && !saDuJoErPermitirNoProbado) {
            return new SaDuJoErResultadoSeteo(false, "No se escribió nada: esta configuración no está probada y no se marcó"
                    + " \"Permitir configuración no probada\".", null, null, false);
        }
        try (SaDuJoErSesionNovastar saDuJoErS = saDuJoErAbrir(saDuJoErPuerto)) {
            return saDuJoErAplicar(saDuJoErS, saDuJoErPuerto, saDuJoErPlan, saDuJoErGuardar, saDuJoErLog, null);
        } catch (SaDuJoErNovastarException saDuJoErE) {
            saDuJoErLog.accept("Error: " + saDuJoErE.getMessage());
            return new SaDuJoErResultadoSeteo(false, saDuJoErE.getMessage(), null, null, false);
        }
    }

    /**
     * Guarda en la memoria de la tarjeta lo que ya se seteo (paso separado, como en la prueba real: primero
     * se mira la pantalla y despues se guarda). Antes comprueba que la tarjeta siga teniendo el plan.
     */
    public synchronized SaDuJoErResultadoSeteo saDuJoErGuardar(String saDuJoErPuerto, SaDuJoErPlanSeteo saDuJoErPlan, Path saDuJoErRespaldo, Consumer<String> saDuJoErLogUi) {
        Consumer<String> saDuJoErLog = saDuJoErConRegistro("Guardar en la tarjeta", saDuJoErPuerto, saDuJoErLogUi);
        LOG.info("[Servicio] Plan a guardar:\n{}", saDuJoErPlan.saDuJoErDescribir());
        try (SaDuJoErSesionNovastar saDuJoErS = saDuJoErAbrir(saDuJoErPuerto)) {
            saDuJoErS.saDuJoErOrdenarEmisoras();
            int saDuJoErModelo = saDuJoErS.saDuJoErModeloEmisora(0);
            if (saDuJoErModelo < 0) {
                throw new SaDuJoErNovastarException("No respondió la emisora en " + saDuJoErPuerto + ". No se guardó nada.");
            }
            saDuJoErS.saDuJoErConexion().saDuJoErSetMaxLongitud(saDuJoErS.saDuJoErPaqueteMaximo(0));
            List<String> saDuJoErCapacidad = saDuJoErErroresCapacidad(saDuJoErPlan.puertos(), saDuJoErModelo);
            if (!saDuJoErCapacidad.isEmpty()) {
                throw new SaDuJoErNovastarException("No se guardó nada: " + String.join("; ", saDuJoErCapacidad));
            }
            List<String> saDuJoErDif = saDuJoErDiferencias(saDuJoErS, saDuJoErPlan);
            if (!saDuJoErDif.isEmpty()) {
                throw new SaDuJoErNovastarException("La tarjeta ya no tiene lo que se seteó (" + String.join("; ", saDuJoErDif)
                        + "). No se guardó nada: vuelve a setear.");
            }
            return saDuJoErGuardarYComprobar(saDuJoErS, saDuJoErPlan, saDuJoErRespaldo, saDuJoErLog);
        } catch (SaDuJoErNovastarException saDuJoErE) {
            saDuJoErLog.accept("Error: " + saDuJoErE.getMessage());
            return new SaDuJoErResultadoSeteo(false, saDuJoErE.getMessage(), saDuJoErRespaldo, null, false);
        }
    }

    /** Vuelve a escribir un respaldo (de esta app) en la tarjeta. */
    public synchronized SaDuJoErResultadoSeteo saDuJoErRestaurar(String saDuJoErPuerto, Path saDuJoErArchivo, boolean saDuJoErGuardar, Consumer<String> saDuJoErLogUi) {
        Consumer<String> saDuJoErLog = saDuJoErConRegistro("Restaurar respaldo " + saDuJoErArchivo.getFileName() + (saDuJoErGuardar ? " y guardar" : ""),
                saDuJoErPuerto, saDuJoErLogUi);
        try (SaDuJoErSesionNovastar saDuJoErS = saDuJoErAbrir(saDuJoErPuerto)) {
            SaDuJoErInfoTarjeta saDuJoErRespaldo = SaDuJoErRespaldoTarjeta.saDuJoErLeer(saDuJoErArchivo);
            saDuJoErLog.accept("Restaurando " + saDuJoErArchivo.getFileName() + "…");
            return saDuJoErAplicar(saDuJoErS, saDuJoErPuerto, saDuJoErPlanDesde(saDuJoErRespaldo), saDuJoErGuardar, saDuJoErLog, saDuJoErRespaldo);
        } catch (SaDuJoErNovastarException saDuJoErE) {
            saDuJoErLog.accept("Error: " + saDuJoErE.getMessage());
            return new SaDuJoErResultadoSeteo(false, saDuJoErE.getMessage(), null, null, false);
        }
    }

    private SaDuJoErResultadoSeteo saDuJoErAplicar(SaDuJoErSesionNovastar saDuJoErS, String saDuJoErPuerto, SaDuJoErPlanSeteo saDuJoErPlan, boolean saDuJoErGuardar,
                                   Consumer<String> saDuJoErLog, SaDuJoErInfoTarjeta saDuJoErRespaldoOrigen) {
        saDuJoErLog.accept("1/6 Volviendo a leer la tarjeta antes de escribir…");
        SaDuJoErInfoTarjeta saDuJoErAntes = saDuJoErDetectar(saDuJoErS, saDuJoErPuerto, saDuJoErLog);
        if (saDuJoErRespaldoOrigen != null && saDuJoErAntes.modelo() != saDuJoErRespaldoOrigen.modelo()) {
            throw new SaDuJoErNovastarException("El respaldo es de otra emisora (" + saDuJoErRespaldoOrigen.nombre() + "). No se escribió nada.");
        }
        // La restauracion de un estado existente sigue disponible para recuperacion en RAM.
        // Ningun plan nuevo ni guardado puede eludir el limite del puerto.
        if (saDuJoErRespaldoOrigen == null || saDuJoErGuardar) {
            List<String> saDuJoErCapacidad = saDuJoErErroresCapacidad(saDuJoErPlan.puertos(), saDuJoErAntes.modelo());
            if (!saDuJoErCapacidad.isEmpty()) {
                throw new SaDuJoErNovastarException("No se escribió configuración: " + String.join("; ", saDuJoErCapacidad));
            }
        }
        int[] saDuJoErHay = saDuJoErAntes.saDuJoErReceptorasPorPuerto();
        for (SaDuJoErPlanPuerto saDuJoErPp : saDuJoErPlan.puertos()) {
            int saDuJoErH = saDuJoErPp.puerto() < saDuJoErHay.length ? saDuJoErHay[saDuJoErPp.puerto()] : -1;
            if (saDuJoErH != saDuJoErPp.receptoras().size()) {
                throw new SaDuJoErNovastarException("Puerto " + saDuJoErPp.saDuJoErNumero() + ": ahora responden " + Math.max(saDuJoErH, 0)
                        + " receptoras y el plan tiene " + saDuJoErPp.receptoras().size() + ". No se escribió nada.");
            }
        }
        if (saDuJoErPlan.puertos().size() != saDuJoErAntes.puertos()) {
            throw new SaDuJoErNovastarException("El plan es para " + saDuJoErPlan.puertos().size() + " puertos y la emisora tiene "
                    + saDuJoErAntes.puertos() + ". No se escribió nada.");
        }
        byte[] saDuJoErBrilloAntes = saDuJoErPrimerBrillo(saDuJoErS, saDuJoErAntes);

        Path saDuJoErArchivo = SaDuJoErRespaldoTarjeta.saDuJoErGuardar(saDuJoErAntes, carpetaRespaldos);
        saDuJoErLog.accept("2/6 Respaldo guardado: " + saDuJoErArchivo.toAbsolutePath());
        SaDuJoErPlanSeteo saDuJoErVuelta = saDuJoErPlanDesde(saDuJoErAntes);

        try {
            saDuJoErLog.accept("3/6 Escribiendo (solo memoria de trabajo, todavía sin guardar)…");
            saDuJoErEscribir(saDuJoErS, saDuJoErPlan, saDuJoErAntes, saDuJoErLog);
            saDuJoErLog.accept("4/6 Releyendo para comprobar…");
            List<String> saDuJoErDif = saDuJoErDiferencias(saDuJoErS, saDuJoErPlan);
            if (!saDuJoErDif.isEmpty()) {
                throw new SaDuJoErNovastarException("La relectura no coincide: " + String.join("; ", saDuJoErDif));
            }
            byte[] saDuJoErBrilloDespues = saDuJoErPrimerBrillo(saDuJoErS, saDuJoErAntes);
            if (!Arrays.equals(saDuJoErBrilloAntes, saDuJoErBrilloDespues)) {
                throw new SaDuJoErNovastarException("El brillo cambió sin que la app lo escribiera.");
            }
        } catch (RuntimeException saDuJoErE) {
            saDuJoErLog.accept("Error: " + saDuJoErE.getMessage());
            saDuJoErLog.accept("Volviendo al estado anterior desde el respaldo…");
            boolean saDuJoErRevertido = false;
            try {
                saDuJoErEscribir(saDuJoErS, saDuJoErVuelta, null, saDuJoErLog);
                saDuJoErRevertido = saDuJoErDiferencias(saDuJoErS, saDuJoErVuelta).isEmpty();
                saDuJoErLog.accept(saDuJoErRevertido ? "Estado anterior restaurado (no se guardó nada en la tarjeta)."
                        : "La restauración no coincide al releer. Apaga y enciende la pantalla: lo no guardado se pierde.");
            } catch (RuntimeException saDuJoErE2) {
                saDuJoErLog.accept("No se pudo restaurar: " + saDuJoErE2.getMessage()
                        + ". Como no se guardó, al apagar y encender la tarjeta vuelve a lo anterior.");
            }
            return new SaDuJoErResultadoSeteo(false, saDuJoErE.getMessage(), saDuJoErArchivo, null, saDuJoErRevertido);
        }
        saDuJoErLog.accept("Escrito y comprobado: la relectura coincide con el plan.");

        if (!saDuJoErGuardar) {
            saDuJoErLog.accept("Todavía no se guardó en la tarjeta: mira la pantalla y, si está bien, pulsa Guardar en la tarjeta. Si la apagas antes, vuelve a lo anterior.");
            String saDuJoErHecho = saDuJoErRespaldoOrigen != null ? "Respaldo restaurado y comprobado." : "Seteo aplicado y comprobado.";
            return new SaDuJoErResultadoSeteo(true, saDuJoErHecho + " Falta guardarlo en la tarjeta.", saDuJoErArchivo, null, false);
        }
        return saDuJoErGuardarYComprobar(saDuJoErS, saDuJoErPlan, saDuJoErArchivo, saDuJoErLog);
    }

    private SaDuJoErResultadoSeteo saDuJoErGuardarYComprobar(SaDuJoErSesionNovastar saDuJoErS, SaDuJoErPlanSeteo saDuJoErPlan, Path saDuJoErArchivo, Consumer<String> saDuJoErLog) {
        saDuJoErLog.accept("5/6 Guardando en la emisora (espera hasta " + esperaGuardadoMs / 1000 + " s)…");
        boolean saDuJoErAcuse = saDuJoErS.saDuJoErGuardarEmisora(0, esperaGuardadoMs);
        if (saDuJoErAcuse) {
            saDuJoErLog.accept("La emisora confirmó el guardado.");
        } else {
            saDuJoErLog.accept("La emisora NO confirmó el guardado en " + esperaGuardadoMs / 1000 + " s (en la prueba con la app"
                    + " confirmó a los ~1,8 s). El resultado es incierto. No se repite automáticamente: apaga y enciende"
                    + " la pantalla y vuelve a buscar la tarjeta para comprobarlo.");
        }
        saDuJoErDormir(pausaTrasGuardarMs);
        List<String> saDuJoErFallos = new ArrayList<>();
        for (SaDuJoErPlanPuerto saDuJoErPp : saDuJoErPlan.puertos()) {
            for (SaDuJoErPlanReceptora saDuJoErR : saDuJoErPp.receptoras()) {
                try {
                    saDuJoErS.saDuJoErGuardarReceptora(0, saDuJoErPp.puerto(), saDuJoErR.indice());
                } catch (SaDuJoErNovastarException saDuJoErE) {
                    saDuJoErFallos.add("puerto " + saDuJoErPp.saDuJoErNumero() + " receptora " + (saDuJoErR.indice() + 1));
                }
            }
        }
        saDuJoErLog.accept(saDuJoErFallos.isEmpty() ? "Receptoras guardadas." : "No confirmaron el guardado: " + String.join(", ", saDuJoErFallos) + ".");
        saDuJoErDormir(pausaTrasGuardarMs);
        saDuJoErLog.accept("6/6 Releyendo después de guardar…");
        List<String> saDuJoErDif = saDuJoErDiferencias(saDuJoErS, saDuJoErPlan);
        if (!saDuJoErDif.isEmpty()) {
            return new SaDuJoErResultadoSeteo(false, "Después de guardar la relectura no coincide: " + String.join("; ", saDuJoErDif)
                    + ". Usa \"Restaurar respaldo\".", saDuJoErArchivo, saDuJoErAcuse, false);
        }
        String saDuJoErMsg = saDuJoErAcuse && saDuJoErFallos.isEmpty()
                ? "Seteo aplicado, comprobado y guardado."
                : "Seteo aplicado y comprobado. Guardado INCIERTO: apaga y enciende la pantalla y vuelve a buscar la tarjeta.";
        return new SaDuJoErResultadoSeteo(true, saDuJoErMsg, saDuJoErArchivo, saDuJoErAcuse, false);
    }

    /** Orden probado: carga de receptoras, areas de puerto y despues posiciones X/Y. */
    private void saDuJoErEscribir(SaDuJoErSesionNovastar saDuJoErS, SaDuJoErPlanSeteo saDuJoErPlan, SaDuJoErInfoTarjeta saDuJoErActual, Consumer<String> saDuJoErLog) {
        for (SaDuJoErPlanPuerto saDuJoErPp : saDuJoErPlan.puertos()) {
            for (SaDuJoErPlanReceptora saDuJoErR : saDuJoErPp.receptoras()) {
                SaDuJoErReceptoraDetectada saDuJoErD = saDuJoErActual == null ? null : saDuJoErActual.detalle().get(saDuJoErPp.puerto()).receptoras().get(saDuJoErR.indice());
                if (saDuJoErD == null || saDuJoErD.ancho() != saDuJoErR.ancho() || saDuJoErD.alto() != saDuJoErR.alto()) {
                    saDuJoErS.saDuJoErEscribirCarga(0, saDuJoErPp.puerto(), saDuJoErR.indice(), saDuJoErR.ancho(), saDuJoErR.alto());
                    saDuJoErLog.accept("  Carga puerto " + saDuJoErPp.saDuJoErNumero() + " receptora " + (saDuJoErR.indice() + 1) + ": " + saDuJoErR.ancho() + "×" + saDuJoErR.alto());
                }
            }
        }
        for (SaDuJoErPlanPuerto saDuJoErPp : saDuJoErPlan.puertos()) {
            saDuJoErS.saDuJoErEscribirAreaPuerto(0, new SaDuJoErAreaPuerto(saDuJoErPp.puerto(), saDuJoErPp.ancho(), saDuJoErPp.alto(), saDuJoErPp.x(), saDuJoErPp.y()));
            saDuJoErLog.accept("  Área puerto " + saDuJoErPp.saDuJoErNumero() + ": " + saDuJoErPp.ancho() + "×" + saDuJoErPp.alto() + " en " + saDuJoErPp.x() + "," + saDuJoErPp.y());
        }
        for (SaDuJoErPlanPuerto saDuJoErPp : saDuJoErPlan.puertos()) {
            if (saDuJoErPp.receptoras().isEmpty()) {
                continue;
            }
            int[][] saDuJoErXy = saDuJoErPp.receptoras().stream().map(saDuJoErR -> new int[]{saDuJoErR.x(), saDuJoErR.y()}).toArray(int[][]::new);
            saDuJoErS.saDuJoErEscribirPosiciones(0, saDuJoErPp.puerto(), saDuJoErXy);
            saDuJoErLog.accept("  Posiciones X/Y puerto " + saDuJoErPp.saDuJoErNumero() + ": " + saDuJoErPp.receptoras().size());
        }
    }

    /** Relee lo que escribe el plan y devuelve las diferencias (vacio = coincide). */
    private List<String> saDuJoErDiferencias(SaDuJoErSesionNovastar saDuJoErS, SaDuJoErPlanSeteo saDuJoErPlan) {
        List<String> saDuJoErDif = new ArrayList<>();
        for (SaDuJoErPlanPuerto saDuJoErPp : saDuJoErPlan.puertos()) {
            SaDuJoErAreaPuerto saDuJoErA = saDuJoErS.saDuJoErLeerAreaPuerto(0, saDuJoErPp.puerto());
            if (saDuJoErA.ancho() != saDuJoErPp.ancho() || saDuJoErA.alto() != saDuJoErPp.alto() || saDuJoErA.x() != saDuJoErPp.x() || saDuJoErA.y() != saDuJoErPp.y()) {
                saDuJoErDif.add("área del puerto " + saDuJoErPp.saDuJoErNumero());
            }
            int[][] saDuJoErXy = saDuJoErS.saDuJoErLeerPosiciones(0, saDuJoErPp.puerto(), saDuJoErPp.receptoras().size());
            for (SaDuJoErPlanReceptora saDuJoErR : saDuJoErPp.receptoras()) {
                if (saDuJoErXy[saDuJoErR.indice()][0] != saDuJoErR.x() || saDuJoErXy[saDuJoErR.indice()][1] != saDuJoErR.y()) {
                    saDuJoErDif.add("posición de la receptora " + (saDuJoErR.indice() + 1) + " del puerto " + saDuJoErPp.saDuJoErNumero());
                }
                int[] saDuJoErCarga = saDuJoErS.saDuJoErLeerCarga(0, saDuJoErPp.puerto(), saDuJoErR.indice());
                if (saDuJoErCarga[0] != saDuJoErR.ancho() || saDuJoErCarga[1] != saDuJoErR.alto()) {
                    saDuJoErDif.add("carga de la receptora " + (saDuJoErR.indice() + 1) + " del puerto " + saDuJoErPp.saDuJoErNumero());
                }
            }
        }
        return saDuJoErDif;
    }

    private static byte[] saDuJoErPrimerBrillo(SaDuJoErSesionNovastar saDuJoErS, SaDuJoErInfoTarjeta saDuJoErInfo) {
        for (SaDuJoErPuertoDetectado saDuJoErD : saDuJoErInfo.detalle()) {
            if (!saDuJoErD.receptoras().isEmpty()) {
                return saDuJoErS.saDuJoErLeerBrillo(0, saDuJoErD.puerto(), 0);
            }
        }
        return new byte[0];
    }

    private static void saDuJoErDormir(long saDuJoErMs) {
        try {
            Thread.sleep(saDuJoErMs);
        } catch (InterruptedException saDuJoErE) {
            Thread.currentThread().interrupt();
        }
    }
}
