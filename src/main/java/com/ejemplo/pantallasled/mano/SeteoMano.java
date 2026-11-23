package com.ejemplo.pantallasled.mano;

import com.ejemplo.pantallasled.model.Gabinete;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

/**
 * Puente entre el mapa de «Setear a mano» y el seteo de siempre. No escribe en la tarjeta: arma el
 * {@link ResultadoPantalla} que {@code TarjetaNovastarService.planificar} ya sabe revisar (respaldo, RAM,
 * relectura, vuelta atrás, receptoras por puerto y 650 000 px por puerto), compara lo leído con lo seteado y
 * guarda/abre el mapa en un archivo.
 */
public final class SeteoMano {

    private SeteoMano() {
    }

    /** Una línea de la comprobación «Leer y comprobar». */
    public record Comprobacion(boolean ok, String texto) {
    }

    /** El mapa como pantalla para el seteo: X = columna × ancho, Y = fila × alto, en el orden del cable de cada puerto. */
    public static ResultadoPantalla aResultado(MapaMano m) {
        MapaMano.Revision r = m.revisar();
        List<Gabinete> recorrido = new ArrayList<>();
        for (int i = 0; i < r.ruta().size(); i++) {
            MapaMano.Celda k = r.ruta().get(i);
            recorrido.add(new Gabinete(k.c(), k.f(), r.puertoDe(i), r.ordenEnPuerto(i), k.c() * m.pxAncho(),
                    k.f() * m.pxAlto(), m.pxAncho(), m.pxAlto()));
        }
        int usados = recorrido.stream().mapToInt(Gabinete::puerto).max().orElse(1);
        int resX = m.columnas() * m.pxAncho();
        int resY = m.filas() * m.pxAlto();
        return new ResultadoPantalla(m.columnas(), m.filas(), m.pxAncho(), m.pxAlto(), 0, 0, resX, resY,
                (long) recorrido.size() * m.pxAncho() * m.pxAlto(), 0, 0, 0, recorrido.size(), 0, usados, 2,
                r.capacidad(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.copyOf(recorrido), List.of(), List.of());
    }

    /**
     * Compara lo que se seteó con lo que la tarjeta tiene ahora (leído con «Buscar», solo lectura).
     * Mira, puerto por puerto, cuántas receptoras responden, el área del puerto y la X/Y y carga de cada una.
     */
    public static List<Comprobacion> comparar(PlanSeteo aplicado, InfoTarjeta leida) {
        List<Comprobacion> out = new ArrayList<>();
        int esperadas = aplicado.totalReceptoras();
        out.add(new Comprobacion(leida.totalReceptoras() == esperadas,
                "Responden " + leida.totalReceptoras() + " de " + esperadas + " receptoras"));
        List<String> diferencias = new ArrayList<>();
        for (PlanSeteo.PlanPuerto pp : aplicado.puertos()) {
            InfoTarjeta.PuertoDetectado d = pp.puerto() < leida.detalle().size() ? leida.detalle().get(pp.puerto()) : null;
            if (d == null) {
                if (!pp.receptoras().isEmpty()) {
                    diferencias.add("el puerto " + pp.numero() + " no se pudo leer");
                }
                continue;
            }
            if (pp.receptoras().isEmpty()) {
                continue;       // puerto sin uso: no se compara lo que tenga
            }
            if (d.ancho() != pp.ancho() || d.alto() != pp.alto() || d.x() != pp.x() || d.y() != pp.y()) {
                diferencias.add("puerto " + pp.numero() + ": área " + d.ancho() + "×" + d.alto() + " en " + d.x() + "," + d.y()
                        + " (se seteó " + pp.ancho() + "×" + pp.alto() + " en " + pp.x() + "," + pp.y() + ")");
            }
            for (PlanSeteo.PlanReceptora pr : pp.receptoras()) {
                if (pr.indice() >= d.receptoras().size()) {
                    diferencias.add("P:0" + pp.numero() + " #" + String.format("%03d", pr.indice() + 1) + " no responde");
                    continue;
                }
                InfoTarjeta.ReceptoraDetectada rd = d.receptoras().get(pr.indice());
                if (rd.x() != pr.x() || rd.y() != pr.y() || rd.ancho() != pr.ancho() || rd.alto() != pr.alto()) {
                    diferencias.add("P:0" + pp.numero() + " #" + String.format("%03d", pr.indice() + 1) + " se leyó en X "
                            + rd.x() + ", Y " + rd.y() + " (" + rd.ancho() + "×" + rd.alto() + "); se seteó en X " + pr.x()
                            + ", Y " + pr.y() + " (" + pr.ancho() + "×" + pr.alto() + ")");
                }
            }
        }
        if (diferencias.isEmpty()) {
            out.add(new Comprobacion(true, "Mapa igual al seteado: áreas de puerto y X/Y de cada receptora en orden"));
        } else {
            diferencias.stream().limit(6).forEach(t -> out.add(new Comprobacion(false, t)));
            if (diferencias.size() > 6) {
                out.add(new Comprobacion(false, "… y " + (diferencias.size() - 6) + " diferencias más"));
            }
        }
        for (PlanSeteo.PlanPuerto pp : aplicado.puertos()) {
            if (!pp.receptoras().isEmpty()) {
                long px = (long) pp.ancho() * pp.alto();
                out.add(new Comprobacion(px <= MapaMano.MAX_PX_PUERTO, "Puerto " + pp.numero() + ": "
                        + String.format("%,d", px).replace(',', '.') + " px (máximo 650.000)"));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ archivo (no toca la tarjeta)

    public static void guardarArchivo(Path archivo, MapaMano m) throws IOException {
        Properties p = new Properties();
        p.setProperty("app", "LED Setup");
        p.setProperty("version", "1");
        p.setProperty("columnas", String.valueOf(m.columnas()));
        p.setProperty("filas", String.valueOf(m.filas()));
        p.setProperty("pixelesAncho", String.valueOf(m.pxAncho()));
        p.setProperty("pixelesAlto", String.valueOf(m.pxAlto()));
        p.setProperty("vacios", celdas(new ArrayList<>(m.vacias())));
        MapaMano.Revision r = m.revisar();
        List<MapaMano.Celda> p1 = new ArrayList<>();
        List<MapaMano.Celda> p2 = new ArrayList<>();
        for (int i = 0; i < r.ruta().size(); i++) {
            (r.puertoDe(i) == 1 ? p1 : p2).add(r.ruta().get(i));
        }
        p.setProperty("puerto1", celdas(p1));
        p.setProperty("puerto2", celdas(p2));
        try (Writer w = Files.newBufferedWriter(archivo, StandardCharsets.UTF_8)) {
            p.store(w, "Mapa de LED Setup: columna,fila de cada gabinete en el orden del cable de cada puerto");
        }
    }

    public static void abrirArchivo(Path archivo, MapaMano m) throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            p.load(r);
        }
        if (!"LED Setup".equals(p.getProperty("app"))) {
            throw new IOException("Ese archivo no es un mapa de LED Setup.");
        }
        try {
            int cols = Integer.parseInt(p.getProperty("columnas"));
            int filas = Integer.parseInt(p.getProperty("filas"));
            int pw = Integer.parseInt(p.getProperty("pixelesAncho"));
            int ph = Integer.parseInt(p.getProperty("pixelesAlto"));
            if (cols < 1 || filas < 1 || cols > 32 || filas > 32 || pw < 8 || ph < 8 || pw > 1024 || ph > 1024) {
                throw new IOException("El mapa tiene medidas fuera de rango.");
            }
            Set<MapaMano.Celda> vacias = new LinkedHashSet<>(leerCeldas(p.getProperty("vacios", ""), cols, filas));
            List<MapaMano.Celda> p1 = leerCeldas(p.getProperty("puerto1", ""), cols, filas);
            List<MapaMano.Celda> p2 = leerCeldas(p.getProperty("puerto2", ""), cols, filas);
            Set<MapaMano.Celda> todas = new LinkedHashSet<>(p1);
            todas.addAll(p2);
            if (todas.size() != p1.size() + p2.size() || todas.stream().anyMatch(vacias::contains)) {
                throw new IOException("El mapa repite gabinetes o numera un lugar vacío.");
            }
            m.cargar(cols, filas, pw, ph, vacias, p1, p2);
        } catch (NumberFormatException e) {
            throw new IOException("Ese archivo no es un mapa de LED Setup.", e);
        }
    }

    private static String celdas(List<MapaMano.Celda> cs) {
        StringBuilder sb = new StringBuilder();
        for (MapaMano.Celda k : cs) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(k.c()).append(',').append(k.f());
        }
        return sb.toString();
    }

    private static List<MapaMano.Celda> leerCeldas(String texto, int cols, int filas) throws IOException {
        List<MapaMano.Celda> out = new ArrayList<>();
        for (String par : texto.trim().split("\\s+")) {
            if (par.isBlank()) continue;
            String[] cf = par.split(",");
            if (cf.length != 2) throw new IOException("Celda mal escrita: " + par);
            int c = Integer.parseInt(cf[0]);
            int f = Integer.parseInt(cf[1]);
            if (c < 0 || f < 0 || c >= cols || f >= filas) throw new IOException("Celda fuera del mapa: " + par);
            out.add(new MapaMano.Celda(c, f));
        }
        return out;
    }
}
