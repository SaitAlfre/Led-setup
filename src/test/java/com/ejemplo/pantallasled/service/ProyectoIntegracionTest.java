package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.exception.NegocioException;
import com.ejemplo.pantallasled.model.Proyecto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class ProyectoIntegracionTest {

    @Autowired
    ProyectoService proyectos;
    @Autowired
    CatalogoService catalogo;
    @Autowired
    CalculadoraPantalla calculadora;

    @Test
    void elCatalogoInicialYLosEjemplosSeCargan() {
        assertThat(catalogo.listarModulos()).hasSizeGreaterThanOrEqualTo(5);
        assertThat(catalogo.listarEmisoras()).extracting("nombre").contains("MCTRL300", "VX600");
        assertThat(proyectos.listar("plaza")).isNotEmpty();
    }

    @Test
    void guardaDuplicaYBorraUnProyecto() {
        Proyecto p = proyectos.nuevo();
        p.setNombre("Iglesia central");
        Proyecto guardado = proyectos.guardar(p);
        assertThat(guardado.getId()).isNotNull();

        Proyecto copia = proyectos.duplicar(guardado);
        assertThat(copia.getId()).isNotEqualTo(guardado.getId());
        assertThat(copia.getNombre()).isEqualTo("Iglesia central (copia)");
        assertThat(calculadora.calcular(copia).resolucionX()).isEqualTo(calculadora.calcular(guardado).resolucionX());

        proyectos.eliminar(copia);
        proyectos.eliminar(guardado);
        assertThat(proyectos.listar("Iglesia")).isEmpty();
    }

    @Test
    void validaElNombreYNoBorraModulosEnUso() {
        Proyecto p = proyectos.nuevo();
        p.setNombre("  ");
        assertThatThrownBy(() -> proyectos.guardar(p)).isInstanceOf(NegocioException.class);

        var usado = proyectos.listar("").get(0).getModulo();
        assertThatThrownBy(() -> catalogo.eliminar(usado))
                .isInstanceOf(NegocioException.class).hasMessageContaining("proyecto");
    }
}
