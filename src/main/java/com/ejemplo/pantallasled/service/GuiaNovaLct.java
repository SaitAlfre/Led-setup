package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.*;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Arma la guia paso a paso para NovaLCT con los valores ya calculados.
 * Los nombres de menus son los de NovaLCT 5.x en espanol (pueden variar un poco segun la version).
 */
@Service
public class GuiaNovaLct {

    public List<PasoNovaLct> pasos(Proyecto p, ResultadoPantalla r) {
        Modulo m = p.getModulo();
        List<PasoNovaLct> pasos = new ArrayList<>();

        pasos.add(new PasoNovaLct("Conectar y entrar como usuario avanzado",
                "Conecta el HDMI y el USB del procesador (" + p.getEmisora().getNombre() + ") a la PC con Windows, "
                        + "enciende la pantalla y abre NovaLCT. Menú User > Advanced Synchronous System User Login "
                        + "(Usuario > Inicio de sesión avanzado).",
                List.of("Contraseña = 666 (en versiones antiguas: admin)")));

        pasos.add(new PasoNovaLct("Abrir Configuración de pantalla",
                "Pulsa Screen Configuration (Configuración de pantalla). Arriba debe decir USB@Port_#...: eso significa "
                        + "que NovaLCT encontró el procesador. Si no aparece, usa Detect Communication y revisa el cable USB.",
                List.of()));

        pasos.add(new PasoNovaLct("Tarjeta emisora: resolución",
                "En la pestaña Tarjeta emisora fija la resolución de entrada igual a la de la pantalla "
                        + "(o la más cercana por encima) y frecuencia 60 Hz.",
                List.of("Resolución = " + r.resolucionX() + " x " + r.resolucionY(), "Frecuencia = 60 Hz")));

        if (m.getArchivoNovaLct() != null && !m.getArchivoNovaLct().isBlank()) {
            pasos.add(new PasoNovaLct("Tarjeta receptora: cargar el archivo del módulo",
                    "Pestaña Receiving Card > Load from File y elige el archivo guardado para " + m.getNombre()
                            + " (ya tiene chip, escaneo y curva de color correctos). Luego Send to Receiving Card.",
                    List.of("Archivo = " + m.getArchivoNovaLct())));
        } else {
            pasos.add(new PasoNovaLct("Tarjeta receptora: tipo de módulo",
                    "Pestaña Receiving Card > Smart Settings (ajuste inteligente). Consejo: cuando quede bien, usa "
                            + "Guardar en archivo y súbelo en Catálogo para este módulo; la próxima vez solo lo cargas.",
                    List.of("Chip = " + m.getChip(), "Píxeles del módulo = " + m.getPixelesX() + " x " + m.getPixelesY(),
                            "Escaneo = " + m.getEscaneo(),
                            "Módulos por gabinete = " + p.getModulosAncho() + " x " + p.getModulosAlto())));
        }

        pasos.add(new PasoNovaLct("Tarjeta receptora: tamaño del gabinete",
                "Pestaña Screen Connection > Standard Screen. En Receiving Card Size escribe Width y Height y pulsa "
                        + "Apply to Entire (aplica el mismo tamaño a todos los gabinetes).",
                List.of("Ancho = " + r.gabinetePxX() + " px", "Alto = " + r.gabinetePxY() + " px")));

        List<String> conexion = new ArrayList<>();
        conexion.add("Columnas = " + r.columnas());
        conexion.add("Filas = " + r.filas());
        int[] porPuerto = r.gabinetesPorPuerto();
        for (int i = 0; i < porPuerto.length; i++) {
            final int puerto = i + 1;
            Gabinete inicio = r.recorrido().stream().filter(g -> g.puerto() == puerto && g.orden() == 1)
                    .findFirst().orElseThrow();
            conexion.add("Puerto " + puerto + " = " + porPuerto[i] + " gabinetes, empieza en " + inicio.ubicacion());
        }
        pasos.add(new PasoNovaLct("Conexión de pantalla",
                "Escribe Columns y Rows. Para cada puerto pulsa su número en Ethernet Port No. y haz clic en los "
                        + "gabinetes en el mismo orden del mapa (vista de frente). Puedes pulsar Read the Number para que "
                        + "NovaLCT cuente las receptoras de cada puerto y compararlo con esta lista."
                        + (p.porPiezas() ? " Las casillas sin gabinete se dejan vacías (Set Blank)." : ""),
                conexion));

        pasos.add(new PasoNovaLct("Send to HW y Save",
                "Pulsa Send to HW (abajo a la derecha), espera a que termine y luego Save. Si no guardas, "
                        + "la configuración se pierde al apagar.",
                List.of()));

        pasos.add(new PasoNovaLct("Configurar la PC",
                "En Windows > Configuración de pantalla elige la salida que va a la emisora y ponla en "
                        + (r.resolucionX() <= 1920 && r.resolucionY() <= 1080 ? "1920 x 1080" : r.resolucionX() + " x " + r.resolucionY())
                        + ". En el reproductor (NovaStudio, VPlayer o el que uses) la ventana va en X=0, Y=0 con el "
                        + "tamaño de la pantalla.",
                List.of("Ventana de reproducción = " + r.resolucionX() + " x " + r.resolucionY() + " en 0,0")));

        pasos.add(new PasoNovaLct("Brillo y respaldo",
                "En NovaLCT > Brillo ajusta el nivel (interior suele ir entre 20 % y 50 %, exterior de día al 100 %). "
                        + "Finalmente, en Conexión de pantalla usa Guardar en archivo para tener un respaldo (.scr).",
                List.of(m.getAmbiente() == Ambiente.INTERIOR ? "Brillo sugerido = 30 %" : "Brillo sugerido = 100 % de día")));
        return pasos;
    }
}
