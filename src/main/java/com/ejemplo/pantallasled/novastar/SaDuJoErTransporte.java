package com.ejemplo.pantallasled.novastar;

/** Canal de bytes con la tarjeta (puerto serie real o simulado en las pruebas). */
public interface SaDuJoErTransporte extends AutoCloseable {

    void saDuJoErEscribir(byte[] saDuJoErDatos);

    /** Lee lo que haya llegado, esperando como mucho {@code esperaMs}. Devuelve 0 si no llego nada. */
    int saDuJoErLeer(byte[] saDuJoErDestino, int saDuJoErEsperaMs);

    String saDuJoErNombre();

    @Override
    void close();
}
