package com.ejemplo.pantallasled.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

/** Ajuste de la app guardado como clave = valor (por ejemplo, la ruta de NovaLCT). */
@Entity
@Table(name = "ajuste")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SaDuJoErAjuste {
    @Id
    @Column(length = 60)
    private String clave;

    @Column(length = 500)
    private String valor;
}
