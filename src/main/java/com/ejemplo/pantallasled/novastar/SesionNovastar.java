package com.ejemplo.pantallasled.novastar;

import java.nio.charset.StandardCharsets;

/**
 * Operaciones de alto nivel sobre una conexion: cada metodo es una lectura o escritura de las que se
 * probaron en el hardware real (ver {@link Direcciones}).
 */
public class SesionNovastar implements AutoCloseable {

    private final ConexionNovastar c;

    public SesionNovastar(ConexionNovastar conexion) {
        this.c = conexion;
    }

    public ConexionNovastar conexion() {
        return c;
    }

    // ------------------------------------------------------------ emisora

    /** Difusion de orden de emisoras (lo hacen NovaLCT y la libreria antes de enumerar). No cambia la configuracion de pantalla. */
    public void ordenarEmisoras() {
        c.enviar(Peticion.escribirEmisora("Ordenar emisoras", 255, Direcciones.ORDEN_EMISORAS, new byte[]{0}).comoDifusion());
    }

    /** Codigo de modelo de la emisora o -1 si no hay emisora en ese indice. */
    public int modeloEmisora(int emisora) {
        byte[] d = c.intentar(Peticion.leerEmisora("Leer modelo de emisora", emisora, Direcciones.MODELO_EMISORA, 2));
        return d == null || d.length < 2 ? -1 : u16(d, 0);
    }

    public int paqueteMaximo(int emisora) {
        byte[] bandera = c.intentar(Peticion.leerEmisora("Leer bandera de paquete", emisora, Direcciones.BANDERA_PAQUETE_MAX, 1));
        if (bandera != null && bandera.length == 1 && (bandera[0] & 0xFF) == 168) {
            byte[] d = c.intentar(Peticion.leerEmisora("Leer paquete máximo", emisora, Direcciones.PAQUETE_MAX, 2));
            if (d != null && d.length == 2 && u16(d, 0) > 0) {
                return u16(d, 0);
            }
        }
        return 256;
    }

    /** Nombre comercial (por ejemplo MCTRL300) o null si la emisora no lo informa. */
    public String nombreEmisora(int emisora) {
        byte[] d = c.intentar(Peticion.leerEmisora("Leer nombre de emisora", emisora, Direcciones.NOMBRE_EMISORA, 88));
        if (d == null || d.length < 19 || (d[0] & 0xFF) != 168) {
            return null;
        }
        int largo = Math.min(d[17] & 0xFF, d.length - 18);
        return new String(d, 18, largo, StandardCharsets.US_ASCII).trim();
    }

    public Boolean haySenal(int emisora) {
        byte[] d = c.intentar(Peticion.leerEmisora("Leer señal DVI/HDMI", emisora, Direcciones.HAY_DVI, 1));
        return d == null || d.length < 1 ? null : d[0] != 0;
    }

    public AreaPuerto leerAreaPuerto(int emisora, int puerto) {
        return new AreaPuerto(puerto,
                leer16(Peticion.leerEmisora("Leer ancho de puerto", emisora, Direcciones.anchoPuerto(puerto), 2)),
                leer16(Peticion.leerEmisora("Leer alto de puerto", emisora, Direcciones.altoPuerto(puerto), 2)),
                leer16(Peticion.leerEmisora("Leer X de puerto", emisora, Direcciones.xPuerto(puerto), 2)),
                leer16(Peticion.leerEmisora("Leer Y de puerto", emisora, Direcciones.yPuerto(puerto), 2)));
    }

    public void escribirAreaPuerto(int emisora, AreaPuerto a) {
        int p = a.puerto();
        c.enviar(Peticion.escribirEmisora("Escribir ancho de puerto " + (p + 1), emisora, Direcciones.anchoPuerto(p), le16(a.ancho())));
        c.enviar(Peticion.escribirEmisora("Escribir alto de puerto " + (p + 1), emisora, Direcciones.altoPuerto(p), le16(a.alto())));
        c.enviar(Peticion.escribirEmisora("Escribir X de puerto " + (p + 1), emisora, Direcciones.xPuerto(p), le16(a.x())));
        c.enviar(Peticion.escribirEmisora("Escribir Y de puerto " + (p + 1), emisora, Direcciones.yPuerto(p), le16(a.y())));
    }

    /** Posiciones X/Y de las primeras {@code cantidad} receptoras del puerto (relativas al origen del puerto). */
    public int[][] leerPosiciones(int emisora, int puerto, int cantidad) {
        int[][] xy = new int[cantidad][2];
        if (cantidad == 0) {
            return xy;
        }
        byte[] d = c.enviar(Peticion.leerEmisora("Leer posiciones del puerto " + (puerto + 1), emisora,
                Direcciones.posicionReceptora(puerto, 0), 4 * cantidad));
        for (int i = 0; i < cantidad; i++) {
            xy[i][0] = u16(d, 4 * i);
            xy[i][1] = u16(d, 4 * i + 2);
        }
        return xy;
    }

    public void escribirPosiciones(int emisora, int puerto, int[][] xy) {
        if (xy.length == 0) {
            return;
        }
        byte[] d = new byte[4 * xy.length];
        for (int i = 0; i < xy.length; i++) {
            PaqueteNovastar.u16(d, 4 * i, xy[i][0]);       // X primero (comprobado)
            PaqueteNovastar.u16(d, 4 * i + 2, xy[i][1]);   // Y despues
        }
        c.enviar(Peticion.escribirEmisora("Escribir posiciones del puerto " + (puerto + 1), emisora,
                Direcciones.posicionReceptora(puerto, 0), d));
    }

    /**
     * Guarda la emisora en su memoria. En la prueba real NO devolvio acuse aunque el guardado sí quedó:
     * por eso un timeout se informa como resultado incierto y NO se repite.
     *
     * @return true si hubo acuse; false si no contesto (incierto)
     */
    public boolean guardarEmisora(int emisora, int esperaMs) {
        try {
            c.enviar(Peticion.escribirEmisora("Guardar emisora", emisora, Direcciones.GUARDAR_EMISORA, new byte[]{1})
                    .conTimeout(esperaMs));
            return true;
        } catch (NovastarException.SinRespuesta e) {
            return false;
        }
    }

    // ------------------------------------------------------------ receptoras

    /** Codigo de modelo de la receptora o 0 si no respondio. */
    public int modeloReceptora(int emisora, int puerto, int indice) {
        byte[] d = c.intentar(Peticion.leerReceptora("Leer modelo de receptora", emisora, puerto, indice,
                Direcciones.MODELO_RECEPTORA, 2));
        return d == null || d.length < 2 ? 0 : u16(d, 0);
    }

    public int[] leerCarga(int emisora, int puerto, int indice) {
        return new int[]{
                leer16(Peticion.leerReceptora("Leer ancho de receptora", emisora, puerto, indice, Direcciones.ANCHO_RECEPTORA, 2)),
                leer16(Peticion.leerReceptora("Leer alto de receptora", emisora, puerto, indice, Direcciones.ALTO_RECEPTORA, 2))};
    }

    public void escribirCarga(int emisora, int puerto, int indice, int ancho, int alto) {
        c.enviar(Peticion.escribirReceptora("Escribir ancho de receptora", emisora, puerto, indice, Direcciones.ANCHO_RECEPTORA, le16(ancho)));
        c.enviar(Peticion.escribirReceptora("Escribir alto de receptora", emisora, puerto, indice, Direcciones.ALTO_RECEPTORA, le16(alto)));
    }

    /** Los 5 bytes de brillo (global y canales). */
    public byte[] leerBrillo(int emisora, int puerto, int indice) {
        return c.enviar(Peticion.leerReceptora("Leer brillo", emisora, puerto, indice, Direcciones.BRILLO, 5));
    }

    /** Guarda la receptora (valor 0x11, plazo 5000 ms como en la prueba). */
    public void guardarReceptora(int emisora, int puerto, int indice) {
        c.enviar(Peticion.escribirReceptora("Guardar receptora", emisora, puerto, indice, Direcciones.GUARDAR_RECEPTORA,
                new byte[]{0x11}).conTimeout(5000));
    }

    // ------------------------------------------------------------ utilidades

    private int leer16(Peticion p) {
        byte[] d = c.enviar(p);
        if (d.length < 2) {
            throw new NovastarException("Respuesta incompleta a " + p.describir());
        }
        return u16(d, 0);
    }

    static int u16(byte[] d, int o) {
        return PaqueteNovastar.r16(d, o);
    }

    static byte[] le16(int v) {
        if (v < 0 || v > 0xFFFF) {
            throw new NovastarException("Valor fuera de rango: " + v);
        }
        byte[] b = new byte[2];
        PaqueteNovastar.u16(b, 0, v);
        return b;
    }

    @Override
    public void close() {
        c.close();
    }

    /** Area de captura de un puerto: tamaño y posicion de su recuadro dentro del video de entrada. */
    public record AreaPuerto(int puerto, int ancho, int alto, int x, int y) {
    }
}
