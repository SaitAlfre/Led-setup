package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.exception.NegocioException;
import com.ejemplo.pantallasled.model.Esquina;
import com.ejemplo.pantallasled.model.Pieza;
import com.ejemplo.pantallasled.model.Proyecto;
import com.ejemplo.pantallasled.model.SentidoCableado;
import com.ejemplo.pantallasled.repository.ProyectoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProyectoService {

    private final ProyectoRepository repo;
    private final CatalogoService catalogo;
    private final Validacion validacion;

    public List<Proyecto> listar(String filtro) {
        if (filtro == null || filtro.isBlank()) {
            return repo.findAllByOrderByActualizadoDesc();
        }
        String f = filtro.trim();
        return repo.findByNombreContainingIgnoreCaseOrClienteContainingIgnoreCaseOrderByActualizadoDesc(f, f);
    }

    @Transactional
    public Proyecto guardar(Proyecto p) {
        validacion.validar(p);
        p.setNombre(p.getNombre().trim());
        p.setActualizado(LocalDateTime.now());
        return repo.save(p);
    }

    @Transactional
    public void eliminar(Proyecto p) {
        if (p.getId() == null) {
            throw new NegocioException("Ese proyecto aún no está guardado");
        }
        repo.deleteById(p.getId());
    }

    /** Copia un proyecto (sin id) para hacer una variante, por ejemplo con otro modulo. */
    @Transactional
    public Proyecto duplicar(Proyecto p) {
        Proyecto copia = p.toBuilder().id(null).nombre(recortar(p.getNombre() + " (copia)"))
                .piezas(copiarPiezas(p.getPiezas())).build();
        return guardar(copia);
    }

    /** Proyecto nuevo con valores tipicos, para empezar a disenar al instante. */
    public Proyecto nuevo() {
        var modulos = catalogo.listarModulos();
        var emisoras = catalogo.listarEmisoras();
        var receptoras = catalogo.listarReceptoras();
        if (modulos.isEmpty() || emisoras.isEmpty() || receptoras.isEmpty()) {
            throw new NegocioException("Primero agrega al menos un módulo, una emisora y una receptora en Catálogo");
        }
        return Proyecto.builder()
                .nombre("Pantalla nueva")
                .cliente("")
                .modulo(modulos.stream().filter(m -> m.getNombre().startsWith("P3")).findFirst().orElse(modulos.get(0)))
                .emisora(emisoras.stream().filter(e -> e.getPuertos() == 4).findFirst().orElse(emisoras.get(0)))
                .receptora(receptoras.get(0))
                .anchoDeseadoM(3.0).altoDeseadoM(2.0)
                .modulosAncho(2).modulosAlto(2)
                .sentido(SentidoCableado.VERTICAL)
                .esquina(Esquina.ABAJO_IZQUIERDA)
                .voltaje(220)
                .build();
    }

    /** Copia independiente de las piezas (Hibernate no permite compartir la misma lista entre dos proyectos). */
    public static List<Pieza> copiarPiezas(List<Pieza> piezas) {
        List<Pieza> copia = new ArrayList<>();
        if (piezas != null) {
            piezas.forEach(z -> copia.add(z.toBuilder().build()));
        }
        return copia;
    }

    private static String recortar(String s) {
        return s.length() > 80 ? s.substring(0, 80) : s;
    }
}
