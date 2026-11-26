package com.ejemplo.pantallasled.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

/** Tarjeta receptora: va una en cada gabinete y limita cuantos pixeles puede tener el gabinete. */
@Entity
@Table(name = "tarjeta_receptora")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SaDuJoErTarjetaReceptora {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Escribe el nombre de la receptora")
    @Size(max = 40)
    @Column(nullable = false, unique = true, length = 40)
    private String nombre;

    @Positive
    private int anchoMax;

    @Positive
    private int altoMax;

    @Override
    public String toString() {
        return nombre + " (" + anchoMax + "x" + altoMax + ")";
    }
}
