package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.*;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Locale;

/**
 * Genera los archivos que se entregan al cliente o se llevan a la obra.
 * El informe es un HTML autocontenido (con la imagen dentro): se abre sin internet
 * en cualquier navegador y desde ahi se imprime o se guarda como PDF.
 */
@Service
public class SaDuJoErExportadorService {

    private static final String[] COLORES = {
            "#2f9bff", "#3fb950", "#f0b429", "#d2a8ff", "#ff7b72",
            "#56d4dd", "#ff9f4a", "#a5d6ff", "#f778ba", "#b8e986"};

    public String saDuJoErCsvReceptoras(SaDuJoErProyecto saDuJoErP, SaDuJoErResultadoPantalla saDuJoErR) {
        StringBuilder saDuJoErSb = new StringBuilder();
        saDuJoErSb.append("N;Pieza;Puerto;Orden en el cable;Columna;Fila;X (px);Y (px);Ancho (px);Alto (px)\n");
        int saDuJoErN = 1;
        for (SaDuJoErGabinete saDuJoErG : saDuJoErR.recorrido()) {
            saDuJoErSb.append(saDuJoErN++).append(';').append(saDuJoErG.pieza() == null ? "" : saDuJoErG.pieza()).append(';').append(saDuJoErG.puerto()).append(';').append(saDuJoErG.orden()).append(';')
                    .append(saDuJoErG.columna() + 1).append(';').append(saDuJoErG.fila() + 1).append(';')
                    .append(saDuJoErG.x()).append(';').append(saDuJoErG.y()).append(';')
                    .append(saDuJoErG.anchoPx()).append(';').append(saDuJoErG.altoPx()).append('\n');
        }
        return saDuJoErSb.toString();
    }

    /** Un slice de Resolume Arena: el rectangulo de pixeles que ocupa una pieza en la salida. */
    public record SaDuJoErSlice(String nombre, int x, int y, int ancho, int alto, String puertos) {
    }

    /**
     * Un slice por pieza (o uno solo si la pantalla es rectangular). Las coordenadas son las mismas X/Y
     * que se escriben en NovaLCT, asi la salida de Resolume cae justo en cada pieza.
     */
    public java.util.List<SaDuJoErSlice> saDuJoErSlices(SaDuJoErProyecto saDuJoErP, SaDuJoErResultadoPantalla saDuJoErR) {
        java.util.List<SaDuJoErSlice> saDuJoErLista = new java.util.ArrayList<>();
        if (!saDuJoErP.saDuJoErPorPiezas()) {
            saDuJoErLista.add(new SaDuJoErSlice(saDuJoErP.getNombre() == null || saDuJoErP.getNombre().isBlank() ? "Pantalla" : saDuJoErP.getNombre(),
                    0, 0, saDuJoErR.resolucionX(), saDuJoErR.resolucionY(), saDuJoErPuertos(saDuJoErR, null)));
            return saDuJoErLista;
        }
        for (SaDuJoErPieza saDuJoErZ : saDuJoErP.getPiezas()) {
            saDuJoErLista.add(new SaDuJoErSlice(saDuJoErZ.getNombre(), saDuJoErZ.getColumna() * saDuJoErR.gabinetePxX(), saDuJoErZ.getFila() * saDuJoErR.gabinetePxY(),
                    saDuJoErZ.getAncho() * saDuJoErR.gabinetePxX(), saDuJoErZ.getAlto() * saDuJoErR.gabinetePxY(), saDuJoErPuertos(saDuJoErR, saDuJoErZ.getNombre())));
        }
        return saDuJoErLista;
    }

    private static String saDuJoErPuertos(SaDuJoErResultadoPantalla saDuJoErR, String saDuJoErPieza) {
        return saDuJoErR.recorrido().stream()
                .filter(saDuJoErG -> saDuJoErPieza == null || saDuJoErPieza.equals(saDuJoErG.pieza()))
                .map(SaDuJoErGabinete::puerto).distinct().sorted()
                .map(String::valueOf).collect(java.util.stream.Collectors.joining(" y "));
    }

    /** Guia en texto para armar los slices en Resolume Arena (Advanced Output). */
    public String saDuJoErGuiaSlices(SaDuJoErProyecto saDuJoErP, SaDuJoErResultadoPantalla saDuJoErR) {
        java.util.List<SaDuJoErSlice> saDuJoErLista = saDuJoErSlices(saDuJoErP, saDuJoErR);
        StringBuilder saDuJoErSb = new StringBuilder();
        saDuJoErSb.append("SLICES PARA RESOLUME ARENA - ").append(saDuJoErP.getNombre()).append("\r\n");
        saDuJoErSb.append("Pantalla completa: ").append(saDuJoErR.resolucionX()).append(" x ").append(saDuJoErR.resolucionY())
                .append(" px (1 pixel = 1 LED)\r\n\r\n");
        saDuJoErSb.append("PASOS\r\n");
        saDuJoErSb.append("1. Composition > Settings: tamaño ").append(saDuJoErR.resolucionX()).append(" x ")
                .append(saDuJoErR.resolucionY()).append(" (o el del procesador si es mayor).\r\n");
        saDuJoErSb.append("2. Output > Advanced Output > Screen: elige la salida que va al procesador o a la emisora.\r\n");
        saDuJoErSb.append("3. Por cada fila de la tabla: Add Slice, ponle el nombre y escribe X, Y, Width y Height en\r\n");
        saDuJoErSb.append("   Input Selection y los mismos valores en Output Transformation.\r\n");
        saDuJoErSb.append("4. Carga el PNG \"Mapa para Resolume\" como clip: cada slice debe mostrar sus números.\r\n\r\n");
        saDuJoErSb.append(String.format(Locale.ROOT, "%-3s %-16s %6s %6s %7s %7s   %s\r\n", "N", "Slice", "X", "Y", "Width", "Height", "Puerto(s)"));
        int saDuJoErN = 1;
        for (SaDuJoErSlice saDuJoErS : saDuJoErLista) {
            saDuJoErSb.append(String.format(Locale.ROOT, "%-3d %-16s %6d %6d %7d %7d   %s\r\n", saDuJoErN++, saDuJoErS.nombre(), saDuJoErS.x(), saDuJoErS.y(),
                    saDuJoErS.ancho(), saDuJoErS.alto(), saDuJoErS.puertos()));
        }
        saDuJoErSb.append("\r\nLas posiciones son las mismas X / Y de NovaLCT: lo que Resolume envía a cada slice cae\r\n");
        saDuJoErSb.append("exactamente en esa pieza de la pantalla. Si cambias la forma en la app, vuelve a exportar.\r\n");
        return saDuJoErSb.toString();
    }

    public String saDuJoErInformeHtml(SaDuJoErProyecto saDuJoErP, SaDuJoErResultadoPantalla saDuJoErR, byte[] saDuJoErPngMapa) {
        SaDuJoErModulo saDuJoErM = saDuJoErP.getModulo();
        StringBuilder saDuJoErH = new StringBuilder();
        saDuJoErH.append("<!doctype html><html lang=\"es\"><head><meta charset=\"utf-8\"><title>")
                .append(saDuJoErEsc(saDuJoErP.getNombre())).append(" - LED Setup</title><style>")
                .append("body{font:14px/1.5 'Segoe UI',Arial,sans-serif;color:#1b1f24;max-width:960px;margin:24px auto;padding:0 16px}")
                .append("h1{margin:0;font-size:24px}h2{font-size:16px;margin:26px 0 8px;border-bottom:2px solid #2f9bff;padding-bottom:4px}")
                .append(".sub{color:#57606a}.kpis{display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-top:14px}")
                .append(".kpi{border:1px solid #d0d7de;border-radius:8px;padding:8px 10px}.kpi b{display:block;font-size:18px}")
                .append("table{border-collapse:collapse;width:100%;font-size:12.5px}td,th{border:1px solid #d0d7de;padding:4px 6px;text-align:left}")
                .append("th{background:#f3f5f7}img{width:100%;border-radius:8px}.ok{color:#1a7f37}.aviso{color:#9a6700}.error{color:#cf222e}")
                .append("ol li{margin:6px 0}code{background:#eef3f8;padding:1px 5px;border-radius:4px}i.c{display:inline-block;width:10px;height:10px;border-radius:2px;margin-right:4px}")
                .append("@media print{h2{break-after:avoid}table,img{break-inside:avoid}}</style></head><body>");

        saDuJoErH.append("<h1>").append(saDuJoErEsc(saDuJoErP.getNombre())).append("</h1><div class=\"sub\">")
                .append(saDuJoErEsc(saDuJoErP.getCliente() == null ? "" : saDuJoErP.getCliente())).append(" &middot; ")
                .append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")))
                .append(" &middot; generado con LED Setup</div>");

        saDuJoErH.append("<div class=\"kpis\">");
        saDuJoErKpi(saDuJoErH, saDuJoErR.resolucionX() + " x " + saDuJoErR.resolucionY() + " px", "Resolución");
        saDuJoErKpi(saDuJoErH, saDuJoErF2(saDuJoErR.anchoRealM()) + " x " + saDuJoErF2(saDuJoErR.altoRealM()) + " m", "Medida real (" + saDuJoErF2(saDuJoErR.areaM2()) + " m²)");
        saDuJoErKpi(saDuJoErH, saDuJoErR.columnas() + " x " + saDuJoErR.filas() + " = " + saDuJoErR.gabinetes(), "Gabinetes (columnas x filas)");
        saDuJoErKpi(saDuJoErH, String.valueOf(saDuJoErR.modulos()), "Módulos " + saDuJoErEsc(saDuJoErM.getNombre()));
        saDuJoErKpi(saDuJoErH, saDuJoErR.puertosUsados() + " de " + saDuJoErR.puertosDisponibles(), "Puertos de la " + saDuJoErEsc(saDuJoErP.getEmisora().getNombre()));
        saDuJoErKpi(saDuJoErH, saDuJoErF2(saDuJoErR.consumoMaxW() / 1000) + " kW", "Consumo máximo (" + saDuJoErF2(saDuJoErR.corrienteMaxA()) + " A a " + saDuJoErP.getVoltaje() + " V)");
        saDuJoErH.append("</div>");

        saDuJoErH.append("<h2>Revisión</h2><ul>");
        for (SaDuJoErAlerta saDuJoErA : saDuJoErR.alertas()) {
            saDuJoErH.append("<li class=\"").append(saDuJoErA.nivel().name().toLowerCase(Locale.ROOT)).append("\">")
                    .append(saDuJoErEsc(saDuJoErA.mensaje())).append("</li>");
        }
        saDuJoErH.append("</ul>");

        if (saDuJoErPngMapa != null) {
            saDuJoErH.append("<h2>Mapa de cableado</h2><img alt=\"Mapa de cableado\" src=\"data:image/png;base64,")
                    .append(Base64.getEncoder().encodeToString(saDuJoErPngMapa)).append("\"><p>");
            for (int saDuJoErI = 1; saDuJoErI <= saDuJoErR.puertosUsados(); saDuJoErI++) {
                saDuJoErH.append("<i class=\"c\" style=\"background:").append(COLORES[(saDuJoErI - 1) % COLORES.length])
                        .append("\"></i>Puerto ").append(saDuJoErI).append(" &nbsp; ");
            }
            saDuJoErH.append("&#9679; inicio del cable</p>");
        }

        saDuJoErH.append("<h2>Datos técnicos</h2><table>");
        saDuJoErFila(saDuJoErH, "Módulo", saDuJoErM.getNombre() + " - " + saDuJoErM.getAnchoMm() + "x" + saDuJoErM.getAltoMm() + " mm, "
                + saDuJoErM.getPixelesX() + "x" + saDuJoErM.getPixelesY() + " px, escaneo " + saDuJoErM.getEscaneo() + ", chip " + saDuJoErM.getChip());
        saDuJoErFila(saDuJoErH, "Gabinete", saDuJoErP.getModulosAncho() + "x" + saDuJoErP.getModulosAlto() + " módulos = " + saDuJoErR.gabineteMmX() + "x"
                + saDuJoErR.gabineteMmY() + " mm = " + saDuJoErR.gabinetePxX() + "x" + saDuJoErR.gabinetePxY() + " px");
        saDuJoErFila(saDuJoErH, "Tarjeta emisora", saDuJoErP.getEmisora().getNombre());
        saDuJoErFila(saDuJoErH, "Tarjetas receptoras", saDuJoErR.gabinetes() + " x " + saDuJoErP.getReceptora().getNombre());
        saDuJoErFila(saDuJoErH, "Cableado", saDuJoErP.getSentido() + ", empieza " + saDuJoErP.getEsquina().toString().toLowerCase(Locale.ROOT)
                + " (vista de frente)");
        saDuJoErFila(saDuJoErH, "Total de píxeles", String.format(Locale.ROOT, "%,d", saDuJoErR.totalPixeles()));
        saDuJoErFila(saDuJoErH, "Consumo promedio", saDuJoErF2(saDuJoErR.consumoPromW() / 1000) + " kW");
        saDuJoErFila(saDuJoErH, "Fuentes 5 V", saDuJoErR.fuentesTotales() + " (" + saDuJoErR.fuentesPorGabinete() + " por gabinete)");
        saDuJoErFila(saDuJoErH, "Circuitos eléctricos", saDuJoErR.circuitos16A() + " circuitos de 16 A");
        saDuJoErFila(saDuJoErH, "Cables de red", saDuJoErR.gabinetes() + " (" + saDuJoErR.puertosUsados() + " desde la emisora + "
                + (saDuJoErR.gabinetes() - saDuJoErR.puertosUsados()) + " entre gabinetes)");
        saDuJoErFila(saDuJoErH, "Peso aproximado de módulos", saDuJoErF2(saDuJoErR.pesoKg()) + " kg");
        saDuJoErFila(saDuJoErH, "Distancia de visión", "mínima " + saDuJoErF2(saDuJoErR.distanciaMinM()) + " m, ideal desde " + saDuJoErF2(saDuJoErR.distanciaOptimaM()) + " m");
        saDuJoErH.append("</table>");

        saDuJoErH.append("<h2>Pasos en NovaLCT</h2><ol>");
        for (SaDuJoErPasoNovaLct saDuJoErPaso : saDuJoErR.pasos()) {
            saDuJoErH.append("<li><b>").append(saDuJoErEsc(saDuJoErPaso.titulo())).append("</b><br>").append(saDuJoErEsc(saDuJoErPaso.detalle()));
            for (String saDuJoErV : saDuJoErPaso.valores()) {
                saDuJoErH.append("<br><code>").append(saDuJoErEsc(saDuJoErV)).append("</code>");
            }
            saDuJoErH.append("</li>");
        }
        saDuJoErH.append("</ol>");

        saDuJoErH.append("<h2>Tabla de receptoras</h2><table><tr><th>N</th><th>Puerto</th><th>Orden</th><th>Columna</th>")
                .append("<th>Fila</th><th>X</th><th>Y</th><th>Ancho</th><th>Alto</th></tr>");
        int saDuJoErN = 1;
        for (SaDuJoErGabinete saDuJoErG : saDuJoErR.recorrido()) {
            saDuJoErH.append("<tr><td>").append(saDuJoErN++).append("</td><td>").append(saDuJoErG.puerto()).append("</td><td>").append(saDuJoErG.orden())
                    .append("</td><td>").append(saDuJoErG.columna() + 1).append("</td><td>").append(saDuJoErG.fila() + 1)
                    .append("</td><td>").append(saDuJoErG.x()).append("</td><td>").append(saDuJoErG.y()).append("</td><td>")
                    .append(saDuJoErG.anchoPx()).append("</td><td>").append(saDuJoErG.altoPx()).append("</td></tr>");
        }
        saDuJoErH.append("</table>");
        if (saDuJoErP.getNotas() != null && !saDuJoErP.getNotas().isBlank()) {
            saDuJoErH.append("<h2>Notas</h2><p>").append(saDuJoErEsc(saDuJoErP.getNotas())).append("</p>");
        }
        saDuJoErH.append("</body></html>");
        return saDuJoErH.toString();
    }

    private static void saDuJoErKpi(StringBuilder saDuJoErH, String saDuJoErValor, String saDuJoErEtiqueta) {
        saDuJoErH.append("<div class=\"kpi\"><b>").append(saDuJoErEsc(saDuJoErValor)).append("</b>").append(saDuJoErEtiqueta).append("</div>");
    }

    private static void saDuJoErFila(StringBuilder saDuJoErH, String saDuJoErK, String saDuJoErV) {
        saDuJoErH.append("<tr><th>").append(saDuJoErEsc(saDuJoErK)).append("</th><td>").append(saDuJoErEsc(saDuJoErV)).append("</td></tr>");
    }

    private static String saDuJoErF2(double saDuJoErV) {
        return String.format(Locale.ROOT, "%.2f", saDuJoErV);
    }

    static String saDuJoErEsc(String saDuJoErS) {
        if (saDuJoErS == null) {
            return "";
        }
        return saDuJoErS.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
