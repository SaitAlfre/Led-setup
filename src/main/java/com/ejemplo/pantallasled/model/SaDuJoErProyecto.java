package com.ejemplo.pantallasled.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Una pantalla que se esta disenando o instalando. */
@Entity
@Table(name = "proyecto")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
@EqualsAndHashCode(of = "id")
public class SaDuJoErProyecto {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Ponle un nombre al proyecto")
    @Size(max = 80, message = "El nombre no puede superar 80 caracteres")
    @Column(nullable = false, length = 80)
    private String nombre;

    @Size(max = 80)
    private String cliente;

    @NotNull(message = "Elige un módulo")
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private SaDuJoErModulo modulo;

    @NotNull(message = "Elige una tarjeta emisora")
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private SaDuJoErTarjetaEmisora emisora;

    @NotNull(message = "Elige una tarjeta receptora")
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    private SaDuJoErTarjetaReceptora receptora;

    /** Medida que pide el cliente, en metros. */
    @Positive(message = "El ancho debe ser mayor que 0")
    private double anchoDeseadoM;

    @Positive(message = "El alto debe ser mayor que 0")
    private double altoDeseadoM;

    /** Cuantos modulos lleva cada gabinete a lo ancho y a lo alto. */
    @Min(value = 1, message = "Minimo 1 módulo a lo ancho por gabinete")
    @Max(value = 20)
    private int modulosAncho;

    @Min(value = 1, message = "Minimo 1 módulo a lo alto por gabinete")
    @Max(value = 20)
    private int modulosAlto;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private SaDuJoErSentidoCableado sentido;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private SaDuJoErEsquina esquina;

    /** Tension de la red electrica (220 V en Peru y casi toda Latinoamerica). */
    @Positive
    private int voltaje;

    @Size(max = 500)
    private String notas;

    private LocalDateTime actualizado;

    /**
     * Si tiene piezas, la pantalla se arma con ellas (lingotes, formas) y se ignora ancho/alto deseado.
     * El orden de la lista es el orden del cable.
     */
    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "pieza", joinColumns = @JoinColumn(name = "proyecto_id"))
    @OrderColumn(name = "orden")
    private List<SaDuJoErPieza> piezas = new ArrayList<>();

    public boolean saDuJoErPorPiezas() {
        return piezas != null && !piezas.isEmpty();
    }
}
