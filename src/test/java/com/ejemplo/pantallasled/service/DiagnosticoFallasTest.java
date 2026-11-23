package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.*;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DiagnosticoFallasTest {

    private final DiagnosticoFallas diag = new DiagnosticoFallas();
    // 2 columnas x 3 filas, 1 puerto: orden (0,2) (0,1) (0,0) (1,0) (1,1) (1,2)
    private final List<Gabinete> recorrido = RecorridoCableado.calcular(2, 3, 128, 128,
            SentidoCableado.VERTICAL, Esquina.ABAJO_IZQUIERDA, 100);

    private List<Alerta> con(Map<String, EstadoGabinete> marcas) {
        return diag.diagnosticar(recorrido, DiagnosticoFallas.desdeMapa(marcas));
    }

    @Test
    void sinMarcasTodoBien() {
        assertThat(con(Map.of())).singleElement().extracting(Alerta::nivel).isEqualTo(NivelAlerta.OK);
    }

    @Test
    void desdeUnGabineteEnAdelanteEsFallaDeRed() {
        Map<String, EstadoGabinete> m = new HashMap<>();
        m.put("1,0", EstadoGabinete.APAGADO);   // gabinete 4
        m.put("1,1", EstadoGabinete.APAGADO);
        m.put("1,2", EstadoGabinete.APAGADO);
        List<Alerta> r = con(m);
        assertThat(r).hasSize(1);
        assertThat(r.get(0).mensaje()).contains("RED", "P1-3", "P1-4");
    }

    @Test
    void apagadoSueltoEsEnergia() {
        List<Alerta> r = con(Map.of("0,1", EstadoGabinete.APAGADO));   // gabinete 2, los demas encienden
        assertThat(r).singleElement().satisfies(a -> assertThat(a.mensaje()).contains("ENERGÍA", "P1-2"));
    }

    @Test
    void puertoSinSenalYPantallaApagada() {
        Map<String, EstadoGabinete> todo = new HashMap<>();
        recorrido.forEach(g -> todo.put(DiagnosticoFallas.clave(g), EstadoGabinete.APAGADO));
        assertThat(con(todo)).singleElement().satisfies(a -> assertThat(a.mensaje()).contains("ningún"));
    }

    @Test
    void coloresRarosEnTodaLaPantallaEsConfiguracion() {
        Map<String, EstadoGabinete> todo = new HashMap<>();
        recorrido.forEach(g -> todo.put(DiagnosticoFallas.clave(g), EstadoGabinete.COLORES_RAROS));
        assertThat(con(todo)).anyMatch(a -> a.mensaje().contains("rcfgx"));
    }
}
