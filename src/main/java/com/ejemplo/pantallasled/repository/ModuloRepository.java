package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.Modulo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ModuloRepository extends JpaRepository<Modulo, Long> {

    List<Modulo> findAllByOrderByNombreAsc();

    Optional<Modulo> findByNombreIgnoreCase(String nombre);
}
