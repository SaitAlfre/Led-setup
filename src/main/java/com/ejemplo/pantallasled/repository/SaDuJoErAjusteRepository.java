package com.ejemplo.pantallasled.repository;

import com.ejemplo.pantallasled.model.SaDuJoErAjuste;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SaDuJoErAjusteRepository extends JpaRepository<SaDuJoErAjuste, String> {
}
