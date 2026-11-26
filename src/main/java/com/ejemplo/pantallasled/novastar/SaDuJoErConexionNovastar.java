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
public class SaDuJoErConexionNovastar implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(SaDuJoErConexionNovastar.class);
    private static final HexFormat HEX = HexFormat.ofDelimiter(" ");

    private final SaDuJoErTransporte transporte;
    private final SaDuJoErDecodificadorNovastar decodificador = new SaDuJoErDecodificadorNovastar();
    private final byte[] buffer = new byte[2048];
    private int serie;
    private int timeoutMs = 1000;
    private int maxLongitud = 256;

    public SaDuJoErConexionNovastar(SaDuJoErTransporte saDuJoErTransporte) {
        this.transporte = saDuJoErTransporte;
    }

    public void saDuJoErSetTimeoutMs(int saDuJoErMs) {
        this.timeoutMs = saDuJoErMs;
    }

    public int saDuJoErGetTimeoutMs() {
        return timeoutMs;
    }

    public void saDuJoErSetMaxLongitud(int saDuJoErMax) {
        this.maxLongitud = saDuJoErMax > 0 ? saDuJoErMax : 256;
    }

    public String saDuJoErNombre() {
        return transporte.saDuJoErNombre();
    }

    /** Envia y exige respuesta correcta (ack 0). Devuelve los datos leidos (vacio en escrituras). */
    public synchronized byte[] saDuJoErEnviar(SaDuJoErPeticion saDuJoErP) {
        int saDuJoErTotal = saDuJoErP.saDuJoErEsEscritura() ? saDuJoErP.datos().length : saDuJoErP.longitud();
        int saDuJoErPartes = Math.max(1, (saDuJoErTotal + maxLongitud - 1) / maxLongitud);
        ByteArrayOutputStream saDuJoErDatos = new ByteArrayOutputStream();
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErPartes; saDuJoErI++) {
            int saDuJoErInicio = saDuJoErI * maxLongitud;
            int saDuJoErLargo = Math.min(saDuJoErTotal - saDuJoErInicio, maxLongitud);
            byte[] saDuJoErTrozo = null;
            if (saDuJoErP.saDuJoErEsEscritura()) {
                saDuJoErTrozo = new byte[saDuJoErLargo];
                System.arraycopy(saDuJoErP.datos(), saDuJoErInicio, saDuJoErTrozo, 0, saDuJoErLargo);
            }
            SaDuJoErPaqueteNovastar saDuJoErR = saDuJoErEnviarUno(saDuJoErP, saDuJoErP.direccion() + saDuJoErInicio, saDuJoErLargo, saDuJoErTrozo);
            if (saDuJoErP.difusion()) {
                continue;
            }
            if (saDuJoErR == null) {
                throw new SaDuJoErNovastarException.SaDuJoErSinRespuesta(saDuJoErP, saDuJoErEspera(saDuJoErP));
            }
            if (saDuJoErR.ack != 0) {
                throw new SaDuJoErNovastarException.SaDuJoErRechazada(saDuJoErP, saDuJoErR.ack);
            }
            if (!saDuJoErP.saDuJoErEsEscritura()) {
                saDuJoErDatos.writeBytes(saDuJoErR.datos);
            }
        }
        return saDuJoErDatos.toByteArray();
    }

    /** Como enviar, pero devuelve null si no hay respuesta o el ack no es 0 (para sondear). */
    public synchronized byte[] saDuJoErIntentar(SaDuJoErPeticion saDuJoErP) {
        if ((saDuJoErP.saDuJoErEsEscritura() ? saDuJoErP.datos().length : saDuJoErP.longitud()) > maxLongitud) {
            throw new IllegalArgumentException("Petición demasiado larga para intentar(): " + saDuJoErP.saDuJoErDescribir());
        }
        SaDuJoErPaqueteNovastar saDuJoErR = saDuJoErEnviarUno(saDuJoErP, saDuJoErP.direccion(), saDuJoErP.longitud(), saDuJoErP.datos());
        return saDuJoErR == null || saDuJoErR.ack != 0 ? null : saDuJoErR.datos;
    }

    private SaDuJoErPaqueteNovastar saDuJoErEnviarUno(SaDuJoErPeticion saDuJoErP, long saDuJoErDireccion, int saDuJoErLongitud, byte[] saDuJoErDatos) {
        serie = (serie + 1) % 256;
        int saDuJoErMiSerie = serie;
        byte[] saDuJoErTrama = SaDuJoErPaqueteNovastar.saDuJoErCodificar(saDuJoErMiSerie, saDuJoErP, saDuJoErDireccion, saDuJoErLongitud, saDuJoErDatos);
        LOG.debug("TX [{}] {}: {}", transporte.saDuJoErNombre(), saDuJoErP.nombre(), HEX.formatHex(saDuJoErTrama));
        transporte.saDuJoErEscribir(saDuJoErTrama);
        if (saDuJoErP.difusion()) {
            saDuJoErDormir(50);
            return null;
        }
        long saDuJoErLimite = System.currentTimeMillis() + saDuJoErEspera(saDuJoErP);
        while (true) {
            long saDuJoErFalta = saDuJoErLimite - System.currentTimeMillis();
            if (saDuJoErFalta <= 0) {
                LOG.debug("Sin respuesta [{}], serie {}, {}", transporte.saDuJoErNombre(), saDuJoErMiSerie, saDuJoErP.saDuJoErDescribir());
                return null;
            }
            int saDuJoErN = transporte.saDuJoErLeer(buffer, (int) Math.min(saDuJoErFalta, 50));
            if (saDuJoErN <= 0) {
                continue;
            }
            LOG.debug("RX [{}]: {}", transporte.saDuJoErNombre(), HEX.formatHex(buffer, 0, saDuJoErN));
            List<SaDuJoErPaqueteNovastar> saDuJoErLlegados = decodificador.saDuJoErAgregar(buffer, saDuJoErN);
            for (SaDuJoErPaqueteNovastar saDuJoErR : saDuJoErLlegados) {
                if (saDuJoErR.serie == saDuJoErMiSerie) {
                    return saDuJoErR;
                }
            }
        }
    }

    private int saDuJoErEspera(SaDuJoErPeticion saDuJoErP) {
        return saDuJoErP.timeoutMs() > 0 ? saDuJoErP.timeoutMs() : timeoutMs;
    }

    private static void saDuJoErDormir(long saDuJoErMs) {
        try {
            Thread.sleep(saDuJoErMs);
        } catch (InterruptedException saDuJoErE) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        transporte.close();
    }
}
