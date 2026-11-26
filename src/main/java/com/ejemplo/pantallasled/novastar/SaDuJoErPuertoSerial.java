package com.ejemplo.pantallasled.novastar;

import com.fazecast.jSerialComm.SerialPort;

import java.util.ArrayList;
import java.util.List;

/** Puerto serie real con jSerialComm: 115200 baudios, 8 bits, sin paridad, 1 bit de parada. */
public class SaDuJoErPuertoSerial implements SaDuJoErTransporte {

    /** Silicon Labs CP210x: el puente USB de la MCTRL300 probada. */
    public static final int VID_NOVASTAR = 0x10C4;
    public static final int PID_NOVASTAR = 0xEA60;

    private final SerialPort puerto;

    public SaDuJoErPuertoSerial(String saDuJoErNombre) {
        puerto = SerialPort.getCommPort(saDuJoErNombre);
        puerto.setComPortParameters(115200, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
        puerto.setFlowControl(SerialPort.FLOW_CONTROL_DISABLED);
        if (!puerto.openPort()) {
            throw new SaDuJoErNovastarException("No se pudo abrir " + saDuJoErNombre + ". Cierra NovaLCT (ocupa el puerto)"
                    + " y revisa el cable USB. En Linux tu usuario debe estar en el grupo dialout.");
        }
    }

    /** Puertos serie de la PC; primero los que parecen una emisora Novastar. */
    public static List<SaDuJoErInfo> saDuJoErListar() {
        List<SaDuJoErInfo> saDuJoErLista = new ArrayList<>();
        for (SerialPort saDuJoErP : SerialPort.getCommPorts()) {
            boolean saDuJoErNova = saDuJoErP.getVendorID() == VID_NOVASTAR && saDuJoErP.getProductID() == PID_NOVASTAR;
            saDuJoErLista.add(new SaDuJoErInfo(saDuJoErP.getSystemPortName(), saDuJoErP.getPortDescription(), saDuJoErNova));
        }
        saDuJoErLista.sort((saDuJoErA, saDuJoErB) -> Boolean.compare(saDuJoErB.pareceNovastar(), saDuJoErA.pareceNovastar()));
        return saDuJoErLista;
    }

    @Override
    public void saDuJoErEscribir(byte[] saDuJoErDatos) {
        int saDuJoErEscritos = puerto.writeBytes(saDuJoErDatos, saDuJoErDatos.length);
        if (saDuJoErEscritos != saDuJoErDatos.length) {
            throw new SaDuJoErNovastarException("No se pudo escribir en " + saDuJoErNombre() + ". ¿Se desconectó el cable USB?");
        }
    }

    @Override
    public int saDuJoErLeer(byte[] saDuJoErDestino, int saDuJoErEsperaMs) {
        puerto.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, Math.max(1, saDuJoErEsperaMs), 0);
        int saDuJoErN = puerto.readBytes(saDuJoErDestino, saDuJoErDestino.length);
        return Math.max(0, saDuJoErN);
    }

    @Override
    public String saDuJoErNombre() {
        return puerto.getSystemPortName();
    }

    @Override
    public void close() {
        if (puerto.isOpen()) {
            puerto.closePort();
        }
    }

    public record SaDuJoErInfo(String nombre, String descripcion, boolean pareceNovastar) {
        @Override
        public String toString() {
            return nombre + " - " + descripcion + (pareceNovastar ? "  (Novastar USB)" : "");
        }
    }
}
