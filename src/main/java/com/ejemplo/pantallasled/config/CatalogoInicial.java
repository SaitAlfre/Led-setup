package com.ejemplo.pantallasled.config;

import com.ejemplo.pantallasled.model.*;
import com.ejemplo.pantallasled.repository.ModuloRepository;
import com.ejemplo.pantallasled.repository.ProyectoRepository;
import com.ejemplo.pantallasled.repository.TarjetaEmisoraRepository;
import com.ejemplo.pantallasled.repository.TarjetaReceptoraRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Carga el catalogo la primera vez (si la tabla esta vacia). Los datos son valores tipicos
 * de fichas tecnicas; cada fabricante cambia un poco, por eso todo se puede editar en Catalogo.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CatalogoInicial implements CommandLineRunner {

    private final ModuloRepository modulos;
    private final TarjetaEmisoraRepository emisoras;
    private final TarjetaReceptoraRepository receptoras;
    private final ProyectoRepository proyectos;

    @Value("${app.seeder.proyectos-ejemplo:true}")
    private boolean proyectosEjemplo;

    @Override
    @Transactional
    public void run(String... args) {
        if (modulos.count() == 0) {
            modulos.saveAll(List.of(
                    modulo("P2.5 interior", Ambiente.INTERIOR, 2.5, 320, 160, 128, 64, "1/32", "ICN2153", 30, 11, 0.45, 800),
                    modulo("P3 interior", Ambiente.INTERIOR, 3, 192, 192, 64, 64, "1/32", "ICN2037", 22, 8, 0.40, 900),
                    modulo("P4 interior", Ambiente.INTERIOR, 4, 256, 128, 64, 32, "1/16", "ICN2037", 22, 8, 0.40, 1000),
                    modulo("P5 exterior", Ambiente.EXTERIOR, 5, 320, 160, 64, 32, "1/8", "MBI5124", 40, 15, 0.60, 5500),
                    modulo("P10 exterior", Ambiente.EXTERIOR, 10, 320, 160, 32, 16, "1/2", "MBI5124", 45, 18, 0.60, 6500),
                    modulo("P3.91 alquiler", Ambiente.EXTERIOR, 3.91, 250, 250, 64, 64, "1/16", "ICN2153", 32, 12, 0.55, 4500)));
            log.info("Catálogo de módulos creado");
        }
        if (emisoras.count() == 0) {
            emisoras.saveAll(List.of(
                    emisora("MCTRL300", 2, 1_300_000, 3840, 1920, "DVI"),
                    emisora("MCTRL600", 4, 2_300_000, 3840, 1920, "DVI, HDMI"),
                    emisora("MCTRL660", 4, 2_300_000, 3840, 1920, "DVI, HDMI"),
                    emisora("MCTRL700", 6, 2_300_000, 3840, 1920, "DVI, HDMI"),
                    emisora("VX400", 4, 2_600_000, 10240, 8192, "HDMI, DVI, USB"),
                    emisora("VX600", 6, 3_900_000, 10240, 8192, "HDMI, DVI, SDI, USB"),
                    emisora("VX1000", 10, 6_500_000, 10240, 8192, "HDMI, DVI, SDI, USB")));
            log.info("Catálogo de emisoras creado");
        }
        if (receptoras.count() == 0) {
            receptoras.saveAll(List.of(
                    receptora("A5s Plus", 512, 384),
                    receptora("A8s Plus", 512, 512),
                    receptora("MRV208-1", 256, 256)));
            log.info("Catálogo de receptoras creado");
        }
        // La receptora con la que se probo el seteo directo (13/11/2026); se agrega tambien a bases ya creadas
        if (receptoras.findByNombreIgnoreCase("MRV210").isEmpty()) {
            receptoras.save(receptora("MRV210", 256, 256));
        }
        if (proyectosEjemplo && proyectos.count() == 0) {
            proyectos.save(Proyecto.builder()
                    .nombre("Pantalla escenario").cliente("Discoteca Plaza Norte")
                    .modulo(modulos.findByNombreIgnoreCase("P3 interior").orElseThrow())
                    .emisora(emisoras.findByNombreIgnoreCase("MCTRL600").orElseThrow())
                    .receptora(receptoras.findByNombreIgnoreCase("A5s Plus").orElseThrow())
                    .anchoDeseadoM(4.6).altoDeseadoM(2.3).modulosAncho(2).modulosAlto(2)
                    .sentido(SentidoCableado.VERTICAL).esquina(Esquina.ABAJO_IZQUIERDA).voltaje(220)
                    .notas("Proyecto de ejemplo").actualizado(LocalDateTime.now()).build());
            proyectos.save(Proyecto.builder()
                    .nombre("Fachada avenida").cliente("Municipalidad")
                    .modulo(modulos.findByNombreIgnoreCase("P10 exterior").orElseThrow())
                    .emisora(emisoras.findByNombreIgnoreCase("MCTRL300").orElseThrow())
                    .receptora(receptoras.findByNombreIgnoreCase("A5s Plus").orElseThrow())
                    .anchoDeseadoM(6.4).altoDeseadoM(3.2).modulosAncho(2).modulosAlto(4)
                    .sentido(SentidoCableado.HORIZONTAL).esquina(Esquina.ABAJO_DERECHA).voltaje(220)
                    .notas("Proyecto de ejemplo").actualizado(LocalDateTime.now().minusDays(1)).build());
            // P5 con gabinete de 128 x 128 px (2 x 4 módulos de 64 x 32): el caso más común en obra
            proyectos.save(Proyecto.builder()
                    .nombre("Pantalla P5 evento").cliente("Ejemplo P5 128x128")
                    .modulo(modulos.findByNombreIgnoreCase("P5 exterior").orElseThrow())
                    .emisora(emisoras.findByNombreIgnoreCase("MCTRL600").orElseThrow())
                    .receptora(receptoras.findByNombreIgnoreCase("A5s Plus").orElseThrow())
                    .anchoDeseadoM(3.84).altoDeseadoM(1.92).modulosAncho(2).modulosAlto(4)
                    .sentido(SentidoCableado.VERTICAL).esquina(Esquina.ABAJO_IZQUIERDA).voltaje(220)
                    .notas("Gabinete 640 x 640 mm = 128 x 128 px en NovaLCT").actualizado(LocalDateTime.now().plusSeconds(1)).build());
            // Escenario por piezas, como el dibujo: PC → lingote derecho → pantalla general → lingote izquierdo
            proyectos.save(Proyecto.builder()
                    .nombre("Escenario con lingotes").cliente("Ejemplo por piezas")
                    .modulo(modulos.findByNombreIgnoreCase("P5 exterior").orElseThrow())
                    .emisora(emisoras.findByNombreIgnoreCase("MCTRL600").orElseThrow())
                    .receptora(receptoras.findByNombreIgnoreCase("A5s Plus").orElseThrow())
                    .anchoDeseadoM(6.4).altoDeseadoM(3.2).modulosAncho(2).modulosAlto(4)
                    .sentido(SentidoCableado.VERTICAL).esquina(Esquina.ABAJO_IZQUIERDA).voltaje(220)
                    .piezas(new java.util.ArrayList<>(List.of(
                            pieza("RI", 9, 0, 1, 5, Esquina.ABAJO_IZQUIERDA, SentidoCableado.VERTICAL),
                            pieza("Main", 2, 0, 6, 4, Esquina.ABAJO_DERECHA, SentidoCableado.HORIZONTAL),
                            pieza("LO", 0, 0, 1, 5, Esquina.ARRIBA_IZQUIERDA, SentidoCableado.VERTICAL))))
                    .notas("Lingotes de 1 x 5 y pantalla general de 6 x 4 gabinetes P5 (128 x 128 px)")
                    .actualizado(LocalDateTime.now().plusSeconds(2)).build());
        }
    }

    private static Modulo modulo(String nombre, Ambiente amb, double pitch, int w, int h, int px, int py,
                                 String scan, String chip, double max, double prom, double kg, int nits) {
        return Modulo.builder().nombre(nombre).ambiente(amb).pitch(pitch).anchoMm(w).altoMm(h)
                .pixelesX(px).pixelesY(py).escaneo(scan).chip(chip).consumoMaxW(max).consumoPromW(prom)
                .pesoKg(kg).brilloNits(nits).build();
    }

    private static TarjetaEmisora emisora(String nombre, int puertos, long px, int w, int h, String entradas) {
        return TarjetaEmisora.builder().nombre(nombre).puertos(puertos).capacidadPixeles(px)
                .anchoMax(w).altoMax(h).entradas(entradas).build();
    }

    private static Pieza pieza(String nombre, int col, int fila, int ancho, int alto, Esquina entrada, SentidoCableado s) {
        return Pieza.builder().nombre(nombre).columna(col).fila(fila).ancho(ancho).alto(alto)
                .entrada(entrada).sentido(s).build();
    }

    private static TarjetaReceptora receptora(String nombre, int w, int h) {
        return TarjetaReceptora.builder().nombre(nombre).anchoMax(w).altoMax(h).build();
    }
}
