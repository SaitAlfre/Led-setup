package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.exception.SaDuJoErNegocioException;
import com.ejemplo.pantallasled.model.SaDuJoErEsquina;
import com.ejemplo.pantallasled.model.SaDuJoErPieza;
import com.ejemplo.pantallasled.model.SaDuJoErProyecto;
import com.ejemplo.pantallasled.model.SaDuJoErSentidoCableado;
import com.ejemplo.pantallasled.repository.SaDuJoErProyectoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SaDuJoErProyectoService {

    private final SaDuJoErProyectoRepository repo;
    private final SaDuJoErCatalogoService catalogo;
    private final SaDuJoErValidacion validacion;

    public List<SaDuJoErProyecto> saDuJoErListar(String saDuJoErFiltro) {
        if (saDuJoErFiltro == null || saDuJoErFiltro.isBlank()) {
            return repo.findAllByOrderByActualizadoDesc();
        }
        String saDuJoErF = saDuJoErFiltro.trim();
        return repo.findByNombreContainingIgnoreCaseOrClienteContainingIgnoreCaseOrderByActualizadoDesc(saDuJoErF, saDuJoErF);
    }

    @Transactional
    public SaDuJoErProyecto saDuJoErGuardar(SaDuJoErProyecto saDuJoErP) {
        validacion.saDuJoErValidar(saDuJoErP);
        saDuJoErP.setNombre(saDuJoErP.getNombre().trim());
        saDuJoErP.setActualizado(LocalDateTime.now());
        return repo.save(saDuJoErP);
    }

    @Transactional
    public void saDuJoErEliminar(SaDuJoErProyecto saDuJoErP) {
        if (saDuJoErP.getId() == null) {
            throw new SaDuJoErNegocioException("Ese proyecto aún no está guardado");
        }
        repo.deleteById(saDuJoErP.getId());
    }

    /** Copia un proyecto (sin id) para hacer una variante, por ejemplo con otro modulo. */
    @Transactional
    public SaDuJoErProyecto saDuJoErDuplicar(SaDuJoErProyecto saDuJoErP) {
        SaDuJoErProyecto saDuJoErCopia = saDuJoErP.toBuilder().id(null).nombre(saDuJoErRecortar(saDuJoErP.getNombre() + " (copia)"))
                .piezas(saDuJoErCopiarPiezas(saDuJoErP.getPiezas())).build();
        return saDuJoErGuardar(saDuJoErCopia);
    }

    /** Proyecto nuevo con valores tipicos, para empezar a disenar al instante. */
    public SaDuJoErProyecto saDuJoErNuevo() {
        var saDuJoErModulos = catalogo.saDuJoErListarModulos();
        var saDuJoErEmisoras = catalogo.saDuJoErListarEmisoras();
        var saDuJoErReceptoras = catalogo.saDuJoErListarReceptoras();
        if (saDuJoErModulos.isEmpty() || saDuJoErEmisoras.isEmpty() || saDuJoErReceptoras.isEmpty()) {
            throw new SaDuJoErNegocioException("Primero agrega al menos un módulo, una emisora y una receptora en Catálogo");
        }
        return SaDuJoErProyecto.builder()
                .nombre("Pantalla nueva")
                .cliente("")
                .modulo(saDuJoErModulos.stream().filter(saDuJoErM -> saDuJoErM.getNombre().startsWith("P3")).findFirst().orElse(saDuJoErModulos.get(0)))
                .emisora(saDuJoErEmisoras.stream().filter(saDuJoErE -> saDuJoErE.getPuertos() == 4).findFirst().orElse(saDuJoErEmisoras.get(0)))
                .receptora(saDuJoErReceptoras.get(0))
                .anchoDeseadoM(3.0).altoDeseadoM(2.0)
                .modulosAncho(2).modulosAlto(2)
                .sentido(SaDuJoErSentidoCableado.VERTICAL)
                .esquina(SaDuJoErEsquina.ABAJO_IZQUIERDA)
                .voltaje(220)
                .build();
    }

    /** Copia independiente de las piezas (Hibernate no permite compartir la misma lista entre dos proyectos). */
    public static List<SaDuJoErPieza> saDuJoErCopiarPiezas(List<SaDuJoErPieza> saDuJoErPiezas) {
        List<SaDuJoErPieza> saDuJoErCopia = new ArrayList<>();
        if (saDuJoErPiezas != null) {
            saDuJoErPiezas.forEach(saDuJoErZ -> saDuJoErCopia.add(saDuJoErZ.toBuilder().build()));
        }
        return saDuJoErCopia;
    }

    private static String saDuJoErRecortar(String saDuJoErS) {
        return saDuJoErS.length() > 80 ? saDuJoErS.substring(0, 80) : saDuJoErS;
    }
}
