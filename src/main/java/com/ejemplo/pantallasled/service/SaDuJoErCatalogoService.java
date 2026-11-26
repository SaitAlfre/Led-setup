package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.exception.SaDuJoErNegocioException;
import com.ejemplo.pantallasled.model.SaDuJoErModulo;
import com.ejemplo.pantallasled.model.SaDuJoErTarjetaEmisora;
import com.ejemplo.pantallasled.model.SaDuJoErTarjetaReceptora;
import com.ejemplo.pantallasled.repository.SaDuJoErModuloRepository;
import com.ejemplo.pantallasled.repository.SaDuJoErProyectoRepository;
import com.ejemplo.pantallasled.repository.SaDuJoErTarjetaEmisoraRepository;
import com.ejemplo.pantallasled.repository.SaDuJoErTarjetaReceptoraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/** CRUD del catalogo: modulos, tarjetas emisoras y tarjetas receptoras. */
@Service
@RequiredArgsConstructor
public class SaDuJoErCatalogoService {

    private final SaDuJoErModuloRepository modulos;
    private final SaDuJoErTarjetaEmisoraRepository emisoras;
    private final SaDuJoErTarjetaReceptoraRepository receptoras;
    private final SaDuJoErProyectoRepository proyectos;
    private final SaDuJoErValidacion validacion;

    // ------------------------------------------------------------ modulos

    public List<SaDuJoErModulo> saDuJoErListarModulos() {
        return modulos.findAllByOrderByNombreAsc();
    }

    @Transactional
    public SaDuJoErModulo saDuJoErGuardar(SaDuJoErModulo saDuJoErM) {
        validacion.saDuJoErValidar(saDuJoErM);
        if (saDuJoErM.getConsumoPromW() > saDuJoErM.getConsumoMaxW()) {
            throw new SaDuJoErNegocioException("El consumo promedio no puede ser mayor que el máximo");
        }
        modulos.findByNombreIgnoreCase(saDuJoErM.getNombre().trim())
                .filter(saDuJoErOtro -> !Objects.equals(saDuJoErOtro.getId(), saDuJoErM.getId()))
                .ifPresent(saDuJoErOtro -> {
                    throw new SaDuJoErNegocioException("Ya existe un módulo llamado " + saDuJoErOtro.getNombre());
                });
        saDuJoErM.setNombre(saDuJoErM.getNombre().trim());
        return modulos.save(saDuJoErM);
    }

    @Transactional
    public void saDuJoErEliminar(SaDuJoErModulo saDuJoErM) {
        if (proyectos.existsByModulo(saDuJoErM)) {
            throw new SaDuJoErNegocioException("No se puede borrar " + saDuJoErM.getNombre() + ": lo usa al menos un proyecto");
        }
        modulos.delete(saDuJoErM);
    }

    // ------------------------------------------------------------ emisoras

    public List<SaDuJoErTarjetaEmisora> saDuJoErListarEmisoras() {
        return emisoras.findAllByOrderByNombreAsc();
    }

    @Transactional
    public SaDuJoErTarjetaEmisora saDuJoErGuardar(SaDuJoErTarjetaEmisora saDuJoErT) {
        validacion.saDuJoErValidar(saDuJoErT);
        emisoras.findByNombreIgnoreCase(saDuJoErT.getNombre().trim())
                .filter(saDuJoErOtro -> !Objects.equals(saDuJoErOtro.getId(), saDuJoErT.getId()))
                .ifPresent(saDuJoErOtro -> {
                    throw new SaDuJoErNegocioException("Ya existe una emisora llamada " + saDuJoErOtro.getNombre());
                });
        saDuJoErT.setNombre(saDuJoErT.getNombre().trim());
        return emisoras.save(saDuJoErT);
    }

    @Transactional
    public void saDuJoErEliminar(SaDuJoErTarjetaEmisora saDuJoErT) {
        if (proyectos.existsByEmisora(saDuJoErT)) {
            throw new SaDuJoErNegocioException("No se puede borrar " + saDuJoErT.getNombre() + ": la usa al menos un proyecto");
        }
        emisoras.delete(saDuJoErT);
    }

    // ------------------------------------------------------------ receptoras

    public List<SaDuJoErTarjetaReceptora> saDuJoErListarReceptoras() {
        return receptoras.findAllByOrderByNombreAsc();
    }

    @Transactional
    public SaDuJoErTarjetaReceptora saDuJoErGuardar(SaDuJoErTarjetaReceptora saDuJoErT) {
        validacion.saDuJoErValidar(saDuJoErT);
        receptoras.findByNombreIgnoreCase(saDuJoErT.getNombre().trim())
                .filter(saDuJoErOtro -> !Objects.equals(saDuJoErOtro.getId(), saDuJoErT.getId()))
                .ifPresent(saDuJoErOtro -> {
                    throw new SaDuJoErNegocioException("Ya existe una receptora llamada " + saDuJoErOtro.getNombre());
                });
        saDuJoErT.setNombre(saDuJoErT.getNombre().trim());
        return receptoras.save(saDuJoErT);
    }

    @Transactional
    public void saDuJoErEliminar(SaDuJoErTarjetaReceptora saDuJoErT) {
        if (proyectos.existsByReceptora(saDuJoErT)) {
            throw new SaDuJoErNegocioException("No se puede borrar " + saDuJoErT.getNombre() + ": la usa al menos un proyecto");
        }
        receptoras.delete(saDuJoErT);
    }
}
