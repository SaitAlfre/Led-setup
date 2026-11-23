package com.ejemplo.pantallasled.novastar;

import java.io.ByteArrayOutputStream;
import java.util.HexFormat;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Envia peticiones y espera la respuesta con el mismo numero de serie (una a la vez, como el codec).
 * Las peticiones largas se parten en trozos del tamaño maximo que anuncia la emisora (256 bytes en el
 * MCTRL300 probado).
 */
public class ConexionNovastar implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(ConexionNovastar.class);
    private static final HexFormat HEX = HexFormat.ofDelimiter(" ");

    private final Transporte transporte;
    private final DecodificadorNovastar decodificador = new DecodificadorNovastar();
    private final byte[] buffer = new byte[2048];
    private int serie;
    private int timeoutMs = 1000;
    private int maxLongitud = 256;

    public ConexionNovastar(Transporte transporte) {
        this.transporte = transporte;
    }

    public void setTimeoutMs(int ms) {
        this.timeoutMs = ms;
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }

    public void setMaxLongitud(int max) {
        this.maxLongitud = max > 0 ? max : 256;
    }

    public String nombre() {
        return transporte.nombre();
    }

    /** Envia y exige respuesta correcta (ack 0). Devuelve los datos leidos (vacio en escrituras). */
    public synchronized byte[] enviar(Peticion p) {
        int total = p.esEscritura() ? p.datos().length : p.longitud();
        int partes = Math.max(1, (total + maxLongitud - 1) / maxLongitud);
        ByteArrayOutputStream datos = new ByteArrayOutputStream();
        for (int i = 0; i < partes; i++) {
            int inicio = i * maxLongitud;
            int largo = Math.min(total - inicio, maxLongitud);
            byte[] trozo = null;
            if (p.esEscritura()) {
                trozo = new byte[largo];
                System.arraycopy(p.datos(), inicio, trozo, 0, largo);
            }
            PaqueteNovastar r = enviarUno(p, p.direccion() + inicio, largo, trozo);
            if (p.difusion()) {
                continue;
            }
            if (r == null) {
                throw new NovastarException.SinRespuesta(p, espera(p));
            }
            if (r.ack != 0) {
                throw new NovastarException.Rechazada(p, r.ack);
            }
            if (!p.esEscritura()) {
                datos.writeBytes(r.datos);
            }
        }
        return datos.toByteArray();
    }

    /** Como enviar, pero devuelve null si no hay respuesta o el ack no es 0 (para sondear). */
    public synchronized byte[] intentar(Peticion p) {
        if ((p.esEscritura() ? p.datos().length : p.longitud()) > maxLongitud) {
            throw new IllegalArgumentException("Petición demasiado larga para intentar(): " + p.describir());
        }
        PaqueteNovastar r = enviarUno(p, p.direccion(), p.longitud(), p.datos());
        return r == null || r.ack != 0 ? null : r.datos;
    }

    private PaqueteNovastar enviarUno(Peticion p, long direccion, int longitud, byte[] datos) {
        serie = (serie + 1) % 256;
        int miSerie = serie;
        byte[] trama = PaqueteNovastar.codificar(miSerie, p, direccion, longitud, datos);
        LOG.debug("TX [{}] {}: {}", transporte.nombre(), p.nombre(), HEX.formatHex(trama));
        transporte.escribir(trama);
        if (p.difusion()) {
            dormir(50);
            return null;
        }
        long limite = System.currentTimeMillis() + espera(p);
        while (true) {
            long falta = limite - System.currentTimeMillis();
            if (falta <= 0) {
                LOG.debug("Sin respuesta [{}], serie {}, {}", transporte.nombre(), miSerie, p.describir());
                return null;
            }
            int n = transporte.leer(buffer, (int) Math.min(falta, 50));
            if (n <= 0) {
                continue;
            }
            LOG.debug("RX [{}]: {}", transporte.nombre(), HEX.formatHex(buffer, 0, n));
            List<PaqueteNovastar> llegados = decodificador.agregar(buffer, n);
            for (PaqueteNovastar r : llegados) {
                if (r.serie == miSerie) {
                    return r;
                }
            }
        }
    }

    private int espera(Peticion p) {
        return p.timeoutMs() > 0 ? p.timeoutMs() : timeoutMs;
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        transporte.close();
    }
}
