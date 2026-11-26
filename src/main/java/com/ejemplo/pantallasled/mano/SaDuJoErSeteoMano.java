package com.ejemplo.pantallasled.mano;

import com.ejemplo.pantallasled.model.SaDuJoErGabinete;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;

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
public final class SaDuJoErSeteoMano {

    private SaDuJoErSeteoMano() {
    }

    /** Una línea de la comprobación «Leer y comprobar». */
    public record SaDuJoErComprobacion(boolean ok, String texto) {
    }

    /** El mapa como pantalla para el seteo: X = columna × ancho, Y = fila × alto, en el orden del cable de cada puerto. */
    public static SaDuJoErResultadoPantalla saDuJoErAResultado(SaDuJoErMapaMano saDuJoErM) {
        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = saDuJoErM.saDuJoErRevisar();
        List<SaDuJoErGabinete> saDuJoErRecorrido = new ArrayList<>();
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErR.ruta().size(); saDuJoErI++) {
            SaDuJoErMapaMano.SaDuJoErCelda saDuJoErK = saDuJoErR.ruta().get(saDuJoErI);
            saDuJoErRecorrido.add(new SaDuJoErGabinete(saDuJoErK.c(), saDuJoErK.f(), saDuJoErR.saDuJoErPuertoDe(saDuJoErI), saDuJoErR.saDuJoErOrdenEnPuerto(saDuJoErI), saDuJoErK.c() * saDuJoErM.saDuJoErPxAncho(),
                    saDuJoErK.f() * saDuJoErM.saDuJoErPxAlto(), saDuJoErM.saDuJoErPxAncho(), saDuJoErM.saDuJoErPxAlto()));
        }
        int saDuJoErUsados = saDuJoErRecorrido.stream().mapToInt(SaDuJoErGabinete::puerto).max().orElse(1);
        int saDuJoErResX = saDuJoErM.saDuJoErColumnas() * saDuJoErM.saDuJoErPxAncho();
        int saDuJoErResY = saDuJoErM.saDuJoErFilas() * saDuJoErM.saDuJoErPxAlto();
        return new SaDuJoErResultadoPantalla(saDuJoErM.saDuJoErColumnas(), saDuJoErM.saDuJoErFilas(), saDuJoErM.saDuJoErPxAncho(), saDuJoErM.saDuJoErPxAlto(), 0, 0, saDuJoErResX, saDuJoErResY,
                (long) saDuJoErRecorrido.size() * saDuJoErM.saDuJoErPxAncho() * saDuJoErM.saDuJoErPxAlto(), 0, 0, 0, saDuJoErRecorrido.size(), 0, saDuJoErUsados, 2,
                saDuJoErR.capacidad(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.copyOf(saDuJoErRecorrido), List.of(), List.of());
    }

    /**
     * Compara lo que se seteó con lo que la tarjeta tiene ahora (leído con «Buscar», solo lectura).
     * Mira, puerto por puerto, cuántas receptoras responden, el área del puerto y la X/Y y carga de cada una.
     */
    public static List<SaDuJoErComprobacion> saDuJoErComparar(SaDuJoErPlanSeteo saDuJoErAplicado, SaDuJoErInfoTarjeta saDuJoErLeida) {
        List<SaDuJoErComprobacion> saDuJoErOut = new ArrayList<>();
        int saDuJoErEsperadas = saDuJoErAplicado.saDuJoErTotalReceptoras();
        saDuJoErOut.add(new SaDuJoErComprobacion(saDuJoErLeida.saDuJoErTotalReceptoras() == saDuJoErEsperadas,
                "Responden " + saDuJoErLeida.saDuJoErTotalReceptoras() + " de " + saDuJoErEsperadas + " receptoras"));
        List<String> saDuJoErDiferencias = new ArrayList<>();
        for (SaDuJoErPlanSeteo.SaDuJoErPlanPuerto saDuJoErPp : saDuJoErAplicado.puertos()) {
            SaDuJoErInfoTarjeta.SaDuJoErPuertoDetectado saDuJoErD = saDuJoErPp.puerto() < saDuJoErLeida.detalle().size() ? saDuJoErLeida.detalle().get(saDuJoErPp.puerto()) : null;
            if (saDuJoErD == null) {
                if (!saDuJoErPp.receptoras().isEmpty()) {
                    saDuJoErDiferencias.add("el puerto " + saDuJoErPp.saDuJoErNumero() + " no se pudo leer");
                }
                continue;
            }
            if (saDuJoErPp.receptoras().isEmpty()) {
                continue;       // puerto sin uso: no se compara lo que tenga
            }
            if (saDuJoErD.ancho() != saDuJoErPp.ancho() || saDuJoErD.alto() != saDuJoErPp.alto() || saDuJoErD.x() != saDuJoErPp.x() || saDuJoErD.y() != saDuJoErPp.y()) {
                saDuJoErDiferencias.add("puerto " + saDuJoErPp.saDuJoErNumero() + ": área " + saDuJoErD.ancho() + "×" + saDuJoErD.alto() + " en " + saDuJoErD.x() + "," + saDuJoErD.y()
                        + " (se seteó " + saDuJoErPp.ancho() + "×" + saDuJoErPp.alto() + " en " + saDuJoErPp.x() + "," + saDuJoErPp.y() + ")");
            }
            for (SaDuJoErPlanSeteo.SaDuJoErPlanReceptora saDuJoErPr : saDuJoErPp.receptoras()) {
                if (saDuJoErPr.indice() >= saDuJoErD.receptoras().size()) {
                    saDuJoErDiferencias.add("P:0" + saDuJoErPp.saDuJoErNumero() + " #" + String.format("%03d", saDuJoErPr.indice() + 1) + " no responde");
                    continue;
                }
                SaDuJoErInfoTarjeta.SaDuJoErReceptoraDetectada saDuJoErRd = saDuJoErD.receptoras().get(saDuJoErPr.indice());
                if (saDuJoErRd.x() != saDuJoErPr.x() || saDuJoErRd.y() != saDuJoErPr.y() || saDuJoErRd.ancho() != saDuJoErPr.ancho() || saDuJoErRd.alto() != saDuJoErPr.alto()) {
                    saDuJoErDiferencias.add("P:0" + saDuJoErPp.saDuJoErNumero() + " #" + String.format("%03d", saDuJoErPr.indice() + 1) + " se leyó en X "
                            + saDuJoErRd.x() + ", Y " + saDuJoErRd.y() + " (" + saDuJoErRd.ancho() + "×" + saDuJoErRd.alto() + "); se seteó en X " + saDuJoErPr.x()
                            + ", Y " + saDuJoErPr.y() + " (" + saDuJoErPr.ancho() + "×" + saDuJoErPr.alto() + ")");
                }
            }
        }
        if (saDuJoErDiferencias.isEmpty()) {
            saDuJoErOut.add(new SaDuJoErComprobacion(true, "Mapa igual al seteado: áreas de puerto y X/Y de cada receptora en orden"));
        } else {
            saDuJoErDiferencias.stream().limit(6).forEach(saDuJoErT -> saDuJoErOut.add(new SaDuJoErComprobacion(false, saDuJoErT)));
            if (saDuJoErDiferencias.size() > 6) {
                saDuJoErOut.add(new SaDuJoErComprobacion(false, "… y " + (saDuJoErDiferencias.size() - 6) + " diferencias más"));
            }
        }
        for (SaDuJoErPlanSeteo.SaDuJoErPlanPuerto saDuJoErPp : saDuJoErAplicado.puertos()) {
            if (!saDuJoErPp.receptoras().isEmpty()) {
                long saDuJoErPx = (long) saDuJoErPp.ancho() * saDuJoErPp.alto();
                saDuJoErOut.add(new SaDuJoErComprobacion(saDuJoErPx <= SaDuJoErMapaMano.MAX_PX_PUERTO, "Puerto " + saDuJoErPp.saDuJoErNumero() + ": "
                        + String.format("%,d", saDuJoErPx).replace(',', '.') + " px (máximo 650.000)"));
            }
        }
        return saDuJoErOut;
    }

    // ------------------------------------------------------------------ archivo (no toca la tarjeta)

    public static void saDuJoErGuardarArchivo(Path saDuJoErArchivo, SaDuJoErMapaMano saDuJoErM) throws IOException {
        Properties saDuJoErP = new Properties();
        saDuJoErP.setProperty("app", "LED Setup");
        saDuJoErP.setProperty("version", "1");
        saDuJoErP.setProperty("columnas", String.valueOf(saDuJoErM.saDuJoErColumnas()));
        saDuJoErP.setProperty("filas", String.valueOf(saDuJoErM.saDuJoErFilas()));
        saDuJoErP.setProperty("pixelesAncho", String.valueOf(saDuJoErM.saDuJoErPxAncho()));
        saDuJoErP.setProperty("pixelesAlto", String.valueOf(saDuJoErM.saDuJoErPxAlto()));
        saDuJoErP.setProperty("vacios", saDuJoErCeldas(new ArrayList<>(saDuJoErM.saDuJoErVacias())));
        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = saDuJoErM.saDuJoErRevisar();
        List<SaDuJoErMapaMano.SaDuJoErCelda> saDuJoErP1 = new ArrayList<>();
        List<SaDuJoErMapaMano.SaDuJoErCelda> saDuJoErP2 = new ArrayList<>();
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErR.ruta().size(); saDuJoErI++) {
            (saDuJoErR.saDuJoErPuertoDe(saDuJoErI) == 1 ? saDuJoErP1 : saDuJoErP2).add(saDuJoErR.ruta().get(saDuJoErI));
        }
        saDuJoErP.setProperty("puerto1", saDuJoErCeldas(saDuJoErP1));
        saDuJoErP.setProperty("puerto2", saDuJoErCeldas(saDuJoErP2));
        try (Writer saDuJoErW = Files.newBufferedWriter(saDuJoErArchivo, StandardCharsets.UTF_8)) {
            saDuJoErP.store(saDuJoErW, "Mapa de LED Setup: columna,fila de cada gabinete en el orden del cable de cada puerto");
        }
    }

    public static void saDuJoErAbrirArchivo(Path saDuJoErArchivo, SaDuJoErMapaMano saDuJoErM) throws IOException {
        Properties saDuJoErP = new Properties();
        try (Reader saDuJoErR = Files.newBufferedReader(saDuJoErArchivo, StandardCharsets.UTF_8)) {
            saDuJoErP.load(saDuJoErR);
        }
        if (!"LED Setup".equals(saDuJoErP.getProperty("app"))) {
            throw new IOException("Ese archivo no es un mapa de LED Setup.");
        }
        try {
            int saDuJoErCols = Integer.parseInt(saDuJoErP.getProperty("columnas"));
            int saDuJoErFilas = Integer.parseInt(saDuJoErP.getProperty("filas"));
            int saDuJoErPw = Integer.parseInt(saDuJoErP.getProperty("pixelesAncho"));
            int saDuJoErPh = Integer.parseInt(saDuJoErP.getProperty("pixelesAlto"));
            if (saDuJoErCols < 1 || saDuJoErFilas < 1 || saDuJoErCols > 32 || saDuJoErFilas > 32 || saDuJoErPw < 8 || saDuJoErPh < 8 || saDuJoErPw > 1024 || saDuJoErPh > 1024) {
                throw new IOException("El mapa tiene medidas fuera de rango.");
            }
            Set<SaDuJoErMapaMano.SaDuJoErCelda> saDuJoErVacias = new LinkedHashSet<>(saDuJoErLeerCeldas(saDuJoErP.getProperty("vacios", ""), saDuJoErCols, saDuJoErFilas));
            List<SaDuJoErMapaMano.SaDuJoErCelda> saDuJoErP1 = saDuJoErLeerCeldas(saDuJoErP.getProperty("puerto1", ""), saDuJoErCols, saDuJoErFilas);
            List<SaDuJoErMapaMano.SaDuJoErCelda> saDuJoErP2 = saDuJoErLeerCeldas(saDuJoErP.getProperty("puerto2", ""), saDuJoErCols, saDuJoErFilas);
            Set<SaDuJoErMapaMano.SaDuJoErCelda> saDuJoErTodas = new LinkedHashSet<>(saDuJoErP1);
            saDuJoErTodas.addAll(saDuJoErP2);
            if (saDuJoErTodas.size() != saDuJoErP1.size() + saDuJoErP2.size() || saDuJoErTodas.stream().anyMatch(saDuJoErVacias::contains)) {
                throw new IOException("El mapa repite gabinetes o numera un lugar vacío.");
            }
            saDuJoErM.saDuJoErCargar(saDuJoErCols, saDuJoErFilas, saDuJoErPw, saDuJoErPh, saDuJoErVacias, saDuJoErP1, saDuJoErP2);
        } catch (NumberFormatException saDuJoErE) {
            throw new IOException("Ese archivo no es un mapa de LED Setup.", saDuJoErE);
        }
    }

    private static String saDuJoErCeldas(List<SaDuJoErMapaMano.SaDuJoErCelda> saDuJoErCs) {
        StringBuilder saDuJoErSb = new StringBuilder();
        for (SaDuJoErMapaMano.SaDuJoErCelda saDuJoErK : saDuJoErCs) {
            if (!saDuJoErSb.isEmpty()) saDuJoErSb.append(' ');
            saDuJoErSb.append(saDuJoErK.c()).append(',').append(saDuJoErK.f());
        }
        return saDuJoErSb.toString();
    }

    private static List<SaDuJoErMapaMano.SaDuJoErCelda> saDuJoErLeerCeldas(String saDuJoErTexto, int saDuJoErCols, int saDuJoErFilas) throws IOException {
        List<SaDuJoErMapaMano.SaDuJoErCelda> saDuJoErOut = new ArrayList<>();
        for (String saDuJoErPar : saDuJoErTexto.trim().split("\\s+")) {
            if (saDuJoErPar.isBlank()) continue;
            String[] saDuJoErCf = saDuJoErPar.split(",");
            if (saDuJoErCf.length != 2) throw new IOException("Celda mal escrita: " + saDuJoErPar);
            int saDuJoErC = Integer.parseInt(saDuJoErCf[0]);
            int saDuJoErF = Integer.parseInt(saDuJoErCf[1]);
            if (saDuJoErC < 0 || saDuJoErF < 0 || saDuJoErC >= saDuJoErCols || saDuJoErF >= saDuJoErFilas) throw new IOException("Celda fuera del mapa: " + saDuJoErPar);
            saDuJoErOut.add(new SaDuJoErMapaMano.SaDuJoErCelda(saDuJoErC, saDuJoErF));
        }
        return saDuJoErOut;
    }
}
