package com.ejemplo.pantallasled.novastar;

/**
 * Una lectura o escritura a la emisora o a una receptora.
 *
 * @param datos   null = leer {@code longitud} bytes; si no, se escriben estos bytes
 * @param difusion no se espera respuesta (la tarjeta no contesta a los mensajes de difusion)
 * @param timeoutMs 0 = el de la conexion
 */
public record SaDuJoErPeticion(String nombre, int destino, SaDuJoErTipoDispositivo tipo, int puerto, int receptora,
                       long direccion, int longitud, byte[] datos, boolean difusion, int timeoutMs) {

    public enum SaDuJoErTipoDispositivo {
        EMISORA(0), RECEPTORA(1), FUNCIONES(2);
        final int codigo;

        SaDuJoErTipoDispositivo(int saDuJoErCodigo) {
            this.codigo = saDuJoErCodigo;
        }
    }

    public static SaDuJoErPeticion saDuJoErLeerEmisora(String saDuJoErNombre, int saDuJoErEmisora, long saDuJoErDireccion, int saDuJoErLongitud) {
        return new SaDuJoErPeticion(saDuJoErNombre, saDuJoErEmisora, SaDuJoErTipoDispositivo.EMISORA, 0, 0, saDuJoErDireccion, saDuJoErLongitud, null, false, 0);
    }

    public static SaDuJoErPeticion saDuJoErEscribirEmisora(String saDuJoErNombre, int saDuJoErEmisora, long saDuJoErDireccion, byte[] saDuJoErDatos) {
        return new SaDuJoErPeticion(saDuJoErNombre, saDuJoErEmisora, SaDuJoErTipoDispositivo.EMISORA, 0, 0, saDuJoErDireccion, saDuJoErDatos.length, saDuJoErDatos, false, 0);
    }

    public static SaDuJoErPeticion saDuJoErLeerReceptora(String saDuJoErNombre, int saDuJoErEmisora, int saDuJoErPuerto, int saDuJoErReceptora, long saDuJoErDireccion, int saDuJoErLongitud) {
        return new SaDuJoErPeticion(saDuJoErNombre, saDuJoErEmisora, SaDuJoErTipoDispositivo.RECEPTORA, saDuJoErPuerto, saDuJoErReceptora, saDuJoErDireccion, saDuJoErLongitud, null, false, 0);
    }

    public static SaDuJoErPeticion saDuJoErEscribirReceptora(String saDuJoErNombre, int saDuJoErEmisora, int saDuJoErPuerto, int saDuJoErReceptora, long saDuJoErDireccion, byte[] saDuJoErDatos) {
        return new SaDuJoErPeticion(saDuJoErNombre, saDuJoErEmisora, SaDuJoErTipoDispositivo.RECEPTORA, saDuJoErPuerto, saDuJoErReceptora, saDuJoErDireccion, saDuJoErDatos.length, saDuJoErDatos, false, 0);
    }

    public boolean saDuJoErEsEscritura() {
        return datos != null;
    }

    public SaDuJoErPeticion saDuJoErConTimeout(int saDuJoErMs) {
        return new SaDuJoErPeticion(nombre, destino, tipo, puerto, receptora, direccion, longitud, datos, difusion, saDuJoErMs);
    }

    public SaDuJoErPeticion saDuJoErComoDifusion() {
        return new SaDuJoErPeticion(nombre, destino, tipo, puerto, receptora, direccion, longitud, datos, true, timeoutMs);
    }

    public String saDuJoErDescribir() {
        String saDuJoErQuien = tipo == SaDuJoErTipoDispositivo.RECEPTORA
                ? "receptora " + (destino + 1) + "/" + (puerto + 1) + "/" + (receptora + 1)
                : "emisora " + (destino + 1);
        return nombre + " (" + saDuJoErQuien + ", 0x" + String.format("%08X", direccion) + ")";
    }
}
