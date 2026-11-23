package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.exception.NegocioException;
import com.ejemplo.pantallasled.model.Modulo;
import com.ejemplo.pantallasled.model.TarjetaEmisora;
import com.ejemplo.pantallasled.model.TarjetaReceptora;
import com.ejemplo.pantallasled.repository.ModuloRepository;
import com.ejemplo.pantallasled.repository.ProyectoRepository;
import com.ejemplo.pantallasled.repository.TarjetaEmisoraRepository;
import com.ejemplo.pantallasled.repository.TarjetaReceptoraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/** CRUD del catalogo: modulos, tarjetas emisoras y tarjetas receptoras. */
@Service
@RequiredArgsConstructor
public class CatalogoService {

    private final ModuloRepository modulos;
    private final TarjetaEmisoraRepository emisoras;
    private final TarjetaReceptoraRepository receptoras;
    private final ProyectoRepository proyectos;
    private final Validacion validacion;

    // ------------------------------------------------------------ modulos

    public List<Modulo> listarModulos() {
        return modulos.findAllByOrderByNombreAsc();
    }

    @Transactional
    public Modulo guardar(Modulo m) {
        validacion.validar(m);
        if (m.getConsumoPromW() > m.getConsumoMaxW()) {
            throw new NegocioException("El consumo promedio no puede ser mayor que el máximo");
        }
        modulos.findByNombreIgnoreCase(m.getNombre().trim())
                .filter(otro -> !Objects.equals(otro.getId(), m.getId()))
                .ifPresent(otro -> {
                    throw new NegocioException("Ya existe un módulo llamado " + otro.getNombre());
                });
        m.setNombre(m.getNombre().trim());
        return modulos.save(m);
    }

    @Transactional
    public void eliminar(Modulo m) {
        if (proyectos.existsByModulo(m)) {
            throw new NegocioException("No se puede borrar " + m.getNombre() + ": lo usa al menos un proyecto");
        }
        modulos.delete(m);
    }

    // ------------------------------------------------------------ emisoras

    public List<TarjetaEmisora> listarEmisoras() {
        return emisoras.findAllByOrderByNombreAsc();
    }

    @Transactional
    public TarjetaEmisora guardar(TarjetaEmisora t) {
        validacion.validar(t);
        emisoras.findByNombreIgnoreCase(t.getNombre().trim())
                .filter(otro -> !Objects.equals(otro.getId(), t.getId()))
                .ifPresent(otro -> {
                    throw new NegocioException("Ya existe una emisora llamada " + otro.getNombre());
                });
        t.setNombre(t.getNombre().trim());
        return emisoras.save(t);
    }

    @Transactional
    public void eliminar(TarjetaEmisora t) {
        if (proyectos.existsByEmisora(t)) {
            throw new NegocioException("No se puede borrar " + t.getNombre() + ": la usa al menos un proyecto");
        }
        emisoras.delete(t);
    }

    // ------------------------------------------------------------ receptoras

    public List<TarjetaReceptora> listarReceptoras() {
        return receptoras.findAllByOrderByNombreAsc();
    }

    @Transactional
    public TarjetaReceptora guardar(TarjetaReceptora t) {
        validacion.validar(t);
        receptoras.findByNombreIgnoreCase(t.getNombre().trim())
                .filter(otro -> !Objects.equals(otro.getId(), t.getId()))
                .ifPresent(otro -> {
                    throw new NegocioException("Ya existe una receptora llamada " + otro.getNombre());
                });
        t.setNombre(t.getNombre().trim());
        return receptoras.save(t);
    }

    @Transactional
    public void eliminar(TarjetaReceptora t) {
        if (proyectos.existsByReceptora(t)) {
            throw new NegocioException("No se puede borrar " + t.getNombre() + ": la usa al menos un proyecto");
        }
        receptoras.delete(t);
    }
}
