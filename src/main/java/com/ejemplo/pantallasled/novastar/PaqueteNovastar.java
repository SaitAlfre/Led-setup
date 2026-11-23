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
public final class PaqueteNovastar {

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

    private PaqueteNovastar(int cabecera, int ack, int serie, int origen, int destino, int tipo, int puerto,
                            int receptora, int io, long direccion, int longitud, byte[] datos) {
        this.cabecera = cabecera;
        this.ack = ack;
        this.serie = serie;
        this.origen = origen;
        this.destino = destino;
        this.tipo = tipo;
        this.puerto = puerto;
        this.receptora = receptora;
        this.io = io;
        this.direccion = direccion;
        this.longitud = longitud;
        this.datos = datos;
    }

    /** Bytes listos para enviar por el puerto serie. */
    public static byte[] codificar(int serie, Peticion p, long direccion, int longitud, byte[] datos) {
        boolean escribir = datos != null;
        int n = escribir ? datos.length : 0;
        byte[] raw = new byte[TAMANO_BASE + n];
        u16(raw, 0, CABECERA_PETICION);
        raw[2] = 0;
        raw[3] = (byte) serie;
        raw[4] = (byte) PC;
        raw[5] = (byte) p.destino();
        raw[6] = (byte) p.tipo().codigo;
        raw[7] = (byte) p.puerto();
        u16(raw, 8, p.receptora());
        raw[10] = (byte) (escribir ? 1 : 0);
        raw[11] = 0;
        u32(raw, 12, direccion);
        u16(raw, OFFSET_LONGITUD, escribir ? n : longitud);
        if (escribir) {
            System.arraycopy(datos, 0, raw, OFFSET_DATOS, n);
        }
        u16(raw, raw.length - 2, suma(raw, 2, raw.length - 2));
        return raw;
    }

    /** Suma de comprobacion: 0x5555 mas todos los bytes, modulo 65536. */
    public static int suma(byte[] raw, int desde, int hasta) {
        int s = 0x5555;
        for (int i = desde; i < hasta; i++) {
            s = (s + (raw[i] & 0xFF)) & 0xFFFF;
        }
        return s;
    }

    /** Interpreta una trama completa (ya comprobada). */
    static PaqueteNovastar leer(byte[] raw) {
        int longitud = r16(raw, OFFSET_LONGITUD);
        return new PaqueteNovastar(r16(raw, 0), raw[2] & 0xFF, raw[3] & 0xFF, raw[4] & 0xFF, raw[5] & 0xFF,
                raw[6] & 0xFF, raw[7] & 0xFF, r16(raw, 8), raw[10] & 0xFF, r32(raw, 12), longitud,
                Arrays.copyOfRange(raw, OFFSET_DATOS, OFFSET_DATOS + Math.max(0, raw.length - TAMANO_BASE)));
    }

    static void u16(byte[] b, int o, int v) {
        b[o] = (byte) v;
        b[o + 1] = (byte) (v >>> 8);
    }

    static void u32(byte[] b, int o, long v) {
        for (int i = 0; i < 4; i++) {
            b[o + i] = (byte) (v >>> (8 * i));
        }
    }

    static int r16(byte[] b, int o) {
        return (b[o] & 0xFF) | (b[o + 1] & 0xFF) << 8;
    }

    static long r32(byte[] b, int o) {
        long v = 0;
        for (int i = 3; i >= 0; i--) {
            v = (v << 8) | (b[o + i] & 0xFF);
        }
        return v;
    }
}
