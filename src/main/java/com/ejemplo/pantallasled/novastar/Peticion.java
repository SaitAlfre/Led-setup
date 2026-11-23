package com.ejemplo.pantallasled.novastar;

/**
 * Una lectura o escritura a la emisora o a una receptora.
 *
 * @param datos   null = leer {@code longitud} bytes; si no, se escriben estos bytes
 * @param difusion no se espera respuesta (la tarjeta no contesta a los mensajes de difusion)
 * @param timeoutMs 0 = el de la conexion
 */
public record Peticion(String nombre, int destino, TipoDispositivo tipo, int puerto, int receptora,
                       long direccion, int longitud, byte[] datos, boolean difusion, int timeoutMs) {

    public enum TipoDispositivo {
        EMISORA(0), RECEPTORA(1), FUNCIONES(2);
        final int codigo;

        TipoDispositivo(int codigo) {
            this.codigo = codigo;
        }
    }

    public static Peticion leerEmisora(String nombre, int emisora, long direccion, int longitud) {
        return new Peticion(nombre, emisora, TipoDispositivo.EMISORA, 0, 0, direccion, longitud, null, false, 0);
    }

    public static Peticion escribirEmisora(String nombre, int emisora, long direccion, byte[] datos) {
        return new Peticion(nombre, emisora, TipoDispositivo.EMISORA, 0, 0, direccion, datos.length, datos, false, 0);
    }

    public static Peticion leerReceptora(String nombre, int emisora, int puerto, int receptora, long direccion, int longitud) {
        return new Peticion(nombre, emisora, TipoDispositivo.RECEPTORA, puerto, receptora, direccion, longitud, null, false, 0);
    }

    public static Peticion escribirReceptora(String nombre, int emisora, int puerto, int receptora, long direccion, byte[] datos) {
        return new Peticion(nombre, emisora, TipoDispositivo.RECEPTORA, puerto, receptora, direccion, datos.length, datos, false, 0);
    }

    public boolean esEscritura() {
        return datos != null;
    }

    public Peticion conTimeout(int ms) {
        return new Peticion(nombre, destino, tipo, puerto, receptora, direccion, longitud, datos, difusion, ms);
    }

    public Peticion comoDifusion() {
        return new Peticion(nombre, destino, tipo, puerto, receptora, direccion, longitud, datos, true, timeoutMs);
    }

    public String describir() {
        String quien = tipo == TipoDispositivo.RECEPTORA
                ? "receptora " + (destino + 1) + "/" + (puerto + 1) + "/" + (receptora + 1)
                : "emisora " + (destino + 1);
        return nombre + " (" + quien + ", 0x" + String.format("%08X", direccion) + ")";
    }
}
