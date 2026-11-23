package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.Modulo;
import com.ejemplo.pantallasled.model.Proyecto;
import com.ejemplo.pantallasled.model.TarjetaEmisora;
import com.ejemplo.pantallasled.model.TarjetaReceptora;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProyectoRepository extends JpaRepository<Proyecto, Long> {

    List<Proyecto> findAllByOrderByActualizadoDesc();

    List<Proyecto> findByNombreContainingIgnoreCaseOrClienteContainingIgnoreCaseOrderByActualizadoDesc(
            String nombre, String cliente);

    boolean existsByModulo(Modulo modulo);

    boolean existsByEmisora(TarjetaEmisora emisora);

    boolean existsByReceptora(TarjetaReceptora receptora);
}
