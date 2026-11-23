package com.ejemplo.pantallasled.novastar;

import com.fazecast.jSerialComm.SerialPort;

import java.util.ArrayList;
import java.util.List;

/** Puerto serie real con jSerialComm: 115200 baudios, 8 bits, sin paridad, 1 bit de parada. */
public class PuertoSerial implements Transporte {

    /** Silicon Labs CP210x: el puente USB de la MCTRL300 probada. */
    public static final int VID_NOVASTAR = 0x10C4;
    public static final int PID_NOVASTAR = 0xEA60;

    private final SerialPort puerto;

    public PuertoSerial(String nombre) {
        puerto = SerialPort.getCommPort(nombre);
        puerto.setComPortParameters(115200, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
        puerto.setFlowControl(SerialPort.FLOW_CONTROL_DISABLED);
        if (!puerto.openPort()) {
            throw new NovastarException("No se pudo abrir " + nombre + ". Cierra NovaLCT (ocupa el puerto)"
                    + " y revisa el cable USB. En Linux tu usuario debe estar en el grupo dialout.");
        }
    }

    /** Puertos serie de la PC; primero los que parecen una emisora Novastar. */
    public static List<Info> listar() {
        List<Info> lista = new ArrayList<>();
        for (SerialPort p : SerialPort.getCommPorts()) {
            boolean nova = p.getVendorID() == VID_NOVASTAR && p.getProductID() == PID_NOVASTAR;
            lista.add(new Info(p.getSystemPortName(), p.getPortDescription(), nova));
        }
        lista.sort((a, b) -> Boolean.compare(b.pareceNovastar(), a.pareceNovastar()));
        return lista;
    }

    @Override
    public void escribir(byte[] datos) {
        int escritos = puerto.writeBytes(datos, datos.length);
        if (escritos != datos.length) {
            throw new NovastarException("No se pudo escribir en " + nombre() + ". ¿Se desconectó el cable USB?");
        }
    }

    @Override
    public int leer(byte[] destino, int esperaMs) {
        puerto.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, Math.max(1, esperaMs), 0);
        int n = puerto.readBytes(destino, destino.length);
        return Math.max(0, n);
    }

    @Override
    public String nombre() {
        return puerto.getSystemPortName();
    }

    @Override
    public void close() {
        if (puerto.isOpen()) {
            puerto.closePort();
        }
    }

    public record Info(String nombre, String descripcion, boolean pareceNovastar) {
        @Override
        public String toString() {
            return nombre + " - " + descripcion + (pareceNovastar ? "  (Novastar USB)" : "");
        }
    }
}
