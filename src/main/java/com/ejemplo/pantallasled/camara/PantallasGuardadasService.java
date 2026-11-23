package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.DetectorMarcas.Marca;
import com.ejemplo.pantallasled.exception.NegocioException;
import com.ejemplo.pantallasled.model.PantallaGuardada;
import com.ejemplo.pantallasled.repository.PantallaGuardadaRepository;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta.PuertoDetectado;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta.ReceptoraDetectada;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Pantallas ya armadas que la app recuerda. Al buscar la tarjeta se compara su huella (lo que se lee por el
 * cable) con las guardadas: si coincide, se puede setear sin numerar ni tomar foto. Si dos pantallas tienen la
 * misma huella (por ejemplo 8 gabinetes en 4×2 o en 8×1), se elige con el dibujo o con una foto parcial.
 */
@Service
@RequiredArgsConstructor
public class PantallasGuardadasService {

    private final PantallaGuardadaRepository repositorio;

    /** Huella de la tarjeta: modelo de emisora y, por puerto, cantidad de receptoras y sus tamanos. */
    public static String huella(InfoTarjeta info) {
        StringBuilder sb = new StringBuilder("m").append(info.modelo());
        for (PuertoDetectado d : info.detalle()) {
            if (d.receptoras().isEmpty()) {
                continue;
            }
            sb.append("|p").append(d.numero()).append('=');
            sb.append(d.receptoras().stream().map(r -> r.ancho() + "x" + r.alto()).collect(Collectors.joining(",")));
        }
        return sb.toString();
    }

    public static String mapaATexto(Map<String, int[]> posiciones) {
        StringBuilder sb = new StringBuilder();
        new java.util.TreeMap<>(posiciones).forEach((k, xy) -> sb.append(k).append('=').append(xy[0]).append(',')
                .append(xy[1]).append(';'));
        return sb.toString();
    }

    public static Map<String, int[]> textoAMapa(String texto) {
        Map<String, int[]> m = new LinkedHashMap<>();
        for (String parte : texto.split(";")) {
            if (parte.isBlank()) {
                continue;
            }
            String[] kv = parte.split("=");
            String[] xy = kv[1].split(",");
            m.put(kv[0], new int[]{Integer.parseInt(xy[0]), Integer.parseInt(xy[1])});
        }
        return m;
    }

    @Transactional(readOnly = true)
    public List<PantallaGuardada> coincidentes(InfoTarjeta info) {
        return info == null ? List.of() : repositorio.findByHuellaOrderByUsadaDesc(huella(info));
    }

    @Transactional(readOnly = true)
    public List<PantallaGuardada> todas() {
        return repositorio.findAllByOrderByUsadaDesc();
    }

    @Transactional
    public PantallaGuardada guardar(String nombre, InfoTarjeta info, Map<String, int[]> posiciones) {
        if (nombre == null || nombre.isBlank()) {
            throw new NegocioException("Ponle un nombre a la pantalla.");
        }
        if (info == null || posiciones.size() != info.totalReceptoras()) {
            throw new NegocioException("El mapa no tiene todas las receptoras: termina la detección antes de guardar.");
        }
        int[] tam = tamanoEnGabinetes(info, posiciones);
        LocalDateTime ahora = LocalDateTime.now();
        return repositorio.save(PantallaGuardada.builder().nombre(nombre.trim()).huella(huella(info))
                .mapa(mapaATexto(posiciones)).gabinetesAncho(tam[0]).gabinetesAlto(tam[1])
                .creada(ahora).usada(ahora).build());
    }

    @Transactional
    public void marcarUsada(PantallaGuardada p) {
        p.setUsada(LocalDateTime.now());
        repositorio.save(p);
    }

    @Transactional
    public void borrar(PantallaGuardada p) {
        repositorio.delete(p);
    }

    /** Plan de seteo de una pantalla guardada para la tarjeta conectada (con todas las guardas). */
    public static PlanSeteo plan(PantallaGuardada p, InfoTarjeta info) {
        if (!huella(info).equals(p.getHuella())) {
            return new PlanSeteo(List.of(), List.of("La tarjeta conectada no coincide con «" + p.getNombre()
                    + "» (otra cantidad o tamaño de receptoras)."), List.of(), false);
        }
        return MapaDesdeCeldas.plan(info, textoAMapa(p.getMapa()), p.getNombre());
    }

    /**
     * Con una foto parcial (aunque este borrosa y solo se vean 2 o 3 marcas) elige cual de las pantallas
     * guardadas es: las distancias entre las marcas vistas tienen que coincidir con las del mapa guardado.
     *
     * @return las candidatas que encajan con la foto (si es una sola, es esa)
     */
    public static List<PantallaGuardada> elegirConFoto(List<PantallaGuardada> candidatas, List<Marca> vistas,
                                                       Map<Integer, Casilla> casillas) {
        List<Marca> conocidas = vistas.stream().filter(m -> casillas.containsKey(m.id())).toList();
        if (conocidas.size() < 2) {
            return candidatas;
        }
        Map<Integer, int[]> celdasFoto = AnalizadorFotos.analizar(List.of(conocidas), casillas).celdas();
        List<PantallaGuardada> encajan = new ArrayList<>();
        for (PantallaGuardada p : candidatas) {
            Map<String, int[]> mapa = textoAMapa(p.getMapa());
            boolean ok = true;
            Integer ref = null;
            int[] refFoto = null;
            int[] refMapa = null;
            for (Map.Entry<Integer, int[]> e : celdasFoto.entrySet()) {
                Casilla c = casillas.get(e.getKey());
                int[] xy = mapa.get(MapaDesdeCeldas.clave(c.puerto(), c.indice()));
                if (xy == null) {
                    ok = false;
                    break;
                }
                int[] celdaMapa = {xy[0] / c.ancho(), xy[1] / c.alto()};
                if (ref == null) {
                    ref = e.getKey();
                    refFoto = e.getValue();
                    refMapa = celdaMapa;
                    continue;
                }
                if (e.getValue()[0] - refFoto[0] != celdaMapa[0] - refMapa[0]
                        || e.getValue()[1] - refFoto[1] != celdaMapa[1] - refMapa[1]) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                encajan.add(p);
            }
        }
        return encajan;
    }

    private static int[] tamanoEnGabinetes(InfoTarjeta info, Map<String, int[]> posiciones) {
        int maxX = 0;
        int maxY = 0;
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int w = 1;
        int h = 1;
        for (PuertoDetectado d : info.detalle()) {
            for (ReceptoraDetectada r : d.receptoras()) {
                int[] xy = posiciones.get(MapaDesdeCeldas.clave(d.puerto(), r.indice()));
                if (xy == null) {
                    continue;
                }
                w = r.ancho();
                h = r.alto();
                minX = Math.min(minX, xy[0]);
                minY = Math.min(minY, xy[1]);
                maxX = Math.max(maxX, xy[0] + r.ancho());
                maxY = Math.max(maxY, xy[1] + r.alto());
            }
        }
        return new int[]{Math.max(1, (maxX - minX) / w), Math.max(1, (maxY - minY) / h)};
    }
}
