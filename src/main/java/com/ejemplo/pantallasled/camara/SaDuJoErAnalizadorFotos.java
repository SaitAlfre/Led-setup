package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca;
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
public final class SaDuJoErAnalizadorFotos {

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
    public record SaDuJoErPared(int foto, Mat homografia, Map<Integer, int[]> celdas) {
    }

    /** Pared ya ubicada en el mapa final: celda final = celda de la pared + (dc, dr). */
    public record SaDuJoErParedUbicada(SaDuJoErPared pared, int dc, int dr) {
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
    public record SaDuJoErResultado(Map<Integer, int[]> celdas, List<Integer> faltantes, List<String> errores,
                            List<String> avisos, List<SaDuJoErParedUbicada> paredes, int anchoCelda, int altoCelda,
                            List<Integer> sinEnlace) {

        public SaDuJoErResultado(Map<Integer, int[]> saDuJoErCeldas, List<Integer> saDuJoErFaltantes, List<String> saDuJoErErrores,
                         List<String> saDuJoErAvisos, List<SaDuJoErParedUbicada> saDuJoErParedes, int saDuJoErAnchoCelda, int saDuJoErAltoCelda) {
            this(saDuJoErCeldas, saDuJoErFaltantes, saDuJoErErrores, saDuJoErAvisos, saDuJoErParedes, saDuJoErAnchoCelda, saDuJoErAltoCelda, List.of());
        }

        /**
         * Se puede setear solo si no hay errores, no falta ninguno y TODAS las posiciones salen de las fotos.
         * Prueba 8 (19/11/2026): con 4 fotos de un gabinete cada una, la app los había puesto en fila «a la
         * derecha» y daba «4 de 4»; con dos fotos oblicuas daba un 2 × 2 equivocado. Eso ya no se puede setear.
         */
        public boolean saDuJoErCompleto() {
            return errores.isEmpty() && faltantes.isEmpty() && sinEnlace.isEmpty();
        }

        /** Posiciones absolutas para {@link MapaDesdeCeldas}: columna × ancho, fila × alto. */
        public Map<String, int[]> saDuJoErPosiciones(Map<Integer, SaDuJoErCasilla> saDuJoErCasillas) {
            Map<String, int[]> saDuJoErM = new HashMap<>();
            celdas.forEach((saDuJoErId, saDuJoErC) -> {
                SaDuJoErCasilla saDuJoErK = saDuJoErCasillas.get(saDuJoErId);
                if (saDuJoErK != null) {
                    saDuJoErM.put(SaDuJoErMapaDesdeCeldas.saDuJoErClave(saDuJoErK.puerto(), saDuJoErK.indice()), new int[]{saDuJoErC[0] * anchoCelda, saDuJoErC[1] * altoCelda});
                }
            });
            return saDuJoErM;
        }

        /** Copia con un gabinete puesto a mano (o por destello) en una celda. */
        public SaDuJoErResultado saDuJoErConCelda(int saDuJoErId, int saDuJoErCol, int saDuJoErFila) {
            Map<Integer, int[]> saDuJoErC = new LinkedHashMap<>(celdas);
            saDuJoErC.put(saDuJoErId, new int[]{saDuJoErCol, saDuJoErFila});
            List<Integer> saDuJoErF = new ArrayList<>(faltantes);
            saDuJoErF.remove(Integer.valueOf(saDuJoErId));
            List<Integer> saDuJoErS = new ArrayList<>(sinEnlace);
            saDuJoErS.remove(Integer.valueOf(saDuJoErId));       // el usuario dijo dónde va: ya no es provisorio
            return saDuJoErNormalizar(saDuJoErC, saDuJoErF, avisos, paredes, anchoCelda, altoCelda, saDuJoErS);
        }
    }

    private SaDuJoErAnalizadorFotos() {
    }

    public static SaDuJoErResultado saDuJoErAnalizar(List<List<SaDuJoErMarca>> saDuJoErFotos, Map<Integer, SaDuJoErCasilla> saDuJoErCasillas) {
        // Las lecturas falsas (forma imposible, diminutas o encima de otra marca) no se usan para el mapa
        List<List<SaDuJoErMarca>> saDuJoErValidas = new ArrayList<>();
        for (List<SaDuJoErMarca> saDuJoErFoto : saDuJoErFotos) {
            saDuJoErValidas.add(saDuJoErFiltrar(saDuJoErFoto, saDuJoErCasillas.keySet()).usadas());
        }
        return saDuJoErAnalizarValidas(saDuJoErValidas, saDuJoErCasillas);
    }

    /** Por qué no se usa una marca leída. */
    public enum SaDuJoErDescarte {
        /** Cuadrilátero imposible: lado corto menor que {@link DetectorMarcas#PROPORCION_MINIMA} del largo. */
        FORMA,
        /** Diminuta comparada con las demás de la misma foto (textura del LED, bordes). */
        PEQUENA,
        /** Cae encima de otra marca: dos lecturas del mismo lugar. */
        ENCIMA
    }

    public record SaDuJoErDescartada(SaDuJoErMarca marca, SaDuJoErDescarte motivo) {
    }

    public record SaDuJoErFiltrado(List<SaDuJoErMarca> usadas, List<SaDuJoErDescartada> descartadas) {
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
    public static SaDuJoErFiltrado saDuJoErFiltrar(List<SaDuJoErMarca> saDuJoErFoto, Set<Integer> saDuJoErIdsPantalla) {
        List<SaDuJoErDescartada> saDuJoErFuera = new ArrayList<>();
        List<SaDuJoErMarca> saDuJoErQuedan = new ArrayList<>();
        for (SaDuJoErMarca saDuJoErM : saDuJoErFoto) {
            if (SaDuJoErDetectorMarcas.saDuJoErFormaPlausible(saDuJoErM)) {
                saDuJoErQuedan.add(saDuJoErM);
            } else {
                saDuJoErFuera.add(new SaDuJoErDescartada(saDuJoErM, SaDuJoErDescarte.FORMA));
            }
        }
        double saDuJoErMayor = saDuJoErQuedan.stream().mapToDouble(SaDuJoErMarca::saDuJoErLado).max().orElse(0);
        for (SaDuJoErMarca saDuJoErM : new ArrayList<>(saDuJoErQuedan)) {
            if (saDuJoErM.saDuJoErLado() < TAMANO_MINIMO_RELATIVO * saDuJoErMayor) {
                saDuJoErQuedan.remove(saDuJoErM);
                saDuJoErFuera.add(new SaDuJoErDescartada(saDuJoErM, SaDuJoErDescarte.PEQUENA));
            }
        }
        Set<SaDuJoErMarca> saDuJoErEncima = new HashSet<>();
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErQuedan.size(); saDuJoErI++) {
            for (int saDuJoErJ = saDuJoErI + 1; saDuJoErJ < saDuJoErQuedan.size(); saDuJoErJ++) {
                SaDuJoErMarca saDuJoErA = saDuJoErQuedan.get(saDuJoErI);
                SaDuJoErMarca saDuJoErB = saDuJoErQuedan.get(saDuJoErJ);
                double saDuJoErD = Math.hypot(saDuJoErA.saDuJoErCentro().x - saDuJoErB.saDuJoErCentro().x, saDuJoErA.saDuJoErCentro().y - saDuJoErB.saDuJoErCentro().y);
                if (saDuJoErD >= 0.5 * Math.max(saDuJoErA.saDuJoErLado(), saDuJoErB.saDuJoErLado())) {
                    continue;
                }
                boolean saDuJoErAEs = saDuJoErIdsPantalla.contains(saDuJoErA.id());
                boolean saDuJoErBEs = saDuJoErIdsPantalla.contains(saDuJoErB.id());
                if (saDuJoErAEs == saDuJoErBEs) {
                    saDuJoErEncima.add(saDuJoErA);
                    saDuJoErEncima.add(saDuJoErB);
                } else {
                    saDuJoErEncima.add(saDuJoErAEs ? saDuJoErB : saDuJoErA);
                }
            }
        }
        for (SaDuJoErMarca saDuJoErM : saDuJoErEncima) {
            saDuJoErQuedan.remove(saDuJoErM);
            saDuJoErFuera.add(new SaDuJoErDescartada(saDuJoErM, SaDuJoErDescarte.ENCIMA));
        }
        return new SaDuJoErFiltrado(List.copyOf(saDuJoErQuedan), List.copyOf(saDuJoErFuera));
    }

    private static SaDuJoErResultado saDuJoErAnalizarValidas(List<List<SaDuJoErMarca>> saDuJoErFotos, Map<Integer, SaDuJoErCasilla> saDuJoErCasillas) {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        List<String> saDuJoErErrores = new ArrayList<>();
        List<String> saDuJoErAvisos = new ArrayList<>();
        if (saDuJoErCasillas.isEmpty()) {
            return new SaDuJoErResultado(Map.of(), List.of(), List.of("Primero numera la pantalla."), List.of(), List.of(), 0, 0);
        }
        SaDuJoErCasilla saDuJoErUna = saDuJoErCasillas.values().iterator().next();
        int saDuJoErW = saDuJoErUna.ancho();
        int saDuJoErH = saDuJoErUna.alto();
        if (saDuJoErCasillas.values().stream().anyMatch(saDuJoErC -> saDuJoErC.ancho() != saDuJoErW || saDuJoErC.alto() != saDuJoErH)) {
            saDuJoErErrores.add("Hay gabinetes de distintos tamaños; esta versión de la detección por cámara necesita que"
                    + " todos sean iguales. Usa el dibujo del paso 2.");
            return new SaDuJoErResultado(Map.of(), List.copyOf(saDuJoErCasillas.keySet()), saDuJoErErrores, saDuJoErAvisos, List.of(), saDuJoErW, saDuJoErH);
        }

        // 1. paredes de cada foto
        List<SaDuJoErPared> saDuJoErParedes = new ArrayList<>();
        Set<Integer> saDuJoErGirados = new HashSet<>();
        for (int saDuJoErF = 0; saDuJoErF < saDuJoErFotos.size(); saDuJoErF++) {
            List<SaDuJoErMarca> saDuJoErMarcas = saDuJoErFotos.get(saDuJoErF).stream().filter(saDuJoErM -> saDuJoErCasillas.containsKey(saDuJoErM.id())).toList();
            if (saDuJoErMarcas.isEmpty()) {
                saDuJoErAvisos.add("En la foto " + (saDuJoErF + 1) + " no se encontró ninguna marca (¿borrosa, muy oscura o con"
                        + " mucho brillo?).");
                continue;
            }
            List<SaDuJoErPared> saDuJoErDeLaFoto = saDuJoErAgrupar(saDuJoErF, saDuJoErMarcas, saDuJoErW, saDuJoErH);
            // marcas sueltas giradas en medio de una pared: gabinete girado (no soportado)
            for (SaDuJoErPared saDuJoErP : new ArrayList<>(saDuJoErDeLaFoto)) {
                if (saDuJoErP.celdas().size() == 1 && saDuJoErDeLaFoto.size() > 1) {
                    int saDuJoErId = saDuJoErP.celdas().keySet().iterator().next();
                    SaDuJoErMarca saDuJoErM = saDuJoErMarcas.stream().filter(saDuJoErX -> saDuJoErX.id() == saDuJoErId).findFirst().orElseThrow();
                    if (saDuJoErPareceGirada(saDuJoErM, saDuJoErMarcas)) {
                        saDuJoErGirados.add(saDuJoErId);
                        saDuJoErDeLaFoto.remove(saDuJoErP);
                    }
                }
            }
            saDuJoErParedes.addAll(saDuJoErDeLaFoto);
        }
        for (int saDuJoErId : saDuJoErGirados) {
            SaDuJoErCasilla saDuJoErC = saDuJoErCasillas.get(saDuJoErId);
            saDuJoErAvisos.add(saDuJoErC.saDuJoErEtiqueta() + " parece girado respecto a sus vecinos. Esta versión no soporta gabinetes"
                    + " girados: colócalo a mano o revísalo.");
        }
        if (saDuJoErParedes.isEmpty()) {
            saDuJoErErrores.add("No se encontró ninguna marca en las fotos. Acércate, evita reflejos o baja el gris de las"
                    + " marcas y vuelve a intentar.");
            return new SaDuJoErResultado(Map.of(), List.copyOf(saDuJoErCasillas.keySet()), saDuJoErErrores, saDuJoErAvisos, List.of(), saDuJoErW, saDuJoErH);
        }

        // 2. unir paredes que comparten gabinetes
        List<SaDuJoErComponente> saDuJoErComps = saDuJoErUnir(saDuJoErParedes, saDuJoErAvisos);

        // 3. acomodar componentes sin gabinetes en comun
        saDuJoErComps.sort(Comparator.comparingInt((SaDuJoErComponente saDuJoErC) -> -saDuJoErC.celdas.size())
                .thenComparingInt(saDuJoErC -> saDuJoErC.celdas.keySet().stream().mapToInt(Integer::intValue).min().orElse(0)));
        Map<Integer, int[]> saDuJoErFinales = new LinkedHashMap<>(saDuJoErComps.get(0).celdas);
        List<SaDuJoErParedUbicada> saDuJoErUbicadas = new ArrayList<>(saDuJoErComps.get(0).paredes);
        List<SaDuJoErComponente> saDuJoErPuestos = new ArrayList<>(List.of(saDuJoErComps.get(0)));
        List<Integer> saDuJoErSinEnlace = new ArrayList<>();
        for (int saDuJoErI = 1; saDuJoErI < saDuJoErComps.size(); saDuJoErI++) {
            SaDuJoErComponente saDuJoErX = saDuJoErComps.get(saDuJoErI);
            int[] saDuJoErD = saDuJoErUbicar(saDuJoErX, saDuJoErPuestos, saDuJoErFotos, saDuJoErFinales, saDuJoErAvisos, saDuJoErCasillas);
            saDuJoErX.saDuJoErMover(saDuJoErD[0], saDuJoErD[1]);
            saDuJoErFinales.putAll(saDuJoErX.celdas);
            saDuJoErUbicadas.addAll(saDuJoErX.paredes);
            saDuJoErPuestos.add(saDuJoErX);
            saDuJoErSinEnlace.addAll(saDuJoErX.celdas.keySet());      // posición provisoria: no sale de ninguna foto
        }
        saDuJoErSinEnlace.sort(Integer::compare);

        List<Integer> saDuJoErFaltantes = new ArrayList<>();
        for (int saDuJoErId : saDuJoErCasillas.keySet()) {
            if (!saDuJoErFinales.containsKey(saDuJoErId)) {
                saDuJoErFaltantes.add(saDuJoErId);
            }
        }
        saDuJoErFaltantes.sort(Integer::compare);
        return saDuJoErNormalizar(saDuJoErFinales, saDuJoErFaltantes, saDuJoErAvisos, saDuJoErUbicadas, saDuJoErW, saDuJoErH, saDuJoErSinEnlace);
    }

    /**
     * Modo destello: el gabinete faltante se encendio solo y la camara vio un punto de luz en {@code p} de la
     * foto {@code foto}. Devuelve la celda final donde cae, o null si no cae en ninguna pared de esa foto.
     */
    public static int[] saDuJoErCeldaDeDestello(SaDuJoErResultado saDuJoErR, int saDuJoErFoto, Point saDuJoErP) {
        int[] saDuJoErMejor = null;
        double saDuJoErMejorDist = Double.MAX_VALUE;
        for (SaDuJoErParedUbicada saDuJoErU : saDuJoErR.paredes()) {
            if (saDuJoErU.pared().foto() != saDuJoErFoto) {
                continue;
            }
            Point saDuJoErQ = saDuJoErAPared(saDuJoErU.pared().homografia(), saDuJoErP);
            int saDuJoErC = (int) Math.floor(saDuJoErQ.x / saDuJoErR.anchoCelda());
            int saDuJoErF = (int) Math.floor(saDuJoErQ.y / saDuJoErR.altoCelda());
            int[] saDuJoErBb = saDuJoErCaja(saDuJoErU.pared().celdas().values());
            double saDuJoErDist = Math.max(Math.max(saDuJoErBb[0] - saDuJoErC, saDuJoErC - saDuJoErBb[2]), Math.max(saDuJoErBb[1] - saDuJoErF, saDuJoErF - saDuJoErBb[3]));
            if (saDuJoErDist <= 2 && saDuJoErDist < saDuJoErMejorDist) {
                saDuJoErMejorDist = saDuJoErDist;
                saDuJoErMejor = new int[]{saDuJoErC + saDuJoErU.dc(), saDuJoErF + saDuJoErU.dr()};
            }
        }
        return saDuJoErMejor;
    }

    // ------------------------------------------------------------------ paredes de una foto

    private static List<SaDuJoErPared> saDuJoErAgrupar(int saDuJoErFoto, List<SaDuJoErMarca> saDuJoErMarcas, int saDuJoErW, int saDuJoErH) {
        Rect saDuJoErCm = SaDuJoErDibujoPatron.saDuJoErCuadroMarca(saDuJoErW, saDuJoErH);
        List<SaDuJoErMarca> saDuJoErResto = new ArrayList<>(saDuJoErMarcas);
        List<SaDuJoErPared> saDuJoErParedes = new ArrayList<>();
        while (!saDuJoErResto.isEmpty()) {
            SaDuJoErMarca saDuJoErSemilla = saDuJoErResto.stream().max(Comparator.comparingDouble(SaDuJoErMarca::saDuJoErLado)).orElseThrow();
            saDuJoErResto.remove(saDuJoErSemilla);
            Map<Integer, int[]> saDuJoErCeldas = new LinkedHashMap<>();
            Map<Integer, SaDuJoErMarca> saDuJoErMiembros = new LinkedHashMap<>();
            saDuJoErCeldas.put(saDuJoErSemilla.id(), new int[]{0, 0});
            saDuJoErMiembros.put(saDuJoErSemilla.id(), saDuJoErSemilla);
            Mat saDuJoErHom = saDuJoErHomografia(saDuJoErCeldas, saDuJoErMiembros, saDuJoErCm, saDuJoErW, saDuJoErH);
            boolean saDuJoErCrecio = true;
            while (saDuJoErCrecio) {
                saDuJoErCrecio = false;
                List<SaDuJoErMarca> saDuJoErCandidatas = new ArrayList<>(saDuJoErResto);
                saDuJoErCandidatas.sort(Comparator.comparingDouble(saDuJoErM -> saDuJoErDistanciaGrupo(saDuJoErM, saDuJoErMiembros.values(), saDuJoErW, saDuJoErCm)));
                for (SaDuJoErMarca saDuJoErM : saDuJoErCandidatas) {
                    if (saDuJoErDistanciaGrupo(saDuJoErM, saDuJoErMiembros.values(), saDuJoErW, saDuJoErCm) > VECINDAD) {
                        break;
                    }
                    double saDuJoErTol = saDuJoErMiembros.size() < 4 ? TOLERANCIA + 0.07 : TOLERANCIA;
                    int[] saDuJoErCelda = saDuJoErEncajar(saDuJoErHom, saDuJoErM, saDuJoErCm, saDuJoErW, saDuJoErH, saDuJoErTol);
                    if (saDuJoErCelda != null && saDuJoErLibre(saDuJoErCeldas, saDuJoErCelda)) {
                        saDuJoErCeldas.put(saDuJoErM.id(), saDuJoErCelda);
                        saDuJoErMiembros.put(saDuJoErM.id(), saDuJoErM);
                        saDuJoErResto.remove(saDuJoErM);
                        saDuJoErHom = saDuJoErHomografia(saDuJoErCeldas, saDuJoErMiembros, saDuJoErCm, saDuJoErW, saDuJoErH);
                        saDuJoErCrecio = true;
                    }
                }
                if (!saDuJoErCrecio) {
                    // huecos grandes (lingotes separados): solo si encajan casi exacto con la perspectiva ya ajustada
                    for (SaDuJoErMarca saDuJoErM : new ArrayList<>(saDuJoErResto)) {
                        int[] saDuJoErCelda = saDuJoErMiembros.size() >= 4 ? saDuJoErEncajar(saDuJoErHom, saDuJoErM, saDuJoErCm, saDuJoErW, saDuJoErH, TOLERANCIA_LEJOS) : null;
                        if (saDuJoErCelda != null && saDuJoErLibre(saDuJoErCeldas, saDuJoErCelda)) {
                            saDuJoErCeldas.put(saDuJoErM.id(), saDuJoErCelda);
                            saDuJoErMiembros.put(saDuJoErM.id(), saDuJoErM);
                            saDuJoErResto.remove(saDuJoErM);
                            saDuJoErHom = saDuJoErHomografia(saDuJoErCeldas, saDuJoErMiembros, saDuJoErCm, saDuJoErW, saDuJoErH);
                            saDuJoErCrecio = true;
                        }
                    }
                }
            }
            saDuJoErParedes.add(new SaDuJoErPared(saDuJoErFoto, saDuJoErHom, saDuJoErCeldas));
        }
        return saDuJoErParedes;
    }

    private static boolean saDuJoErLibre(Map<Integer, int[]> saDuJoErCeldas, int[] saDuJoErC) {
        return saDuJoErCeldas.values().stream().noneMatch(saDuJoErO -> saDuJoErO[0] == saDuJoErC[0] && saDuJoErO[1] == saDuJoErC[1]);
    }

    /** Esquinas de la marca de la celda (c, f) en pixeles de pared. */
    private static Point[] saDuJoErEsquinasModelo(int saDuJoErC, int saDuJoErF, Rect saDuJoErCm, int saDuJoErW, int saDuJoErH) {
        double saDuJoErX0 = (double) saDuJoErC * saDuJoErW + saDuJoErCm.x;
        double saDuJoErY0 = (double) saDuJoErF * saDuJoErH + saDuJoErCm.y;
        double saDuJoErS = saDuJoErCm.width;
        return new Point[]{new Point(saDuJoErX0, saDuJoErY0), new Point(saDuJoErX0 + saDuJoErS, saDuJoErY0), new Point(saDuJoErX0 + saDuJoErS, saDuJoErY0 + saDuJoErS), new Point(saDuJoErX0, saDuJoErY0 + saDuJoErS)};
    }

    private static Mat saDuJoErHomografia(Map<Integer, int[]> saDuJoErCeldas, Map<Integer, SaDuJoErMarca> saDuJoErMiembros, Rect saDuJoErCm, int saDuJoErW, int saDuJoErH) {
        List<Point> saDuJoErModelo = new ArrayList<>();
        List<Point> saDuJoErFoto = new ArrayList<>();
        saDuJoErCeldas.forEach((saDuJoErId, saDuJoErC) -> {
            saDuJoErModelo.addAll(List.of(saDuJoErEsquinasModelo(saDuJoErC[0], saDuJoErC[1], saDuJoErCm, saDuJoErW, saDuJoErH)));
            saDuJoErFoto.addAll(List.of(saDuJoErMiembros.get(saDuJoErId).esquinas()));
        });
        MatOfPoint2f saDuJoErA = new MatOfPoint2f(saDuJoErModelo.toArray(new Point[0]));
        MatOfPoint2f saDuJoErB = new MatOfPoint2f(saDuJoErFoto.toArray(new Point[0]));
        Mat saDuJoErHom = Calib3d.findHomography(saDuJoErA, saDuJoErB, 0, 3);
        if (saDuJoErHom.empty()) {
            saDuJoErHom = Mat.eye(3, 3, CvType.CV_64F);
        }
        return saDuJoErHom;
    }

    /** Celda donde encaja la marca con esta perspectiva, o null si no encaja dentro de la tolerancia. */
    private static int[] saDuJoErEncajar(Mat saDuJoErHom, SaDuJoErMarca saDuJoErM, Rect saDuJoErCm, int saDuJoErW, int saDuJoErH, double saDuJoErTol) {
        Point[] saDuJoErQ = new Point[4];
        for (int saDuJoErK = 0; saDuJoErK < 4; saDuJoErK++) {
            saDuJoErQ[saDuJoErK] = saDuJoErAPared(saDuJoErHom, saDuJoErM.esquinas()[saDuJoErK]);
        }
        Point[] saDuJoErBase = saDuJoErEsquinasModelo(0, 0, saDuJoErCm, saDuJoErW, saDuJoErH);
        double saDuJoErCf = 0;
        double saDuJoErFf = 0;
        for (int saDuJoErK = 0; saDuJoErK < 4; saDuJoErK++) {
            saDuJoErCf += (saDuJoErQ[saDuJoErK].x - saDuJoErBase[saDuJoErK].x) / saDuJoErW;
            saDuJoErFf += (saDuJoErQ[saDuJoErK].y - saDuJoErBase[saDuJoErK].y) / saDuJoErH;
        }
        int saDuJoErC = (int) Math.round(saDuJoErCf / 4);
        int saDuJoErF = (int) Math.round(saDuJoErFf / 4);
        Point[] saDuJoErEsperadas = saDuJoErEsquinasModelo(saDuJoErC, saDuJoErF, saDuJoErCm, saDuJoErW, saDuJoErH);
        double saDuJoErPeor = 0;
        for (int saDuJoErK = 0; saDuJoErK < 4; saDuJoErK++) {
            saDuJoErPeor = Math.max(saDuJoErPeor, Math.max(Math.abs(saDuJoErQ[saDuJoErK].x - saDuJoErEsperadas[saDuJoErK].x) / saDuJoErW, Math.abs(saDuJoErQ[saDuJoErK].y - saDuJoErEsperadas[saDuJoErK].y) / saDuJoErH));
        }
        return saDuJoErPeor <= saDuJoErTol ? new int[]{saDuJoErC, saDuJoErF} : null;
    }

    private static Point saDuJoErAPared(Mat saDuJoErHom, Point saDuJoErP) {
        Mat saDuJoErInv = saDuJoErHom.inv();
        MatOfPoint2f saDuJoErSrc = new MatOfPoint2f(saDuJoErP);
        MatOfPoint2f saDuJoErDst = new MatOfPoint2f();
        Core.perspectiveTransform(saDuJoErSrc, saDuJoErDst, saDuJoErInv);
        return saDuJoErDst.toArray()[0];
    }

    /** Distancia (en gabinetes, medida en la foto) de la marca a la marca mas cercana del grupo. */
    private static double saDuJoErDistanciaGrupo(SaDuJoErMarca saDuJoErM, Iterable<SaDuJoErMarca> saDuJoErGrupo, int saDuJoErW, Rect saDuJoErCm) {
        double saDuJoErMejor = Double.MAX_VALUE;
        Point saDuJoErC = saDuJoErM.saDuJoErCentro();
        for (SaDuJoErMarca saDuJoErG : saDuJoErGrupo) {
            double saDuJoErGabinete = saDuJoErG.saDuJoErLado() * saDuJoErW / saDuJoErCm.width;
            Point saDuJoErD = saDuJoErG.saDuJoErCentro();
            saDuJoErMejor = Math.min(saDuJoErMejor, Math.hypot(saDuJoErC.x - saDuJoErD.x, saDuJoErC.y - saDuJoErD.y) / saDuJoErGabinete);
        }
        return saDuJoErMejor;
    }

    private static double saDuJoErAngulo(SaDuJoErMarca saDuJoErM) {
        Point saDuJoErA = saDuJoErM.esquinas()[0];
        Point saDuJoErB = saDuJoErM.esquinas()[1];
        return Math.atan2(saDuJoErB.y - saDuJoErA.y, saDuJoErB.x - saDuJoErA.x);
    }

    private static boolean saDuJoErPareceGirada(SaDuJoErMarca saDuJoErM, List<SaDuJoErMarca> saDuJoErTodas) {
        SaDuJoErMarca saDuJoErCerca = null;
        double saDuJoErMejor = Double.MAX_VALUE;
        for (SaDuJoErMarca saDuJoErO : saDuJoErTodas) {
            if (saDuJoErO.id() == saDuJoErM.id()) {
                continue;
            }
            double saDuJoErD = Math.hypot(saDuJoErO.saDuJoErCentro().x - saDuJoErM.saDuJoErCentro().x, saDuJoErO.saDuJoErCentro().y - saDuJoErM.saDuJoErCentro().y) / saDuJoErO.saDuJoErLado();
            if (saDuJoErD < saDuJoErMejor) {
                saDuJoErMejor = saDuJoErD;
                saDuJoErCerca = saDuJoErO;
            }
        }
        if (saDuJoErCerca == null || saDuJoErMejor > 4) {
            return false;
        }
        double saDuJoErDif = Math.abs(Math.IEEEremainder(saDuJoErAngulo(saDuJoErM) - saDuJoErAngulo(saDuJoErCerca), 2 * Math.PI));
        return saDuJoErDif > Math.PI / 4;
    }

    // ------------------------------------------------------------------ unir paredes entre fotos

    private static final class SaDuJoErComponente {
        final Map<Integer, int[]> celdas = new LinkedHashMap<>();
        final List<SaDuJoErParedUbicada> paredes = new ArrayList<>();

        void saDuJoErAgregar(SaDuJoErPared saDuJoErP, int saDuJoErDc, int saDuJoErDr) {
            saDuJoErP.celdas().forEach((saDuJoErId, saDuJoErC) -> celdas.putIfAbsent(saDuJoErId, new int[]{saDuJoErC[0] + saDuJoErDc, saDuJoErC[1] + saDuJoErDr}));
            paredes.add(new SaDuJoErParedUbicada(saDuJoErP, saDuJoErDc, saDuJoErDr));
        }

        void saDuJoErMover(int saDuJoErDc, int saDuJoErDr) {
            celdas.values().forEach(saDuJoErC -> {
                saDuJoErC[0] += saDuJoErDc;
                saDuJoErC[1] += saDuJoErDr;
            });
            for (int saDuJoErI = 0; saDuJoErI < paredes.size(); saDuJoErI++) {
                SaDuJoErParedUbicada saDuJoErU = paredes.get(saDuJoErI);
                paredes.set(saDuJoErI, new SaDuJoErParedUbicada(saDuJoErU.pared(), saDuJoErU.dc() + saDuJoErDc, saDuJoErU.dr() + saDuJoErDr));
            }
        }
    }

    private static List<SaDuJoErComponente> saDuJoErUnir(List<SaDuJoErPared> saDuJoErParedes, List<String> saDuJoErAvisos) {
        List<SaDuJoErComponente> saDuJoErComps = new ArrayList<>();
        boolean[] saDuJoErUsada = new boolean[saDuJoErParedes.size()];
        List<Integer> saDuJoErOrden = new ArrayList<>();
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErParedes.size(); saDuJoErI++) {
            saDuJoErOrden.add(saDuJoErI);
        }
        saDuJoErOrden.sort(Comparator.comparingInt(saDuJoErI -> -saDuJoErParedes.get(saDuJoErI).celdas().size()));
        for (int saDuJoErInicio : saDuJoErOrden) {
            if (saDuJoErUsada[saDuJoErInicio]) {
                continue;
            }
            SaDuJoErComponente saDuJoErComp = new SaDuJoErComponente();
            saDuJoErComp.saDuJoErAgregar(saDuJoErParedes.get(saDuJoErInicio), 0, 0);
            saDuJoErUsada[saDuJoErInicio] = true;
            boolean saDuJoErCrecio = true;
            while (saDuJoErCrecio) {
                saDuJoErCrecio = false;
                for (int saDuJoErJ : saDuJoErOrden) {
                    if (saDuJoErUsada[saDuJoErJ]) {
                        continue;
                    }
                    SaDuJoErPared saDuJoErP = saDuJoErParedes.get(saDuJoErJ);
                    Map<String, Integer> saDuJoErVotos = new TreeMap<>();
                    saDuJoErP.celdas().forEach((saDuJoErId, saDuJoErC) -> {
                        int[] saDuJoErEnComp = saDuJoErComp.celdas.get(saDuJoErId);
                        if (saDuJoErEnComp != null) {
                            saDuJoErVotos.merge((saDuJoErEnComp[0] - saDuJoErC[0]) + "," + (saDuJoErEnComp[1] - saDuJoErC[1]), 1, Integer::sum);
                        }
                    });
                    if (saDuJoErVotos.isEmpty()) {
                        continue;
                    }
                    String saDuJoErMejor = saDuJoErVotos.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
                    int saDuJoErTotal = saDuJoErVotos.values().stream().mapToInt(Integer::intValue).sum();
                    if (saDuJoErVotos.get(saDuJoErMejor) < saDuJoErTotal) {
                        saDuJoErAvisos.add("La foto " + (saDuJoErP.foto() + 1) + " no coincide del todo con las otras en los"
                                + " gabinetes que comparten; se usó la ubicación de la mayoría. Revisa el dibujo.");
                    }
                    String[] saDuJoErD = saDuJoErMejor.split(",");
                    saDuJoErComp.saDuJoErAgregar(saDuJoErP, Integer.parseInt(saDuJoErD[0]), Integer.parseInt(saDuJoErD[1]));
                    saDuJoErUsada[saDuJoErJ] = true;
                    saDuJoErCrecio = true;
                }
            }
            saDuJoErComps.add(saDuJoErComp);
        }
        return saDuJoErComps;
    }

    /**
     * Desplazamiento para una pared que no comparte gabinetes con las ya puestas: se mira en una foto donde
     * aparezcan las dos de que lado esta, y se pega por ese lado alineada por arriba (o por la izquierda).
     */
    private static int[] saDuJoErUbicar(SaDuJoErComponente saDuJoErX, List<SaDuJoErComponente> saDuJoErPuestos, List<List<SaDuJoErMarca>> saDuJoErFotos,
                                Map<Integer, int[]> saDuJoErFinales, List<String> saDuJoErAvisos, Map<Integer, SaDuJoErCasilla> saDuJoErCasillas) {
        int[] saDuJoErBx = saDuJoErCaja(saDuJoErX.celdas.values());
        String saDuJoErNombre = saDuJoErCasillas.get(saDuJoErX.celdas.keySet().iterator().next()).saDuJoErEtiqueta();
        for (SaDuJoErComponente saDuJoErP : saDuJoErPuestos) {
            for (List<SaDuJoErMarca> saDuJoErFoto : saDuJoErFotos) {
                Point saDuJoErCx = saDuJoErCentroide(saDuJoErFoto, saDuJoErX.celdas.keySet());
                Point saDuJoErCp = saDuJoErCentroide(saDuJoErFoto, saDuJoErP.celdas.keySet());
                if (saDuJoErCx == null || saDuJoErCp == null) {
                    continue;
                }
                int[] saDuJoErBp = saDuJoErCaja(saDuJoErP.celdas.values());
                double saDuJoErLadoX = saDuJoErLadoMedio(saDuJoErFoto, saDuJoErX.celdas.keySet());
                double saDuJoErDx = (saDuJoErCx.x - saDuJoErCp.x) / saDuJoErLadoX;
                double saDuJoErDy = (saDuJoErCx.y - saDuJoErCp.y) / saDuJoErLadoX;
                int saDuJoErDc;
                int saDuJoErDr;
                String saDuJoErLado;
                if (Math.abs(saDuJoErDx) >= Math.abs(saDuJoErDy)) {
                    saDuJoErDr = saDuJoErBp[1] - saDuJoErBx[1];
                    saDuJoErDc = saDuJoErDx > 0 ? saDuJoErBp[2] + 1 - saDuJoErBx[0] : saDuJoErBp[0] - 1 - saDuJoErBx[2];
                    saDuJoErLado = saDuJoErDx > 0 ? "a la derecha" : "a la izquierda";
                } else {
                    saDuJoErDc = saDuJoErBp[0] - saDuJoErBx[0];
                    saDuJoErDr = saDuJoErDy > 0 ? saDuJoErBp[3] + 1 - saDuJoErBx[1] : saDuJoErBp[1] - 1 - saDuJoErBx[3];
                    saDuJoErLado = saDuJoErDy > 0 ? "debajo" : "arriba";
                }
                saDuJoErDc = saDuJoErSinChoque(saDuJoErX, saDuJoErFinales, saDuJoErDc, saDuJoErDr);
                saDuJoErAvisos.add(saDuJoErNombre + " no está pegado a los demás en ninguna foto; quedó " + saDuJoErLado
                        + " de forma provisoria. Saca una foto de frente con todos juntos o colócalo a mano.");
                return new int[]{saDuJoErDc, saDuJoErDr};
            }
        }
        int[] saDuJoErTodo = saDuJoErCaja(saDuJoErFinales.values());
        int saDuJoErDc = saDuJoErSinChoque(saDuJoErX, saDuJoErFinales, saDuJoErTodo[2] + 1 - saDuJoErBx[0], saDuJoErTodo[1] - saDuJoErBx[1]);
        saDuJoErAvisos.add("No se sabe dónde va " + saDuJoErNombre + ": no aparece junto a los demás en ninguna foto. Saca una"
                + " foto de frente con todos juntos o colócalo a mano.");
        return new int[]{saDuJoErDc, saDuJoErTodo[1] - saDuJoErBx[1]};
    }

    private static int saDuJoErSinChoque(SaDuJoErComponente saDuJoErX, Map<Integer, int[]> saDuJoErFinales, int saDuJoErDc, int saDuJoErDr) {
        Set<String> saDuJoErOcupadas = new HashSet<>();
        saDuJoErFinales.values().forEach(saDuJoErC -> saDuJoErOcupadas.add(saDuJoErC[0] + "," + saDuJoErC[1]));
        int saDuJoErIntento = saDuJoErDc;
        for (int saDuJoErN = 0; saDuJoErN < 1000; saDuJoErN++) {
            final int saDuJoErD = saDuJoErIntento;
            boolean saDuJoErChoca = saDuJoErX.celdas.values().stream().anyMatch(saDuJoErC -> saDuJoErOcupadas.contains((saDuJoErC[0] + saDuJoErD) + "," + (saDuJoErC[1] + saDuJoErDr)));
            if (!saDuJoErChoca) {
                return saDuJoErD;
            }
            saDuJoErIntento++;
        }
        return saDuJoErIntento;
    }

    private static Point saDuJoErCentroide(List<SaDuJoErMarca> saDuJoErFoto, Set<Integer> saDuJoErIds) {
        double saDuJoErX = 0;
        double saDuJoErY = 0;
        int saDuJoErN = 0;
        for (SaDuJoErMarca saDuJoErM : saDuJoErFoto) {
            if (saDuJoErIds.contains(saDuJoErM.id())) {
                saDuJoErX += saDuJoErM.saDuJoErCentro().x;
                saDuJoErY += saDuJoErM.saDuJoErCentro().y;
                saDuJoErN++;
            }
        }
        return saDuJoErN == 0 ? null : new Point(saDuJoErX / saDuJoErN, saDuJoErY / saDuJoErN);
    }

    private static double saDuJoErLadoMedio(List<SaDuJoErMarca> saDuJoErFoto, Set<Integer> saDuJoErIds) {
        return saDuJoErFoto.stream().filter(saDuJoErM -> saDuJoErIds.contains(saDuJoErM.id())).mapToDouble(SaDuJoErMarca::saDuJoErLado).average().orElse(1);
    }

    /** {minCol, minFila, maxCol, maxFila}. */
    private static int[] saDuJoErCaja(Iterable<int[]> saDuJoErCeldas) {
        int[] saDuJoErB = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int[] saDuJoErC : saDuJoErCeldas) {
            saDuJoErB[0] = Math.min(saDuJoErB[0], saDuJoErC[0]);
            saDuJoErB[1] = Math.min(saDuJoErB[1], saDuJoErC[1]);
            saDuJoErB[2] = Math.max(saDuJoErB[2], saDuJoErC[0]);
            saDuJoErB[3] = Math.max(saDuJoErB[3], saDuJoErC[1]);
        }
        return saDuJoErB;
    }

    /** Lleva el mapa a 0,0 y revisa que no haya dos receptoras en la misma celda. */
    private static SaDuJoErResultado saDuJoErNormalizar(Map<Integer, int[]> saDuJoErCeldas, List<Integer> saDuJoErFaltantes, List<String> saDuJoErAvisos,
                                        List<SaDuJoErParedUbicada> saDuJoErParedes, int saDuJoErW, int saDuJoErH, List<Integer> saDuJoErSinEnlace) {
        List<String> saDuJoErErrores = new ArrayList<>();
        if (saDuJoErCeldas.isEmpty()) {
            return new SaDuJoErResultado(Map.of(), List.copyOf(saDuJoErFaltantes), List.of(), List.copyOf(saDuJoErAvisos), List.copyOf(saDuJoErParedes),
                    saDuJoErW, saDuJoErH, List.copyOf(saDuJoErSinEnlace));
        }
        int[] saDuJoErB = saDuJoErCaja(saDuJoErCeldas.values());
        Map<Integer, int[]> saDuJoErN = new LinkedHashMap<>();
        Map<String, Integer> saDuJoErOcupadas = new HashMap<>();
        saDuJoErCeldas.forEach((saDuJoErId, saDuJoErC) -> {
            int[] saDuJoErK = {saDuJoErC[0] - saDuJoErB[0], saDuJoErC[1] - saDuJoErB[1]};
            saDuJoErN.put(saDuJoErId, saDuJoErK);
            Integer saDuJoErOtro = saDuJoErOcupadas.put(saDuJoErK[0] + "," + saDuJoErK[1], saDuJoErId);
            if (saDuJoErOtro != null) {
                saDuJoErErrores.add("Las marcas " + saDuJoErOtro + " y " + saDuJoErId + " quedaron en el mismo lugar. Toma otra foto.");
            }
        });
        List<SaDuJoErParedUbicada> saDuJoErMovidas = saDuJoErParedes.stream()
                .map(saDuJoErU -> new SaDuJoErParedUbicada(saDuJoErU.pared(), saDuJoErU.dc() - saDuJoErB[0], saDuJoErU.dr() - saDuJoErB[1])).toList();
        return new SaDuJoErResultado(saDuJoErN, List.copyOf(saDuJoErFaltantes), List.copyOf(saDuJoErErrores), List.copyOf(saDuJoErAvisos), saDuJoErMovidas, saDuJoErW, saDuJoErH,
                List.copyOf(saDuJoErSinEnlace));
    }
}
