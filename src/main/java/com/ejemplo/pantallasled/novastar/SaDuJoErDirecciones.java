package com.ejemplo.pantallasled.novastar;

/**
 * Direcciones de registros usadas por la app. Salen de @novastar/native 2.5.1 (generado a partir de
 * NovaLCT) y SOLO las marcadas como probadas se usaron en el MCTRL300 + MRV210 del 13/11/2026.
 */
public final class SaDuJoErDirecciones {

    private SaDuJoErDirecciones() {
    }

    // ---- emisora
    /** Modelo de la emisora (2 bytes). Probado. */
    public static final long MODELO_EMISORA = 0x00000002L;
    /** Si vale 168 (0xA8) la emisora informa su tamaño maximo de paquete en 0x07. Probado (via reload). */
    public static final long BANDERA_PAQUETE_MAX = 0x00000006L;
    public static final long PAQUETE_MAX = 0x00000007L;
    /** Bloque de 88 bytes con el nombre comercial (byte 0 = 168, largo en 17, texto desde 18). Probado. */
    public static final long NOMBRE_EMISORA = 0x14000000L;
    /** Orden de emisoras en cascada (difusion, valor 0). Lo envia NovaLCT y reload() al buscar. Probado. */
    public static final long ORDEN_EMISORAS = 0x01000000L;
    /** Hay señal DVI/HDMI de entrada (1 byte). Probado. */
    public static final long HAY_DVI = 0x02000017L;
    /** Guardar parametros de la emisora en su memoria (valor 1). Probado: NO devolvio acuse. */
    public static final long GUARDAR_EMISORA = 0x01000001L;
    /** Tabla de posiciones X/Y de receptoras: base + 0x1000 por puerto + 4 bytes por receptora. Probado. */
    public static final long TABLA_XY = 0x03000000L;

    // ---- receptora (tipo 1)
    /** Modelo de la receptora (2 bytes, 0 = no hay). Probado. */
    public static final long MODELO_RECEPTORA = 0x00000000L;
    /** Brillo: 1 byte global o 5 bytes (global + canales). Probado. */
    public static final long BRILLO = 0x02000001L;
    /** Carga de la receptora: ancho y alto en pixeles (2 bytes cada uno). Probado. */
    public static final long ANCHO_RECEPTORA = 0x02000017L;
    public static final long ALTO_RECEPTORA = 0x02000019L;
    /** Guardar parametros de la receptora (valor 0x11, plazo 5000 ms). Probado: ack 0. */
    public static final long GUARDAR_RECEPTORA = 0x01000011L;

    /** Area de cada puerto de la emisora: ancho, alto, X, Y (2 bytes cada uno). Probado en puertos 1 y 2. */
    public static long saDuJoErAreaPuerto(int saDuJoErPuerto) {
        if (saDuJoErPuerto >= 16) {
            return 0x02010041L + 9L * (saDuJoErPuerto - 16);
        } else if (saDuJoErPuerto >= 8) {
            return 0x02000131L + 9L * (saDuJoErPuerto - 8);
        } else if (saDuJoErPuerto >= 4) {
            return 0x020000B1L + 9L * (saDuJoErPuerto - 4);
        }
        return 0x02000051L + 9L * saDuJoErPuerto;
    }

    public static long saDuJoErAnchoPuerto(int saDuJoErPuerto) {
        return saDuJoErAreaPuerto(saDuJoErPuerto);
    }

    public static long saDuJoErAltoPuerto(int saDuJoErPuerto) {
        return saDuJoErAreaPuerto(saDuJoErPuerto) + 2;
    }

    public static long saDuJoErXPuerto(int saDuJoErPuerto) {
        return saDuJoErAreaPuerto(saDuJoErPuerto) + 4;
    }

    public static long saDuJoErYPuerto(int saDuJoErPuerto) {
        return saDuJoErAreaPuerto(saDuJoErPuerto) + 6;
    }

    /** Posicion de una receptora: X UInt16LE y despues Y UInt16LE (orden comprobado con el patron 1-2-16-1). */
    public static long saDuJoErPosicionReceptora(int saDuJoErPuerto, int saDuJoErIndice) {
        return TABLA_XY + 0x1000L * saDuJoErPuerto + 4L * saDuJoErIndice;
    }
}
