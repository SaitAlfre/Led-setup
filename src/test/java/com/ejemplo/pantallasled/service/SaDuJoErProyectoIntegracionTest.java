package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.exception.SaDuJoErNegocioException;
import com.ejemplo.pantallasled.model.SaDuJoErProyecto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class SaDuJoErProyectoIntegracionTest {

    @Autowired
    SaDuJoErProyectoService proyectos;
    @Autowired
    SaDuJoErCatalogoService catalogo;
    @Autowired
    SaDuJoErCalculadoraPantalla calculadora;

    @Test
    void saDuJoErElCatalogoInicialYLosEjemplosSeCargan() {
        assertThat(catalogo.saDuJoErListarModulos()).hasSizeGreaterThanOrEqualTo(5);
        assertThat(catalogo.saDuJoErListarEmisoras()).extracting("nombre").contains("MCTRL300", "VX600");
        assertThat(proyectos.saDuJoErListar("plaza")).isNotEmpty();
    }

    @Test
    void saDuJoErGuardaDuplicaYBorraUnProyecto() {
        SaDuJoErProyecto saDuJoErP = proyectos.saDuJoErNuevo();
        saDuJoErP.setNombre("Iglesia central");
        SaDuJoErProyecto saDuJoErGuardado = proyectos.saDuJoErGuardar(saDuJoErP);
        assertThat(saDuJoErGuardado.getId()).isNotNull();

        SaDuJoErProyecto saDuJoErCopia = proyectos.saDuJoErDuplicar(saDuJoErGuardado);
        assertThat(saDuJoErCopia.getId()).isNotEqualTo(saDuJoErGuardado.getId());
        assertThat(saDuJoErCopia.getNombre()).isEqualTo("Iglesia central (copia)");
        assertThat(calculadora.saDuJoErCalcular(saDuJoErCopia).resolucionX()).isEqualTo(calculadora.saDuJoErCalcular(saDuJoErGuardado).resolucionX());

        proyectos.saDuJoErEliminar(saDuJoErCopia);
        proyectos.saDuJoErEliminar(saDuJoErGuardado);
        assertThat(proyectos.saDuJoErListar("Iglesia")).isEmpty();
    }

    @Test
    void saDuJoErValidaElNombreYNoBorraModulosEnUso() {
        SaDuJoErProyecto saDuJoErP = proyectos.saDuJoErNuevo();
        saDuJoErP.setNombre("  ");
        assertThatThrownBy(() -> proyectos.saDuJoErGuardar(saDuJoErP)).isInstanceOf(SaDuJoErNegocioException.class);

        var saDuJoErUsado = proyectos.saDuJoErListar("").get(0).getModulo();
        assertThatThrownBy(() -> catalogo.saDuJoErEliminar(saDuJoErUsado))
                .isInstanceOf(SaDuJoErNegocioException.class).hasMessageContaining("proyecto");
    }
}
