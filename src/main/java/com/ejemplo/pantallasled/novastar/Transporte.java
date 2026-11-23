package com.ejemplo.pantallasled.novastar;

/** Canal de bytes con la tarjeta (puerto serie real o simulado en las pruebas). */
public interface Transporte extends AutoCloseable {

    void escribir(byte[] datos);

    /** Lee lo que haya llegado, esperando como mucho {@code esperaMs}. Devuelve 0 si no llego nada. */
    int leer(byte[] destino, int esperaMs);

    String nombre();

    @Override
    void close();
}
