package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.PantallaGuardada;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PantallaGuardadaRepository extends JpaRepository<PantallaGuardada, Long> {

    List<PantallaGuardada> findByHuellaOrderByUsadaDesc(String huella);

    List<PantallaGuardada> findAllByOrderByUsadaDesc();
}
