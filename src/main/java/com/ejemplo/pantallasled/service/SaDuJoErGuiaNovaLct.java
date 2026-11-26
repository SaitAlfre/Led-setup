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
public class SaDuJoErGuiaNovaLct {

    public List<SaDuJoErPasoNovaLct> saDuJoErPasos(SaDuJoErProyecto saDuJoErP, SaDuJoErResultadoPantalla saDuJoErR) {
        SaDuJoErModulo saDuJoErM = saDuJoErP.getModulo();
        List<SaDuJoErPasoNovaLct> saDuJoErPasos = new ArrayList<>();

        saDuJoErPasos.add(new SaDuJoErPasoNovaLct("Conectar y entrar como usuario avanzado",
                "Conecta el HDMI y el USB del procesador (" + saDuJoErP.getEmisora().getNombre() + ") a la PC con Windows, "
                        + "enciende la pantalla y abre NovaLCT. Menú User > Advanced Synchronous System User Login "
                        + "(Usuario > Inicio de sesión avanzado).",
                List.of("Contraseña = 666 (en versiones antiguas: admin)")));

        saDuJoErPasos.add(new SaDuJoErPasoNovaLct("Abrir Configuración de pantalla",
                "Pulsa Screen Configuration (Configuración de pantalla). Arriba debe decir USB@Port_#...: eso significa "
                        + "que NovaLCT encontró el procesador. Si no aparece, usa Detect Communication y revisa el cable USB.",
                List.of()));

        saDuJoErPasos.add(new SaDuJoErPasoNovaLct("Tarjeta emisora: resolución",
                "En la pestaña Tarjeta emisora fija la resolución de entrada igual a la de la pantalla "
                        + "(o la más cercana por encima) y frecuencia 60 Hz.",
                List.of("Resolución = " + saDuJoErR.resolucionX() + " x " + saDuJoErR.resolucionY(), "Frecuencia = 60 Hz")));

        if (saDuJoErM.getArchivoNovaLct() != null && !saDuJoErM.getArchivoNovaLct().isBlank()) {
            saDuJoErPasos.add(new SaDuJoErPasoNovaLct("Tarjeta receptora: cargar el archivo del módulo",
                    "Pestaña Receiving Card > Load from File y elige el archivo guardado para " + saDuJoErM.getNombre()
                            + " (ya tiene chip, escaneo y curva de color correctos). Luego Send to Receiving Card.",
                    List.of("Archivo = " + saDuJoErM.getArchivoNovaLct())));
        } else {
            saDuJoErPasos.add(new SaDuJoErPasoNovaLct("Tarjeta receptora: tipo de módulo",
                    "Pestaña Receiving Card > Smart Settings (ajuste inteligente). Consejo: cuando quede bien, usa "
                            + "Guardar en archivo y súbelo en Catálogo para este módulo; la próxima vez solo lo cargas.",
                    List.of("Chip = " + saDuJoErM.getChip(), "Píxeles del módulo = " + saDuJoErM.getPixelesX() + " x " + saDuJoErM.getPixelesY(),
                            "Escaneo = " + saDuJoErM.getEscaneo(),
                            "Módulos por gabinete = " + saDuJoErP.getModulosAncho() + " x " + saDuJoErP.getModulosAlto())));
        }

        saDuJoErPasos.add(new SaDuJoErPasoNovaLct("Tarjeta receptora: tamaño del gabinete",
                "Pestaña Screen Connection > Standard Screen. En Receiving Card Size escribe Width y Height y pulsa "
                        + "Apply to Entire (aplica el mismo tamaño a todos los gabinetes).",
                List.of("Ancho = " + saDuJoErR.gabinetePxX() + " px", "Alto = " + saDuJoErR.gabinetePxY() + " px")));

        List<String> saDuJoErConexion = new ArrayList<>();
        saDuJoErConexion.add("Columnas = " + saDuJoErR.columnas());
        saDuJoErConexion.add("Filas = " + saDuJoErR.filas());
        int[] saDuJoErPorPuerto = saDuJoErR.saDuJoErGabinetesPorPuerto();
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErPorPuerto.length; saDuJoErI++) {
            final int saDuJoErPuerto = saDuJoErI + 1;
            SaDuJoErGabinete saDuJoErInicio = saDuJoErR.recorrido().stream().filter(saDuJoErG -> saDuJoErG.puerto() == saDuJoErPuerto && saDuJoErG.orden() == 1)
                    .findFirst().orElseThrow();
            saDuJoErConexion.add("Puerto " + saDuJoErPuerto + " = " + saDuJoErPorPuerto[saDuJoErI] + " gabinetes, empieza en " + saDuJoErInicio.saDuJoErUbicacion());
        }
        saDuJoErPasos.add(new SaDuJoErPasoNovaLct("Conexión de pantalla",
                "Escribe Columns y Rows. Para cada puerto pulsa su número en Ethernet Port No. y haz clic en los "
                        + "gabinetes en el mismo orden del mapa (vista de frente). Puedes pulsar Read the Number para que "
                        + "NovaLCT cuente las receptoras de cada puerto y compararlo con esta lista."
                        + (saDuJoErP.saDuJoErPorPiezas() ? " Las casillas sin gabinete se dejan vacías (Set Blank)." : ""),
                saDuJoErConexion));

        saDuJoErPasos.add(new SaDuJoErPasoNovaLct("Send to HW y Save",
                "Pulsa Send to HW (abajo a la derecha), espera a que termine y luego Save. Si no guardas, "
                        + "la configuración se pierde al apagar.",
                List.of()));

        saDuJoErPasos.add(new SaDuJoErPasoNovaLct("Configurar la PC",
                "En Windows > Configuración de pantalla elige la salida que va a la emisora y ponla en "
                        + (saDuJoErR.resolucionX() <= 1920 && saDuJoErR.resolucionY() <= 1080 ? "1920 x 1080" : saDuJoErR.resolucionX() + " x " + saDuJoErR.resolucionY())
                        + ". En el reproductor (NovaStudio, VPlayer o el que uses) la ventana va en X=0, Y=0 con el "
                        + "tamaño de la pantalla.",
                List.of("Ventana de reproducción = " + saDuJoErR.resolucionX() + " x " + saDuJoErR.resolucionY() + " en 0,0")));

        saDuJoErPasos.add(new SaDuJoErPasoNovaLct("Brillo y respaldo",
                "En NovaLCT > Brillo ajusta el nivel (interior suele ir entre 20 % y 50 %, exterior de día al 100 %). "
                        + "Finalmente, en Conexión de pantalla usa Guardar en archivo para tener un respaldo (.scr).",
                List.of(saDuJoErM.getAmbiente() == SaDuJoErAmbiente.INTERIOR ? "Brillo sugerido = 30 %" : "Brillo sugerido = 100 % de día")));
        return saDuJoErPasos;
    }
}
