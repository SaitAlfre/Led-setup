package com.ejemplo.pantallasled.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Valores de referencia editables en application.properties.
 *
 * @param capacidadPuerto pixeles por puerto gigabit (Novastar: unos 650 000 a 60 Hz y 8 bits)
 * @param potenciaFuenteW potencia de la fuente de cada gabinete (5 V 40 A = 200 W)
 */
@ConfigurationProperties(prefix = "app.led")
public record SaDuJoErParametrosTecnicos(long capacidadPuerto, int potenciaFuenteW) {

    public SaDuJoErParametrosTecnicos {
        if (capacidadPuerto <= 0) {
            capacidadPuerto = 650_000;
        }
        if (potenciaFuenteW <= 0) {
            potenciaFuenteW = 200;
        }
    }
}
