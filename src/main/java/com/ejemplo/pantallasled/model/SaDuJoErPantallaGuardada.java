package com.ejemplo.pantallasled.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Una pantalla que ya se detecto con la camara (o se seteo) y se guardo para volver a setearla rapido.
 * La "huella" es lo que se puede leer por el cable sin camara: modelo de emisora y, por puerto, cuantas
 * receptoras hay y de que tamano. El mapa guarda donde va cada receptora.
 */
@Entity
@Table(name = "pantalla_guardada")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaDuJoErPantallaGuardada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nombre;

    /** Por ejemplo "m1|p1=16x128x128|p2=8x128x128". */
    @Column(nullable = false, length = 1000)
    private String huella;

    /** Una entrada por receptora: "puerto:indice=x,y;" con X/Y absolutos en el video. */
    @Lob
    @Column(nullable = false)
    private String mapa;

    private int gabinetesAncho;

    private int gabinetesAlto;

    private LocalDateTime creada;

    private LocalDateTime usada;
}
