package com.ejemplo.pantallasled.tarjeta;

import java.nio.file.Path;

/**
 * Como termino un "Setear" o un "Restaurar respaldo".
 *
 * @param correcto         true si se escribio y la relectura coincide
 * @param mensaje          resumen para el usuario
 * @param respaldo         archivo con el estado anterior (null si no se llego a crear)
 * @param guardadoEmisora  null = no se pidio guardar; true = la emisora confirmo; false = sin confirmacion (incierto)
 * @param revertido        true si hubo un error y se volvio al estado anterior
 */
public record SaDuJoErResultadoSeteo(boolean correcto, String mensaje, Path respaldo, Boolean guardadoEmisora,
                             boolean revertido) {
}
