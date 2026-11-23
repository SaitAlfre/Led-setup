package com.ejemplo.pantallasled.mano;

import com.ejemplo.pantallasled.model.Esquina;
import com.ejemplo.pantallasled.model.SentidoCableado;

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
public class MapaMano {

    public static final long MAX_PX_PUERTO = 650_000;

    public enum Modo { AUTOMATICO, MOUSE }

    /** Un lugar de la cuadrícula: columna (0 = izquierda) y fila (0 = arriba). */
    public record Celda(int c, int f) {
        boolean vecina(Celda o) {
            return Math.abs(c - o.c) + Math.abs(f - o.f) == 1;
        }
    }

    /** Las 8 conexiones rápidas, en el mismo orden que NovaLCT y el prototipo. */
    public record Patron(Esquina esquina, SentidoCableado sentido) {
    }

    public static final List<Patron> PATRONES = List.of(
            new Patron(Esquina.ARRIBA_IZQUIERDA, SentidoCableado.HORIZONTAL),
            new Patron(Esquina.ARRIBA_DERECHA, SentidoCableado.HORIZONTAL),
            new Patron(Esquina.ABAJO_IZQUIERDA, SentidoCableado.HORIZONTAL),
            new Patron(Esquina.ABAJO_DERECHA, SentidoCableado.HORIZONTAL),
            new Patron(Esquina.ARRIBA_IZQUIERDA, SentidoCableado.VERTICAL),
            new Patron(Esquina.ARRIBA_DERECHA, SentidoCableado.VERTICAL),
            new Patron(Esquina.ABAJO_IZQUIERDA, SentidoCableado.VERTICAL),
            new Patron(Esquina.ABAJO_DERECHA, SentidoCableado.VERTICAL));

    /**
     * Resultado de revisar el mapa.
     *
     * @param ruta    todos los gabinetes en orden: primero el tramo del puerto {@code prim}, después el del otro
     * @param nPrim   cuántos de {@code ruta} van al puerto {@code prim}
     * @param saltos  índices i de {@code ruta} donde el cable pasa entre dos gabinetes que no están juntos
     * @param listo   true si se puede setear (todo numerado o vacío, y cada puerto dentro del máximo)
     */
    public record Revision(List<Celda> ruta, List<Celda> activas, List<Celda> faltan, List<Integer> saltos,
                           int prim, int nPrim, int n1, int n2, long px1, long px2, int capacidad,
                           boolean exceso, boolean noEntra, List<String> bordes, boolean listo) {

        public int puertoDe(int i) {
            return i < nPrim ? prim : 3 - prim;
        }

        /** Número de receptora dentro de su puerto (empieza en 1). */
        public int ordenEnPuerto(int i) {
            return i < nPrim ? i + 1 : i - nPrim + 1;
        }
    }

    private record Estado(List<Celda> clics, List<Celda> otro, int pa, Set<Celda> vacias, Set<Celda> auto,
                          Modo modo, Esquina esquina, SentidoCableado sentido) {
    }

    private int cols = 2;
    private int filas = 2;
    private int pw = 128;
    private int ph = 128;
    private Modo modo = Modo.AUTOMATICO;
    private Esquina esquina = Esquina.ABAJO_IZQUIERDA;
    private SentidoCableado sentido = SentidoCableado.VERTICAL;
    /** Cadena del puerto elegido ({@code pa}). */
    private List<Celda> clics = new ArrayList<>();
    /** Cadena del otro puerto. */
    private List<Celda> otro = new ArrayList<>();
    private int pa = 1;
    private final Set<Celda> vacias = new LinkedHashSet<>();
    /** Gabinetes que llenó «Autocompletar» (se dibujan en plomo). */
    private final Set<Celda> auto = new LinkedHashSet<>();
    private final Deque<Estado> historia = new ArrayDeque<>();

    // ------------------------------------------------------------------ lectura

    public int columnas() { return cols; }
    public int filas() { return filas; }
    public int pxAncho() { return pw; }
    public int pxAlto() { return ph; }
    public Modo modo() { return modo; }
    public Esquina esquina() { return esquina; }
    public SentidoCableado sentido() { return sentido; }
    public int puertoElegido() { return pa; }
    public List<Celda> cadenaActiva() { return List.copyOf(clics); }
    public boolean esVacia(Celda k) { return vacias.contains(k); }
    public Set<Celda> vacias() { return Set.copyOf(vacias); }
    public boolean esAutocompletada(Celda k) { return modo == Modo.MOUSE && auto.contains(k); }
    public int autocompletadas() { return modo == Modo.MOUSE ? auto.size() : 0; }
    public boolean puedeDeshacer() { return !historia.isEmpty(); }
    public boolean tieneAlgo() { return !clics.isEmpty() || !otro.isEmpty() || !vacias.isEmpty(); }

    public boolean enUso(Celda k) {
        return clics.contains(k) || otro.contains(k);
    }

    public List<Celda> cadenaPuerto1() {
        return List.copyOf(pa == 1 ? clics : otro);
    }

    public List<Celda> cadenaPuerto2() {
        return List.copyOf(pa == 2 ? clics : otro);
    }

    public int capacidadGabinetes() {
        return (int) Math.max(1, MAX_PX_PUERTO / ((long) pw * ph));
    }

    // ------------------------------------------------------------------ recorrido

    /** Orden del cable en zigzag para toda la cuadrícula, sin mirar vacíos. */
    public static List<Celda> orden(int cols, int filas, Esquina esquina, SentidoCableado sentido) {
        List<Celda> out = new ArrayList<>();
        boolean izq = esquina.esIzquierda();
        boolean arriba = !esquina.esAbajo();
        if (sentido == SentidoCableado.VERTICAL) {
            for (int c = 0; c < cols; c++) {
                int col = izq ? c : cols - 1 - c;
                for (int f = 0; f < filas; f++) {
                    boolean sube = (c % 2 == 0) != arriba;
                    out.add(new Celda(col, sube ? filas - 1 - f : f));
                }
            }
        } else {
            for (int f = 0; f < filas; f++) {
                int fila = arriba ? f : filas - 1 - f;
                for (int c = 0; c < cols; c++) {
                    boolean der = (f % 2 == 0) == izq;
                    out.add(new Celda(der ? c : cols - 1 - c, fila));
                }
            }
        }
        return out;
    }

    /** Lugares con gabinete, de arriba hacia abajo y de izquierda a derecha. */
    public List<Celda> activas() {
        List<Celda> out = new ArrayList<>();
        for (int f = 0; f < filas; f++) {
            for (int c = 0; c < cols; c++) {
                Celda k = new Celda(c, f);
                if (!vacias.contains(k)) {
                    out.add(k);
                }
            }
        }
        return out;
    }

    /** El patrón saltando vacíos (solo lo usa Autocompletar). */
    private List<Celda> rutaPatron(Patron p) {
        return orden(cols, filas, p.esquina(), p.sentido()).stream().filter(k -> !vacias.contains(k)).toList();
    }

    /** El cable es uno solo: al llegar a un vacío se corta ahí. */
    public List<Celda> rutaCable(Esquina e, SentidoCableado s) {
        List<Celda> out = new ArrayList<>();
        for (Celda k : orden(cols, filas, e, s)) {
            if (vacias.contains(k)) {
                break;
            }
            out.add(k);
        }
        return out;
    }

    public List<Celda> ruta() {
        if (modo == Modo.MOUSE) {
            List<Celda> r = new ArrayList<>(pa == 1 ? clics : otro);
            r.addAll(pa == 1 ? otro : clics);
            return r;
        }
        return rutaCable(esquina, sentido);
    }

    /** Área del rectángulo que la emisora recibe para estos gabinetes (lo que limita el puerto). */
    public long area(List<Celda> gs) {
        if (gs.isEmpty()) {
            return 0;
        }
        int c0 = Integer.MAX_VALUE, f0 = Integer.MAX_VALUE, c1 = -1, f1 = -1;
        for (Celda k : gs) {
            c0 = Math.min(c0, k.c);
            f0 = Math.min(f0, k.f);
            c1 = Math.max(c1, k.c);
            f1 = Math.max(f1, k.f);
        }
        return (long) (c1 - c0 + 1) * pw * (long) (f1 - f0 + 1) * ph;
    }

    public Revision revisar() {
        List<Celda> ruta = ruta();
        List<Celda> act = activas();
        List<Celda> faltan = act.stream().filter(k -> !ruta.contains(k)).toList();
        int prim;
        int nPrim;
        if (modo == Modo.MOUSE) {
            prim = 1;
            nPrim = (pa == 1 ? clics : otro).size();
        } else {
            prim = pa;
            // El primer puerto se llena siguiendo el cable mientras su rectángulo entre en 650 000 px.
            nPrim = 0;
            while (nPrim < ruta.size() && area(ruta.subList(0, nPrim + 1)) <= MAX_PX_PUERTO) {
                nPrim++;
            }
        }
        List<Celda> primero = ruta.subList(0, nPrim);
        List<Celda> segundo = ruta.subList(nPrim, ruta.size());
        long aPrim = area(primero);
        long aSeg = area(segundo);
        int n1 = prim == 1 ? primero.size() : segundo.size();
        int n2 = prim == 1 ? segundo.size() : primero.size();
        long px1 = prim == 1 ? aPrim : aSeg;
        long px2 = prim == 1 ? aSeg : aPrim;
        boolean noEntra = modo == Modo.AUTOMATICO && (aSeg > MAX_PX_PUERTO || (nPrim == 0 && !ruta.isEmpty()));
        boolean exceso = px1 > MAX_PX_PUERTO || px2 > MAX_PX_PUERTO || noEntra;
        List<Integer> saltos = new ArrayList<>();
        for (int i = 1; i < ruta.size(); i++) {
            if (i != nPrim && !ruta.get(i).vecina(ruta.get(i - 1))) {
                saltos.add(i);
            }
        }
        List<String> bordes = new ArrayList<>();
        if (!act.isEmpty()) {
            if (act.stream().noneMatch(k -> k.f == 0)) bordes.add("la fila de arriba");
            if (filas > 1 && act.stream().noneMatch(k -> k.f == filas - 1)) bordes.add("la fila de abajo");
            if (act.stream().noneMatch(k -> k.c == 0)) bordes.add("la columna izquierda");
            if (cols > 1 && act.stream().noneMatch(k -> k.c == cols - 1)) bordes.add("la columna derecha");
        }
        boolean listo = !act.isEmpty() && faltan.isEmpty() && !exceso;
        return new Revision(List.copyOf(ruta), act, faltan, List.copyOf(saltos), prim, nPrim, n1, n2, px1, px2,
                capacidadGabinetes(), exceso, noEntra, List.copyOf(bordes), listo);
    }

    // ------------------------------------------------------------------ cambios

    private void guardarHistoria() {
        historia.push(new Estado(List.copyOf(clics), List.copyOf(otro), pa, Set.copyOf(vacias), Set.copyOf(auto),
                modo, esquina, sentido));
        while (historia.size() > 200) {
            historia.removeLast();
        }
    }

    public boolean deshacer() {
        if (historia.isEmpty()) {
            return false;
        }
        Estado e = historia.pop();
        clics = new ArrayList<>(e.clics());
        otro = new ArrayList<>(e.otro());
        pa = e.pa();
        vacias.clear();
        vacias.addAll(e.vacias());
        auto.clear();
        auto.addAll(e.auto());
        modo = e.modo();
        esquina = e.esquina();
        sentido = e.sentido();
        return true;
    }

    private void podarAuto() {
        auto.removeIf(k -> !enUso(k));
    }

    public void tamano(int nuevasCols, int nuevasFilas, int nuevoPw, int nuevoPh) {
        nuevasCols = Math.max(1, Math.min(32, nuevasCols));
        nuevasFilas = Math.max(1, Math.min(32, nuevasFilas));
        nuevoPw = Math.max(8, Math.min(1024, nuevoPw));
        nuevoPh = Math.max(8, Math.min(1024, nuevoPh));
        if (nuevasCols == cols && nuevasFilas == filas && nuevoPw == pw && nuevoPh == ph) {
            return;
        }
        guardarHistoria();
        cols = nuevasCols;
        filas = nuevasFilas;
        pw = nuevoPw;
        ph = nuevoPh;
        cortarFuera(clics);
        cortarFuera(otro);
        vacias.removeIf(this::fuera);
        podarAuto();
    }

    private boolean fuera(Celda k) {
        return k.c >= cols || k.f >= filas;
    }

    /** Si un gabinete quedó fuera de la cuadrícula, el cable se corta ahí (lo que sigue ya no está conectado). */
    private void cortarFuera(List<Celda> cadena) {
        for (int i = 0; i < cadena.size(); i++) {
            if (fuera(cadena.get(i))) {
                cadena.subList(i, cadena.size()).clear();
                return;
            }
        }
    }

    public void modo(Modo nuevo) {
        if (nuevo != modo) {
            guardarHistoria();
            modo = nuevo;
        }
    }

    /** Puerto donde se numera (mouse) o donde empieza la pantalla (automático). */
    public void elegirPuerto(int n) {
        if (n == pa || (n != 1 && n != 2)) {
            return;
        }
        guardarHistoria();
        List<Celda> t = clics;
        clics = otro;
        otro = t;
        pa = n;
    }

    /**
     * Conexión rápida. En Automático elige el patrón; con el mouse llena la cadena con el patrón, cortándose en el
     * primer vacío. Si el puerto 1 se pasa del máximo, lo que sobra pasa al puerto 2.
     *
     * @return cuántos gabinetes pasaron al puerto 2
     */
    public int patron(Patron p) {
        guardarHistoria();
        if (modo == Modo.AUTOMATICO) {
            esquina = p.esquina();
            sentido = p.sentido();
            return 0;
        }
        pa = 1;
        otro = new ArrayList<>();
        clics = new ArrayList<>(rutaCable(p.esquina(), p.sentido()));
        auto.clear();
        return repartir();
    }

    /** Clic izquierdo con el mouse: numera el lugar si está libre. */
    public boolean numerar(Celda k) {
        if (!dentro(k) || vacias.contains(k) || enUso(k)) {
            return false;
        }
        guardarHistoria();
        clics.add(k);
        return true;
    }

    /** Al arrastrar: igual que numerar, pero sin nueva entrada de historia (un arrastre se deshace de una vez). */
    public boolean numerarArrastrando(Celda k) {
        if (!dentro(k) || vacias.contains(k) || enUso(k)) {
            return false;
        }
        clics.add(k);
        return true;
    }

    /** Flechas: sigue desde el último del puerto elegido. Devuelve un mensaje si no se pudo, o null. */
    public String flecha(int dc, int df) {
        if (clics.isEmpty()) {
            return "Primero haz clic donde entra el cable del puerto " + pa + ".";
        }
        Celda u = clics.get(clics.size() - 1);
        Celda n = new Celda(u.c + dc, u.f + df);
        if (!dentro(n)) return "Ahí no hay gabinete.";
        if (vacias.contains(n)) return "Ese lugar está vacío.";
        if (enUso(n)) return "Ese gabinete ya tiene número.";
        guardarHistoria();
        clics.add(n);
        return null;
    }

    public boolean quitarUltimo() {
        if (clics.isEmpty()) {
            return false;
        }
        guardarHistoria();
        clics.remove(clics.size() - 1);
        podarAuto();
        return true;
    }

    /**
     * Clic derecho con el mouse. Sobre un gabinete numerado corta el cable ahí: se borran ese y todos los que
     * siguen en su puerto (borrar el primero borra todo el puerto). Sobre un lugar sin número lo deja vacío; sobre
     * un vacío, lo quita.
     *
     * @return cuántos gabinetes se borraron (0 si se marcó o quitó un vacío)
     */
    public int clicDerecho(Celda k) {
        if (!dentro(k)) {
            return 0;
        }
        if (vacias.contains(k)) {
            guardarHistoria();
            vacias.remove(k);
            return 0;
        }
        if (!clics.contains(k) && otro.contains(k)) {
            List<Celda> t = clics;
            clics = otro;
            otro = t;
            pa = 3 - pa;
        }
        int i = clics.indexOf(k);
        if (i < 0) {
            guardarHistoria();
            vacias.add(k);
            return 0;
        }
        guardarHistoria();
        int quitados = clics.size() - i;
        clics.subList(i, clics.size()).clear();
        podarAuto();
        return quitados;
    }

    /**
     * Clic en Automático: marca o quita un vacío. Si el vacío corta el cable antes del final, se pasa a «Con el
     * mouse» con el tramo que queda (el cable no salta solo).
     *
     * @return true si se pasó a «Con el mouse»
     */
    public boolean vacioEnAutomatico(Celda k, boolean marcar) {
        if (!dentro(k) || vacias.contains(k) == marcar) {
            return false;
        }
        guardarHistoria();
        if (marcar) vacias.add(k); else vacias.remove(k);
        return cortarSiHaceFalta();
    }

    /** Al apretar el mouse en Automático: marca o quita un vacío; el corte se revisa al soltar. */
    public boolean vacioPresionar(Celda k, boolean marcar) {
        if (!dentro(k) || vacias.contains(k) == marcar) {
            return false;
        }
        guardarHistoria();
        if (marcar) vacias.add(k); else vacias.remove(k);
        return true;
    }

    /** Lo mismo al arrastrar (sin nueva historia; el corte se revisa al soltar). */
    public boolean vacioArrastrando(Celda k, boolean marcar) {
        if (!dentro(k) || vacias.contains(k) == marcar || (marcar && modo == Modo.MOUSE && enUso(k))) {
            return false;
        }
        if (marcar) vacias.add(k); else vacias.remove(k);
        return true;
    }

    /** Llamar al soltar el mouse en Automático. */
    public boolean cortarSiHaceFalta() {
        if (modo != Modo.AUTOMATICO) {
            return false;
        }
        List<Celda> r = rutaCable(esquina, sentido);
        if (r.size() >= activas().size()) {
            return false;
        }
        modo = Modo.MOUSE;
        List<Celda> tramo = new ArrayList<>(r);
        auto.clear();
        if (pa == 1) {
            clics = tramo;
            otro = new ArrayList<>();
            repartir();
        } else {
            clics = tramo;     // el tramo es del puerto 2 (donde empezaba la pantalla)
            otro = new ArrayList<>();
        }
        return true;
    }

    public void reiniciar() {
        guardarHistoria();
        clics = new ArrayList<>();
        otro = new ArrayList<>();
        pa = 1;
        vacias.clear();
        auto.clear();
    }

    /** Lo que leyó «Buscar»: tamaño de la receptora y N gabinetes en una fila (o el rectángulo que ya había). */
    public void traer(int receptoras, int anchoPx, int altoPx) {
        guardarHistoria();
        pw = anchoPx;
        ph = altoPx;
        if (cols * filas != receptoras) {
            cols = Math.max(1, receptoras);
            filas = 1;
        }
        vacias.clear();
        auto.clear();
        otro = new ArrayList<>();
        pa = 1;
        clics = modo == Modo.MOUSE ? new ArrayList<>(orden(cols, filas, esquina, sentido)) : new ArrayList<>();
    }

    /** Carga un mapa completo (archivo). Queda «Con el mouse» con las cadenas tal cual. */
    public void cargar(int nCols, int nFilas, int nPw, int nPh, Set<Celda> nVacias, List<Celda> p1, List<Celda> p2) {
        guardarHistoria();
        cols = nCols;
        filas = nFilas;
        pw = nPw;
        ph = nPh;
        vacias.clear();
        vacias.addAll(nVacias);
        auto.clear();
        modo = Modo.MOUSE;
        pa = 1;
        clics = new ArrayList<>(p1);
        otro = new ArrayList<>(p2);
    }

    /**
     * Autocompletar: sigue el zigzag en el puerto elegido, saltando vacíos y lo que ya es del otro puerto. Si lo
     * hecho coincide con el comienzo de una conexión rápida, la termina; si no, sigue la línea en curso y luego las
     * siguientes alternando sentido. Si el puerto 1 se llena, lo que sobra pasa al puerto 2.
     *
     * @return {agregados, pasadosAlPuerto2}, o null si no había nada que hacer
     */
    public int[] autocompletar() {
        if (modo != Modo.MOUSE || clics.isEmpty() || revisar().faltan().isEmpty()) {
            return null;
        }
        guardarHistoria();
        int antes = clics.size();
        List<Celda> encontrado = null;
        for (Patron p : PATRONES) {
            List<Celda> ru = rutaPatron(p).stream().filter(k -> !otro.contains(k)).toList();
            boolean coincide = ru.size() >= clics.size();
            for (int i = 0; coincide && i < clics.size(); i++) {
                coincide = ru.get(i).equals(clics.get(i));
            }
            if (coincide) {
                encontrado = ru;
                break;
            }
        }
        if (encontrado != null) {
            clics = new ArrayList<>(encontrado);
        } else {
            seguirZigzag();
        }
        for (int i = antes; i < clics.size(); i++) {
            auto.add(clics.get(i));
        }
        int pasan = repartir();
        return new int[]{clics.size() + pasan - antes, pasan};
    }

    private void seguirZigzag() {
        Celda ult = clics.get(clics.size() - 1);
        Celda pen = clics.size() > 1 ? clics.get(clics.size() - 2) : null;
        boolean horiz = pen == null || pen.f == ult.f;
        int nLineas = horiz ? filas : cols;
        int dir = pen == null ? 1 : Integer.signum(eje(ult, horiz) - eje(pen, horiz));
        if (dir == 0) dir = 1;
        int l0 = linea(ult, horiz);
        tomar(l0, dir, eje(ult, horiz), horiz);
        int cambio = 0;
        for (int i = clics.size() - 1; i > 0 && cambio == 0; i--) {
            cambio = Integer.signum(linea(clics.get(i), horiz) - linea(clics.get(i - 1), horiz));
        }
        int paso = cambio != 0 ? cambio : (ladoRestante(l0, 1, horiz) >= ladoRestante(l0, -1, horiz) ? 1 : -1);
        for (int st : new int[]{paso, -paso}) {
            for (int l = l0 + st; l >= 0 && l < nLineas; l += st) {
                dir = -dir;
                tomar(l, dir, null, horiz);
            }
        }
        for (Celda k : activas()) {
            if (!enUso(k)) {
                clics.add(k);
            }
        }
    }

    private static int eje(Celda k, boolean horiz) { return horiz ? k.c : k.f; }
    private static int linea(Celda k, boolean horiz) { return horiz ? k.f : k.c; }

    private long ladoRestante(int l0, int st, boolean horiz) {
        return activas().stream().filter(k -> !enUso(k) && (linea(k, horiz) - l0) * st > 0).count();
    }

    private void tomar(int l, int d, Integer desde, boolean horiz) {
        activas().stream()
                .filter(k -> !enUso(k) && linea(k, horiz) == l && (desde == null || (eje(k, horiz) - desde) * d > 0))
                .sorted((p, q) -> (eje(p, horiz) - eje(q, horiz)) * d)
                .forEach(clics::add);
    }

    /** Si la cadena del puerto 1 pasa el máximo y el puerto 2 está libre, lo que sobra pasa al puerto 2. */
    private int repartir() {
        if (pa != 1 || !otro.isEmpty()) {
            return 0;
        }
        int n = 0;
        while (n < clics.size() && area(clics.subList(0, n + 1)) <= MAX_PX_PUERTO) {
            n++;
        }
        if (n >= clics.size() || n == 0) {
            return 0;
        }
        otro = new ArrayList<>(clics.subList(n, clics.size()));
        clics.subList(n, clics.size()).clear();
        return otro.size();
    }

    private boolean dentro(Celda k) {
        return k != null && k.c >= 0 && k.f >= 0 && k.c < cols && k.f < filas;
    }
}
