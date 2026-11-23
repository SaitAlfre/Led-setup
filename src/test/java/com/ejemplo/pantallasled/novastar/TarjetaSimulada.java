package com.ejemplo.pantallasled.novastar;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Una MCTRL300 con receptoras MRV210 simulada en memoria, que responde como la tarjeta real
 * (mismo formato de trama). Sirve para probar la app sin hardware.
 */
public class TarjetaSimulada implements Transporte {

    /** Memoria de la emisora y de cada receptora ("R puerto indice"). */
    private final Map<String, Map<Long, Byte>> memoria = new HashMap<>();
    private final int[] receptoras;
    private final ByteArrayOutputStream salida = new ByteArrayOutputStream();

    /** Cada escritura recibida, por ejemplo "E 0x02000051" o "R1.1 0x02000017". */
    public final List<String> escrituras = new ArrayList<>();
    /** Si es true la emisora guarda pero NO contesta al guardado (como en la prueba real). */
    public boolean guardadoSinAcuse;
    /** Direcciones de la emisora que contestan OK pero no cambian (para probar la vuelta atras). */
    public final Set<Long> ignorarEscrituras = new HashSet<>();
    public int guardadosEmisora;
    public int guardadosReceptora;
    public boolean cerrada;

    /** @param receptorasPorPuerto cuantas receptoras responden en cada puerto */
    public TarjetaSimulada(int... receptorasPorPuerto) {
        this.receptoras = receptorasPorPuerto;
        poner("E", Direcciones.MODELO_EMISORA, 1, 0);
        poner("E", Direcciones.BANDERA_PAQUETE_MAX, 168);
        poner("E", Direcciones.PAQUETE_MAX, 0, 1);              // 256
        byte[] nombre = new byte[88];
        nombre[0] = (byte) 168;
        byte[] txt = "MCTRL300".getBytes(StandardCharsets.US_ASCII);
        nombre[17] = (byte) txt.length;
        System.arraycopy(txt, 0, nombre, 18, txt.length);
        poner("E", Direcciones.NOMBRE_EMISORA, nombre);
        poner("E", Direcciones.HAY_DVI, 1);
        for (int p = 0; p < receptorasPorPuerto.length; p++) {
            for (int i = 0; i < receptorasPorPuerto[p]; i++) {
                String r = clave(p, i);
                poner(r, Direcciones.MODELO_RECEPTORA, 0x01, 0x41);   // 16641 = MRV210
                poner(r, Direcciones.ANCHO_RECEPTORA, 128, 0);
                poner(r, Direcciones.ALTO_RECEPTORA, 128, 0);
                poner(r, Direcciones.BRILLO, 66, 175, 178, 254, 175);
            }
        }
    }

    public static String clave(int puerto, int indice) {
        return "R" + puerto + "." + indice;
    }

    public void poner(String dispositivo, long direccion, int... valores) {
        byte[] b = new byte[valores.length];
        for (int i = 0; i < valores.length; i++) {
            b[i] = (byte) valores[i];
        }
        poner(dispositivo, direccion, b);
    }

    public void poner(String dispositivo, long direccion, byte[] valores) {
        Map<Long, Byte> m = memoria.computeIfAbsent(dispositivo, k -> new HashMap<>());
        for (int i = 0; i < valores.length; i++) {
            m.put(direccion + i, valores[i]);
        }
    }

    public int leer16(String dispositivo, long direccion) {
        Map<Long, Byte> m = memoria.getOrDefault(dispositivo, Map.of());
        return (m.getOrDefault(direccion, (byte) 0) & 0xFF) | (m.getOrDefault(direccion + 1, (byte) 0) & 0xFF) << 8;
    }

    @Override
    public void escribir(byte[] t) {
        int serie = t[3] & 0xFF;
        int destino = t[5] & 0xFF;
        int tipo = t[6] & 0xFF;
        int puerto = t[7] & 0xFF;
        int indice = PaqueteNovastar.r16(t, 8);
        boolean escritura = t[10] == 1;
        long dir = PaqueteNovastar.r32(t, 12);
        int largo = PaqueteNovastar.r16(t, 16);
        if (PaqueteNovastar.suma(t, 2, t.length - 2) != PaqueteNovastar.r16(t, t.length - 2)) {
            throw new AssertionError("Trama con suma incorrecta");
        }
        if (destino != 0) {
            return;                                  // difusion u otra emisora: no hay respuesta
        }
        String disp;
        if (tipo == 0) {
            disp = "E";
        } else {
            if (puerto >= receptoras.length || indice >= receptoras[puerto]) {
                return;                              // receptora inexistente: silencio
            }
            disp = clave(puerto, indice);
        }
        byte[] datos = new byte[0];
        if (escritura) {
            escrituras.add((tipo == 0 ? "E" : "R" + (puerto + 1) + "." + (indice + 1)) + String.format(" 0x%08X", dir));
            byte[] valor = new byte[largo];
            System.arraycopy(t, 18, valor, 0, largo);
            if (tipo == 0 && dir == Direcciones.GUARDAR_EMISORA) {
                guardadosEmisora++;
                if (guardadoSinAcuse) {
                    return;
                }
            } else if (tipo != 0 && dir == Direcciones.GUARDAR_RECEPTORA) {
                guardadosReceptora++;
            } else if (!(tipo == 0 && ignorarEscrituras.contains(dir))) {
                poner(disp, dir, valor);
            }
        } else {
            Map<Long, Byte> m = memoria.getOrDefault(disp, Map.of());
            datos = new byte[largo];
            for (int i = 0; i < largo; i++) {
                datos[i] = m.getOrDefault(dir + i, (byte) 0);
            }
        }
        byte[] r = new byte[20 + datos.length];
        PaqueteNovastar.u16(r, 0, PaqueteNovastar.CABECERA_RESPUESTA);
        r[2] = 0;
        r[3] = (byte) serie;
        r[4] = (byte) destino;
        r[5] = (byte) PaqueteNovastar.PC;
        r[6] = (byte) tipo;
        r[7] = (byte) puerto;
        PaqueteNovastar.u16(r, 8, indice);
        r[10] = t[10];
        PaqueteNovastar.u32(r, 12, dir);
        PaqueteNovastar.u16(r, 16, datos.length);
        System.arraycopy(datos, 0, r, 18, datos.length);
        PaqueteNovastar.u16(r, r.length - 2, PaqueteNovastar.suma(r, 2, r.length - 2));
        salida.writeBytes(r);
    }

    @Override
    public int leer(byte[] destino, int esperaMs) {
        byte[] b = salida.toByteArray();
        if (b.length == 0) {
            try {
                Thread.sleep(Math.min(esperaMs, 5));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return 0;
        }
        int n = Math.min(b.length, destino.length);
        System.arraycopy(b, 0, destino, 0, n);
        salida.reset();
        salida.write(b, n, b.length - n);
        return n;
    }

    @Override
    public String nombre() {
        return "SIMULADA";
    }

    @Override
    public void close() {
        cerrada = true;
    }
}
