package com.ejemplo.pantallasled.model;

public record Alerta(NivelAlerta nivel, String mensaje) {

    public static Alerta ok(String mensaje) {
        return new Alerta(NivelAlerta.OK, mensaje);
    }

    public static Alerta aviso(String mensaje) {
        return new Alerta(NivelAlerta.AVISO, mensaje);
    }

    public static Alerta error(String mensaje) {
        return new Alerta(NivelAlerta.ERROR, mensaje);
    }
}
