package com.ejemplo.pantallasled.config;

import com.ejemplo.pantallasled.model.*;
import com.ejemplo.pantallasled.repository.SaDuJoErModuloRepository;
import com.ejemplo.pantallasled.repository.SaDuJoErProyectoRepository;
import com.ejemplo.pantallasled.repository.SaDuJoErTarjetaEmisoraRepository;
import com.ejemplo.pantallasled.repository.SaDuJoErTarjetaReceptoraRepository;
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
public class SaDuJoErCatalogoInicial implements CommandLineRunner {

    private final SaDuJoErModuloRepository modulos;
    private final SaDuJoErTarjetaEmisoraRepository emisoras;
    private final SaDuJoErTarjetaReceptoraRepository receptoras;
    private final SaDuJoErProyectoRepository proyectos;

    @Value("${app.seeder.proyectos-ejemplo:true}")
    private boolean proyectosEjemplo;

    @Override
    @Transactional
    public void run(String... saDuJoErArgs) {
        if (modulos.count() == 0) {
            modulos.saveAll(List.of(
                    saDuJoErModulo("P2.5 interior", SaDuJoErAmbiente.INTERIOR, 2.5, 320, 160, 128, 64, "1/32", "ICN2153", 30, 11, 0.45, 800),
                    saDuJoErModulo("P3 interior", SaDuJoErAmbiente.INTERIOR, 3, 192, 192, 64, 64, "1/32", "ICN2037", 22, 8, 0.40, 900),
                    saDuJoErModulo("P4 interior", SaDuJoErAmbiente.INTERIOR, 4, 256, 128, 64, 32, "1/16", "ICN2037", 22, 8, 0.40, 1000),
                    saDuJoErModulo("P5 exterior", SaDuJoErAmbiente.EXTERIOR, 5, 320, 160, 64, 32, "1/8", "MBI5124", 40, 15, 0.60, 5500),
                    saDuJoErModulo("P10 exterior", SaDuJoErAmbiente.EXTERIOR, 10, 320, 160, 32, 16, "1/2", "MBI5124", 45, 18, 0.60, 6500),
                    saDuJoErModulo("P3.91 alquiler", SaDuJoErAmbiente.EXTERIOR, 3.91, 250, 250, 64, 64, "1/16", "ICN2153", 32, 12, 0.55, 4500)));
            log.info("Catálogo de módulos creado");
        }
        if (emisoras.count() == 0) {
            emisoras.saveAll(List.of(
                    saDuJoErEmisora("MCTRL300", 2, 1_300_000, 3840, 1920, "DVI"),
                    saDuJoErEmisora("MCTRL600", 4, 2_300_000, 3840, 1920, "DVI, HDMI"),
                    saDuJoErEmisora("MCTRL660", 4, 2_300_000, 3840, 1920, "DVI, HDMI"),
                    saDuJoErEmisora("MCTRL700", 6, 2_300_000, 3840, 1920, "DVI, HDMI"),
                    saDuJoErEmisora("VX400", 4, 2_600_000, 10240, 8192, "HDMI, DVI, USB"),
                    saDuJoErEmisora("VX600", 6, 3_900_000, 10240, 8192, "HDMI, DVI, SDI, USB"),
                    saDuJoErEmisora("VX1000", 10, 6_500_000, 10240, 8192, "HDMI, DVI, SDI, USB")));
            log.info("Catálogo de emisoras creado");
        }
        if (receptoras.count() == 0) {
            receptoras.saveAll(List.of(
                    saDuJoErReceptora("A5s Plus", 512, 384),
                    saDuJoErReceptora("A8s Plus", 512, 512),
                    saDuJoErReceptora("MRV208-1", 256, 256)));
            log.info("Catálogo de receptoras creado");
        }
        // La receptora con la que se probo el seteo directo (13/11/2026); se agrega tambien a bases ya creadas
        if (receptoras.findByNombreIgnoreCase("MRV210").isEmpty()) {
            receptoras.save(saDuJoErReceptora("MRV210", 256, 256));
        }
        if (proyectosEjemplo && proyectos.count() == 0) {
            proyectos.save(SaDuJoErProyecto.builder()
                    .nombre("Pantalla escenario").cliente("Discoteca Plaza Norte")
                    .modulo(modulos.findByNombreIgnoreCase("P3 interior").orElseThrow())
                    .emisora(emisoras.findByNombreIgnoreCase("MCTRL600").orElseThrow())
                    .receptora(receptoras.findByNombreIgnoreCase("A5s Plus").orElseThrow())
                    .anchoDeseadoM(4.6).altoDeseadoM(2.3).modulosAncho(2).modulosAlto(2)
                    .sentido(SaDuJoErSentidoCableado.VERTICAL).esquina(SaDuJoErEsquina.ABAJO_IZQUIERDA).voltaje(220)
                    .notas("Proyecto de ejemplo").actualizado(LocalDateTime.now()).build());
            proyectos.save(SaDuJoErProyecto.builder()
                    .nombre("Fachada avenida").cliente("Municipalidad")
                    .modulo(modulos.findByNombreIgnoreCase("P10 exterior").orElseThrow())
                    .emisora(emisoras.findByNombreIgnoreCase("MCTRL300").orElseThrow())
                    .receptora(receptoras.findByNombreIgnoreCase("A5s Plus").orElseThrow())
                    .anchoDeseadoM(6.4).altoDeseadoM(3.2).modulosAncho(2).modulosAlto(4)
                    .sentido(SaDuJoErSentidoCableado.HORIZONTAL).esquina(SaDuJoErEsquina.ABAJO_DERECHA).voltaje(220)
                    .notas("Proyecto de ejemplo").actualizado(LocalDateTime.now().minusDays(1)).build());
            // P5 con gabinete de 128 x 128 px (2 x 4 módulos de 64 x 32): el caso más común en obra
            proyectos.save(SaDuJoErProyecto.builder()
                    .nombre("Pantalla P5 evento").cliente("Ejemplo P5 128x128")
                    .modulo(modulos.findByNombreIgnoreCase("P5 exterior").orElseThrow())
                    .emisora(emisoras.findByNombreIgnoreCase("MCTRL600").orElseThrow())
                    .receptora(receptoras.findByNombreIgnoreCase("A5s Plus").orElseThrow())
                    .anchoDeseadoM(3.84).altoDeseadoM(1.92).modulosAncho(2).modulosAlto(4)
                    .sentido(SaDuJoErSentidoCableado.VERTICAL).esquina(SaDuJoErEsquina.ABAJO_IZQUIERDA).voltaje(220)
                    .notas("Gabinete 640 x 640 mm = 128 x 128 px en NovaLCT").actualizado(LocalDateTime.now().plusSeconds(1)).build());
            // Escenario por piezas, como el dibujo: PC → lingote derecho → pantalla general → lingote izquierdo
            proyectos.save(SaDuJoErProyecto.builder()
                    .nombre("Escenario con lingotes").cliente("Ejemplo por piezas")
                    .modulo(modulos.findByNombreIgnoreCase("P5 exterior").orElseThrow())
                    .emisora(emisoras.findByNombreIgnoreCase("MCTRL600").orElseThrow())
                    .receptora(receptoras.findByNombreIgnoreCase("A5s Plus").orElseThrow())
                    .anchoDeseadoM(6.4).altoDeseadoM(3.2).modulosAncho(2).modulosAlto(4)
                    .sentido(SaDuJoErSentidoCableado.VERTICAL).esquina(SaDuJoErEsquina.ABAJO_IZQUIERDA).voltaje(220)
                    .piezas(new java.util.ArrayList<>(List.of(
                            saDuJoErPieza("RI", 9, 0, 1, 5, SaDuJoErEsquina.ABAJO_IZQUIERDA, SaDuJoErSentidoCableado.VERTICAL),
                            saDuJoErPieza("Main", 2, 0, 6, 4, SaDuJoErEsquina.ABAJO_DERECHA, SaDuJoErSentidoCableado.HORIZONTAL),
                            saDuJoErPieza("LO", 0, 0, 1, 5, SaDuJoErEsquina.ARRIBA_IZQUIERDA, SaDuJoErSentidoCableado.VERTICAL))))
                    .notas("Lingotes de 1 x 5 y pantalla general de 6 x 4 gabinetes P5 (128 x 128 px)")
                    .actualizado(LocalDateTime.now().plusSeconds(2)).build());
        }
    }

    private static SaDuJoErModulo saDuJoErModulo(String saDuJoErNombre, SaDuJoErAmbiente saDuJoErAmb, double saDuJoErPitch, int saDuJoErW, int saDuJoErH, int saDuJoErPx, int saDuJoErPy,
                                 String saDuJoErScan, String saDuJoErChip, double saDuJoErMax, double saDuJoErProm, double saDuJoErKg, int saDuJoErNits) {
        return SaDuJoErModulo.builder().nombre(saDuJoErNombre).ambiente(saDuJoErAmb).pitch(saDuJoErPitch).anchoMm(saDuJoErW).altoMm(saDuJoErH)
                .pixelesX(saDuJoErPx).pixelesY(saDuJoErPy).escaneo(saDuJoErScan).chip(saDuJoErChip).consumoMaxW(saDuJoErMax).consumoPromW(saDuJoErProm)
                .pesoKg(saDuJoErKg).brilloNits(saDuJoErNits).build();
    }

    private static SaDuJoErTarjetaEmisora saDuJoErEmisora(String saDuJoErNombre, int saDuJoErPuertos, long saDuJoErPx, int saDuJoErW, int saDuJoErH, String saDuJoErEntradas) {
        return SaDuJoErTarjetaEmisora.builder().nombre(saDuJoErNombre).puertos(saDuJoErPuertos).capacidadPixeles(saDuJoErPx)
                .anchoMax(saDuJoErW).altoMax(saDuJoErH).entradas(saDuJoErEntradas).build();
    }

    private static SaDuJoErPieza saDuJoErPieza(String saDuJoErNombre, int saDuJoErCol, int saDuJoErFila, int saDuJoErAncho, int saDuJoErAlto, SaDuJoErEsquina saDuJoErEntrada, SaDuJoErSentidoCableado saDuJoErS) {
        return SaDuJoErPieza.builder().nombre(saDuJoErNombre).columna(saDuJoErCol).fila(saDuJoErFila).ancho(saDuJoErAncho).alto(saDuJoErAlto)
                .entrada(saDuJoErEntrada).sentido(saDuJoErS).build();
    }

    private static SaDuJoErTarjetaReceptora saDuJoErReceptora(String saDuJoErNombre, int saDuJoErW, int saDuJoErH) {
        return SaDuJoErTarjetaReceptora.builder().nombre(saDuJoErNombre).anchoMax(saDuJoErW).altoMax(saDuJoErH).build();
    }
}
