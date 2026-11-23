package com.ejemplo.pantallasled.novastar;

/** Error al hablar con la tarjeta Novastar. El mensaje esta en español para mostrarlo tal cual. */
public class NovastarException extends RuntimeException {

    public NovastarException(String mensaje) {
        super(mensaje);
    }

    public NovastarException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }

    /** La tarjeta no contesto a tiempo. En una escritura el resultado queda INCIERTO. */
    public static class SinRespuesta extends NovastarException {
        public SinRespuesta(Peticion p, int ms) {
            super("La tarjeta no respondió en " + ms + " ms a " + p.describir() + ".");
        }
    }

    /** La tarjeta contesto con un codigo de error. */
    public static class Rechazada extends NovastarException {
        public final int ack;

        public Rechazada(Peticion p, int ack) {
            super("La tarjeta rechazó " + p.describir() + " (código " + ack + ").");
            this.ack = ack;
        }
    }
}
