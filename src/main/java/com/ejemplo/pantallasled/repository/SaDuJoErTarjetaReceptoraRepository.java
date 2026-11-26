package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.SaDuJoErTarjetaReceptora;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SaDuJoErTarjetaReceptoraRepository extends JpaRepository<SaDuJoErTarjetaReceptora, Long> {

    List<SaDuJoErTarjetaReceptora> findAllByOrderByNombreAsc();

    Optional<SaDuJoErTarjetaReceptora> findByNombreIgnoreCase(String saDuJoErNombre);
}
