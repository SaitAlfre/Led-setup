package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.SaDuJoErModulo;
import com.ejemplo.pantallasled.model.SaDuJoErProyecto;
import com.ejemplo.pantallasled.model.SaDuJoErTarjetaEmisora;
import com.ejemplo.pantallasled.model.SaDuJoErTarjetaReceptora;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SaDuJoErProyectoRepository extends JpaRepository<SaDuJoErProyecto, Long> {

    List<SaDuJoErProyecto> findAllByOrderByActualizadoDesc();

    List<SaDuJoErProyecto> findByNombreContainingIgnoreCaseOrClienteContainingIgnoreCaseOrderByActualizadoDesc(
            String saDuJoErNombre, String saDuJoErCliente);

    boolean existsByModulo(SaDuJoErModulo saDuJoErModulo);

    boolean existsByEmisora(SaDuJoErTarjetaEmisora saDuJoErEmisora);

    boolean existsByReceptora(SaDuJoErTarjetaReceptora saDuJoErReceptora);
}
