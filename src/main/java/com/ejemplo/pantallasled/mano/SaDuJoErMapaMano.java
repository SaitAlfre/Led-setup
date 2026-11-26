package com.ejemplo.pantallasled.mano;

import com.ejemplo.pantallasled.model.SaDuJoErEsquina;
import com.ejemplo.pantallasled.model.SaDuJoErSentidoCableado;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * El mapa de «Setear a mano», igual que el prototipo HTML aprobado por el usuario (21/11/2026).
 * <p>
 * Es solo un dibujo en memoria: no toca la tarjeta. Reglas:
 * <ul>
 *   <li>La cuadrícula tiene {@code cols × filas} lugares de {@code pw × ph} píxeles. Un lugar puede quedar
 *       <b>vacío</b> (sin gabinete) para formas irregulares.</li>
 *   <li>El cable de red es uno solo por puerto (LAN): <b>nunca salta solo</b>. En Automático, al llegar a un
 *       vacío el cable se corta ahí. Solo «Autocompletar», pulsado a propósito, sigue saltando vacíos.</li>
 *   <li>Cada puerto lleva como máximo 650 000 píxeles. Se mide el rectángulo que se escribe en la emisora
 *       (igual que {@code TarjetaNovastarService.erroresCapacidad}), no solo la suma de gabinetes.</li>
 *   <li>Con el mouse: el usuario elige el puerto y numera; cada puerto tiene su propia cadena.
 *       En Automático: elige en qué puerto empieza; si se llena, sigue en el otro.</li>
 * </ul>
 */
public class SaDuJoErMapaMano {

    public static final long MAX_PX_PUERTO = 650_000;

    public enum SaDuJoErModo { AUTOMATICO, MOUSE }

    /** Un lugar de la cuadrícula: columna (0 = izquierda) y fila (0 = arriba). */
    public record SaDuJoErCelda(int c, int f) {
        boolean saDuJoErVecina(SaDuJoErCelda saDuJoErO) {
            return Math.abs(c - saDuJoErO.c) + Math.abs(f - saDuJoErO.f) == 1;
        }
    }

    /** Las 8 conexiones rápidas, en el mismo orden que NovaLCT y el prototipo. */
    public record SaDuJoErPatron(SaDuJoErEsquina esquina, SaDuJoErSentidoCableado sentido) {
    }

    public static final List<SaDuJoErPatron> PATRONES = List.of(
            new SaDuJoErPatron(SaDuJoErEsquina.ARRIBA_IZQUIERDA, SaDuJoErSentidoCableado.HORIZONTAL),
            new SaDuJoErPatron(SaDuJoErEsquina.ARRIBA_DERECHA, SaDuJoErSentidoCableado.HORIZONTAL),
            new SaDuJoErPatron(SaDuJoErEsquina.ABAJO_IZQUIERDA, SaDuJoErSentidoCableado.HORIZONTAL),
            new SaDuJoErPatron(SaDuJoErEsquina.ABAJO_DERECHA, SaDuJoErSentidoCableado.HORIZONTAL),
            new SaDuJoErPatron(SaDuJoErEsquina.ARRIBA_IZQUIERDA, SaDuJoErSentidoCableado.VERTICAL),
            new SaDuJoErPatron(SaDuJoErEsquina.ARRIBA_DERECHA, SaDuJoErSentidoCableado.VERTICAL),
            new SaDuJoErPatron(SaDuJoErEsquina.ABAJO_IZQUIERDA, SaDuJoErSentidoCableado.VERTICAL),
            new SaDuJoErPatron(SaDuJoErEsquina.ABAJO_DERECHA, SaDuJoErSentidoCableado.VERTICAL));

    /**
     * Resultado de revisar el mapa.
     *
     * @param ruta    todos los gabinetes en orden: primero el tramo del puerto {@code prim}, después el del otro
     * @param nPrim   cuántos de {@code ruta} van al puerto {@code prim}
     * @param saltos  índices i de {@code ruta} donde el cable pasa entre dos gabinetes que no están juntos
     * @param listo   true si se puede setear (todo numerado o vacío, y cada puerto dentro del máximo)
     */
    public record SaDuJoErRevision(List<SaDuJoErCelda> ruta, List<SaDuJoErCelda> activas, List<SaDuJoErCelda> faltan, List<Integer> saltos,
                           int prim, int nPrim, int n1, int n2, long px1, long px2, int capacidad,
                           boolean exceso, boolean noEntra, List<String> bordes, boolean listo) {

        public int saDuJoErPuertoDe(int saDuJoErI) {
            return saDuJoErI < nPrim ? prim : 3 - prim;
        }

        /** Número de receptora dentro de su puerto (empieza en 1). */
        public int saDuJoErOrdenEnPuerto(int saDuJoErI) {
            return saDuJoErI < nPrim ? saDuJoErI + 1 : saDuJoErI - nPrim + 1;
        }
    }

    private record SaDuJoErEstado(List<SaDuJoErCelda> clics, List<SaDuJoErCelda> otro, int pa, Set<SaDuJoErCelda> vacias, Set<SaDuJoErCelda> auto,
                          SaDuJoErModo modo, SaDuJoErEsquina esquina, SaDuJoErSentidoCableado sentido) {
    }

    private int cols = 2;
    private int filas = 2;
    private int pw = 128;
    private int ph = 128;
    private SaDuJoErModo modo = SaDuJoErModo.AUTOMATICO;
    private SaDuJoErEsquina esquina = SaDuJoErEsquina.ABAJO_IZQUIERDA;
    private SaDuJoErSentidoCableado sentido = SaDuJoErSentidoCableado.VERTICAL;
    /** Cadena del puerto elegido ({@code pa}). */
    private List<SaDuJoErCelda> clics = new ArrayList<>();
    /** Cadena del otro puerto. */
    private List<SaDuJoErCelda> otro = new ArrayList<>();
    private int pa = 1;
    private final Set<SaDuJoErCelda> vacias = new LinkedHashSet<>();
    /** Gabinetes que llenó «Autocompletar» (se dibujan en plomo). */
    private final Set<SaDuJoErCelda> auto = new LinkedHashSet<>();
    private final Deque<SaDuJoErEstado> historia = new ArrayDeque<>();

    // ------------------------------------------------------------------ lectura

    public int saDuJoErColumnas() { return cols; }
    public int saDuJoErFilas() { return filas; }
    public int saDuJoErPxAncho() { return pw; }
    public int saDuJoErPxAlto() { return ph; }
    public SaDuJoErModo saDuJoErModo() { return modo; }
    public SaDuJoErEsquina saDuJoErEsquina() { return esquina; }
    public SaDuJoErSentidoCableado saDuJoErSentido() { return sentido; }
    public int saDuJoErPuertoElegido() { return pa; }
    public List<SaDuJoErCelda> saDuJoErCadenaActiva() { return List.copyOf(clics); }
    public boolean saDuJoErEsVacia(SaDuJoErCelda saDuJoErK) { return vacias.contains(saDuJoErK); }
    public Set<SaDuJoErCelda> saDuJoErVacias() { return Set.copyOf(vacias); }
    public boolean saDuJoErEsAutocompletada(SaDuJoErCelda saDuJoErK) { return modo == SaDuJoErModo.MOUSE && auto.contains(saDuJoErK); }
    public int saDuJoErAutocompletadas() { return modo == SaDuJoErModo.MOUSE ? auto.size() : 0; }
    public boolean saDuJoErPuedeDeshacer() { return !historia.isEmpty(); }
    public boolean saDuJoErTieneAlgo() { return !clics.isEmpty() || !otro.isEmpty() || !vacias.isEmpty(); }

    public boolean saDuJoErEnUso(SaDuJoErCelda saDuJoErK) {
        return clics.contains(saDuJoErK) || otro.contains(saDuJoErK);
    }

    public List<SaDuJoErCelda> saDuJoErCadenaPuerto1() {
        return List.copyOf(pa == 1 ? clics : otro);
    }

    public List<SaDuJoErCelda> saDuJoErCadenaPuerto2() {
        return List.copyOf(pa == 2 ? clics : otro);
    }

    public int saDuJoErCapacidadGabinetes() {
        return (int) Math.max(1, MAX_PX_PUERTO / ((long) pw * ph));
    }

    // ------------------------------------------------------------------ recorrido

    /** Orden del cable en zigzag para toda la cuadrícula, sin mirar vacíos. */
    public static List<SaDuJoErCelda> saDuJoErOrden(int saDuJoErCols, int saDuJoErFilas, SaDuJoErEsquina saDuJoErEsquina, SaDuJoErSentidoCableado saDuJoErSentido) {
        List<SaDuJoErCelda> saDuJoErOut = new ArrayList<>();
        boolean saDuJoErIzq = saDuJoErEsquina.saDuJoErEsIzquierda();
        boolean saDuJoErArriba = !saDuJoErEsquina.saDuJoErEsAbajo();
        if (saDuJoErSentido == SaDuJoErSentidoCableado.VERTICAL) {
            for (int saDuJoErC = 0; saDuJoErC < saDuJoErCols; saDuJoErC++) {
                int saDuJoErCol = saDuJoErIzq ? saDuJoErC : saDuJoErCols - 1 - saDuJoErC;
                for (int saDuJoErF = 0; saDuJoErF < saDuJoErFilas; saDuJoErF++) {
                    boolean saDuJoErSube = (saDuJoErC % 2 == 0) != saDuJoErArriba;
                    saDuJoErOut.add(new SaDuJoErCelda(saDuJoErCol, saDuJoErSube ? saDuJoErFilas - 1 - saDuJoErF : saDuJoErF));
                }
            }
        } else {
            for (int saDuJoErF = 0; saDuJoErF < saDuJoErFilas; saDuJoErF++) {
                int saDuJoErFila = saDuJoErArriba ? saDuJoErF : saDuJoErFilas - 1 - saDuJoErF;
                for (int saDuJoErC = 0; saDuJoErC < saDuJoErCols; saDuJoErC++) {
                    boolean saDuJoErDer = (saDuJoErF % 2 == 0) == saDuJoErIzq;
                    saDuJoErOut.add(new SaDuJoErCelda(saDuJoErDer ? saDuJoErC : saDuJoErCols - 1 - saDuJoErC, saDuJoErFila));
                }
            }
        }
        return saDuJoErOut;
    }

    /** Lugares con gabinete, de arriba hacia abajo y de izquierda a derecha. */
    public List<SaDuJoErCelda> saDuJoErActivas() {
        List<SaDuJoErCelda> saDuJoErOut = new ArrayList<>();
        for (int saDuJoErF = 0; saDuJoErF < filas; saDuJoErF++) {
            for (int saDuJoErC = 0; saDuJoErC < cols; saDuJoErC++) {
                SaDuJoErCelda saDuJoErK = new SaDuJoErCelda(saDuJoErC, saDuJoErF);
                if (!vacias.contains(saDuJoErK)) {
                    saDuJoErOut.add(saDuJoErK);
                }
            }
        }
        return saDuJoErOut;
    }

    /** El patrón saltando vacíos (solo lo usa Autocompletar). */
    private List<SaDuJoErCelda> saDuJoErRutaPatron(SaDuJoErPatron saDuJoErP) {
        return saDuJoErOrden(cols, filas, saDuJoErP.esquina(), saDuJoErP.sentido()).stream().filter(saDuJoErK -> !vacias.contains(saDuJoErK)).toList();
    }

    /** El cable es uno solo: al llegar a un vacío se corta ahí. */
    public List<SaDuJoErCelda> saDuJoErRutaCable(SaDuJoErEsquina saDuJoErE, SaDuJoErSentidoCableado saDuJoErS) {
        List<SaDuJoErCelda> saDuJoErOut = new ArrayList<>();
        for (SaDuJoErCelda saDuJoErK : saDuJoErOrden(cols, filas, saDuJoErE, saDuJoErS)) {
            if (vacias.contains(saDuJoErK)) {
                break;
            }
            saDuJoErOut.add(saDuJoErK);
        }
        return saDuJoErOut;
    }

    public List<SaDuJoErCelda> saDuJoErRuta() {
        if (modo == SaDuJoErModo.MOUSE) {
            List<SaDuJoErCelda> saDuJoErR = new ArrayList<>(pa == 1 ? clics : otro);
            saDuJoErR.addAll(pa == 1 ? otro : clics);
            return saDuJoErR;
        }
        return saDuJoErRutaCable(esquina, sentido);
    }

    /** Área del rectángulo que la emisora recibe para estos gabinetes (lo que limita el puerto). */
    public long saDuJoErArea(List<SaDuJoErCelda> saDuJoErGs) {
        if (saDuJoErGs.isEmpty()) {
            return 0;
        }
        int saDuJoErC0 = Integer.MAX_VALUE, saDuJoErF0 = Integer.MAX_VALUE, saDuJoErC1 = -1, saDuJoErF1 = -1;
        for (SaDuJoErCelda saDuJoErK : saDuJoErGs) {
            saDuJoErC0 = Math.min(saDuJoErC0, saDuJoErK.c);
            saDuJoErF0 = Math.min(saDuJoErF0, saDuJoErK.f);
            saDuJoErC1 = Math.max(saDuJoErC1, saDuJoErK.c);
            saDuJoErF1 = Math.max(saDuJoErF1, saDuJoErK.f);
        }
        return (long) (saDuJoErC1 - saDuJoErC0 + 1) * pw * (long) (saDuJoErF1 - saDuJoErF0 + 1) * ph;
    }

    public SaDuJoErRevision saDuJoErRevisar() {
        List<SaDuJoErCelda> saDuJoErRuta = saDuJoErRuta();
        List<SaDuJoErCelda> saDuJoErAct = saDuJoErActivas();
        List<SaDuJoErCelda> saDuJoErFaltan = saDuJoErAct.stream().filter(saDuJoErK -> !saDuJoErRuta.contains(saDuJoErK)).toList();
        int saDuJoErPrim;
        int saDuJoErNPrim;
        if (modo == SaDuJoErModo.MOUSE) {
            saDuJoErPrim = 1;
            saDuJoErNPrim = (pa == 1 ? clics : otro).size();
        } else {
            saDuJoErPrim = pa;
            // El primer puerto se llena siguiendo el cable mientras su rectángulo entre en 650 000 px.
            saDuJoErNPrim = 0;
            while (saDuJoErNPrim < saDuJoErRuta.size() && saDuJoErArea(saDuJoErRuta.subList(0, saDuJoErNPrim + 1)) <= MAX_PX_PUERTO) {
                saDuJoErNPrim++;
            }
        }
        List<SaDuJoErCelda> saDuJoErPrimero = saDuJoErRuta.subList(0, saDuJoErNPrim);
        List<SaDuJoErCelda> saDuJoErSegundo = saDuJoErRuta.subList(saDuJoErNPrim, saDuJoErRuta.size());
        long saDuJoErAPrim = saDuJoErArea(saDuJoErPrimero);
        long saDuJoErASeg = saDuJoErArea(saDuJoErSegundo);
        int saDuJoErN1 = saDuJoErPrim == 1 ? saDuJoErPrimero.size() : saDuJoErSegundo.size();
        int saDuJoErN2 = saDuJoErPrim == 1 ? saDuJoErSegundo.size() : saDuJoErPrimero.size();
        long saDuJoErPx1 = saDuJoErPrim == 1 ? saDuJoErAPrim : saDuJoErASeg;
        long saDuJoErPx2 = saDuJoErPrim == 1 ? saDuJoErASeg : saDuJoErAPrim;
        boolean saDuJoErNoEntra = modo == SaDuJoErModo.AUTOMATICO && (saDuJoErASeg > MAX_PX_PUERTO || (saDuJoErNPrim == 0 && !saDuJoErRuta.isEmpty()));
        boolean saDuJoErExceso = saDuJoErPx1 > MAX_PX_PUERTO || saDuJoErPx2 > MAX_PX_PUERTO || saDuJoErNoEntra;
        List<Integer> saDuJoErSaltos = new ArrayList<>();
        for (int saDuJoErI = 1; saDuJoErI < saDuJoErRuta.size(); saDuJoErI++) {
            if (saDuJoErI != saDuJoErNPrim && !saDuJoErRuta.get(saDuJoErI).saDuJoErVecina(saDuJoErRuta.get(saDuJoErI - 1))) {
                saDuJoErSaltos.add(saDuJoErI);
            }
        }
        List<String> saDuJoErBordes = new ArrayList<>();
        if (!saDuJoErAct.isEmpty()) {
            if (saDuJoErAct.stream().noneMatch(saDuJoErK -> saDuJoErK.f == 0)) saDuJoErBordes.add("la fila de arriba");
            if (filas > 1 && saDuJoErAct.stream().noneMatch(saDuJoErK -> saDuJoErK.f == filas - 1)) saDuJoErBordes.add("la fila de abajo");
            if (saDuJoErAct.stream().noneMatch(saDuJoErK -> saDuJoErK.c == 0)) saDuJoErBordes.add("la columna izquierda");
            if (cols > 1 && saDuJoErAct.stream().noneMatch(saDuJoErK -> saDuJoErK.c == cols - 1)) saDuJoErBordes.add("la columna derecha");
        }
        boolean saDuJoErListo = !saDuJoErAct.isEmpty() && saDuJoErFaltan.isEmpty() && !saDuJoErExceso;
        return new SaDuJoErRevision(List.copyOf(saDuJoErRuta), saDuJoErAct, saDuJoErFaltan, List.copyOf(saDuJoErSaltos), saDuJoErPrim, saDuJoErNPrim, saDuJoErN1, saDuJoErN2, saDuJoErPx1, saDuJoErPx2,
                saDuJoErCapacidadGabinetes(), saDuJoErExceso, saDuJoErNoEntra, List.copyOf(saDuJoErBordes), saDuJoErListo);
    }

    // ------------------------------------------------------------------ cambios

    private void saDuJoErGuardarHistoria() {
        historia.push(new SaDuJoErEstado(List.copyOf(clics), List.copyOf(otro), pa, Set.copyOf(vacias), Set.copyOf(auto),
                modo, esquina, sentido));
        while (historia.size() > 200) {
            historia.removeLast();
        }
    }

    public boolean saDuJoErDeshacer() {
        if (historia.isEmpty()) {
            return false;
        }
        SaDuJoErEstado saDuJoErE = historia.pop();
        clics = new ArrayList<>(saDuJoErE.clics());
        otro = new ArrayList<>(saDuJoErE.otro());
        pa = saDuJoErE.pa();
        vacias.clear();
        vacias.addAll(saDuJoErE.vacias());
        auto.clear();
        auto.addAll(saDuJoErE.auto());
        modo = saDuJoErE.modo();
        esquina = saDuJoErE.esquina();
        sentido = saDuJoErE.sentido();
        return true;
    }

    private void saDuJoErPodarAuto() {
        auto.removeIf(saDuJoErK -> !saDuJoErEnUso(saDuJoErK));
    }

    public void saDuJoErTamano(int saDuJoErNuevasCols, int saDuJoErNuevasFilas, int saDuJoErNuevoPw, int saDuJoErNuevoPh) {
        saDuJoErNuevasCols = Math.max(1, Math.min(32, saDuJoErNuevasCols));
        saDuJoErNuevasFilas = Math.max(1, Math.min(32, saDuJoErNuevasFilas));
        saDuJoErNuevoPw = Math.max(8, Math.min(1024, saDuJoErNuevoPw));
        saDuJoErNuevoPh = Math.max(8, Math.min(1024, saDuJoErNuevoPh));
        if (saDuJoErNuevasCols == cols && saDuJoErNuevasFilas == filas && saDuJoErNuevoPw == pw && saDuJoErNuevoPh == ph) {
            return;
        }
        saDuJoErGuardarHistoria();
        cols = saDuJoErNuevasCols;
        filas = saDuJoErNuevasFilas;
        pw = saDuJoErNuevoPw;
        ph = saDuJoErNuevoPh;
        saDuJoErCortarFuera(clics);
        saDuJoErCortarFuera(otro);
        vacias.removeIf(this::saDuJoErFuera);
        saDuJoErPodarAuto();
    }

    private boolean saDuJoErFuera(SaDuJoErCelda saDuJoErK) {
        return saDuJoErK.c >= cols || saDuJoErK.f >= filas;
    }

    /** Si un gabinete quedó fuera de la cuadrícula, el cable se corta ahí (lo que sigue ya no está conectado). */
    private void saDuJoErCortarFuera(List<SaDuJoErCelda> saDuJoErCadena) {
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErCadena.size(); saDuJoErI++) {
            if (saDuJoErFuera(saDuJoErCadena.get(saDuJoErI))) {
                saDuJoErCadena.subList(saDuJoErI, saDuJoErCadena.size()).clear();
                return;
            }
        }
    }

    public void saDuJoErModo(SaDuJoErModo saDuJoErNuevo) {
        if (saDuJoErNuevo != modo) {
            saDuJoErGuardarHistoria();
            modo = saDuJoErNuevo;
        }
    }

    /** Puerto donde se numera (mouse) o donde empieza la pantalla (automático). */
    public void saDuJoErElegirPuerto(int saDuJoErN) {
        if (saDuJoErN == pa || (saDuJoErN != 1 && saDuJoErN != 2)) {
            return;
        }
        saDuJoErGuardarHistoria();
        List<SaDuJoErCelda> saDuJoErT = clics;
        clics = otro;
        otro = saDuJoErT;
        pa = saDuJoErN;
    }

    /**
     * Conexión rápida. En Automático elige el patrón; con el mouse llena la cadena con el patrón, cortándose en el
     * primer vacío. Si el puerto 1 se pasa del máximo, lo que sobra pasa al puerto 2.
     *
     * @return cuántos gabinetes pasaron al puerto 2
     */
    public int saDuJoErPatron(SaDuJoErPatron saDuJoErP) {
        saDuJoErGuardarHistoria();
        if (modo == SaDuJoErModo.AUTOMATICO) {
            esquina = saDuJoErP.esquina();
            sentido = saDuJoErP.sentido();
            return 0;
        }
        pa = 1;
        otro = new ArrayList<>();
        clics = new ArrayList<>(saDuJoErRutaCable(saDuJoErP.esquina(), saDuJoErP.sentido()));
        auto.clear();
        return saDuJoErRepartir();
    }

    /** Clic izquierdo con el mouse: numera el lugar si está libre. */
    public boolean saDuJoErNumerar(SaDuJoErCelda saDuJoErK) {
        if (!saDuJoErDentro(saDuJoErK) || vacias.contains(saDuJoErK) || saDuJoErEnUso(saDuJoErK)) {
            return false;
        }
        saDuJoErGuardarHistoria();
        clics.add(saDuJoErK);
        return true;
    }

    /** Al arrastrar: igual que numerar, pero sin nueva entrada de historia (un arrastre se deshace de una vez). */
    public boolean saDuJoErNumerarArrastrando(SaDuJoErCelda saDuJoErK) {
        if (!saDuJoErDentro(saDuJoErK) || vacias.contains(saDuJoErK) || saDuJoErEnUso(saDuJoErK)) {
            return false;
        }
        clics.add(saDuJoErK);
        return true;
    }

    /** Flechas: sigue desde el último del puerto elegido. Devuelve un mensaje si no se pudo, o null. */
    public String saDuJoErFlecha(int saDuJoErDc, int saDuJoErDf) {
        if (clics.isEmpty()) {
            return "Primero haz clic donde entra el cable del puerto " + pa + ".";
        }
        SaDuJoErCelda saDuJoErU = clics.get(clics.size() - 1);
        SaDuJoErCelda saDuJoErN = new SaDuJoErCelda(saDuJoErU.c + saDuJoErDc, saDuJoErU.f + saDuJoErDf);
        if (!saDuJoErDentro(saDuJoErN)) return "Ahí no hay gabinete.";
        if (vacias.contains(saDuJoErN)) return "Ese lugar está vacío.";
        if (saDuJoErEnUso(saDuJoErN)) return "Ese gabinete ya tiene número.";
        saDuJoErGuardarHistoria();
        clics.add(saDuJoErN);
        return null;
    }

    public boolean saDuJoErQuitarUltimo() {
        if (clics.isEmpty()) {
            return false;
        }
        saDuJoErGuardarHistoria();
        clics.remove(clics.size() - 1);
        saDuJoErPodarAuto();
        return true;
    }

    /**
     * Clic derecho con el mouse. Sobre un gabinete numerado corta el cable ahí: se borran ese y todos los que
     * siguen en su puerto (borrar el primero borra todo el puerto). Sobre un lugar sin número lo deja vacío; sobre
     * un vacío, lo quita.
     *
     * @return cuántos gabinetes se borraron (0 si se marcó o quitó un vacío)
     */
    public int saDuJoErClicDerecho(SaDuJoErCelda saDuJoErK) {
        if (!saDuJoErDentro(saDuJoErK)) {
            return 0;
        }
        if (vacias.contains(saDuJoErK)) {
            saDuJoErGuardarHistoria();
            vacias.remove(saDuJoErK);
            return 0;
        }
        if (!clics.contains(saDuJoErK) && otro.contains(saDuJoErK)) {
            List<SaDuJoErCelda> saDuJoErT = clics;
            clics = otro;
            otro = saDuJoErT;
            pa = 3 - pa;
        }
        int saDuJoErI = clics.indexOf(saDuJoErK);
        if (saDuJoErI < 0) {
            saDuJoErGuardarHistoria();
            vacias.add(saDuJoErK);
            return 0;
        }
        saDuJoErGuardarHistoria();
        int saDuJoErQuitados = clics.size() - saDuJoErI;
        clics.subList(saDuJoErI, clics.size()).clear();
        saDuJoErPodarAuto();
        return saDuJoErQuitados;
    }

    /**
     * Clic en Automático: marca o quita un vacío. Si el vacío corta el cable antes del final, se pasa a «Con el
     * mouse» con el tramo que queda (el cable no salta solo).
     *
     * @return true si se pasó a «Con el mouse»
     */
    public boolean saDuJoErVacioEnAutomatico(SaDuJoErCelda saDuJoErK, boolean saDuJoErMarcar) {
        if (!saDuJoErDentro(saDuJoErK) || vacias.contains(saDuJoErK) == saDuJoErMarcar) {
            return false;
        }
        saDuJoErGuardarHistoria();
        if (saDuJoErMarcar) vacias.add(saDuJoErK); else vacias.remove(saDuJoErK);
        return saDuJoErCortarSiHaceFalta();
    }

    /** Al apretar el mouse en Automático: marca o quita un vacío; el corte se revisa al soltar. */
    public boolean saDuJoErVacioPresionar(SaDuJoErCelda saDuJoErK, boolean saDuJoErMarcar) {
        if (!saDuJoErDentro(saDuJoErK) || vacias.contains(saDuJoErK) == saDuJoErMarcar) {
            return false;
        }
        saDuJoErGuardarHistoria();
        if (saDuJoErMarcar) vacias.add(saDuJoErK); else vacias.remove(saDuJoErK);
        return true;
    }

    /** Lo mismo al arrastrar (sin nueva historia; el corte se revisa al soltar). */
    public boolean saDuJoErVacioArrastrando(SaDuJoErCelda saDuJoErK, boolean saDuJoErMarcar) {
        if (!saDuJoErDentro(saDuJoErK) || vacias.contains(saDuJoErK) == saDuJoErMarcar || (saDuJoErMarcar && modo == SaDuJoErModo.MOUSE && saDuJoErEnUso(saDuJoErK))) {
            return false;
        }
        if (saDuJoErMarcar) vacias.add(saDuJoErK); else vacias.remove(saDuJoErK);
        return true;
    }

    /** Llamar al soltar el mouse en Automático. */
    public boolean saDuJoErCortarSiHaceFalta() {
        if (modo != SaDuJoErModo.AUTOMATICO) {
            return false;
        }
        List<SaDuJoErCelda> saDuJoErR = saDuJoErRutaCable(esquina, sentido);
        if (saDuJoErR.size() >= saDuJoErActivas().size()) {
            return false;
        }
        modo = SaDuJoErModo.MOUSE;
        List<SaDuJoErCelda> saDuJoErTramo = new ArrayList<>(saDuJoErR);
        auto.clear();
        if (pa == 1) {
            clics = saDuJoErTramo;
            otro = new ArrayList<>();
            saDuJoErRepartir();
        } else {
            clics = saDuJoErTramo;     // el tramo es del puerto 2 (donde empezaba la pantalla)
            otro = new ArrayList<>();
        }
        return true;
    }

    public void saDuJoErReiniciar() {
        saDuJoErGuardarHistoria();
        clics = new ArrayList<>();
        otro = new ArrayList<>();
        pa = 1;
        vacias.clear();
        auto.clear();
    }

    /** Lo que leyó «Buscar»: tamaño de la receptora y N gabinetes en una fila (o el rectángulo que ya había). */
    public void saDuJoErTraer(int saDuJoErReceptoras, int saDuJoErAnchoPx, int saDuJoErAltoPx) {
        saDuJoErGuardarHistoria();
        pw = saDuJoErAnchoPx;
        ph = saDuJoErAltoPx;
        if (cols * filas != saDuJoErReceptoras) {
            cols = Math.max(1, saDuJoErReceptoras);
            filas = 1;
        }
        vacias.clear();
        auto.clear();
        otro = new ArrayList<>();
        pa = 1;
        clics = modo == SaDuJoErModo.MOUSE ? new ArrayList<>(saDuJoErOrden(cols, filas, esquina, sentido)) : new ArrayList<>();
    }

    /** Carga un mapa completo (archivo). Queda «Con el mouse» con las cadenas tal cual. */
    public void saDuJoErCargar(int saDuJoErNCols, int saDuJoErNFilas, int saDuJoErNPw, int saDuJoErNPh, Set<SaDuJoErCelda> saDuJoErNVacias, List<SaDuJoErCelda> saDuJoErP1, List<SaDuJoErCelda> saDuJoErP2) {
        saDuJoErGuardarHistoria();
        cols = saDuJoErNCols;
        filas = saDuJoErNFilas;
        pw = saDuJoErNPw;
        ph = saDuJoErNPh;
        vacias.clear();
        vacias.addAll(saDuJoErNVacias);
        auto.clear();
        modo = SaDuJoErModo.MOUSE;
        pa = 1;
        clics = new ArrayList<>(saDuJoErP1);
        otro = new ArrayList<>(saDuJoErP2);
    }

    /**
     * Autocompletar: sigue el zigzag en el puerto elegido, saltando vacíos y lo que ya es del otro puerto. Si lo
     * hecho coincide con el comienzo de una conexión rápida, la termina; si no, sigue la línea en curso y luego las
     * siguientes alternando sentido. Si el puerto 1 se llena, lo que sobra pasa al puerto 2.
     *
     * @return {agregados, pasadosAlPuerto2}, o null si no había nada que hacer
     */
    public int[] saDuJoErAutocompletar() {
        if (modo != SaDuJoErModo.MOUSE || clics.isEmpty() || saDuJoErRevisar().faltan().isEmpty()) {
            return null;
        }
        saDuJoErGuardarHistoria();
        int saDuJoErAntes = clics.size();
        List<SaDuJoErCelda> saDuJoErEncontrado = null;
        for (SaDuJoErPatron saDuJoErP : PATRONES) {
            List<SaDuJoErCelda> saDuJoErRu = saDuJoErRutaPatron(saDuJoErP).stream().filter(saDuJoErK -> !otro.contains(saDuJoErK)).toList();
            boolean saDuJoErCoincide = saDuJoErRu.size() >= clics.size();
            for (int saDuJoErI = 0; saDuJoErCoincide && saDuJoErI < clics.size(); saDuJoErI++) {
                saDuJoErCoincide = saDuJoErRu.get(saDuJoErI).equals(clics.get(saDuJoErI));
            }
            if (saDuJoErCoincide) {
                saDuJoErEncontrado = saDuJoErRu;
                break;
            }
        }
        if (saDuJoErEncontrado != null) {
            clics = new ArrayList<>(saDuJoErEncontrado);
        } else {
            saDuJoErSeguirZigzag();
        }
        for (int saDuJoErI = saDuJoErAntes; saDuJoErI < clics.size(); saDuJoErI++) {
            auto.add(clics.get(saDuJoErI));
        }
        int saDuJoErPasan = saDuJoErRepartir();
        return new int[]{clics.size() + saDuJoErPasan - saDuJoErAntes, saDuJoErPasan};
    }

    private void saDuJoErSeguirZigzag() {
        SaDuJoErCelda saDuJoErUlt = clics.get(clics.size() - 1);
        SaDuJoErCelda saDuJoErPen = clics.size() > 1 ? clics.get(clics.size() - 2) : null;
        boolean saDuJoErHoriz = saDuJoErPen == null || saDuJoErPen.f == saDuJoErUlt.f;
        int saDuJoErNLineas = saDuJoErHoriz ? filas : cols;
        int saDuJoErDir = saDuJoErPen == null ? 1 : Integer.signum(saDuJoErEje(saDuJoErUlt, saDuJoErHoriz) - saDuJoErEje(saDuJoErPen, saDuJoErHoriz));
        if (saDuJoErDir == 0) saDuJoErDir = 1;
        int saDuJoErL0 = saDuJoErLinea(saDuJoErUlt, saDuJoErHoriz);
        saDuJoErTomar(saDuJoErL0, saDuJoErDir, saDuJoErEje(saDuJoErUlt, saDuJoErHoriz), saDuJoErHoriz);
        int saDuJoErCambio = 0;
        for (int saDuJoErI = clics.size() - 1; saDuJoErI > 0 && saDuJoErCambio == 0; saDuJoErI--) {
            saDuJoErCambio = Integer.signum(saDuJoErLinea(clics.get(saDuJoErI), saDuJoErHoriz) - saDuJoErLinea(clics.get(saDuJoErI - 1), saDuJoErHoriz));
        }
        int saDuJoErPaso = saDuJoErCambio != 0 ? saDuJoErCambio : (saDuJoErLadoRestante(saDuJoErL0, 1, saDuJoErHoriz) >= saDuJoErLadoRestante(saDuJoErL0, -1, saDuJoErHoriz) ? 1 : -1);
        for (int saDuJoErSt : new int[]{saDuJoErPaso, -saDuJoErPaso}) {
            for (int saDuJoErL = saDuJoErL0 + saDuJoErSt; saDuJoErL >= 0 && saDuJoErL < saDuJoErNLineas; saDuJoErL += saDuJoErSt) {
                saDuJoErDir = -saDuJoErDir;
                saDuJoErTomar(saDuJoErL, saDuJoErDir, null, saDuJoErHoriz);
            }
        }
        for (SaDuJoErCelda saDuJoErK : saDuJoErActivas()) {
            if (!saDuJoErEnUso(saDuJoErK)) {
                clics.add(saDuJoErK);
            }
        }
    }

    private static int saDuJoErEje(SaDuJoErCelda saDuJoErK, boolean saDuJoErHoriz) { return saDuJoErHoriz ? saDuJoErK.c : saDuJoErK.f; }
    private static int saDuJoErLinea(SaDuJoErCelda saDuJoErK, boolean saDuJoErHoriz) { return saDuJoErHoriz ? saDuJoErK.f : saDuJoErK.c; }

    private long saDuJoErLadoRestante(int saDuJoErL0, int saDuJoErSt, boolean saDuJoErHoriz) {
        return saDuJoErActivas().stream().filter(saDuJoErK -> !saDuJoErEnUso(saDuJoErK) && (saDuJoErLinea(saDuJoErK, saDuJoErHoriz) - saDuJoErL0) * saDuJoErSt > 0).count();
    }

    private void saDuJoErTomar(int saDuJoErL, int saDuJoErD, Integer saDuJoErDesde, boolean saDuJoErHoriz) {
        saDuJoErActivas().stream()
                .filter(saDuJoErK -> !saDuJoErEnUso(saDuJoErK) && saDuJoErLinea(saDuJoErK, saDuJoErHoriz) == saDuJoErL && (saDuJoErDesde == null || (saDuJoErEje(saDuJoErK, saDuJoErHoriz) - saDuJoErDesde) * saDuJoErD > 0))
                .sorted((saDuJoErP, saDuJoErQ) -> (saDuJoErEje(saDuJoErP, saDuJoErHoriz) - saDuJoErEje(saDuJoErQ, saDuJoErHoriz)) * saDuJoErD)
                .forEach(clics::add);
    }

    /** Si la cadena del puerto 1 pasa el máximo y el puerto 2 está libre, lo que sobra pasa al puerto 2. */
    private int saDuJoErRepartir() {
        if (pa != 1 || !otro.isEmpty()) {
            return 0;
        }
        int saDuJoErN = 0;
        while (saDuJoErN < clics.size() && saDuJoErArea(clics.subList(0, saDuJoErN + 1)) <= MAX_PX_PUERTO) {
            saDuJoErN++;
        }
        if (saDuJoErN >= clics.size() || saDuJoErN == 0) {
            return 0;
        }
        otro = new ArrayList<>(clics.subList(saDuJoErN, clics.size()));
        clics.subList(saDuJoErN, clics.size()).clear();
        return otro.size();
    }

    private boolean saDuJoErDentro(SaDuJoErCelda saDuJoErK) {
        return saDuJoErK != null && saDuJoErK.c >= 0 && saDuJoErK.f >= 0 && saDuJoErK.c < cols && saDuJoErK.f < filas;
    }
}
