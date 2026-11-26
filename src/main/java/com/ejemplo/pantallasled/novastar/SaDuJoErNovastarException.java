package com.ejemplo.pantallasled.novastar;

/** Error al hablar con la tarjeta Novastar. El mensaje esta en español para mostrarlo tal cual. */
public class SaDuJoErNovastarException extends RuntimeException {

    public SaDuJoErNovastarException(String saDuJoErMensaje) {
        super(saDuJoErMensaje);
    }

    public SaDuJoErNovastarException(String saDuJoErMensaje, Throwable saDuJoErCausa) {
        super(saDuJoErMensaje, saDuJoErCausa);
    }

    /** La tarjeta no contesto a tiempo. En una escritura el resultado queda INCIERTO. */
    public static class SaDuJoErSinRespuesta extends SaDuJoErNovastarException {
        public SaDuJoErSinRespuesta(SaDuJoErPeticion saDuJoErP, int saDuJoErMs) {
            super("La tarjeta no respondió en " + saDuJoErMs + " ms a " + saDuJoErP.saDuJoErDescribir() + ".");
        }
    }

    /** La tarjeta contesto con un codigo de error. */
    public static class SaDuJoErRechazada extends SaDuJoErNovastarException {
        public final int ack;

        public SaDuJoErRechazada(SaDuJoErPeticion saDuJoErP, int saDuJoErAck) {
            super("La tarjeta rechazó " + saDuJoErP.saDuJoErDescribir() + " (código " + saDuJoErAck + ").");
            this.ack = saDuJoErAck;
        }
    }
}
