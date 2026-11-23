package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.TarjetaReceptora;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TarjetaReceptoraRepository extends JpaRepository<TarjetaReceptora, Long> {

    List<TarjetaReceptora> findAllByOrderByNombreAsc();

    Optional<TarjetaReceptora> findByNombreIgnoreCase(String nombre);
}
