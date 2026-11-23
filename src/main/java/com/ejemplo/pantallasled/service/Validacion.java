package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.exception.NegocioException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;

/** Valida una entidad con sus anotaciones y lanza el primer mensaje como NegocioException. */
@Component
@RequiredArgsConstructor
public class Validacion {

    private final Validator validator;

    public <T> void validar(T objeto) {
        validator.validate(objeto).stream()
                .min(Comparator.comparing(v -> v.getPropertyPath().toString()))
                .map(ConstraintViolation::getMessage)
                .ifPresent(m -> {
                    throw new NegocioException(m);
                });
    }
}
