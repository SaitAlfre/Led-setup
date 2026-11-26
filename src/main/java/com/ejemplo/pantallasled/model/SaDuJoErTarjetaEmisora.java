package com.ejemplo.pantallasled.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

/** Tarjeta emisora o controlador (MCTRL300, VX600...). */
@Entity
@Table(name = "tarjeta_emisora")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SaDuJoErTarjetaEmisora {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Escribe el nombre de la tarjeta")
    @Size(max = 40)
    @Column(nullable = false, unique = true, length = 40)
    private String nombre;

    @Min(value = 1, message = "Debe tener al menos 1 puerto")
    @Max(value = 40)
    private int puertos;

    /** Pixeles totales que puede manejar. */
    @Positive
    private long capacidadPixeles;

    @Positive
    private int anchoMax;

    @Positive
    private int altoMax;

    @Size(max = 60)
    private String entradas;

    @Override
    public String toString() {
        return nombre + " (" + puertos + " puertos)";
    }
}
