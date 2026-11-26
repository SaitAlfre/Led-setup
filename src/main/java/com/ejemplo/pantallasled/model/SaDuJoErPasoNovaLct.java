package com.ejemplo.pantallasled.model;

import java.util.List;

/**
 * Un paso de la guia de NovaLCT.
 *
 * @param valores pares "campo = valor" que el tecnico debe escribir en NovaLCT
 */
public record SaDuJoErPasoNovaLct(String titulo, String detalle, List<String> valores) {
}
