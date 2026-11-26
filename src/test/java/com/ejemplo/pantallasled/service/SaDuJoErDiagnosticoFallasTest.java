package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.*;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SaDuJoErDiagnosticoFallasTest {

    private final SaDuJoErDiagnosticoFallas diag = new SaDuJoErDiagnosticoFallas();
    // 2 columnas x 3 filas, 1 puerto: orden (0,2) (0,1) (0,0) (1,0) (1,1) (1,2)
    private final List<SaDuJoErGabinete> recorrido = SaDuJoErRecorridoCableado.saDuJoErCalcular(2, 3, 128, 128,
            SaDuJoErSentidoCableado.VERTICAL, SaDuJoErEsquina.ABAJO_IZQUIERDA, 100);

    private List<SaDuJoErAlerta> saDuJoErCon(Map<String, SaDuJoErEstadoGabinete> saDuJoErMarcas) {
        return diag.saDuJoErDiagnosticar(recorrido, SaDuJoErDiagnosticoFallas.saDuJoErDesdeMapa(saDuJoErMarcas));
    }

    @Test
    void saDuJoErSinMarcasTodoBien() {
        assertThat(saDuJoErCon(Map.of())).singleElement().extracting(SaDuJoErAlerta::nivel).isEqualTo(SaDuJoErNivelAlerta.OK);
    }

    @Test
    void saDuJoErDesdeUnGabineteEnAdelanteEsFallaDeRed() {
        Map<String, SaDuJoErEstadoGabinete> saDuJoErM = new HashMap<>();
        saDuJoErM.put("1,0", SaDuJoErEstadoGabinete.APAGADO);   // gabinete 4
        saDuJoErM.put("1,1", SaDuJoErEstadoGabinete.APAGADO);
        saDuJoErM.put("1,2", SaDuJoErEstadoGabinete.APAGADO);
        List<SaDuJoErAlerta> saDuJoErR = saDuJoErCon(saDuJoErM);
        assertThat(saDuJoErR).hasSize(1);
        assertThat(saDuJoErR.get(0).mensaje()).contains("RED", "P1-3", "P1-4");
    }

    @Test
    void saDuJoErApagadoSueltoEsEnergia() {
        List<SaDuJoErAlerta> saDuJoErR = saDuJoErCon(Map.of("0,1", SaDuJoErEstadoGabinete.APAGADO));   // gabinete 2, los demas encienden
        assertThat(saDuJoErR).singleElement().satisfies(saDuJoErA -> assertThat(saDuJoErA.mensaje()).contains("ENERGÍA", "P1-2"));
    }

    @Test
    void saDuJoErPuertoSinSenalYPantallaApagada() {
        Map<String, SaDuJoErEstadoGabinete> saDuJoErTodo = new HashMap<>();
        recorrido.forEach(saDuJoErG -> saDuJoErTodo.put(SaDuJoErDiagnosticoFallas.saDuJoErClave(saDuJoErG), SaDuJoErEstadoGabinete.APAGADO));
        assertThat(saDuJoErCon(saDuJoErTodo)).singleElement().satisfies(saDuJoErA -> assertThat(saDuJoErA.mensaje()).contains("ningún"));
    }

    @Test
    void saDuJoErColoresRarosEnTodaLaPantallaEsConfiguracion() {
        Map<String, SaDuJoErEstadoGabinete> saDuJoErTodo = new HashMap<>();
        recorrido.forEach(saDuJoErG -> saDuJoErTodo.put(SaDuJoErDiagnosticoFallas.saDuJoErClave(saDuJoErG), SaDuJoErEstadoGabinete.COLORES_RAROS));
        assertThat(saDuJoErCon(saDuJoErTodo)).anyMatch(saDuJoErA -> saDuJoErA.mensaje().contains("rcfgx"));
    }
}
