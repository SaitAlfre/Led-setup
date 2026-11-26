package com.ejemplo.pantallasled.novastar;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Junta los bytes que llegan por el puerto serie y separa las respuestas completas y validas. */
public class SaDuJoErDecodificadorNovastar {

    private byte[] pendiente = new byte[0];

    public List<SaDuJoErPaqueteNovastar> saDuJoErAgregar(byte[] saDuJoErBytes, int saDuJoErN) {
        ByteArrayOutputStream saDuJoErJunto = new ByteArrayOutputStream(pendiente.length + saDuJoErN);
        saDuJoErJunto.writeBytes(pendiente);
        saDuJoErJunto.write(saDuJoErBytes, 0, saDuJoErN);
        byte[] saDuJoErData = saDuJoErJunto.toByteArray();
        List<SaDuJoErPaqueteNovastar> saDuJoErPaquetes = new ArrayList<>();
        int saDuJoErOffset = 0;
        while (true) {
            int saDuJoErInicio = saDuJoErBuscarPreambulo(saDuJoErData, saDuJoErOffset);
            if (saDuJoErInicio < 0) {
                // puede quedar un 0xAA suelto al final esperando su 0x55
                pendiente = saDuJoErData.length > 0 && (saDuJoErData[saDuJoErData.length - 1] & 0xFF) == 0xAA
                        ? new byte[]{saDuJoErData[saDuJoErData.length - 1]} : new byte[0];
                return saDuJoErPaquetes;
            }
            int saDuJoErResto = saDuJoErData.length - saDuJoErInicio;
            if (saDuJoErResto < SaDuJoErPaqueteNovastar.TAMANO_BASE) {
                pendiente = Arrays.copyOfRange(saDuJoErData, saDuJoErInicio, saDuJoErData.length);
                return saDuJoErPaquetes;
            }
            int saDuJoErTotal = SaDuJoErPaqueteNovastar.saDuJoErR16(saDuJoErData, saDuJoErInicio + SaDuJoErPaqueteNovastar.OFFSET_LONGITUD) + SaDuJoErPaqueteNovastar.TAMANO_BASE;
            if (saDuJoErResto < saDuJoErTotal) {
                pendiente = Arrays.copyOfRange(saDuJoErData, saDuJoErInicio, saDuJoErData.length);
                return saDuJoErPaquetes;
            }
            byte[] saDuJoErTrama = Arrays.copyOfRange(saDuJoErData, saDuJoErInicio, saDuJoErInicio + saDuJoErTotal);
            int saDuJoErSuma = SaDuJoErPaqueteNovastar.saDuJoErSuma(saDuJoErTrama, 2, saDuJoErTotal - 2);
            if (saDuJoErSuma == SaDuJoErPaqueteNovastar.saDuJoErR16(saDuJoErTrama, saDuJoErTotal - 2)) {
                SaDuJoErPaqueteNovastar saDuJoErP = SaDuJoErPaqueteNovastar.saDuJoErLeer(saDuJoErTrama);
                if (saDuJoErP.destino == SaDuJoErPaqueteNovastar.PC) {
                    saDuJoErPaquetes.add(saDuJoErP);
                }
                saDuJoErOffset = saDuJoErInicio + saDuJoErTotal;
            } else {
                saDuJoErOffset = saDuJoErInicio + 1;
            }
        }
    }

    private static int saDuJoErBuscarPreambulo(byte[] saDuJoErD, int saDuJoErDesde) {
        for (int saDuJoErI = saDuJoErDesde; saDuJoErI + 1 < saDuJoErD.length; saDuJoErI++) {
            if ((saDuJoErD[saDuJoErI] & 0xFF) == 0xAA && (saDuJoErD[saDuJoErI + 1] & 0xFF) == 0x55) {
                return saDuJoErI;
            }
        }
        return -1;
    }
}
