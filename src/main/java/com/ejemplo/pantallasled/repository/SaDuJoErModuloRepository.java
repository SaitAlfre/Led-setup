package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.SaDuJoErModulo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SaDuJoErModuloRepository extends JpaRepository<SaDuJoErModulo, Long> {

    List<SaDuJoErModulo> findAllByOrderByNombreAsc();

    Optional<SaDuJoErModulo> findByNombreIgnoreCase(String saDuJoErNombre);
}
