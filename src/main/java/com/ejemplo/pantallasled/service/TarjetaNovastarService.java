package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.Gabinete;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
import com.ejemplo.pantallasled.novastar.ConexionNovastar;
import com.ejemplo.pantallasled.novastar.ModelosEmisora;
import com.ejemplo.pantallasled.novastar.NovastarException;
import com.ejemplo.pantallasled.novastar.PuertoSerial;
import com.ejemplo.pantallasled.novastar.SesionNovastar;
import com.ejemplo.pantallasled.novastar.SesionNovastar.AreaPuerto;
import com.ejemplo.pantallasled.novastar.Transporte;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta.PuertoDetectado;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta.ReceptoraDetectada;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo.PlanPuerto;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo.PlanReceptora;
import com.ejemplo.pantallasled.tarjeta.RespaldoTarjeta;
import com.ejemplo.pantallasled.tarjeta.ResultadoSeteo;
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
public class TarjetaNovastarService {

    private static final Logger LOG = LoggerFactory.getLogger(TarjetaNovastarService.class);

    /** Limite de receptoras que se sondean por puerto. */
    static final int MAX_RECEPTORAS = 64;
    /** NovaStar MCTRL300 Specifications V2.4.1, pagina 2: hasta 650.000 pixeles por salida RJ45. */
    static final long MAX_PIXELES_PUERTO_MCTRL300 = 650_000L;

    private final Function<String, Transporte> abrirPuerto;
    private final Path carpetaRespaldos;
    private int esperaGuardadoMs = 5000;
    private int pausaTrasGuardarMs = 1200;
    /** Espera por respuesta en lecturas/escrituras normales (1000 ms, como la libreria probada). */
    private int timeoutMs = 1000;

    @Autowired
    public TarjetaNovastarService() {
        this(PuertoSerial::new, Path.of("respaldos-tarjeta"));
    }

    /** Para pruebas: permite usar una tarjeta simulada y otra carpeta de respaldos. */
    public TarjetaNovastarService(Function<String, Transporte> abrirPuerto, Path carpetaRespaldos) {
        this.abrirPuerto = abrirPuerto;
        this.carpetaRespaldos = carpetaRespaldos;
    }

    void setTiempos(int timeoutMs, int esperaGuardadoMs, int pausaTrasGuardarMs) {
        this.timeoutMs = timeoutMs;
        this.esperaGuardadoMs = esperaGuardadoMs;
        this.pausaTrasGuardarMs = pausaTrasGuardarMs;
    }

    public Path carpetaRespaldos() {
        return carpetaRespaldos.toAbsolutePath();
    }

    /**
     * Copia cada linea que ve el usuario al archivo de registro (registros/led-setup.log), junto a las tramas
     * TX/RX. Asi el registro muestra que operacion se pidio y su resultado, aunque la app se abra sin argumentos.
     */
    private static Consumer<String> conRegistro(String operacion, String puerto, Consumer<String> logUi) {
        LOG.info("[Servicio] Inicio: {} en {}", operacion, puerto);
        return m -> {
            LOG.info("[Servicio] {}", m);
            logUi.accept(m);
        };
    }

    public List<PuertoSerial.Info> listarPuertos() {
        return PuertoSerial.listar();
    }

    // ================================================================== E1: buscar (descubrimiento 0x01000000=00 + lecturas; no cambia la pantalla)

    /** Paso E1: abre el puerto, lee la emisora y sus receptoras, y lo cierra. No escribe configuracion. */
    public synchronized InfoTarjeta buscar(String puerto, Consumer<String> logUi) {
        Consumer<String> log = conRegistro("Buscar tarjeta", puerto, logUi);
        try (SesionNovastar s = abrir(puerto)) {
            return detectar(s, puerto, log);
        }
    }

    private SesionNovastar abrir(String puerto) {
        if (puerto == null || puerto.isBlank()) {
            throw new NovastarException("Elige el puerto USB de la tarjeta.");
        }
        ConexionNovastar c = new ConexionNovastar(abrirPuerto.apply(puerto));
        c.setTimeoutMs(timeoutMs);
        return new SesionNovastar(c);
    }

    InfoTarjeta detectar(SesionNovastar s, String puerto, Consumer<String> log) {
        log.accept("Buscando emisora en " + puerto + "…");
        s.ordenarEmisoras();
        int modelo = s.modeloEmisora(0);
        if (modelo < 0) {
            throw new NovastarException("No respondió ninguna emisora en " + puerto
                    + ". Revisa que esté encendida, que el USB sea el de la emisora y que NovaLCT esté cerrado.");
        }
        int paquete = s.paqueteMaximo(0);
        s.conexion().setMaxLongitud(paquete);
        ModelosEmisora.Modelo catalogo = ModelosEmisora.buscar(modelo);
        String nombre = s.nombreEmisora(0);
        if (nombre == null || nombre.isBlank()) {
            nombre = catalogo.nombre();
        }
        log.accept("Emisora " + nombre + " (código " + modelo + "), " + catalogo.puertos() + " puertos de red.");
        if (s.modeloEmisora(1) >= 0) {
            log.accept("Aviso: hay más de una emisora en cascada. Por ahora la app solo usa la primera.");
        }
        Boolean senal = s.haySenal(0);

        List<PuertoDetectado> detalle = new ArrayList<>();
        double brillo = -1;
        for (int p = 0; p < catalogo.puertos(); p++) {
            AreaPuerto area = s.leerAreaPuerto(0, p);
            List<int[]> encontradas = new ArrayList<>();
            for (int i = 0; i < MAX_RECEPTORAS; i++) {
                int m = s.modeloReceptora(0, p, i);
                if (m == 0) {
                    m = s.modeloReceptora(0, p, i);   // segundo intento: un fallo suelto no corta la busqueda
                }
                if (m == 0) {
                    break;
                }
                int[] carga = s.leerCarga(0, p, i);
                encontradas.add(new int[]{m, carga[0], carga[1]});
            }
            int[][] xy = s.leerPosiciones(0, p, encontradas.size());
            List<ReceptoraDetectada> receptoras = new ArrayList<>();
            for (int i = 0; i < encontradas.size(); i++) {
                int[] e = encontradas.get(i);
                receptoras.add(new ReceptoraDetectada(i, e[0], e[1], e[2], xy[i][0], xy[i][1]));
            }
            if (brillo < 0 && !receptoras.isEmpty()) {
                brillo = Math.round((s.leerBrillo(0, p, 0)[0] & 0xFF) * 10000.0 / 255) / 100.0;
            }
            log.accept("Puerto " + (p + 1) + ": " + receptoras.size() + (receptoras.size() == 1 ? " receptora" : " receptoras")
                    + (receptoras.isEmpty() ? "" : " de " + receptoras.get(0).ancho() + "×" + receptoras.get(0).alto() + " px"));
            detalle.add(new PuertoDetectado(p, area.ancho(), area.alto(), area.x(), area.y(), List.copyOf(receptoras)));
        }
        return new InfoTarjeta(puerto, modelo, nombre, catalogo.puertos(), paquete, senal, brillo, List.copyOf(detalle));
    }

    // ================================================================== E2: plan (no toca la tarjeta)

    /** Arma lo que se escribiria a partir del recorrido del proyecto y lo compara con lo detectado. */
    public PlanSeteo planificar(ResultadoPantalla r, InfoTarjeta info) {
        List<String> errores = new ArrayList<>();
        List<String> avisos = new ArrayList<>();
        Map<Integer, List<Gabinete>> porPuerto = new TreeMap<>();
        for (Gabinete g : r.recorrido()) {
            porPuerto.computeIfAbsent(g.puerto() - 1, k -> new ArrayList<>()).add(g);
        }
        int ultimoUsado = porPuerto.isEmpty() ? 0 : ((TreeMap<Integer, List<Gabinete>>) porPuerto).lastKey() + 1;
        int puertos = info != null ? info.puertos() : Math.max(1, ultimoUsado);

        if (info == null) {
            errores.add("Primero busca la tarjeta en el paso 1.");
        }
        if (r.tieneErrores()) {
            errores.add("El proyecto tiene errores en la revisión. Corrígelos antes de setear.");
        }
        if (ultimoUsado > puertos) {
            errores.add("El proyecto usa " + ultimoUsado + " puertos y la emisora tiene " + puertos + ".");
        }

        List<PlanPuerto> plan = new ArrayList<>();
        for (int p = 0; p < puertos; p++) {
            List<Gabinete> gs = porPuerto.getOrDefault(p, List.of());
            if (gs.isEmpty()) {
                plan.add(new PlanPuerto(p, 0, 0, 0, 0, List.of()));
                continue;
            }
            gs.sort(Comparator.comparingInt(Gabinete::orden));
            int ox = gs.stream().mapToInt(Gabinete::x).min().orElse(0);
            int oy = gs.stream().mapToInt(Gabinete::y).min().orElse(0);
            int fx = gs.stream().mapToInt(g -> g.x() + g.anchoPx()).max().orElse(0);
            int fy = gs.stream().mapToInt(g -> g.y() + g.altoPx()).max().orElse(0);
            List<PlanReceptora> rs = new ArrayList<>();
            for (int i = 0; i < gs.size(); i++) {
                Gabinete g = gs.get(i);
                rs.add(new PlanReceptora(i, g.x() - ox, g.y() - oy, g.anchoPx(), g.altoPx(),
                        g.etiqueta() + " (" + g.ubicacion() + ")"));
            }
            if (fx > 0xFFFF || fy > 0xFFFF) {
                errores.add("Puerto " + (p + 1) + ": la pantalla es demasiado grande para la emisora.");
            }
            plan.add(new PlanPuerto(p, fx - ox, fy - oy, ox, oy, List.copyOf(rs)));
        }

        if (info != null) {
            int[] detectadas = info.receptorasPorPuerto();
            for (PlanPuerto pp : plan) {
                int esperadas = pp.receptoras().size();
                int hay = pp.puerto() < detectadas.length ? detectadas[pp.puerto()] : 0;
                if (hay < esperadas) {
                    errores.add("Puerto " + pp.numero() + ": el proyecto tiene " + esperadas + " gabinetes pero respondieron "
                            + hay + " receptoras. Revisa cables de red y energía, y vuelve a buscar la tarjeta.");
                } else if (hay > esperadas) {
                    errores.add("Puerto " + pp.numero() + ": respondieron " + hay + " receptoras y el proyecto tiene "
                            + esperadas + " gabinetes. Ajusta el proyecto para que coincida.");
                } else {
                    PuertoDetectado d = info.detalle().get(pp.puerto());
                    for (PlanReceptora pr : pp.receptoras()) {
                        ReceptoraDetectada rd = d.receptoras().get(pr.indice());
                        if (rd.ancho() != pr.ancho() || rd.alto() != pr.alto()) {
                            avisos.add("Puerto " + pp.numero() + ", receptora " + (pr.indice() + 1) + ": su carga cambiará de "
                                    + rd.ancho() + "×" + rd.alto() + " a " + pr.ancho() + "×" + pr.alto()
                                    + " px. Revisa que el gabinete del proyecto sea el correcto.");
                        }
                    }
                }
            }
        }

        if (info != null) {
            errores.addAll(erroresCapacidad(plan, info.modelo()));
        }
        boolean probado = esCasoProbado(plan, info);
        if (!probado) {
            avisos.add("Configuración NO probada en hardware: el caso probado es MCTRL300, 1 receptora de 128×128"
                    + " en el puerto 1 y origen 0,0."
                    + " Varias receptoras, zigzag entre ellas y figuras están pendientes de prueba.");
        }
        avisos.add("NovaLCT puede seguir mostrando el dibujo anterior en su pantalla de configuración:"
                + " la app cambia la imagen real de la tarjeta, no el dibujo de NovaLCT.");
        return new PlanSeteo(List.copyOf(plan), List.copyOf(errores), List.copyOf(avisos), probado);
    }

    public static boolean esCasoProbado(List<PlanPuerto> plan, InfoTarjeta info) {
        if (info == null || info.modelo() != 1 || info.puertos() != 2 || plan.size() != 2
                || plan.get(0).receptoras().size() != 1 || !plan.get(1).receptoras().isEmpty()) {
            return false;
        }
        PlanPuerto p = plan.get(0);
        PlanReceptora r = p.receptoras().get(0);
        return p.puerto() == 0 && p.ancho() == 128 && p.alto() == 128 && p.x() == 0 && p.y() == 0
                && r.indice() == 0 && r.ancho() == 128 && r.alto() == 128 && r.x() == 0 && r.y() == 0
                && plan.get(1).ancho() == 0 && plan.get(1).alto() == 0;
    }

    /** Limita el rectangulo enviado por este protocolo, no solo la suma de gabinetes ocupados. */
    public static List<String> erroresCapacidad(List<PlanPuerto> puertos, int modelo) {
        if (modelo != 1) {
            return List.of();   // no se presupone la capacidad de otros modelos
        }
        List<String> errores = new ArrayList<>();
        for (PlanPuerto p : puertos) {
            long pixeles = (long) p.ancho() * p.alto();
            if (pixeles > MAX_PIXELES_PUERTO_MCTRL300) {
                errores.add("Puerto " + p.numero() + ": el área enviada de " + p.ancho() + "×" + p.alto()
                        + " ocupa " + pixeles + " píxeles y supera los " + MAX_PIXELES_PUERTO_MCTRL300
                        + " por puerto de la MCTRL300. Reduce el área o reparte la pantalla entre puertos.");
            }
        }
        return List.copyOf(errores);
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
    public PlanSeteo planificarSimulado(ResultadoPantalla r, InfoTarjeta info, int indiceReal) {
        List<String> errores = new ArrayList<>();
        List<String> avisos = new ArrayList<>();
        if (info == null) {
            return new PlanSeteo(List.of(), List.of("Primero busca la tarjeta en el paso 1."), List.of(), false);
        }
        if (info.totalReceptoras() != 1) {
            errores.add("El modo simulación necesita exactamente 1 receptora conectada; respondieron "
                    + info.totalReceptoras() + ".");
        }
        if (r.tieneErrores()) {
            errores.add("El proyecto tiene errores en la revisión. Corrígelos antes de setear.");
        }
        List<Gabinete> recorrido = r.recorrido();
        if (indiceReal < 0 || indiceReal >= recorrido.size()) {
            errores.add("Elige cuál gabinete de la figura es el real.");
            return new PlanSeteo(List.of(), List.copyOf(errores), List.of(), false);
        }
        int puertoReal = 0;
        ReceptoraDetectada rd = null;
        for (PuertoDetectado d : info.detalle()) {
            if (!d.receptoras().isEmpty()) {
                puertoReal = d.puerto();
                rd = d.receptoras().get(0);
                break;
            }
        }
        Gabinete g = recorrido.get(indiceReal);
        int ox = recorrido.stream().mapToInt(Gabinete::x).min().orElse(0);
        int oy = recorrido.stream().mapToInt(Gabinete::y).min().orElse(0);
        // Los gabinetes irreales posteriores no deben ampliar lo enviado por el unico puerto real.
        // Se conserva el origen de la figura y las X/Y: solo se recorta el borde derecho e inferior.
        int fx = g.x() + g.anchoPx();
        int fy = g.y() + g.altoPx();
        if (fx > 0xFFFF || fy > 0xFFFF) {
            errores.add("La pantalla es demasiado grande para la emisora.");
        }
        List<PlanPuerto> plan = new ArrayList<>();
        for (int p = 0; p < info.puertos(); p++) {
            if (p == puertoReal) {
                plan.add(new PlanPuerto(p, fx - ox, fy - oy, ox, oy, List.of(new PlanReceptora(0, g.x() - ox, g.y() - oy,
                        g.anchoPx(), g.altoPx(), g.etiqueta() + " (" + g.ubicacion() + ") = gabinete REAL"))));
            } else {
                plan.add(new PlanPuerto(p, 0, 0, 0, 0, List.of()));
            }
        }
        if (rd != null && (rd.ancho() != g.anchoPx() || rd.alto() != g.altoPx())) {
            avisos.add("La carga de la receptora real cambiará de " + rd.ancho() + "×" + rd.alto() + " a "
                    + g.anchoPx() + "×" + g.altoPx() + " px. Revisa que el gabinete del proyecto sea el correcto.");
        }
        errores.addAll(erroresCapacidad(plan, info.modelo()));
        avisos.add("SIMULACIÓN: solo " + g.etiqueta() + " es real; los otros " + (recorrido.size() - 1)
                + " gabinetes no existen y no se escriben. El gabinete real debe mostrar SU parte de la figura."
                + " El área enviada se limita hasta el borde del gabinete real."
                + " Esto comprueba la posición X/Y dentro de la figura, no la cadena real de varias receptoras.");
        avisos.add("NovaLCT puede seguir mostrando el dibujo anterior en su pantalla de configuración:"
                + " la app cambia la imagen real de la tarjeta, no el dibujo de NovaLCT.");
        return new PlanSeteo(List.copyOf(plan), List.copyOf(errores), List.copyOf(avisos), false);
    }

    /** Plan que deja la tarjeta como estaba cuando se hizo el respaldo. */
    public static PlanSeteo planDesde(InfoTarjeta info) {
        List<PlanPuerto> puertos = new ArrayList<>();
        for (PuertoDetectado d : info.detalle()) {
            List<PlanReceptora> rs = d.receptoras().stream()
                    .map(r -> new PlanReceptora(r.indice(), r.x(), r.y(), r.ancho(), r.alto(), "Receptora " + (r.indice() + 1)))
                    .toList();
            puertos.add(new PlanPuerto(d.puerto(), d.ancho(), d.alto(), d.x(), d.y(), rs));
        }
        return new PlanSeteo(List.copyOf(puertos), List.of(), List.of(), true);
    }

    // ================================================================== E2: setear

    /**
     * Paso E2. Vuelve a leer la tarjeta, guarda un respaldo, escribe el plan y lo comprueba releyendo.
     * Si algo falla antes de guardar, restaura el respaldo. Guardar en la memoria de la tarjeta es opcional.
     */
    public synchronized ResultadoSeteo setear(String puerto, PlanSeteo plan, boolean guardar,
                                              boolean permitirNoProbado, Consumer<String> logUi) {
        Consumer<String> log = conRegistro("Setear" + (guardar ? " y guardar" : ""), puerto, logUi);
        LOG.info("[Servicio] Plan a escribir:\n{}", plan.describir());
        if (!plan.sePuedeSetear()) {
            return new ResultadoSeteo(false, "No se escribió nada: " + String.join(" ", plan.errores()), null, null, false);
        }
        if (!plan.probado() && !permitirNoProbado) {
            return new ResultadoSeteo(false, "No se escribió nada: esta configuración no está probada y no se marcó"
                    + " \"Permitir configuración no probada\".", null, null, false);
        }
        try (SesionNovastar s = abrir(puerto)) {
            return aplicar(s, puerto, plan, guardar, log, null);
        } catch (NovastarException e) {
            log.accept("Error: " + e.getMessage());
            return new ResultadoSeteo(false, e.getMessage(), null, null, false);
        }
    }

    /**
     * Guarda en la memoria de la tarjeta lo que ya se seteo (paso separado, como en la prueba real: primero
     * se mira la pantalla y despues se guarda). Antes comprueba que la tarjeta siga teniendo el plan.
     */
    public synchronized ResultadoSeteo guardar(String puerto, PlanSeteo plan, Path respaldo, Consumer<String> logUi) {
        Consumer<String> log = conRegistro("Guardar en la tarjeta", puerto, logUi);
        LOG.info("[Servicio] Plan a guardar:\n{}", plan.describir());
        try (SesionNovastar s = abrir(puerto)) {
            s.ordenarEmisoras();
            int modelo = s.modeloEmisora(0);
            if (modelo < 0) {
                throw new NovastarException("No respondió la emisora en " + puerto + ". No se guardó nada.");
            }
            s.conexion().setMaxLongitud(s.paqueteMaximo(0));
            List<String> capacidad = erroresCapacidad(plan.puertos(), modelo);
            if (!capacidad.isEmpty()) {
                throw new NovastarException("No se guardó nada: " + String.join("; ", capacidad));
            }
            List<String> dif = diferencias(s, plan);
            if (!dif.isEmpty()) {
                throw new NovastarException("La tarjeta ya no tiene lo que se seteó (" + String.join("; ", dif)
                        + "). No se guardó nada: vuelve a setear.");
            }
            return guardarYComprobar(s, plan, respaldo, log);
        } catch (NovastarException e) {
            log.accept("Error: " + e.getMessage());
            return new ResultadoSeteo(false, e.getMessage(), respaldo, null, false);
        }
    }

    /** Vuelve a escribir un respaldo (de esta app) en la tarjeta. */
    public synchronized ResultadoSeteo restaurar(String puerto, Path archivo, boolean guardar, Consumer<String> logUi) {
        Consumer<String> log = conRegistro("Restaurar respaldo " + archivo.getFileName() + (guardar ? " y guardar" : ""),
                puerto, logUi);
        try (SesionNovastar s = abrir(puerto)) {
            InfoTarjeta respaldo = RespaldoTarjeta.leer(archivo);
            log.accept("Restaurando " + archivo.getFileName() + "…");
            return aplicar(s, puerto, planDesde(respaldo), guardar, log, respaldo);
        } catch (NovastarException e) {
            log.accept("Error: " + e.getMessage());
            return new ResultadoSeteo(false, e.getMessage(), null, null, false);
        }
    }

    private ResultadoSeteo aplicar(SesionNovastar s, String puerto, PlanSeteo plan, boolean guardar,
                                   Consumer<String> log, InfoTarjeta respaldoOrigen) {
        log.accept("1/6 Volviendo a leer la tarjeta antes de escribir…");
        InfoTarjeta antes = detectar(s, puerto, log);
        if (respaldoOrigen != null && antes.modelo() != respaldoOrigen.modelo()) {
            throw new NovastarException("El respaldo es de otra emisora (" + respaldoOrigen.nombre() + "). No se escribió nada.");
        }
        // La restauracion de un estado existente sigue disponible para recuperacion en RAM.
        // Ningun plan nuevo ni guardado puede eludir el limite del puerto.
        if (respaldoOrigen == null || guardar) {
            List<String> capacidad = erroresCapacidad(plan.puertos(), antes.modelo());
            if (!capacidad.isEmpty()) {
                throw new NovastarException("No se escribió configuración: " + String.join("; ", capacidad));
            }
        }
        int[] hay = antes.receptorasPorPuerto();
        for (PlanPuerto pp : plan.puertos()) {
            int h = pp.puerto() < hay.length ? hay[pp.puerto()] : -1;
            if (h != pp.receptoras().size()) {
                throw new NovastarException("Puerto " + pp.numero() + ": ahora responden " + Math.max(h, 0)
                        + " receptoras y el plan tiene " + pp.receptoras().size() + ". No se escribió nada.");
            }
        }
        if (plan.puertos().size() != antes.puertos()) {
            throw new NovastarException("El plan es para " + plan.puertos().size() + " puertos y la emisora tiene "
                    + antes.puertos() + ". No se escribió nada.");
        }
        byte[] brilloAntes = primerBrillo(s, antes);

        Path archivo = RespaldoTarjeta.guardar(antes, carpetaRespaldos);
        log.accept("2/6 Respaldo guardado: " + archivo.toAbsolutePath());
        PlanSeteo vuelta = planDesde(antes);

        try {
            log.accept("3/6 Escribiendo (solo memoria de trabajo, todavía sin guardar)…");
            escribir(s, plan, antes, log);
            log.accept("4/6 Releyendo para comprobar…");
            List<String> dif = diferencias(s, plan);
            if (!dif.isEmpty()) {
                throw new NovastarException("La relectura no coincide: " + String.join("; ", dif));
            }
            byte[] brilloDespues = primerBrillo(s, antes);
            if (!Arrays.equals(brilloAntes, brilloDespues)) {
                throw new NovastarException("El brillo cambió sin que la app lo escribiera.");
            }
        } catch (RuntimeException e) {
            log.accept("Error: " + e.getMessage());
            log.accept("Volviendo al estado anterior desde el respaldo…");
            boolean revertido = false;
            try {
                escribir(s, vuelta, null, log);
                revertido = diferencias(s, vuelta).isEmpty();
                log.accept(revertido ? "Estado anterior restaurado (no se guardó nada en la tarjeta)."
                        : "La restauración no coincide al releer. Apaga y enciende la pantalla: lo no guardado se pierde.");
            } catch (RuntimeException e2) {
                log.accept("No se pudo restaurar: " + e2.getMessage()
                        + ". Como no se guardó, al apagar y encender la tarjeta vuelve a lo anterior.");
            }
            return new ResultadoSeteo(false, e.getMessage(), archivo, null, revertido);
        }
        log.accept("Escrito y comprobado: la relectura coincide con el plan.");

        if (!guardar) {
            log.accept("Todavía no se guardó en la tarjeta: mira la pantalla y, si está bien, pulsa Guardar en la tarjeta. Si la apagas antes, vuelve a lo anterior.");
            String hecho = respaldoOrigen != null ? "Respaldo restaurado y comprobado." : "Seteo aplicado y comprobado.";
            return new ResultadoSeteo(true, hecho + " Falta guardarlo en la tarjeta.", archivo, null, false);
        }
        return guardarYComprobar(s, plan, archivo, log);
    }

    private ResultadoSeteo guardarYComprobar(SesionNovastar s, PlanSeteo plan, Path archivo, Consumer<String> log) {
        log.accept("5/6 Guardando en la emisora (espera hasta " + esperaGuardadoMs / 1000 + " s)…");
        boolean acuse = s.guardarEmisora(0, esperaGuardadoMs);
        if (acuse) {
            log.accept("La emisora confirmó el guardado.");
        } else {
            log.accept("La emisora NO confirmó el guardado en " + esperaGuardadoMs / 1000 + " s (en la prueba con la app"
                    + " confirmó a los ~1,8 s). El resultado es incierto. No se repite automáticamente: apaga y enciende"
                    + " la pantalla y vuelve a buscar la tarjeta para comprobarlo.");
        }
        dormir(pausaTrasGuardarMs);
        List<String> fallos = new ArrayList<>();
        for (PlanPuerto pp : plan.puertos()) {
            for (PlanReceptora r : pp.receptoras()) {
                try {
                    s.guardarReceptora(0, pp.puerto(), r.indice());
                } catch (NovastarException e) {
                    fallos.add("puerto " + pp.numero() + " receptora " + (r.indice() + 1));
                }
            }
        }
        log.accept(fallos.isEmpty() ? "Receptoras guardadas." : "No confirmaron el guardado: " + String.join(", ", fallos) + ".");
        dormir(pausaTrasGuardarMs);
        log.accept("6/6 Releyendo después de guardar…");
        List<String> dif = diferencias(s, plan);
        if (!dif.isEmpty()) {
            return new ResultadoSeteo(false, "Después de guardar la relectura no coincide: " + String.join("; ", dif)
                    + ". Usa \"Restaurar respaldo\".", archivo, acuse, false);
        }
        String msg = acuse && fallos.isEmpty()
                ? "Seteo aplicado, comprobado y guardado."
                : "Seteo aplicado y comprobado. Guardado INCIERTO: apaga y enciende la pantalla y vuelve a buscar la tarjeta.";
        return new ResultadoSeteo(true, msg, archivo, acuse, false);
    }

    /** Orden probado: carga de receptoras, areas de puerto y despues posiciones X/Y. */
    private void escribir(SesionNovastar s, PlanSeteo plan, InfoTarjeta actual, Consumer<String> log) {
        for (PlanPuerto pp : plan.puertos()) {
            for (PlanReceptora r : pp.receptoras()) {
                ReceptoraDetectada d = actual == null ? null : actual.detalle().get(pp.puerto()).receptoras().get(r.indice());
                if (d == null || d.ancho() != r.ancho() || d.alto() != r.alto()) {
                    s.escribirCarga(0, pp.puerto(), r.indice(), r.ancho(), r.alto());
                    log.accept("  Carga puerto " + pp.numero() + " receptora " + (r.indice() + 1) + ": " + r.ancho() + "×" + r.alto());
                }
            }
        }
        for (PlanPuerto pp : plan.puertos()) {
            s.escribirAreaPuerto(0, new AreaPuerto(pp.puerto(), pp.ancho(), pp.alto(), pp.x(), pp.y()));
            log.accept("  Área puerto " + pp.numero() + ": " + pp.ancho() + "×" + pp.alto() + " en " + pp.x() + "," + pp.y());
        }
        for (PlanPuerto pp : plan.puertos()) {
            if (pp.receptoras().isEmpty()) {
                continue;
            }
            int[][] xy = pp.receptoras().stream().map(r -> new int[]{r.x(), r.y()}).toArray(int[][]::new);
            s.escribirPosiciones(0, pp.puerto(), xy);
            log.accept("  Posiciones X/Y puerto " + pp.numero() + ": " + pp.receptoras().size());
        }
    }

    /** Relee lo que escribe el plan y devuelve las diferencias (vacio = coincide). */
    private List<String> diferencias(SesionNovastar s, PlanSeteo plan) {
        List<String> dif = new ArrayList<>();
        for (PlanPuerto pp : plan.puertos()) {
            AreaPuerto a = s.leerAreaPuerto(0, pp.puerto());
            if (a.ancho() != pp.ancho() || a.alto() != pp.alto() || a.x() != pp.x() || a.y() != pp.y()) {
                dif.add("área del puerto " + pp.numero());
            }
            int[][] xy = s.leerPosiciones(0, pp.puerto(), pp.receptoras().size());
            for (PlanReceptora r : pp.receptoras()) {
                if (xy[r.indice()][0] != r.x() || xy[r.indice()][1] != r.y()) {
                    dif.add("posición de la receptora " + (r.indice() + 1) + " del puerto " + pp.numero());
                }
                int[] carga = s.leerCarga(0, pp.puerto(), r.indice());
                if (carga[0] != r.ancho() || carga[1] != r.alto()) {
                    dif.add("carga de la receptora " + (r.indice() + 1) + " del puerto " + pp.numero());
                }
            }
        }
        return dif;
    }

    private static byte[] primerBrillo(SesionNovastar s, InfoTarjeta info) {
        for (PuertoDetectado d : info.detalle()) {
            if (!d.receptoras().isEmpty()) {
                return s.leerBrillo(0, d.puerto(), 0);
            }
        }
        return new byte[0];
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
