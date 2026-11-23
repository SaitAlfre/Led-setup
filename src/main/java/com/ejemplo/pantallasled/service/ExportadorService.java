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
public class ExportadorService {

    private static final String[] COLORES = {
            "#2f9bff", "#3fb950", "#f0b429", "#d2a8ff", "#ff7b72",
            "#56d4dd", "#ff9f4a", "#a5d6ff", "#f778ba", "#b8e986"};

    public String csvReceptoras(Proyecto p, ResultadoPantalla r) {
        StringBuilder sb = new StringBuilder();
        sb.append("N;Pieza;Puerto;Orden en el cable;Columna;Fila;X (px);Y (px);Ancho (px);Alto (px)\n");
        int n = 1;
        for (Gabinete g : r.recorrido()) {
            sb.append(n++).append(';').append(g.pieza() == null ? "" : g.pieza()).append(';').append(g.puerto()).append(';').append(g.orden()).append(';')
                    .append(g.columna() + 1).append(';').append(g.fila() + 1).append(';')
                    .append(g.x()).append(';').append(g.y()).append(';')
                    .append(g.anchoPx()).append(';').append(g.altoPx()).append('\n');
        }
        return sb.toString();
    }

    /** Un slice de Resolume Arena: el rectangulo de pixeles que ocupa una pieza en la salida. */
    public record Slice(String nombre, int x, int y, int ancho, int alto, String puertos) {
    }

    /**
     * Un slice por pieza (o uno solo si la pantalla es rectangular). Las coordenadas son las mismas X/Y
     * que se escriben en NovaLCT, asi la salida de Resolume cae justo en cada pieza.
     */
    public java.util.List<Slice> slices(Proyecto p, ResultadoPantalla r) {
        java.util.List<Slice> lista = new java.util.ArrayList<>();
        if (!p.porPiezas()) {
            lista.add(new Slice(p.getNombre() == null || p.getNombre().isBlank() ? "Pantalla" : p.getNombre(),
                    0, 0, r.resolucionX(), r.resolucionY(), puertos(r, null)));
            return lista;
        }
        for (Pieza z : p.getPiezas()) {
            lista.add(new Slice(z.getNombre(), z.getColumna() * r.gabinetePxX(), z.getFila() * r.gabinetePxY(),
                    z.getAncho() * r.gabinetePxX(), z.getAlto() * r.gabinetePxY(), puertos(r, z.getNombre())));
        }
        return lista;
    }

    private static String puertos(ResultadoPantalla r, String pieza) {
        return r.recorrido().stream()
                .filter(g -> pieza == null || pieza.equals(g.pieza()))
                .map(Gabinete::puerto).distinct().sorted()
                .map(String::valueOf).collect(java.util.stream.Collectors.joining(" y "));
    }

    /** Guia en texto para armar los slices en Resolume Arena (Advanced Output). */
    public String guiaSlices(Proyecto p, ResultadoPantalla r) {
        java.util.List<Slice> lista = slices(p, r);
        StringBuilder sb = new StringBuilder();
        sb.append("SLICES PARA RESOLUME ARENA - ").append(p.getNombre()).append("\r\n");
        sb.append("Pantalla completa: ").append(r.resolucionX()).append(" x ").append(r.resolucionY())
                .append(" px (1 pixel = 1 LED)\r\n\r\n");
        sb.append("PASOS\r\n");
        sb.append("1. Composition > Settings: tamaño ").append(r.resolucionX()).append(" x ")
                .append(r.resolucionY()).append(" (o el del procesador si es mayor).\r\n");
        sb.append("2. Output > Advanced Output > Screen: elige la salida que va al procesador o a la emisora.\r\n");
        sb.append("3. Por cada fila de la tabla: Add Slice, ponle el nombre y escribe X, Y, Width y Height en\r\n");
        sb.append("   Input Selection y los mismos valores en Output Transformation.\r\n");
        sb.append("4. Carga el PNG \"Mapa para Resolume\" como clip: cada slice debe mostrar sus números.\r\n\r\n");
        sb.append(String.format(Locale.ROOT, "%-3s %-16s %6s %6s %7s %7s   %s\r\n", "N", "Slice", "X", "Y", "Width", "Height", "Puerto(s)"));
        int n = 1;
        for (Slice s : lista) {
            sb.append(String.format(Locale.ROOT, "%-3d %-16s %6d %6d %7d %7d   %s\r\n", n++, s.nombre(), s.x(), s.y(),
                    s.ancho(), s.alto(), s.puertos()));
        }
        sb.append("\r\nLas posiciones son las mismas X / Y de NovaLCT: lo que Resolume envía a cada slice cae\r\n");
        sb.append("exactamente en esa pieza de la pantalla. Si cambias la forma en la app, vuelve a exportar.\r\n");
        return sb.toString();
    }

    public String informeHtml(Proyecto p, ResultadoPantalla r, byte[] pngMapa) {
        Modulo m = p.getModulo();
        StringBuilder h = new StringBuilder();
        h.append("<!doctype html><html lang=\"es\"><head><meta charset=\"utf-8\"><title>")
                .append(esc(p.getNombre())).append(" - LED Setup</title><style>")
                .append("body{font:14px/1.5 'Segoe UI',Arial,sans-serif;color:#1b1f24;max-width:960px;margin:24px auto;padding:0 16px}")
                .append("h1{margin:0;font-size:24px}h2{font-size:16px;margin:26px 0 8px;border-bottom:2px solid #2f9bff;padding-bottom:4px}")
                .append(".sub{color:#57606a}.kpis{display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-top:14px}")
                .append(".kpi{border:1px solid #d0d7de;border-radius:8px;padding:8px 10px}.kpi b{display:block;font-size:18px}")
                .append("table{border-collapse:collapse;width:100%;font-size:12.5px}td,th{border:1px solid #d0d7de;padding:4px 6px;text-align:left}")
                .append("th{background:#f3f5f7}img{width:100%;border-radius:8px}.ok{color:#1a7f37}.aviso{color:#9a6700}.error{color:#cf222e}")
                .append("ol li{margin:6px 0}code{background:#eef3f8;padding:1px 5px;border-radius:4px}i.c{display:inline-block;width:10px;height:10px;border-radius:2px;margin-right:4px}")
                .append("@media print{h2{break-after:avoid}table,img{break-inside:avoid}}</style></head><body>");

        h.append("<h1>").append(esc(p.getNombre())).append("</h1><div class=\"sub\">")
                .append(esc(p.getCliente() == null ? "" : p.getCliente())).append(" &middot; ")
                .append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")))
                .append(" &middot; generado con LED Setup</div>");

        h.append("<div class=\"kpis\">");
        kpi(h, r.resolucionX() + " x " + r.resolucionY() + " px", "Resolución");
        kpi(h, f2(r.anchoRealM()) + " x " + f2(r.altoRealM()) + " m", "Medida real (" + f2(r.areaM2()) + " m²)");
        kpi(h, r.columnas() + " x " + r.filas() + " = " + r.gabinetes(), "Gabinetes (columnas x filas)");
        kpi(h, String.valueOf(r.modulos()), "Módulos " + esc(m.getNombre()));
        kpi(h, r.puertosUsados() + " de " + r.puertosDisponibles(), "Puertos de la " + esc(p.getEmisora().getNombre()));
        kpi(h, f2(r.consumoMaxW() / 1000) + " kW", "Consumo máximo (" + f2(r.corrienteMaxA()) + " A a " + p.getVoltaje() + " V)");
        h.append("</div>");

        h.append("<h2>Revisión</h2><ul>");
        for (Alerta a : r.alertas()) {
            h.append("<li class=\"").append(a.nivel().name().toLowerCase(Locale.ROOT)).append("\">")
                    .append(esc(a.mensaje())).append("</li>");
        }
        h.append("</ul>");

        if (pngMapa != null) {
            h.append("<h2>Mapa de cableado</h2><img alt=\"Mapa de cableado\" src=\"data:image/png;base64,")
                    .append(Base64.getEncoder().encodeToString(pngMapa)).append("\"><p>");
            for (int i = 1; i <= r.puertosUsados(); i++) {
                h.append("<i class=\"c\" style=\"background:").append(COLORES[(i - 1) % COLORES.length])
                        .append("\"></i>Puerto ").append(i).append(" &nbsp; ");
            }
            h.append("&#9679; inicio del cable</p>");
        }

        h.append("<h2>Datos técnicos</h2><table>");
        fila(h, "Módulo", m.getNombre() + " - " + m.getAnchoMm() + "x" + m.getAltoMm() + " mm, "
                + m.getPixelesX() + "x" + m.getPixelesY() + " px, escaneo " + m.getEscaneo() + ", chip " + m.getChip());
        fila(h, "Gabinete", p.getModulosAncho() + "x" + p.getModulosAlto() + " módulos = " + r.gabineteMmX() + "x"
                + r.gabineteMmY() + " mm = " + r.gabinetePxX() + "x" + r.gabinetePxY() + " px");
        fila(h, "Tarjeta emisora", p.getEmisora().getNombre());
        fila(h, "Tarjetas receptoras", r.gabinetes() + " x " + p.getReceptora().getNombre());
        fila(h, "Cableado", p.getSentido() + ", empieza " + p.getEsquina().toString().toLowerCase(Locale.ROOT)
                + " (vista de frente)");
        fila(h, "Total de píxeles", String.format(Locale.ROOT, "%,d", r.totalPixeles()));
        fila(h, "Consumo promedio", f2(r.consumoPromW() / 1000) + " kW");
        fila(h, "Fuentes 5 V", r.fuentesTotales() + " (" + r.fuentesPorGabinete() + " por gabinete)");
        fila(h, "Circuitos eléctricos", r.circuitos16A() + " circuitos de 16 A");
        fila(h, "Cables de red", r.gabinetes() + " (" + r.puertosUsados() + " desde la emisora + "
                + (r.gabinetes() - r.puertosUsados()) + " entre gabinetes)");
        fila(h, "Peso aproximado de módulos", f2(r.pesoKg()) + " kg");
        fila(h, "Distancia de visión", "mínima " + f2(r.distanciaMinM()) + " m, ideal desde " + f2(r.distanciaOptimaM()) + " m");
        h.append("</table>");

        h.append("<h2>Pasos en NovaLCT</h2><ol>");
        for (PasoNovaLct paso : r.pasos()) {
            h.append("<li><b>").append(esc(paso.titulo())).append("</b><br>").append(esc(paso.detalle()));
            for (String v : paso.valores()) {
                h.append("<br><code>").append(esc(v)).append("</code>");
            }
            h.append("</li>");
        }
        h.append("</ol>");

        h.append("<h2>Tabla de receptoras</h2><table><tr><th>N</th><th>Puerto</th><th>Orden</th><th>Columna</th>")
                .append("<th>Fila</th><th>X</th><th>Y</th><th>Ancho</th><th>Alto</th></tr>");
        int n = 1;
        for (Gabinete g : r.recorrido()) {
            h.append("<tr><td>").append(n++).append("</td><td>").append(g.puerto()).append("</td><td>").append(g.orden())
                    .append("</td><td>").append(g.columna() + 1).append("</td><td>").append(g.fila() + 1)
                    .append("</td><td>").append(g.x()).append("</td><td>").append(g.y()).append("</td><td>")
                    .append(g.anchoPx()).append("</td><td>").append(g.altoPx()).append("</td></tr>");
        }
        h.append("</table>");
        if (p.getNotas() != null && !p.getNotas().isBlank()) {
            h.append("<h2>Notas</h2><p>").append(esc(p.getNotas())).append("</p>");
        }
        h.append("</body></html>");
        return h.toString();
    }

    private static void kpi(StringBuilder h, String valor, String etiqueta) {
        h.append("<div class=\"kpi\"><b>").append(esc(valor)).append("</b>").append(etiqueta).append("</div>");
    }

    private static void fila(StringBuilder h, String k, String v) {
        h.append("<tr><th>").append(esc(k)).append("</th><td>").append(esc(v)).append("</td></tr>");
    }

    private static String f2(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
