package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.exception.SaDuJoErNegocioException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;

/** Valida una entidad con sus anotaciones y lanza el primer mensaje como NegocioException. */
@Component
@RequiredArgsConstructor
public class SaDuJoErValidacion {

    private final Validator validator;

    public <T> void saDuJoErValidar(T saDuJoErObjeto) {
        validator.validate(saDuJoErObjeto).stream()
                .min(Comparator.comparing(saDuJoErV -> saDuJoErV.getPropertyPath().toString()))
                .map(ConstraintViolation::getMessage)
                .ifPresent(saDuJoErM -> {
                    throw new SaDuJoErNegocioException(saDuJoErM);
                });
    }
}
