package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca;
import com.ejemplo.pantallasled.exception.SaDuJoErNegocioException;
import com.ejemplo.pantallasled.model.SaDuJoErPantallaGuardada;
import com.ejemplo.pantallasled.repository.SaDuJoErPantallaGuardadaRepository;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta.SaDuJoErPuertoDetectado;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta.SaDuJoErReceptoraDetectada;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;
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
public class SaDuJoErPantallasGuardadasService {

    private final SaDuJoErPantallaGuardadaRepository repositorio;

    /** Huella de la tarjeta: modelo de emisora y, por puerto, cantidad de receptoras y sus tamanos. */
    public static String saDuJoErHuella(SaDuJoErInfoTarjeta saDuJoErInfo) {
        StringBuilder saDuJoErSb = new StringBuilder("m").append(saDuJoErInfo.modelo());
        for (SaDuJoErPuertoDetectado saDuJoErD : saDuJoErInfo.detalle()) {
            if (saDuJoErD.receptoras().isEmpty()) {
                continue;
            }
            saDuJoErSb.append("|p").append(saDuJoErD.saDuJoErNumero()).append('=');
            saDuJoErSb.append(saDuJoErD.receptoras().stream().map(saDuJoErR -> saDuJoErR.ancho() + "x" + saDuJoErR.alto()).collect(Collectors.joining(",")));
        }
        return saDuJoErSb.toString();
    }

    public static String saDuJoErMapaATexto(Map<String, int[]> saDuJoErPosiciones) {
        StringBuilder saDuJoErSb = new StringBuilder();
        new java.util.TreeMap<>(saDuJoErPosiciones).forEach((saDuJoErK, saDuJoErXy) -> saDuJoErSb.append(saDuJoErK).append('=').append(saDuJoErXy[0]).append(',')
                .append(saDuJoErXy[1]).append(';'));
        return saDuJoErSb.toString();
    }

    public static Map<String, int[]> saDuJoErTextoAMapa(String saDuJoErTexto) {
        Map<String, int[]> saDuJoErM = new LinkedHashMap<>();
        for (String saDuJoErParte : saDuJoErTexto.split(";")) {
            if (saDuJoErParte.isBlank()) {
                continue;
            }
            String[] saDuJoErKv = saDuJoErParte.split("=");
            String[] saDuJoErXy = saDuJoErKv[1].split(",");
            saDuJoErM.put(saDuJoErKv[0], new int[]{Integer.parseInt(saDuJoErXy[0]), Integer.parseInt(saDuJoErXy[1])});
        }
        return saDuJoErM;
    }

    @Transactional(readOnly = true)
    public List<SaDuJoErPantallaGuardada> saDuJoErCoincidentes(SaDuJoErInfoTarjeta saDuJoErInfo) {
        return saDuJoErInfo == null ? List.of() : repositorio.findByHuellaOrderByUsadaDesc(saDuJoErHuella(saDuJoErInfo));
    }

    @Transactional(readOnly = true)
    public List<SaDuJoErPantallaGuardada> saDuJoErTodas() {
        return repositorio.findAllByOrderByUsadaDesc();
    }

    @Transactional
    public SaDuJoErPantallaGuardada saDuJoErGuardar(String saDuJoErNombre, SaDuJoErInfoTarjeta saDuJoErInfo, Map<String, int[]> saDuJoErPosiciones) {
        if (saDuJoErNombre == null || saDuJoErNombre.isBlank()) {
            throw new SaDuJoErNegocioException("Ponle un nombre a la pantalla.");
        }
        if (saDuJoErInfo == null || saDuJoErPosiciones.size() != saDuJoErInfo.saDuJoErTotalReceptoras()) {
            throw new SaDuJoErNegocioException("El mapa no tiene todas las receptoras: termina la detección antes de guardar.");
        }
        int[] saDuJoErTam = saDuJoErTamanoEnGabinetes(saDuJoErInfo, saDuJoErPosiciones);
        LocalDateTime saDuJoErAhora = LocalDateTime.now();
        return repositorio.save(SaDuJoErPantallaGuardada.builder().nombre(saDuJoErNombre.trim()).huella(saDuJoErHuella(saDuJoErInfo))
                .mapa(saDuJoErMapaATexto(saDuJoErPosiciones)).gabinetesAncho(saDuJoErTam[0]).gabinetesAlto(saDuJoErTam[1])
                .creada(saDuJoErAhora).usada(saDuJoErAhora).build());
    }

    @Transactional
    public void saDuJoErMarcarUsada(SaDuJoErPantallaGuardada saDuJoErP) {
        saDuJoErP.setUsada(LocalDateTime.now());
        repositorio.save(saDuJoErP);
    }

    @Transactional
    public void saDuJoErBorrar(SaDuJoErPantallaGuardada saDuJoErP) {
        repositorio.delete(saDuJoErP);
    }

    /** Plan de seteo de una pantalla guardada para la tarjeta conectada (con todas las guardas). */
    public static SaDuJoErPlanSeteo saDuJoErPlan(SaDuJoErPantallaGuardada saDuJoErP, SaDuJoErInfoTarjeta saDuJoErInfo) {
        if (!saDuJoErHuella(saDuJoErInfo).equals(saDuJoErP.getHuella())) {
            return new SaDuJoErPlanSeteo(List.of(), List.of("La tarjeta conectada no coincide con «" + saDuJoErP.getNombre()
                    + "» (otra cantidad o tamaño de receptoras)."), List.of(), false);
        }
        return SaDuJoErMapaDesdeCeldas.saDuJoErPlan(saDuJoErInfo, saDuJoErTextoAMapa(saDuJoErP.getMapa()), saDuJoErP.getNombre());
    }

    /**
     * Con una foto parcial (aunque este borrosa y solo se vean 2 o 3 marcas) elige cual de las pantallas
     * guardadas es: las distancias entre las marcas vistas tienen que coincidir con las del mapa guardado.
     *
     * @return las candidatas que encajan con la foto (si es una sola, es esa)
     */
    public static List<SaDuJoErPantallaGuardada> saDuJoErElegirConFoto(List<SaDuJoErPantallaGuardada> saDuJoErCandidatas, List<SaDuJoErMarca> saDuJoErVistas,
                                                       Map<Integer, SaDuJoErCasilla> saDuJoErCasillas) {
        List<SaDuJoErMarca> saDuJoErConocidas = saDuJoErVistas.stream().filter(saDuJoErM -> saDuJoErCasillas.containsKey(saDuJoErM.id())).toList();
        if (saDuJoErConocidas.size() < 2) {
            return saDuJoErCandidatas;
        }
        Map<Integer, int[]> saDuJoErCeldasFoto = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(List.of(saDuJoErConocidas), saDuJoErCasillas).celdas();
        List<SaDuJoErPantallaGuardada> saDuJoErEncajan = new ArrayList<>();
        for (SaDuJoErPantallaGuardada saDuJoErP : saDuJoErCandidatas) {
            Map<String, int[]> saDuJoErMapa = saDuJoErTextoAMapa(saDuJoErP.getMapa());
            boolean saDuJoErOk = true;
            Integer saDuJoErRef = null;
            int[] saDuJoErRefFoto = null;
            int[] saDuJoErRefMapa = null;
            for (Map.Entry<Integer, int[]> saDuJoErE : saDuJoErCeldasFoto.entrySet()) {
                SaDuJoErCasilla saDuJoErC = saDuJoErCasillas.get(saDuJoErE.getKey());
                int[] saDuJoErXy = saDuJoErMapa.get(SaDuJoErMapaDesdeCeldas.saDuJoErClave(saDuJoErC.puerto(), saDuJoErC.indice()));
                if (saDuJoErXy == null) {
                    saDuJoErOk = false;
                    break;
                }
                int[] saDuJoErCeldaMapa = {saDuJoErXy[0] / saDuJoErC.ancho(), saDuJoErXy[1] / saDuJoErC.alto()};
                if (saDuJoErRef == null) {
                    saDuJoErRef = saDuJoErE.getKey();
                    saDuJoErRefFoto = saDuJoErE.getValue();
                    saDuJoErRefMapa = saDuJoErCeldaMapa;
                    continue;
                }
                if (saDuJoErE.getValue()[0] - saDuJoErRefFoto[0] != saDuJoErCeldaMapa[0] - saDuJoErRefMapa[0]
                        || saDuJoErE.getValue()[1] - saDuJoErRefFoto[1] != saDuJoErCeldaMapa[1] - saDuJoErRefMapa[1]) {
                    saDuJoErOk = false;
                    break;
                }
            }
            if (saDuJoErOk) {
                saDuJoErEncajan.add(saDuJoErP);
            }
        }
        return saDuJoErEncajan;
    }

    private static int[] saDuJoErTamanoEnGabinetes(SaDuJoErInfoTarjeta saDuJoErInfo, Map<String, int[]> saDuJoErPosiciones) {
        int saDuJoErMaxX = 0;
        int saDuJoErMaxY = 0;
        int saDuJoErMinX = Integer.MAX_VALUE;
        int saDuJoErMinY = Integer.MAX_VALUE;
        int saDuJoErW = 1;
        int saDuJoErH = 1;
        for (SaDuJoErPuertoDetectado saDuJoErD : saDuJoErInfo.detalle()) {
            for (SaDuJoErReceptoraDetectada saDuJoErR : saDuJoErD.receptoras()) {
                int[] saDuJoErXy = saDuJoErPosiciones.get(SaDuJoErMapaDesdeCeldas.saDuJoErClave(saDuJoErD.puerto(), saDuJoErR.indice()));
                if (saDuJoErXy == null) {
                    continue;
                }
                saDuJoErW = saDuJoErR.ancho();
                saDuJoErH = saDuJoErR.alto();
                saDuJoErMinX = Math.min(saDuJoErMinX, saDuJoErXy[0]);
                saDuJoErMinY = Math.min(saDuJoErMinY, saDuJoErXy[1]);
                saDuJoErMaxX = Math.max(saDuJoErMaxX, saDuJoErXy[0] + saDuJoErR.ancho());
                saDuJoErMaxY = Math.max(saDuJoErMaxY, saDuJoErXy[1] + saDuJoErR.alto());
            }
        }
        return new int[]{Math.max(1, (saDuJoErMaxX - saDuJoErMinX) / saDuJoErW), Math.max(1, (saDuJoErMaxY - saDuJoErMinY) / saDuJoErH)};
    }
}
