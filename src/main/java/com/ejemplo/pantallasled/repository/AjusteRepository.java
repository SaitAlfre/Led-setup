package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.Ajuste;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AjusteRepository extends JpaRepository<Ajuste, String> {
}
