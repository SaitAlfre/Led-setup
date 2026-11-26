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
public class SaDuJoErTarjetaSimulada implements SaDuJoErTransporte {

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
    public SaDuJoErTarjetaSimulada(int... saDuJoErReceptorasPorPuerto) {
        this.receptoras = saDuJoErReceptorasPorPuerto;
        saDuJoErPoner("E", SaDuJoErDirecciones.MODELO_EMISORA, 1, 0);
        saDuJoErPoner("E", SaDuJoErDirecciones.BANDERA_PAQUETE_MAX, 168);
        saDuJoErPoner("E", SaDuJoErDirecciones.PAQUETE_MAX, 0, 1);              // 256
        byte[] saDuJoErNombre = new byte[88];
        saDuJoErNombre[0] = (byte) 168;
        byte[] saDuJoErTxt = "MCTRL300".getBytes(StandardCharsets.US_ASCII);
        saDuJoErNombre[17] = (byte) saDuJoErTxt.length;
        System.arraycopy(saDuJoErTxt, 0, saDuJoErNombre, 18, saDuJoErTxt.length);
        saDuJoErPoner("E", SaDuJoErDirecciones.NOMBRE_EMISORA, saDuJoErNombre);
        saDuJoErPoner("E", SaDuJoErDirecciones.HAY_DVI, 1);
        for (int saDuJoErP = 0; saDuJoErP < saDuJoErReceptorasPorPuerto.length; saDuJoErP++) {
            for (int saDuJoErI = 0; saDuJoErI < saDuJoErReceptorasPorPuerto[saDuJoErP]; saDuJoErI++) {
                String saDuJoErR = saDuJoErClave(saDuJoErP, saDuJoErI);
                saDuJoErPoner(saDuJoErR, SaDuJoErDirecciones.MODELO_RECEPTORA, 0x01, 0x41);   // 16641 = MRV210
                saDuJoErPoner(saDuJoErR, SaDuJoErDirecciones.ANCHO_RECEPTORA, 128, 0);
                saDuJoErPoner(saDuJoErR, SaDuJoErDirecciones.ALTO_RECEPTORA, 128, 0);
                saDuJoErPoner(saDuJoErR, SaDuJoErDirecciones.BRILLO, 66, 175, 178, 254, 175);
            }
        }
    }

    public static String saDuJoErClave(int saDuJoErPuerto, int saDuJoErIndice) {
        return "R" + saDuJoErPuerto + "." + saDuJoErIndice;
    }

    public void saDuJoErPoner(String saDuJoErDispositivo, long saDuJoErDireccion, int... saDuJoErValores) {
        byte[] saDuJoErB = new byte[saDuJoErValores.length];
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErValores.length; saDuJoErI++) {
            saDuJoErB[saDuJoErI] = (byte) saDuJoErValores[saDuJoErI];
        }
        saDuJoErPoner(saDuJoErDispositivo, saDuJoErDireccion, saDuJoErB);
    }

    public void saDuJoErPoner(String saDuJoErDispositivo, long saDuJoErDireccion, byte[] saDuJoErValores) {
        Map<Long, Byte> saDuJoErM = memoria.computeIfAbsent(saDuJoErDispositivo, saDuJoErK -> new HashMap<>());
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErValores.length; saDuJoErI++) {
            saDuJoErM.put(saDuJoErDireccion + saDuJoErI, saDuJoErValores[saDuJoErI]);
        }
    }

    public int saDuJoErLeer16(String saDuJoErDispositivo, long saDuJoErDireccion) {
        Map<Long, Byte> saDuJoErM = memoria.getOrDefault(saDuJoErDispositivo, Map.of());
        return (saDuJoErM.getOrDefault(saDuJoErDireccion, (byte) 0) & 0xFF) | (saDuJoErM.getOrDefault(saDuJoErDireccion + 1, (byte) 0) & 0xFF) << 8;
    }

    @Override
    public void saDuJoErEscribir(byte[] saDuJoErT) {
        int saDuJoErSerie = saDuJoErT[3] & 0xFF;
        int saDuJoErDestino = saDuJoErT[5] & 0xFF;
        int saDuJoErTipo = saDuJoErT[6] & 0xFF;
        int saDuJoErPuerto = saDuJoErT[7] & 0xFF;
        int saDuJoErIndice = SaDuJoErPaqueteNovastar.saDuJoErR16(saDuJoErT, 8);
        boolean saDuJoErEscritura = saDuJoErT[10] == 1;
        long saDuJoErDir = SaDuJoErPaqueteNovastar.saDuJoErR32(saDuJoErT, 12);
        int saDuJoErLargo = SaDuJoErPaqueteNovastar.saDuJoErR16(saDuJoErT, 16);
        if (SaDuJoErPaqueteNovastar.saDuJoErSuma(saDuJoErT, 2, saDuJoErT.length - 2) != SaDuJoErPaqueteNovastar.saDuJoErR16(saDuJoErT, saDuJoErT.length - 2)) {
            throw new AssertionError("Trama con suma incorrecta");
        }
        if (saDuJoErDestino != 0) {
            return;                                  // difusion u otra emisora: no hay respuesta
        }
        String saDuJoErDisp;
        if (saDuJoErTipo == 0) {
            saDuJoErDisp = "E";
        } else {
            if (saDuJoErPuerto >= receptoras.length || saDuJoErIndice >= receptoras[saDuJoErPuerto]) {
                return;                              // receptora inexistente: silencio
            }
            saDuJoErDisp = saDuJoErClave(saDuJoErPuerto, saDuJoErIndice);
        }
        byte[] saDuJoErDatos = new byte[0];
        if (saDuJoErEscritura) {
            escrituras.add((saDuJoErTipo == 0 ? "E" : "R" + (saDuJoErPuerto + 1) + "." + (saDuJoErIndice + 1)) + String.format(" 0x%08X", saDuJoErDir));
            byte[] saDuJoErValor = new byte[saDuJoErLargo];
            System.arraycopy(saDuJoErT, 18, saDuJoErValor, 0, saDuJoErLargo);
            if (saDuJoErTipo == 0 && saDuJoErDir == SaDuJoErDirecciones.GUARDAR_EMISORA) {
                guardadosEmisora++;
                if (guardadoSinAcuse) {
                    return;
                }
            } else if (saDuJoErTipo != 0 && saDuJoErDir == SaDuJoErDirecciones.GUARDAR_RECEPTORA) {
                guardadosReceptora++;
            } else if (!(saDuJoErTipo == 0 && ignorarEscrituras.contains(saDuJoErDir))) {
                saDuJoErPoner(saDuJoErDisp, saDuJoErDir, saDuJoErValor);
            }
        } else {
            Map<Long, Byte> saDuJoErM = memoria.getOrDefault(saDuJoErDisp, Map.of());
            saDuJoErDatos = new byte[saDuJoErLargo];
            for (int saDuJoErI = 0; saDuJoErI < saDuJoErLargo; saDuJoErI++) {
                saDuJoErDatos[saDuJoErI] = saDuJoErM.getOrDefault(saDuJoErDir + saDuJoErI, (byte) 0);
            }
        }
        byte[] saDuJoErR = new byte[20 + saDuJoErDatos.length];
        SaDuJoErPaqueteNovastar.saDuJoErU16(saDuJoErR, 0, SaDuJoErPaqueteNovastar.CABECERA_RESPUESTA);
        saDuJoErR[2] = 0;
        saDuJoErR[3] = (byte) saDuJoErSerie;
        saDuJoErR[4] = (byte) saDuJoErDestino;
        saDuJoErR[5] = (byte) SaDuJoErPaqueteNovastar.PC;
        saDuJoErR[6] = (byte) saDuJoErTipo;
        saDuJoErR[7] = (byte) saDuJoErPuerto;
        SaDuJoErPaqueteNovastar.saDuJoErU16(saDuJoErR, 8, saDuJoErIndice);
        saDuJoErR[10] = saDuJoErT[10];
        SaDuJoErPaqueteNovastar.saDuJoErU32(saDuJoErR, 12, saDuJoErDir);
        SaDuJoErPaqueteNovastar.saDuJoErU16(saDuJoErR, 16, saDuJoErDatos.length);
        System.arraycopy(saDuJoErDatos, 0, saDuJoErR, 18, saDuJoErDatos.length);
        SaDuJoErPaqueteNovastar.saDuJoErU16(saDuJoErR, saDuJoErR.length - 2, SaDuJoErPaqueteNovastar.saDuJoErSuma(saDuJoErR, 2, saDuJoErR.length - 2));
        salida.writeBytes(saDuJoErR);
    }

    @Override
    public int saDuJoErLeer(byte[] saDuJoErDestino, int saDuJoErEsperaMs) {
        byte[] saDuJoErB = salida.toByteArray();
        if (saDuJoErB.length == 0) {
            try {
                Thread.sleep(Math.min(saDuJoErEsperaMs, 5));
            } catch (InterruptedException saDuJoErE) {
                Thread.currentThread().interrupt();
            }
            return 0;
        }
        int saDuJoErN = Math.min(saDuJoErB.length, saDuJoErDestino.length);
        System.arraycopy(saDuJoErB, 0, saDuJoErDestino, 0, saDuJoErN);
        salida.reset();
        salida.write(saDuJoErB, saDuJoErN, saDuJoErB.length - saDuJoErN);
        return saDuJoErN;
    }

    @Override
    public String saDuJoErNombre() {
        return "SIMULADA";
    }

    @Override
    public void close() {
        cerrada = true;
    }
}
