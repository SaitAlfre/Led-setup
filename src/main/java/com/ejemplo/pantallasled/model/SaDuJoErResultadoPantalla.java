package com.ejemplo.pantallasled.model;

import java.util.List;

/** Todo lo que la app calcula para un proyecto. No se guarda: se recalcula al instante. */
public record SaDuJoErResultadoPantalla(
        int columnas,
        int filas,
        int gabinetePxX,
        int gabinetePxY,
        int gabineteMmX,
        int gabineteMmY,
        int resolucionX,
        int resolucionY,
        long totalPixeles,
        double anchoRealM,
        double altoRealM,
        double areaM2,
        int gabinetes,
        int modulos,
        int puertosUsados,
        int puertosDisponibles,
        int maxGabinetesPorPuerto,
        double cargaMaxPuerto,
        double consumoMaxW,
        double consumoPromW,
        double corrienteMaxA,
        int fuentesPorGabinete,
        int fuentesTotales,
        int circuitos16A,
        double pesoKg,
        double distanciaMinM,
        double distanciaOptimaM,
        List<SaDuJoErGabinete> recorrido,
        List<SaDuJoErAlerta> alertas,
        List<SaDuJoErPasoNovaLct> pasos) {

    public SaDuJoErResultadoPantalla saDuJoErConPasos(List<SaDuJoErPasoNovaLct> saDuJoErNuevosPasos) {
        return new SaDuJoErResultadoPantalla(columnas, filas, gabinetePxX, gabinetePxY, gabineteMmX, gabineteMmY,
                resolucionX, resolucionY, totalPixeles, anchoRealM, altoRealM, areaM2, gabinetes, modulos,
                puertosUsados, puertosDisponibles, maxGabinetesPorPuerto, cargaMaxPuerto, consumoMaxW,
                consumoPromW, corrienteMaxA, fuentesPorGabinete, fuentesTotales, circuitos16A, pesoKg,
                distanciaMinM, distanciaOptimaM, recorrido, alertas, List.copyOf(saDuJoErNuevosPasos));
    }

    public boolean saDuJoErTieneErrores() {
        return alertas.stream().anyMatch(saDuJoErA -> saDuJoErA.nivel() == SaDuJoErNivelAlerta.ERROR);
    }

    /** Gabinetes que lleva cada puerto (indice 0 = puerto 1). */
    public int[] saDuJoErGabinetesPorPuerto() {
        int[] saDuJoErCuenta = new int[puertosUsados];
        recorrido.forEach(saDuJoErG -> saDuJoErCuenta[saDuJoErG.puerto() - 1]++);
        return saDuJoErCuenta;
    }
}
