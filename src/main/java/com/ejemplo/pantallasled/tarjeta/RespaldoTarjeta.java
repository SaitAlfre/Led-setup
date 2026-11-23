package com.ejemplo.pantallasled.tarjeta;

import com.ejemplo.pantallasled.novastar.NovastarException;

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
public final class RespaldoTarjeta {

    private static final DateTimeFormatter NOMBRE = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private RespaldoTarjeta() {
    }

    public static Path guardar(InfoTarjeta info, Path carpeta) {
        Properties p = new Properties();
        p.setProperty("formato", "led-setup-respaldo-1");
        p.setProperty("puertoSerie", info.puertoSerie());
        p.setProperty("modelo", String.valueOf(info.modelo()));
        p.setProperty("nombre", info.nombre());
        p.setProperty("puertos", String.valueOf(info.puertos()));
        p.setProperty("brillo", String.valueOf(info.brillo()));
        for (InfoTarjeta.PuertoDetectado d : info.detalle()) {
            String k = "puerto." + d.numero() + ".";
            p.setProperty(k + "area", d.ancho() + "," + d.alto() + "," + d.x() + "," + d.y());
            p.setProperty(k + "receptoras", String.valueOf(d.receptoras().size()));
            for (InfoTarjeta.ReceptoraDetectada r : d.receptoras()) {
                p.setProperty(k + "receptora." + (r.indice() + 1),
                        r.modelo() + "," + r.ancho() + "," + r.alto() + "," + r.x() + "," + r.y());
            }
        }
        try {
            Files.createDirectories(carpeta);
            Path archivo = carpeta.resolve("respaldo-" + LocalDateTime.now().format(NOMBRE) + ".properties");
            int n = 2;
            while (Files.exists(archivo)) {
                archivo = carpeta.resolve("respaldo-" + LocalDateTime.now().format(NOMBRE) + "-" + n++ + ".properties");
            }
            try (Writer w = Files.newBufferedWriter(archivo, StandardCharsets.UTF_8)) {
                p.store(w, "LED Setup - respaldo de la tarjeta antes de setear."
                        + " area = ancho,alto,x,y ; receptora = modelo,ancho,alto,x,y (x/y relativos al puerto)");
            }
            return archivo;
        } catch (IOException e) {
            throw new NovastarException("No se pudo guardar el respaldo en " + carpeta.toAbsolutePath()
                    + ". No se escribió nada en la tarjeta. (" + e.getMessage() + ")");
        }
    }

    public static InfoTarjeta leer(Path archivo) {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException e) {
            throw new NovastarException("No se pudo leer el respaldo " + archivo + ": " + e.getMessage());
        }
        if (!"led-setup-respaldo-1".equals(p.getProperty("formato"))) {
            throw new NovastarException("El archivo " + archivo.getFileName() + " no es un respaldo de LED Setup.");
        }
        try {
            int puertos = Integer.parseInt(p.getProperty("puertos"));
            List<InfoTarjeta.PuertoDetectado> detalle = new ArrayList<>();
            for (int i = 1; i <= puertos; i++) {
                String k = "puerto." + i + ".";
                int[] a = numeros(p.getProperty(k + "area"), 4);
                int cantidad = Integer.parseInt(p.getProperty(k + "receptoras"));
                List<InfoTarjeta.ReceptoraDetectada> rs = new ArrayList<>();
                for (int j = 1; j <= cantidad; j++) {
                    int[] v = numeros(p.getProperty(k + "receptora." + j), 5);
                    rs.add(new InfoTarjeta.ReceptoraDetectada(j - 1, v[0], v[1], v[2], v[3], v[4]));
                }
                detalle.add(new InfoTarjeta.PuertoDetectado(i - 1, a[0], a[1], a[2], a[3], List.copyOf(rs)));
            }
            return new InfoTarjeta(p.getProperty("puertoSerie"), Integer.parseInt(p.getProperty("modelo")),
                    p.getProperty("nombre"), puertos, 256, null, Double.parseDouble(p.getProperty("brillo", "-1")),
                    List.copyOf(detalle));
        } catch (RuntimeException e) {
            throw new NovastarException("El respaldo " + archivo.getFileName() + " está incompleto o dañado.");
        }
    }

    private static int[] numeros(String texto, int cantidad) {
        String[] partes = texto.split(",");
        if (partes.length != cantidad) {
            throw new IllegalArgumentException(texto);
        }
        int[] v = new int[cantidad];
        for (int i = 0; i < cantidad; i++) {
            v[i] = Integer.parseInt(partes[i].trim());
        }
        return v;
    }
}
