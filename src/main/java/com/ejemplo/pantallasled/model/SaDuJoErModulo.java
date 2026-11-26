package com.ejemplo.pantallasled.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

/** Modulo LED (P2.5, P3, P4...). Los valores vienen de la ficha tecnica del fabricante. */
@Entity
@Table(name = "módulo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SaDuJoErModulo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Escribe el nombre del módulo")
    @Size(max = 40)
    @Column(nullable = false, unique = true, length = 40)
    private String nombre;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SaDuJoErAmbiente ambiente;

    /** Distancia entre LEDs en milimetros. */
    @Positive(message = "El pitch debe ser mayor que 0")
    private double pitch;

    @Positive(message = "El ancho del módulo debe ser mayor que 0")
    private int anchoMm;

    @Positive(message = "El alto del módulo debe ser mayor que 0")
    private int altoMm;

    @Positive(message = "Los píxeles en X deben ser mayor que 0")
    private int pixelesX;

    @Positive(message = "Los píxeles en Y deben ser mayor que 0")
    private int pixelesY;

    /** Escaneo, por ejemplo 1/32. */
    @NotBlank(message = "Indica el escaneo (ej. 1/16)")
    @Size(max = 10)
    private String escaneo;

    @NotBlank(message = "Indica el chip driver")
    @Size(max = 20)
    private String chip;

    /** Consumo maximo por modulo (todo blanco al 100 %), en vatios. */
    @Positive(message = "El consumo máximo debe ser mayor que 0")
    private double consumoMaxW;

    /** Consumo promedio por modulo con video normal, en vatios. */
    @Positive(message = "El consumo promedio debe ser mayor que 0")
    private double consumoPromW;

    @PositiveOrZero
    private double pesoKg;

    @PositiveOrZero
    private int brilloNits;

    /** Archivo de configuracion de NovaLCT para este modulo (.rcfgx), copiado a la carpeta "configuraciones". */
    @Size(max = 500)
    private String archivoNovaLct;

    @Override
    public String toString() {
        return nombre;
    }
}
