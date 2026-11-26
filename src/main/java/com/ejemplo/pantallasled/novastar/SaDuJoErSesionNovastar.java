package com.ejemplo.pantallasled.novastar;

import java.nio.charset.StandardCharsets;

/**
 * Operaciones de alto nivel sobre una conexion: cada metodo es una lectura o escritura de las que se
 * probaron en el hardware real (ver {@link Direcciones}).
 */
public class SaDuJoErSesionNovastar implements AutoCloseable {

    private final SaDuJoErConexionNovastar c;

    public SaDuJoErSesionNovastar(SaDuJoErConexionNovastar saDuJoErConexion) {
        this.c = saDuJoErConexion;
    }

    public SaDuJoErConexionNovastar saDuJoErConexion() {
        return c;
    }

    // ------------------------------------------------------------ emisora

    /** Difusion de orden de emisoras (lo hacen NovaLCT y la libreria antes de enumerar). No cambia la configuracion de pantalla. */
    public void saDuJoErOrdenarEmisoras() {
        c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErEscribirEmisora("Ordenar emisoras", 255, SaDuJoErDirecciones.ORDEN_EMISORAS, new byte[]{0}).saDuJoErComoDifusion());
    }

    /** Codigo de modelo de la emisora o -1 si no hay emisora en ese indice. */
    public int saDuJoErModeloEmisora(int saDuJoErEmisora) {
        byte[] saDuJoErD = c.saDuJoErIntentar(SaDuJoErPeticion.saDuJoErLeerEmisora("Leer modelo de emisora", saDuJoErEmisora, SaDuJoErDirecciones.MODELO_EMISORA, 2));
        return saDuJoErD == null || saDuJoErD.length < 2 ? -1 : saDuJoErU16(saDuJoErD, 0);
    }

    public int saDuJoErPaqueteMaximo(int saDuJoErEmisora) {
        byte[] saDuJoErBandera = c.saDuJoErIntentar(SaDuJoErPeticion.saDuJoErLeerEmisora("Leer bandera de paquete", saDuJoErEmisora, SaDuJoErDirecciones.BANDERA_PAQUETE_MAX, 1));
        if (saDuJoErBandera != null && saDuJoErBandera.length == 1 && (saDuJoErBandera[0] & 0xFF) == 168) {
            byte[] saDuJoErD = c.saDuJoErIntentar(SaDuJoErPeticion.saDuJoErLeerEmisora("Leer paquete máximo", saDuJoErEmisora, SaDuJoErDirecciones.PAQUETE_MAX, 2));
            if (saDuJoErD != null && saDuJoErD.length == 2 && saDuJoErU16(saDuJoErD, 0) > 0) {
                return saDuJoErU16(saDuJoErD, 0);
            }
        }
        return 256;
    }

    /** Nombre comercial (por ejemplo MCTRL300) o null si la emisora no lo informa. */
    public String saDuJoErNombreEmisora(int saDuJoErEmisora) {
        byte[] saDuJoErD = c.saDuJoErIntentar(SaDuJoErPeticion.saDuJoErLeerEmisora("Leer nombre de emisora", saDuJoErEmisora, SaDuJoErDirecciones.NOMBRE_EMISORA, 88));
        if (saDuJoErD == null || saDuJoErD.length < 19 || (saDuJoErD[0] & 0xFF) != 168) {
            return null;
        }
        int saDuJoErLargo = Math.min(saDuJoErD[17] & 0xFF, saDuJoErD.length - 18);
        return new String(saDuJoErD, 18, saDuJoErLargo, StandardCharsets.US_ASCII).trim();
    }

    public Boolean saDuJoErHaySenal(int saDuJoErEmisora) {
        byte[] saDuJoErD = c.saDuJoErIntentar(SaDuJoErPeticion.saDuJoErLeerEmisora("Leer señal DVI/HDMI", saDuJoErEmisora, SaDuJoErDirecciones.HAY_DVI, 1));
        return saDuJoErD == null || saDuJoErD.length < 1 ? null : saDuJoErD[0] != 0;
    }

    public SaDuJoErAreaPuerto saDuJoErLeerAreaPuerto(int saDuJoErEmisora, int saDuJoErPuerto) {
        return new SaDuJoErAreaPuerto(saDuJoErPuerto,
                saDuJoErLeer16(SaDuJoErPeticion.saDuJoErLeerEmisora("Leer ancho de puerto", saDuJoErEmisora, SaDuJoErDirecciones.saDuJoErAnchoPuerto(saDuJoErPuerto), 2)),
                saDuJoErLeer16(SaDuJoErPeticion.saDuJoErLeerEmisora("Leer alto de puerto", saDuJoErEmisora, SaDuJoErDirecciones.saDuJoErAltoPuerto(saDuJoErPuerto), 2)),
                saDuJoErLeer16(SaDuJoErPeticion.saDuJoErLeerEmisora("Leer X de puerto", saDuJoErEmisora, SaDuJoErDirecciones.saDuJoErXPuerto(saDuJoErPuerto), 2)),
                saDuJoErLeer16(SaDuJoErPeticion.saDuJoErLeerEmisora("Leer Y de puerto", saDuJoErEmisora, SaDuJoErDirecciones.saDuJoErYPuerto(saDuJoErPuerto), 2)));
    }

    public void saDuJoErEscribirAreaPuerto(int saDuJoErEmisora, SaDuJoErAreaPuerto saDuJoErA) {
        int saDuJoErP = saDuJoErA.puerto();
        c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErEscribirEmisora("Escribir ancho de puerto " + (saDuJoErP + 1), saDuJoErEmisora, SaDuJoErDirecciones.saDuJoErAnchoPuerto(saDuJoErP), saDuJoErLe16(saDuJoErA.ancho())));
        c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErEscribirEmisora("Escribir alto de puerto " + (saDuJoErP + 1), saDuJoErEmisora, SaDuJoErDirecciones.saDuJoErAltoPuerto(saDuJoErP), saDuJoErLe16(saDuJoErA.alto())));
        c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErEscribirEmisora("Escribir X de puerto " + (saDuJoErP + 1), saDuJoErEmisora, SaDuJoErDirecciones.saDuJoErXPuerto(saDuJoErP), saDuJoErLe16(saDuJoErA.x())));
        c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErEscribirEmisora("Escribir Y de puerto " + (saDuJoErP + 1), saDuJoErEmisora, SaDuJoErDirecciones.saDuJoErYPuerto(saDuJoErP), saDuJoErLe16(saDuJoErA.y())));
    }

    /** Posiciones X/Y de las primeras {@code cantidad} receptoras del puerto (relativas al origen del puerto). */
    public int[][] saDuJoErLeerPosiciones(int saDuJoErEmisora, int saDuJoErPuerto, int saDuJoErCantidad) {
        int[][] saDuJoErXy = new int[saDuJoErCantidad][2];
        if (saDuJoErCantidad == 0) {
            return saDuJoErXy;
        }
        byte[] saDuJoErD = c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErLeerEmisora("Leer posiciones del puerto " + (saDuJoErPuerto + 1), saDuJoErEmisora,
                SaDuJoErDirecciones.saDuJoErPosicionReceptora(saDuJoErPuerto, 0), 4 * saDuJoErCantidad));
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErCantidad; saDuJoErI++) {
            saDuJoErXy[saDuJoErI][0] = saDuJoErU16(saDuJoErD, 4 * saDuJoErI);
            saDuJoErXy[saDuJoErI][1] = saDuJoErU16(saDuJoErD, 4 * saDuJoErI + 2);
        }
        return saDuJoErXy;
    }

    public void saDuJoErEscribirPosiciones(int saDuJoErEmisora, int saDuJoErPuerto, int[][] saDuJoErXy) {
        if (saDuJoErXy.length == 0) {
            return;
        }
        byte[] saDuJoErD = new byte[4 * saDuJoErXy.length];
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErXy.length; saDuJoErI++) {
            SaDuJoErPaqueteNovastar.saDuJoErU16(saDuJoErD, 4 * saDuJoErI, saDuJoErXy[saDuJoErI][0]);       // X primero (comprobado)
            SaDuJoErPaqueteNovastar.saDuJoErU16(saDuJoErD, 4 * saDuJoErI + 2, saDuJoErXy[saDuJoErI][1]);   // Y despues
        }
        c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErEscribirEmisora("Escribir posiciones del puerto " + (saDuJoErPuerto + 1), saDuJoErEmisora,
                SaDuJoErDirecciones.saDuJoErPosicionReceptora(saDuJoErPuerto, 0), saDuJoErD));
    }

    /**
     * Guarda la emisora en su memoria. En la prueba real NO devolvio acuse aunque el guardado sí quedó:
     * por eso un timeout se informa como resultado incierto y NO se repite.
     *
     * @return true si hubo acuse; false si no contesto (incierto)
     */
    public boolean saDuJoErGuardarEmisora(int saDuJoErEmisora, int saDuJoErEsperaMs) {
        try {
            c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErEscribirEmisora("Guardar emisora", saDuJoErEmisora, SaDuJoErDirecciones.GUARDAR_EMISORA, new byte[]{1})
                    .saDuJoErConTimeout(saDuJoErEsperaMs));
            return true;
        } catch (SaDuJoErNovastarException.SaDuJoErSinRespuesta saDuJoErE) {
            return false;
        }
    }

    // ------------------------------------------------------------ receptoras

    /** Codigo de modelo de la receptora o 0 si no respondio. */
    public int saDuJoErModeloReceptora(int saDuJoErEmisora, int saDuJoErPuerto, int saDuJoErIndice) {
        byte[] saDuJoErD = c.saDuJoErIntentar(SaDuJoErPeticion.saDuJoErLeerReceptora("Leer modelo de receptora", saDuJoErEmisora, saDuJoErPuerto, saDuJoErIndice,
                SaDuJoErDirecciones.MODELO_RECEPTORA, 2));
        return saDuJoErD == null || saDuJoErD.length < 2 ? 0 : saDuJoErU16(saDuJoErD, 0);
    }

    public int[] saDuJoErLeerCarga(int saDuJoErEmisora, int saDuJoErPuerto, int saDuJoErIndice) {
        return new int[]{
                saDuJoErLeer16(SaDuJoErPeticion.saDuJoErLeerReceptora("Leer ancho de receptora", saDuJoErEmisora, saDuJoErPuerto, saDuJoErIndice, SaDuJoErDirecciones.ANCHO_RECEPTORA, 2)),
                saDuJoErLeer16(SaDuJoErPeticion.saDuJoErLeerReceptora("Leer alto de receptora", saDuJoErEmisora, saDuJoErPuerto, saDuJoErIndice, SaDuJoErDirecciones.ALTO_RECEPTORA, 2))};
    }

    public void saDuJoErEscribirCarga(int saDuJoErEmisora, int saDuJoErPuerto, int saDuJoErIndice, int saDuJoErAncho, int saDuJoErAlto) {
        c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErEscribirReceptora("Escribir ancho de receptora", saDuJoErEmisora, saDuJoErPuerto, saDuJoErIndice, SaDuJoErDirecciones.ANCHO_RECEPTORA, saDuJoErLe16(saDuJoErAncho)));
        c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErEscribirReceptora("Escribir alto de receptora", saDuJoErEmisora, saDuJoErPuerto, saDuJoErIndice, SaDuJoErDirecciones.ALTO_RECEPTORA, saDuJoErLe16(saDuJoErAlto)));
    }

    /** Los 5 bytes de brillo (global y canales). */
    public byte[] saDuJoErLeerBrillo(int saDuJoErEmisora, int saDuJoErPuerto, int saDuJoErIndice) {
        return c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErLeerReceptora("Leer brillo", saDuJoErEmisora, saDuJoErPuerto, saDuJoErIndice, SaDuJoErDirecciones.BRILLO, 5));
    }

    /** Guarda la receptora (valor 0x11, plazo 5000 ms como en la prueba). */
    public void saDuJoErGuardarReceptora(int saDuJoErEmisora, int saDuJoErPuerto, int saDuJoErIndice) {
        c.saDuJoErEnviar(SaDuJoErPeticion.saDuJoErEscribirReceptora("Guardar receptora", saDuJoErEmisora, saDuJoErPuerto, saDuJoErIndice, SaDuJoErDirecciones.GUARDAR_RECEPTORA,
                new byte[]{0x11}).saDuJoErConTimeout(5000));
    }

    // ------------------------------------------------------------ utilidades

    private int saDuJoErLeer16(SaDuJoErPeticion saDuJoErP) {
        byte[] saDuJoErD = c.saDuJoErEnviar(saDuJoErP);
        if (saDuJoErD.length < 2) {
            throw new SaDuJoErNovastarException("Respuesta incompleta a " + saDuJoErP.saDuJoErDescribir());
        }
        return saDuJoErU16(saDuJoErD, 0);
    }

    static int saDuJoErU16(byte[] saDuJoErD, int saDuJoErO) {
        return SaDuJoErPaqueteNovastar.saDuJoErR16(saDuJoErD, saDuJoErO);
    }

    static byte[] saDuJoErLe16(int saDuJoErV) {
        if (saDuJoErV < 0 || saDuJoErV > 0xFFFF) {
            throw new SaDuJoErNovastarException("Valor fuera de rango: " + saDuJoErV);
        }
        byte[] saDuJoErB = new byte[2];
        SaDuJoErPaqueteNovastar.saDuJoErU16(saDuJoErB, 0, saDuJoErV);
        return saDuJoErB;
    }

    @Override
    public void close() {
        c.close();
    }

    /** Area de captura de un puerto: tamaño y posicion de su recuadro dentro del video de entrada. */
    public record SaDuJoErAreaPuerto(int puerto, int ancho, int alto, int x, int y) {
    }
}
