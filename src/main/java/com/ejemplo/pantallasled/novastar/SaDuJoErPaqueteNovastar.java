package com.ejemplo.pantallasled.novastar;

import java.util.Arrays;

/**
 * Trama binaria del protocolo Novastar (puerto serie USB de la emisora).
 *
 * <p>Formato (little endian), portado de @novastar/codec 2.2.3 (MIT, no oficial) y comprobado en un
 * MCTRL300 real:
 * <pre>
 *  0  cabecera   2  peticion 0xAA55 (bytes 55 AA) / respuesta 0x55AA (bytes AA 55)
 *  2  ack        1  0 = correcto
 *  3  serie      1  numero de la peticion (la respuesta trae el mismo)
 *  4  origen     1  0xFE = la PC
 *  5  destino    1  indice de la emisora (0 = la primera)
 *  6  tipo       1  0 emisora, 1 receptora, 2 tarjeta de funciones
 *  7  puerto     1  puerto de red de la emisora (0 = puerto 1)
 *  8  receptora  2  indice de la receptora en ese puerto
 * 10  io         1  0 leer, 1 escribir
 * 11  (reserva)  1
 * 12  direccion  4
 * 16  longitud   2  bytes a leer o escritos
 * 18  datos      n  (vacio en una peticion de lectura)
 * 18+n suma      2  0x5555 + suma de los bytes 2..17+n, modulo 65536
 * </pre>
 */
public final class SaDuJoErPaqueteNovastar {

    public static final int CABECERA_PETICION = 0xAA55;
    public static final int CABECERA_RESPUESTA = 0x55AA;
    public static final int PC = 0xFE;
    public static final int TAMANO_BASE = 20;
    static final int OFFSET_LONGITUD = 16;
    static final int OFFSET_DATOS = 18;

    public final int cabecera;
    public final int ack;
    public final int serie;
    public final int origen;
    public final int destino;
    public final int tipo;
    public final int puerto;
    public final int receptora;
    public final int io;
    public final long direccion;
    public final int longitud;
    public final byte[] datos;

    private SaDuJoErPaqueteNovastar(int saDuJoErCabecera, int saDuJoErAck, int saDuJoErSerie, int saDuJoErOrigen, int saDuJoErDestino, int saDuJoErTipo, int saDuJoErPuerto,
                            int saDuJoErReceptora, int saDuJoErIo, long saDuJoErDireccion, int saDuJoErLongitud, byte[] saDuJoErDatos) {
        this.cabecera = saDuJoErCabecera;
        this.ack = saDuJoErAck;
        this.serie = saDuJoErSerie;
        this.origen = saDuJoErOrigen;
        this.destino = saDuJoErDestino;
        this.tipo = saDuJoErTipo;
        this.puerto = saDuJoErPuerto;
        this.receptora = saDuJoErReceptora;
        this.io = saDuJoErIo;
        this.direccion = saDuJoErDireccion;
        this.longitud = saDuJoErLongitud;
        this.datos = saDuJoErDatos;
    }

    /** Bytes listos para enviar por el puerto serie. */
    public static byte[] saDuJoErCodificar(int saDuJoErSerie, SaDuJoErPeticion saDuJoErP, long saDuJoErDireccion, int saDuJoErLongitud, byte[] saDuJoErDatos) {
        boolean saDuJoErEscribir = saDuJoErDatos != null;
        int saDuJoErN = saDuJoErEscribir ? saDuJoErDatos.length : 0;
        byte[] saDuJoErRaw = new byte[TAMANO_BASE + saDuJoErN];
        saDuJoErU16(saDuJoErRaw, 0, CABECERA_PETICION);
        saDuJoErRaw[2] = 0;
        saDuJoErRaw[3] = (byte) saDuJoErSerie;
        saDuJoErRaw[4] = (byte) PC;
        saDuJoErRaw[5] = (byte) saDuJoErP.destino();
        saDuJoErRaw[6] = (byte) saDuJoErP.tipo().codigo;
        saDuJoErRaw[7] = (byte) saDuJoErP.puerto();
        saDuJoErU16(saDuJoErRaw, 8, saDuJoErP.receptora());
        saDuJoErRaw[10] = (byte) (saDuJoErEscribir ? 1 : 0);
        saDuJoErRaw[11] = 0;
        saDuJoErU32(saDuJoErRaw, 12, saDuJoErDireccion);
        saDuJoErU16(saDuJoErRaw, OFFSET_LONGITUD, saDuJoErEscribir ? saDuJoErN : saDuJoErLongitud);
        if (saDuJoErEscribir) {
            System.arraycopy(saDuJoErDatos, 0, saDuJoErRaw, OFFSET_DATOS, saDuJoErN);
        }
        saDuJoErU16(saDuJoErRaw, saDuJoErRaw.length - 2, saDuJoErSuma(saDuJoErRaw, 2, saDuJoErRaw.length - 2));
        return saDuJoErRaw;
    }

    /** Suma de comprobacion: 0x5555 mas todos los bytes, modulo 65536. */
    public static int saDuJoErSuma(byte[] saDuJoErRaw, int saDuJoErDesde, int saDuJoErHasta) {
        int saDuJoErS = 0x5555;
        for (int saDuJoErI = saDuJoErDesde; saDuJoErI < saDuJoErHasta; saDuJoErI++) {
            saDuJoErS = (saDuJoErS + (saDuJoErRaw[saDuJoErI] & 0xFF)) & 0xFFFF;
        }
        return saDuJoErS;
    }

    /** Interpreta una trama completa (ya comprobada). */
    static SaDuJoErPaqueteNovastar saDuJoErLeer(byte[] saDuJoErRaw) {
        int saDuJoErLongitud = saDuJoErR16(saDuJoErRaw, OFFSET_LONGITUD);
        return new SaDuJoErPaqueteNovastar(saDuJoErR16(saDuJoErRaw, 0), saDuJoErRaw[2] & 0xFF, saDuJoErRaw[3] & 0xFF, saDuJoErRaw[4] & 0xFF, saDuJoErRaw[5] & 0xFF,
                saDuJoErRaw[6] & 0xFF, saDuJoErRaw[7] & 0xFF, saDuJoErR16(saDuJoErRaw, 8), saDuJoErRaw[10] & 0xFF, saDuJoErR32(saDuJoErRaw, 12), saDuJoErLongitud,
                Arrays.copyOfRange(saDuJoErRaw, OFFSET_DATOS, OFFSET_DATOS + Math.max(0, saDuJoErRaw.length - TAMANO_BASE)));
    }

    static void saDuJoErU16(byte[] saDuJoErB, int saDuJoErO, int saDuJoErV) {
        saDuJoErB[saDuJoErO] = (byte) saDuJoErV;
        saDuJoErB[saDuJoErO + 1] = (byte) (saDuJoErV >>> 8);
    }

    static void saDuJoErU32(byte[] saDuJoErB, int saDuJoErO, long saDuJoErV) {
        for (int saDuJoErI = 0; saDuJoErI < 4; saDuJoErI++) {
            saDuJoErB[saDuJoErO + saDuJoErI] = (byte) (saDuJoErV >>> (8 * saDuJoErI));
        }
    }

    static int saDuJoErR16(byte[] saDuJoErB, int saDuJoErO) {
        return (saDuJoErB[saDuJoErO] & 0xFF) | (saDuJoErB[saDuJoErO + 1] & 0xFF) << 8;
    }

    static long saDuJoErR32(byte[] saDuJoErB, int saDuJoErO) {
        long saDuJoErV = 0;
        for (int saDuJoErI = 3; saDuJoErI >= 0; saDuJoErI--) {
            saDuJoErV = (saDuJoErV << 8) | (saDuJoErB[saDuJoErO + saDuJoErI] & 0xFF);
        }
        return saDuJoErV;
    }
}
