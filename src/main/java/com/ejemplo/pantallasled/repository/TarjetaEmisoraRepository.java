package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.TarjetaEmisora;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TarjetaEmisoraRepository extends JpaRepository<TarjetaEmisora, Long> {

    List<TarjetaEmisora> findAllByOrderByNombreAsc();

    Optional<TarjetaEmisora> findByNombreIgnoreCase(String nombre);
}
