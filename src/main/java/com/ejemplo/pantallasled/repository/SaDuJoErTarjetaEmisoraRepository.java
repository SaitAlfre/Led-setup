package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.SaDuJoErTarjetaEmisora;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SaDuJoErTarjetaEmisoraRepository extends JpaRepository<SaDuJoErTarjetaEmisora, Long> {

    List<SaDuJoErTarjetaEmisora> findAllByOrderByNombreAsc();

    Optional<SaDuJoErTarjetaEmisora> findByNombreIgnoreCase(String saDuJoErNombre);
}
