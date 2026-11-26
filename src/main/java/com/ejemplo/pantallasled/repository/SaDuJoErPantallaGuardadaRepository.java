package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.SaDuJoErPantallaGuardada;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SaDuJoErPantallaGuardadaRepository extends JpaRepository<SaDuJoErPantallaGuardada, Long> {

    List<SaDuJoErPantallaGuardada> findByHuellaOrderByUsadaDesc(String saDuJoErHuella);

    List<SaDuJoErPantallaGuardada> findAllByOrderByUsadaDesc();
}
