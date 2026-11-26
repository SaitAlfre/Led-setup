package com.ejemplo.pantallasled.model;

public record SaDuJoErAlerta(SaDuJoErNivelAlerta nivel, String mensaje) {

    public static SaDuJoErAlerta saDuJoErOk(String saDuJoErMensaje) {
        return new SaDuJoErAlerta(SaDuJoErNivelAlerta.OK, saDuJoErMensaje);
    }

    public static SaDuJoErAlerta saDuJoErAviso(String saDuJoErMensaje) {
        return new SaDuJoErAlerta(SaDuJoErNivelAlerta.AVISO, saDuJoErMensaje);
    }

    public static SaDuJoErAlerta saDuJoErError(String saDuJoErMensaje) {
        return new SaDuJoErAlerta(SaDuJoErNivelAlerta.ERROR, saDuJoErMensaje);
    }
}
