package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.DetectorMarcas.Marca;
import org.opencv.calib3d.Calib3d;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.core.Rect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Convierte las marcas encontradas en una o varias fotos en "en que columna y fila esta cada receptora".
 * <ol>
 *   <li>En cada foto agrupa las marcas que estan en la misma pared (mismo plano): parte de la marca mas grande,
 *       va sumando vecinas y en cada paso recalcula la perspectiva (homografia) con todas las esquinas juntas.
 *       Asi corrige fotos inclinadas, giradas o tomadas de lado.</li>
 *   <li>Une las paredes de distintas fotos que comparten gabinetes (como una foto panoramica).</li>
 *   <li>Si quedan paredes sin gabinetes en comun, las acomoda segun como se ven en la foto (al lado, debajo)
 *       y avisa para que se revise el dibujo.</li>
 *   <li>Revisa que no falte ninguna receptora y que dos no caigan en el mismo lugar.</li>
 * </ol>
 * No usa internet ni entrenamiento: es geometria sobre las esquinas de las marcas.
 */
public final class AnalizadorFotos {

    /** Tolerancia (en fracciones de gabinete) para aceptar una marca en una celda. */
    private static final double TOLERANCIA = 0.28;
    private static final double TOLERANCIA_LEJOS = 0.14;
    /** Una marca se considera vecina si esta a menos de esta cantidad de gabinetes de otra del grupo. */
    private static final double VECINDAD = 2.6;

    /**
     * Una pared vista en una foto.
     *
     * @param foto       indice de la foto
     * @param homografia de pixeles de la pared (gabinete = ancho×alto) a pixeles de la foto
     * @param celdas     id de marca → {columna, fila} dentro de la pared
     */
    public record Pared(int foto, Mat homografia, Map<Integer, int[]> celdas) {
    }

    /** Pared ya ubicada en el mapa final: celda final = celda de la pared + (dc, dr). */
    public record ParedUbicada(Pared pared, int dc, int dr) {
    }

    /**
     * @param celdas     id de marca → {columna, fila} en el mapa final (empieza en 0,0)
     * @param faltantes  ids de marcas que no se vieron en ninguna foto
     * @param errores    impiden setear
     * @param avisos     revisar el dibujo antes de setear
     * @param paredes    para ubicar gabinetes faltantes con el modo destello
     * @param sinEnlace  gabinetes que se VIERON pero cuya posición respecto de los demás no se sabe (ninguna foto
     *                   los muestra pegados al resto); la app los dejó en un lugar provisorio. Impiden setear
     *                   hasta que una foto los una o el usuario los coloque a mano.
     */
    public record Resultado(Map<Integer, int[]> celdas, List<Integer> faltantes, List<String> errores,
                            List<String> avisos, List<ParedUbicada> paredes, int anchoCelda, int altoCelda,
                            List<Integer> sinEnlace) {

        public Resultado(Map<Integer, int[]> celdas, List<Integer> faltantes, List<String> errores,
                         List<String> avisos, List<ParedUbicada> paredes, int anchoCelda, int altoCelda) {
            this(celdas, faltantes, errores, avisos, paredes, anchoCelda, altoCelda, List.of());
        }

        /**
         * Se puede setear solo si no hay errores, no falta ninguno y TODAS las posiciones salen de las fotos.
         * Prueba 8 (19/11/2026): con 4 fotos de un gabinete cada una, la app los había puesto en fila «a la
         * derecha» y daba «4 de 4»; con dos fotos oblicuas daba un 2 × 2 equivocado. Eso ya no se puede setear.
         */
        public boolean completo() {
            return errores.isEmpty() && faltantes.isEmpty() && sinEnlace.isEmpty();
        }

        /** Posiciones absolutas para {@link MapaDesdeCeldas}: columna × ancho, fila × alto. */
        public Map<String, int[]> posiciones(Map<Integer, Casilla> casillas) {
            Map<String, int[]> m = new HashMap<>();
            celdas.forEach((id, c) -> {
                Casilla k = casillas.get(id);
                if (k != null) {
                    m.put(MapaDesdeCeldas.clave(k.puerto(), k.indice()), new int[]{c[0] * anchoCelda, c[1] * altoCelda});
                }
            });
            return m;
        }

        /** Copia con un gabinete puesto a mano (o por destello) en una celda. */
        public Resultado conCelda(int id, int col, int fila) {
            Map<Integer, int[]> c = new LinkedHashMap<>(celdas);
            c.put(id, new int[]{col, fila});
            List<Integer> f = new ArrayList<>(faltantes);
            f.remove(Integer.valueOf(id));
            List<Integer> s = new ArrayList<>(sinEnlace);
            s.remove(Integer.valueOf(id));       // el usuario dijo dónde va: ya no es provisorio
            return normalizar(c, f, avisos, paredes, anchoCelda, altoCelda, s);
        }
    }

    private AnalizadorFotos() {
    }

    public static Resultado analizar(List<List<Marca>> fotos, Map<Integer, Casilla> casillas) {
        // Las lecturas falsas (forma imposible, diminutas o encima de otra marca) no se usan para el mapa
        List<List<Marca>> validas = new ArrayList<>();
        for (List<Marca> foto : fotos) {
            validas.add(filtrar(foto, casillas.keySet()).usadas());
        }
        return analizarValidas(validas, casillas);
    }

    /** Por qué no se usa una marca leída. */
    public enum Descarte {
        /** Cuadrilátero imposible: lado corto menor que {@link DetectorMarcas#PROPORCION_MINIMA} del largo. */
        FORMA,
        /** Diminuta comparada con las demás de la misma foto (textura del LED, bordes). */
        PEQUENA,
        /** Cae encima de otra marca: dos lecturas del mismo lugar. */
        ENCIMA
    }

    public record Descartada(Marca marca, Descarte motivo) {
    }

    public record Filtrado(List<Marca> usadas, List<Descartada> descartadas) {
    }

    /** Una marca menor que esta fracción de la más grande de la foto no se usa. */
    public static final double TAMANO_MINIMO_RELATIVO = 0.25;

    /**
     * Separa las marcas útiles de las lecturas falsas de UNA foto.
     * <p>
     * Evidencia (fotos reales, Pruebas 4, 5 y 8): las falsas midieron 18–41 px con proporción 0,12–0,27
     * (ids 22, 167, 190, 109, 128), o cayeron encima de una real (id 106: 0,41 y 459 px sobre P:01 #003). Las
     * reales, vistas muy de costado, bajaron hasta 0,35 y medían 265 px o más.
     *
     * @param idsPantalla ids de la numeración actual: si dos marcas se pisan, se queda la de esta pantalla; si
     *                    las dos son de esta pantalla, no se usa ninguna (no se sabe cuál es la verdadera)
     */
    public static Filtrado filtrar(List<Marca> foto, Set<Integer> idsPantalla) {
        List<Descartada> fuera = new ArrayList<>();
        List<Marca> quedan = new ArrayList<>();
        for (Marca m : foto) {
            if (DetectorMarcas.formaPlausible(m)) {
                quedan.add(m);
            } else {
                fuera.add(new Descartada(m, Descarte.FORMA));
            }
        }
        double mayor = quedan.stream().mapToDouble(Marca::lado).max().orElse(0);
        for (Marca m : new ArrayList<>(quedan)) {
            if (m.lado() < TAMANO_MINIMO_RELATIVO * mayor) {
                quedan.remove(m);
                fuera.add(new Descartada(m, Descarte.PEQUENA));
            }
        }
        Set<Marca> encima = new HashSet<>();
        for (int i = 0; i < quedan.size(); i++) {
            for (int j = i + 1; j < quedan.size(); j++) {
                Marca a = quedan.get(i);
                Marca b = quedan.get(j);
                double d = Math.hypot(a.centro().x - b.centro().x, a.centro().y - b.centro().y);
                if (d >= 0.5 * Math.max(a.lado(), b.lado())) {
                    continue;
                }
                boolean aEs = idsPantalla.contains(a.id());
                boolean bEs = idsPantalla.contains(b.id());
                if (aEs == bEs) {
                    encima.add(a);
                    encima.add(b);
                } else {
                    encima.add(aEs ? b : a);
                }
            }
        }
        for (Marca m : encima) {
            quedan.remove(m);
            fuera.add(new Descartada(m, Descarte.ENCIMA));
        }
        return new Filtrado(List.copyOf(quedan), List.copyOf(fuera));
    }

    private static Resultado analizarValidas(List<List<Marca>> fotos, Map<Integer, Casilla> casillas) {
        OpenCvLocal.cargar();
        List<String> errores = new ArrayList<>();
        List<String> avisos = new ArrayList<>();
        if (casillas.isEmpty()) {
            return new Resultado(Map.of(), List.of(), List.of("Primero numera la pantalla."), List.of(), List.of(), 0, 0);
        }
        Casilla una = casillas.values().iterator().next();
        int w = una.ancho();
        int h = una.alto();
        if (casillas.values().stream().anyMatch(c -> c.ancho() != w || c.alto() != h)) {
            errores.add("Hay gabinetes de distintos tamaños; esta versión de la detección por cámara necesita que"
                    + " todos sean iguales. Usa el dibujo del paso 2.");
            return new Resultado(Map.of(), List.copyOf(casillas.keySet()), errores, avisos, List.of(), w, h);
        }

        // 1. paredes de cada foto
        List<Pared> paredes = new ArrayList<>();
        Set<Integer> girados = new HashSet<>();
        for (int f = 0; f < fotos.size(); f++) {
            List<Marca> marcas = fotos.get(f).stream().filter(m -> casillas.containsKey(m.id())).toList();
            if (marcas.isEmpty()) {
                avisos.add("En la foto " + (f + 1) + " no se encontró ninguna marca (¿borrosa, muy oscura o con"
                        + " mucho brillo?).");
                continue;
            }
            List<Pared> deLaFoto = agrupar(f, marcas, w, h);
            // marcas sueltas giradas en medio de una pared: gabinete girado (no soportado)
            for (Pared p : new ArrayList<>(deLaFoto)) {
                if (p.celdas().size() == 1 && deLaFoto.size() > 1) {
                    int id = p.celdas().keySet().iterator().next();
                    Marca m = marcas.stream().filter(x -> x.id() == id).findFirst().orElseThrow();
                    if (pareceGirada(m, marcas)) {
                        girados.add(id);
                        deLaFoto.remove(p);
                    }
                }
            }
            paredes.addAll(deLaFoto);
        }
        for (int id : girados) {
            Casilla c = casillas.get(id);
            avisos.add(c.etiqueta() + " parece girado respecto a sus vecinos. Esta versión no soporta gabinetes"
                    + " girados: colócalo a mano o revísalo.");
        }
        if (paredes.isEmpty()) {
            errores.add("No se encontró ninguna marca en las fotos. Acércate, evita reflejos o baja el gris de las"
                    + " marcas y vuelve a intentar.");
            return new Resultado(Map.of(), List.copyOf(casillas.keySet()), errores, avisos, List.of(), w, h);
        }

        // 2. unir paredes que comparten gabinetes
        List<Componente> comps = unir(paredes, avisos);

        // 3. acomodar componentes sin gabinetes en comun
        comps.sort(Comparator.comparingInt((Componente c) -> -c.celdas.size())
                .thenComparingInt(c -> c.celdas.keySet().stream().mapToInt(Integer::intValue).min().orElse(0)));
        Map<Integer, int[]> finales = new LinkedHashMap<>(comps.get(0).celdas);
        List<ParedUbicada> ubicadas = new ArrayList<>(comps.get(0).paredes);
        List<Componente> puestos = new ArrayList<>(List.of(comps.get(0)));
        List<Integer> sinEnlace = new ArrayList<>();
        for (int i = 1; i < comps.size(); i++) {
            Componente x = comps.get(i);
            int[] d = ubicar(x, puestos, fotos, finales, avisos, casillas);
            x.mover(d[0], d[1]);
            finales.putAll(x.celdas);
            ubicadas.addAll(x.paredes);
            puestos.add(x);
            sinEnlace.addAll(x.celdas.keySet());      // posición provisoria: no sale de ninguna foto
        }
        sinEnlace.sort(Integer::compare);

        List<Integer> faltantes = new ArrayList<>();
        for (int id : casillas.keySet()) {
            if (!finales.containsKey(id)) {
                faltantes.add(id);
            }
        }
        faltantes.sort(Integer::compare);
        return normalizar(finales, faltantes, avisos, ubicadas, w, h, sinEnlace);
    }

    /**
     * Modo destello: el gabinete faltante se encendio solo y la camara vio un punto de luz en {@code p} de la
     * foto {@code foto}. Devuelve la celda final donde cae, o null si no cae en ninguna pared de esa foto.
     */
    public static int[] celdaDeDestello(Resultado r, int foto, Point p) {
        int[] mejor = null;
        double mejorDist = Double.MAX_VALUE;
        for (ParedUbicada u : r.paredes()) {
            if (u.pared().foto() != foto) {
                continue;
            }
            Point q = aPared(u.pared().homografia(), p);
            int c = (int) Math.floor(q.x / r.anchoCelda());
            int f = (int) Math.floor(q.y / r.altoCelda());
            int[] bb = caja(u.pared().celdas().values());
            double dist = Math.max(Math.max(bb[0] - c, c - bb[2]), Math.max(bb[1] - f, f - bb[3]));
            if (dist <= 2 && dist < mejorDist) {
                mejorDist = dist;
                mejor = new int[]{c + u.dc(), f + u.dr()};
            }
        }
        return mejor;
    }

    // ------------------------------------------------------------------ paredes de una foto

    private static List<Pared> agrupar(int foto, List<Marca> marcas, int w, int h) {
        Rect cm = DibujoPatron.cuadroMarca(w, h);
        List<Marca> resto = new ArrayList<>(marcas);
        List<Pared> paredes = new ArrayList<>();
        while (!resto.isEmpty()) {
            Marca semilla = resto.stream().max(Comparator.comparingDouble(Marca::lado)).orElseThrow();
            resto.remove(semilla);
            Map<Integer, int[]> celdas = new LinkedHashMap<>();
            Map<Integer, Marca> miembros = new LinkedHashMap<>();
            celdas.put(semilla.id(), new int[]{0, 0});
            miembros.put(semilla.id(), semilla);
            Mat hom = homografia(celdas, miembros, cm, w, h);
            boolean crecio = true;
            while (crecio) {
                crecio = false;
                List<Marca> candidatas = new ArrayList<>(resto);
                candidatas.sort(Comparator.comparingDouble(m -> distanciaGrupo(m, miembros.values(), w, cm)));
                for (Marca m : candidatas) {
                    if (distanciaGrupo(m, miembros.values(), w, cm) > VECINDAD) {
                        break;
                    }
                    double tol = miembros.size() < 4 ? TOLERANCIA + 0.07 : TOLERANCIA;
                    int[] celda = encajar(hom, m, cm, w, h, tol);
                    if (celda != null && libre(celdas, celda)) {
                        celdas.put(m.id(), celda);
                        miembros.put(m.id(), m);
                        resto.remove(m);
                        hom = homografia(celdas, miembros, cm, w, h);
                        crecio = true;
                    }
                }
                if (!crecio) {
                    // huecos grandes (lingotes separados): solo si encajan casi exacto con la perspectiva ya ajustada
                    for (Marca m : new ArrayList<>(resto)) {
                        int[] celda = miembros.size() >= 4 ? encajar(hom, m, cm, w, h, TOLERANCIA_LEJOS) : null;
                        if (celda != null && libre(celdas, celda)) {
                            celdas.put(m.id(), celda);
                            miembros.put(m.id(), m);
                            resto.remove(m);
                            hom = homografia(celdas, miembros, cm, w, h);
                            crecio = true;
                        }
                    }
                }
            }
            paredes.add(new Pared(foto, hom, celdas));
        }
        return paredes;
    }

    private static boolean libre(Map<Integer, int[]> celdas, int[] c) {
        return celdas.values().stream().noneMatch(o -> o[0] == c[0] && o[1] == c[1]);
    }

    /** Esquinas de la marca de la celda (c, f) en pixeles de pared. */
    private static Point[] esquinasModelo(int c, int f, Rect cm, int w, int h) {
        double x0 = (double) c * w + cm.x;
        double y0 = (double) f * h + cm.y;
        double s = cm.width;
        return new Point[]{new Point(x0, y0), new Point(x0 + s, y0), new Point(x0 + s, y0 + s), new Point(x0, y0 + s)};
    }

    private static Mat homografia(Map<Integer, int[]> celdas, Map<Integer, Marca> miembros, Rect cm, int w, int h) {
        List<Point> modelo = new ArrayList<>();
        List<Point> foto = new ArrayList<>();
        celdas.forEach((id, c) -> {
            modelo.addAll(List.of(esquinasModelo(c[0], c[1], cm, w, h)));
            foto.addAll(List.of(miembros.get(id).esquinas()));
        });
        MatOfPoint2f a = new MatOfPoint2f(modelo.toArray(new Point[0]));
        MatOfPoint2f b = new MatOfPoint2f(foto.toArray(new Point[0]));
        Mat hom = Calib3d.findHomography(a, b, 0, 3);
        if (hom.empty()) {
            hom = Mat.eye(3, 3, CvType.CV_64F);
        }
        return hom;
    }

    /** Celda donde encaja la marca con esta perspectiva, o null si no encaja dentro de la tolerancia. */
    private static int[] encajar(Mat hom, Marca m, Rect cm, int w, int h, double tol) {
        Point[] q = new Point[4];
        for (int k = 0; k < 4; k++) {
            q[k] = aPared(hom, m.esquinas()[k]);
        }
        Point[] base = esquinasModelo(0, 0, cm, w, h);
        double cf = 0;
        double ff = 0;
        for (int k = 0; k < 4; k++) {
            cf += (q[k].x - base[k].x) / w;
            ff += (q[k].y - base[k].y) / h;
        }
        int c = (int) Math.round(cf / 4);
        int f = (int) Math.round(ff / 4);
        Point[] esperadas = esquinasModelo(c, f, cm, w, h);
        double peor = 0;
        for (int k = 0; k < 4; k++) {
            peor = Math.max(peor, Math.max(Math.abs(q[k].x - esperadas[k].x) / w, Math.abs(q[k].y - esperadas[k].y) / h));
        }
        return peor <= tol ? new int[]{c, f} : null;
    }

    private static Point aPared(Mat hom, Point p) {
        Mat inv = hom.inv();
        MatOfPoint2f src = new MatOfPoint2f(p);
        MatOfPoint2f dst = new MatOfPoint2f();
        Core.perspectiveTransform(src, dst, inv);
        return dst.toArray()[0];
    }

    /** Distancia (en gabinetes, medida en la foto) de la marca a la marca mas cercana del grupo. */
    private static double distanciaGrupo(Marca m, Iterable<Marca> grupo, int w, Rect cm) {
        double mejor = Double.MAX_VALUE;
        Point c = m.centro();
        for (Marca g : grupo) {
            double gabinete = g.lado() * w / cm.width;
            Point d = g.centro();
            mejor = Math.min(mejor, Math.hypot(c.x - d.x, c.y - d.y) / gabinete);
        }
        return mejor;
    }

    private static double angulo(Marca m) {
        Point a = m.esquinas()[0];
        Point b = m.esquinas()[1];
        return Math.atan2(b.y - a.y, b.x - a.x);
    }

    private static boolean pareceGirada(Marca m, List<Marca> todas) {
        Marca cerca = null;
        double mejor = Double.MAX_VALUE;
        for (Marca o : todas) {
            if (o.id() == m.id()) {
                continue;
            }
            double d = Math.hypot(o.centro().x - m.centro().x, o.centro().y - m.centro().y) / o.lado();
            if (d < mejor) {
                mejor = d;
                cerca = o;
            }
        }
        if (cerca == null || mejor > 4) {
            return false;
        }
        double dif = Math.abs(Math.IEEEremainder(angulo(m) - angulo(cerca), 2 * Math.PI));
        return dif > Math.PI / 4;
    }

    // ------------------------------------------------------------------ unir paredes entre fotos

    private static final class Componente {
        final Map<Integer, int[]> celdas = new LinkedHashMap<>();
        final List<ParedUbicada> paredes = new ArrayList<>();

        void agregar(Pared p, int dc, int dr) {
            p.celdas().forEach((id, c) -> celdas.putIfAbsent(id, new int[]{c[0] + dc, c[1] + dr}));
            paredes.add(new ParedUbicada(p, dc, dr));
        }

        void mover(int dc, int dr) {
            celdas.values().forEach(c -> {
                c[0] += dc;
                c[1] += dr;
            });
            for (int i = 0; i < paredes.size(); i++) {
                ParedUbicada u = paredes.get(i);
                paredes.set(i, new ParedUbicada(u.pared(), u.dc() + dc, u.dr() + dr));
            }
        }
    }

    private static List<Componente> unir(List<Pared> paredes, List<String> avisos) {
        List<Componente> comps = new ArrayList<>();
        boolean[] usada = new boolean[paredes.size()];
        List<Integer> orden = new ArrayList<>();
        for (int i = 0; i < paredes.size(); i++) {
            orden.add(i);
        }
        orden.sort(Comparator.comparingInt(i -> -paredes.get(i).celdas().size()));
        for (int inicio : orden) {
            if (usada[inicio]) {
                continue;
            }
            Componente comp = new Componente();
            comp.agregar(paredes.get(inicio), 0, 0);
            usada[inicio] = true;
            boolean crecio = true;
            while (crecio) {
                crecio = false;
                for (int j : orden) {
                    if (usada[j]) {
                        continue;
                    }
                    Pared p = paredes.get(j);
                    Map<String, Integer> votos = new TreeMap<>();
                    p.celdas().forEach((id, c) -> {
                        int[] enComp = comp.celdas.get(id);
                        if (enComp != null) {
                            votos.merge((enComp[0] - c[0]) + "," + (enComp[1] - c[1]), 1, Integer::sum);
                        }
                    });
                    if (votos.isEmpty()) {
                        continue;
                    }
                    String mejor = votos.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
                    int total = votos.values().stream().mapToInt(Integer::intValue).sum();
                    if (votos.get(mejor) < total) {
                        avisos.add("La foto " + (p.foto() + 1) + " no coincide del todo con las otras en los"
                                + " gabinetes que comparten; se usó la ubicación de la mayoría. Revisa el dibujo.");
                    }
                    String[] d = mejor.split(",");
                    comp.agregar(p, Integer.parseInt(d[0]), Integer.parseInt(d[1]));
                    usada[j] = true;
                    crecio = true;
                }
            }
            comps.add(comp);
        }
        return comps;
    }

    /**
     * Desplazamiento para una pared que no comparte gabinetes con las ya puestas: se mira en una foto donde
     * aparezcan las dos de que lado esta, y se pega por ese lado alineada por arriba (o por la izquierda).
     */
    private static int[] ubicar(Componente x, List<Componente> puestos, List<List<Marca>> fotos,
                                Map<Integer, int[]> finales, List<String> avisos, Map<Integer, Casilla> casillas) {
        int[] bx = caja(x.celdas.values());
        String nombre = casillas.get(x.celdas.keySet().iterator().next()).etiqueta();
        for (Componente p : puestos) {
            for (List<Marca> foto : fotos) {
                Point cx = centroide(foto, x.celdas.keySet());
                Point cp = centroide(foto, p.celdas.keySet());
                if (cx == null || cp == null) {
                    continue;
                }
                int[] bp = caja(p.celdas.values());
                double ladoX = ladoMedio(foto, x.celdas.keySet());
                double dx = (cx.x - cp.x) / ladoX;
                double dy = (cx.y - cp.y) / ladoX;
                int dc;
                int dr;
                String lado;
                if (Math.abs(dx) >= Math.abs(dy)) {
                    dr = bp[1] - bx[1];
                    dc = dx > 0 ? bp[2] + 1 - bx[0] : bp[0] - 1 - bx[2];
                    lado = dx > 0 ? "a la derecha" : "a la izquierda";
                } else {
                    dc = bp[0] - bx[0];
                    dr = dy > 0 ? bp[3] + 1 - bx[1] : bp[1] - 1 - bx[3];
                    lado = dy > 0 ? "debajo" : "arriba";
                }
                dc = sinChoque(x, finales, dc, dr);
                avisos.add(nombre + " no está pegado a los demás en ninguna foto; quedó " + lado
                        + " de forma provisoria. Saca una foto de frente con todos juntos o colócalo a mano.");
                return new int[]{dc, dr};
            }
        }
        int[] todo = caja(finales.values());
        int dc = sinChoque(x, finales, todo[2] + 1 - bx[0], todo[1] - bx[1]);
        avisos.add("No se sabe dónde va " + nombre + ": no aparece junto a los demás en ninguna foto. Saca una"
                + " foto de frente con todos juntos o colócalo a mano.");
        return new int[]{dc, todo[1] - bx[1]};
    }

    private static int sinChoque(Componente x, Map<Integer, int[]> finales, int dc, int dr) {
        Set<String> ocupadas = new HashSet<>();
        finales.values().forEach(c -> ocupadas.add(c[0] + "," + c[1]));
        int intento = dc;
        for (int n = 0; n < 1000; n++) {
            final int d = intento;
            boolean choca = x.celdas.values().stream().anyMatch(c -> ocupadas.contains((c[0] + d) + "," + (c[1] + dr)));
            if (!choca) {
                return d;
            }
            intento++;
        }
        return intento;
    }

    private static Point centroide(List<Marca> foto, Set<Integer> ids) {
        double x = 0;
        double y = 0;
        int n = 0;
        for (Marca m : foto) {
            if (ids.contains(m.id())) {
                x += m.centro().x;
                y += m.centro().y;
                n++;
            }
        }
        return n == 0 ? null : new Point(x / n, y / n);
    }

    private static double ladoMedio(List<Marca> foto, Set<Integer> ids) {
        return foto.stream().filter(m -> ids.contains(m.id())).mapToDouble(Marca::lado).average().orElse(1);
    }

    /** {minCol, minFila, maxCol, maxFila}. */
    private static int[] caja(Iterable<int[]> celdas) {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int[] c : celdas) {
            b[0] = Math.min(b[0], c[0]);
            b[1] = Math.min(b[1], c[1]);
            b[2] = Math.max(b[2], c[0]);
            b[3] = Math.max(b[3], c[1]);
        }
        return b;
    }

    /** Lleva el mapa a 0,0 y revisa que no haya dos receptoras en la misma celda. */
    private static Resultado normalizar(Map<Integer, int[]> celdas, List<Integer> faltantes, List<String> avisos,
                                        List<ParedUbicada> paredes, int w, int h, List<Integer> sinEnlace) {
        List<String> errores = new ArrayList<>();
        if (celdas.isEmpty()) {
            return new Resultado(Map.of(), List.copyOf(faltantes), List.of(), List.copyOf(avisos), List.copyOf(paredes),
                    w, h, List.copyOf(sinEnlace));
        }
        int[] b = caja(celdas.values());
        Map<Integer, int[]> n = new LinkedHashMap<>();
        Map<String, Integer> ocupadas = new HashMap<>();
        celdas.forEach((id, c) -> {
            int[] k = {c[0] - b[0], c[1] - b[1]};
            n.put(id, k);
            Integer otro = ocupadas.put(k[0] + "," + k[1], id);
            if (otro != null) {
                errores.add("Las marcas " + otro + " y " + id + " quedaron en el mismo lugar. Toma otra foto.");
            }
        });
        List<ParedUbicada> movidas = paredes.stream()
                .map(u -> new ParedUbicada(u.pared(), u.dc() - b[0], u.dr() - b[1])).toList();
        return new Resultado(n, List.copyOf(faltantes), List.copyOf(errores), List.copyOf(avisos), movidas, w, h,
                List.copyOf(sinEnlace));
    }
}
