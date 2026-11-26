package com.ejemplo.pantallasled.tarjeta;

import com.ejemplo.pantallasled.novastar.SaDuJoErNovastarException;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Respaldo del estado que "Setear" puede cambiar: area de cada puerto y, de cada receptora, su posicion
 * X/Y y su carga. Es un archivo de texto (.properties) que se puede abrir con el Bloc de notas.
 * <p>
 * No reemplaza al respaldo de NovaLCT (Guardar en archivo .scr): ese guarda tambien el resto de parametros.
 */
public final class SaDuJoErRespaldoTarjeta {

    private static final DateTimeFormatter NOMBRE = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private SaDuJoErRespaldoTarjeta() {
    }

    public static Path saDuJoErGuardar(SaDuJoErInfoTarjeta saDuJoErInfo, Path saDuJoErCarpeta) {
        Properties saDuJoErP = new Properties();
        saDuJoErP.setProperty("formato", "led-setup-respaldo-1");
        saDuJoErP.setProperty("puertoSerie", saDuJoErInfo.puertoSerie());
        saDuJoErP.setProperty("modelo", String.valueOf(saDuJoErInfo.modelo()));
        saDuJoErP.setProperty("nombre", saDuJoErInfo.nombre());
        saDuJoErP.setProperty("puertos", String.valueOf(saDuJoErInfo.puertos()));
        saDuJoErP.setProperty("brillo", String.valueOf(saDuJoErInfo.brillo()));
        for (SaDuJoErInfoTarjeta.SaDuJoErPuertoDetectado saDuJoErD : saDuJoErInfo.detalle()) {
            String saDuJoErK = "puerto." + saDuJoErD.saDuJoErNumero() + ".";
            saDuJoErP.setProperty(saDuJoErK + "area", saDuJoErD.ancho() + "," + saDuJoErD.alto() + "," + saDuJoErD.x() + "," + saDuJoErD.y());
            saDuJoErP.setProperty(saDuJoErK + "receptoras", String.valueOf(saDuJoErD.receptoras().size()));
            for (SaDuJoErInfoTarjeta.SaDuJoErReceptoraDetectada saDuJoErR : saDuJoErD.receptoras()) {
                saDuJoErP.setProperty(saDuJoErK + "receptora." + (saDuJoErR.indice() + 1),
                        saDuJoErR.modelo() + "," + saDuJoErR.ancho() + "," + saDuJoErR.alto() + "," + saDuJoErR.x() + "," + saDuJoErR.y());
            }
        }
        try {
            Files.createDirectories(saDuJoErCarpeta);
            Path saDuJoErArchivo = saDuJoErCarpeta.resolve("respaldo-" + LocalDateTime.now().format(NOMBRE) + ".properties");
            int saDuJoErN = 2;
            while (Files.exists(saDuJoErArchivo)) {
                saDuJoErArchivo = saDuJoErCarpeta.resolve("respaldo-" + LocalDateTime.now().format(NOMBRE) + "-" + saDuJoErN++ + ".properties");
            }
            try (Writer saDuJoErW = Files.newBufferedWriter(saDuJoErArchivo, StandardCharsets.UTF_8)) {
                saDuJoErP.store(saDuJoErW, "LED Setup - respaldo de la tarjeta antes de setear."
                        + " area = ancho,alto,x,y ; receptora = modelo,ancho,alto,x,y (x/y relativos al puerto)");
            }
            return saDuJoErArchivo;
        } catch (IOException saDuJoErE) {
            throw new SaDuJoErNovastarException("No se pudo guardar el respaldo en " + saDuJoErCarpeta.toAbsolutePath()
                    + ". No se escribió nada en la tarjeta. (" + saDuJoErE.getMessage() + ")");
        }
    }

    public static SaDuJoErInfoTarjeta saDuJoErLeer(Path saDuJoErArchivo) {
        Properties saDuJoErP = new Properties();
        try (Reader saDuJoErR = Files.newBufferedReader(saDuJoErArchivo, StandardCharsets.UTF_8)) {
            saDuJoErP.load(saDuJoErR);
        } catch (IOException saDuJoErE) {
            throw new SaDuJoErNovastarException("No se pudo leer el respaldo " + saDuJoErArchivo + ": " + saDuJoErE.getMessage());
        }
        if (!"led-setup-respaldo-1".equals(saDuJoErP.getProperty("formato"))) {
            throw new SaDuJoErNovastarException("El archivo " + saDuJoErArchivo.getFileName() + " no es un respaldo de LED Setup.");
        }
        try {
            int saDuJoErPuertos = Integer.parseInt(saDuJoErP.getProperty("puertos"));
            List<SaDuJoErInfoTarjeta.SaDuJoErPuertoDetectado> saDuJoErDetalle = new ArrayList<>();
            for (int saDuJoErI = 1; saDuJoErI <= saDuJoErPuertos; saDuJoErI++) {
                String saDuJoErK = "puerto." + saDuJoErI + ".";
                int[] saDuJoErA = saDuJoErNumeros(saDuJoErP.getProperty(saDuJoErK + "area"), 4);
                int saDuJoErCantidad = Integer.parseInt(saDuJoErP.getProperty(saDuJoErK + "receptoras"));
                List<SaDuJoErInfoTarjeta.SaDuJoErReceptoraDetectada> saDuJoErRs = new ArrayList<>();
                for (int saDuJoErJ = 1; saDuJoErJ <= saDuJoErCantidad; saDuJoErJ++) {
                    int[] saDuJoErV = saDuJoErNumeros(saDuJoErP.getProperty(saDuJoErK + "receptora." + saDuJoErJ), 5);
                    saDuJoErRs.add(new SaDuJoErInfoTarjeta.SaDuJoErReceptoraDetectada(saDuJoErJ - 1, saDuJoErV[0], saDuJoErV[1], saDuJoErV[2], saDuJoErV[3], saDuJoErV[4]));
                }
                saDuJoErDetalle.add(new SaDuJoErInfoTarjeta.SaDuJoErPuertoDetectado(saDuJoErI - 1, saDuJoErA[0], saDuJoErA[1], saDuJoErA[2], saDuJoErA[3], List.copyOf(saDuJoErRs)));
            }
            return new SaDuJoErInfoTarjeta(saDuJoErP.getProperty("puertoSerie"), Integer.parseInt(saDuJoErP.getProperty("modelo")),
                    saDuJoErP.getProperty("nombre"), saDuJoErPuertos, 256, null, Double.parseDouble(saDuJoErP.getProperty("brillo", "-1")),
                    List.copyOf(saDuJoErDetalle));
        } catch (RuntimeException saDuJoErE) {
            throw new SaDuJoErNovastarException("El respaldo " + saDuJoErArchivo.getFileName() + " está incompleto o dañado.");
        }
    }

    private static int[] saDuJoErNumeros(String saDuJoErTexto, int saDuJoErCantidad) {
        String[] saDuJoErPartes = saDuJoErTexto.split(",");
        if (saDuJoErPartes.length != saDuJoErCantidad) {
            throw new IllegalArgumentException(saDuJoErTexto);
        }
        int[] saDuJoErV = new int[saDuJoErCantidad];
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErCantidad; saDuJoErI++) {
            saDuJoErV[saDuJoErI] = Integer.parseInt(saDuJoErPartes[saDuJoErI].trim());
        }
        return saDuJoErV;
    }
}
