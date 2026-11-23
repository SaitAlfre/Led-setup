package com.ejemplo.pantallasled.novastar;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Junta los bytes que llegan por el puerto serie y separa las respuestas completas y validas. */
public class DecodificadorNovastar {

    private byte[] pendiente = new byte[0];

    public List<PaqueteNovastar> agregar(byte[] bytes, int n) {
        ByteArrayOutputStream junto = new ByteArrayOutputStream(pendiente.length + n);
        junto.writeBytes(pendiente);
        junto.write(bytes, 0, n);
        byte[] data = junto.toByteArray();
        List<PaqueteNovastar> paquetes = new ArrayList<>();
        int offset = 0;
        while (true) {
            int inicio = buscarPreambulo(data, offset);
            if (inicio < 0) {
                // puede quedar un 0xAA suelto al final esperando su 0x55
                pendiente = data.length > 0 && (data[data.length - 1] & 0xFF) == 0xAA
                        ? new byte[]{data[data.length - 1]} : new byte[0];
                return paquetes;
            }
            int resto = data.length - inicio;
            if (resto < PaqueteNovastar.TAMANO_BASE) {
                pendiente = Arrays.copyOfRange(data, inicio, data.length);
                return paquetes;
            }
            int total = PaqueteNovastar.r16(data, inicio + PaqueteNovastar.OFFSET_LONGITUD) + PaqueteNovastar.TAMANO_BASE;
            if (resto < total) {
                pendiente = Arrays.copyOfRange(data, inicio, data.length);
                return paquetes;
            }
            byte[] trama = Arrays.copyOfRange(data, inicio, inicio + total);
            int suma = PaqueteNovastar.suma(trama, 2, total - 2);
            if (suma == PaqueteNovastar.r16(trama, total - 2)) {
                PaqueteNovastar p = PaqueteNovastar.leer(trama);
                if (p.destino == PaqueteNovastar.PC) {
                    paquetes.add(p);
                }
                offset = inicio + total;
            } else {
                offset = inicio + 1;
            }
        }
    }

    private static int buscarPreambulo(byte[] d, int desde) {
        for (int i = desde; i + 1 < d.length; i++) {
            if ((d[i] & 0xFF) == 0xAA && (d[i + 1] & 0xFF) == 0x55) {
                return i;
            }
        }
        return -1;
    }
}
