package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.exception.SaDuJoErNegocioException;
import com.ejemplo.pantallasled.model.SaDuJoErAjuste;
import com.ejemplo.pantallasled.repository.SaDuJoErAjusteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Todo lo relacionado con NovaLCT que se puede hacer sin el SDK de Novastar:
 * encontrar el programa instalado, abrirlo y guardar los archivos de configuracion por modulo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SaDuJoErNovaLctService {

    static final String CLAVE_RUTA = "novalct.ruta";
    /** Carpeta (junto a la app) donde se guardan las copias de los archivos de NovaLCT. */
    public static final Path CARPETA = Paths.get("configuraciones");

    private final SaDuJoErAjusteRepository ajustes;

    /** Ruta guardada o encontrada de NovaLCT.exe, si existe. */
    public Optional<Path> saDuJoErRuta() {
        Optional<Path> saDuJoErGuardada = ajustes.findById(CLAVE_RUTA).map(SaDuJoErAjuste::getValor)
                .map(Paths::get).filter(Files::isRegularFile);
        if (saDuJoErGuardada.isPresent()) {
            return saDuJoErGuardada;
        }
        Optional<Path> saDuJoErEncontrada = saDuJoErBuscar();
        saDuJoErEncontrada.ifPresent(this::saDuJoErGuardarRuta);
        return saDuJoErEncontrada;
    }

    public void saDuJoErGuardarRuta(Path saDuJoErExe) {
        ajustes.save(new SaDuJoErAjuste(CLAVE_RUTA, saDuJoErExe.toAbsolutePath().toString()));
    }

    /** Busca NovaLCT en las carpetas donde normalmente se instala (solo Windows). */
    Optional<Path> saDuJoErBuscar() {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            return Optional.empty();
        }
        List<String> saDuJoErRaices = List.of(
                System.getenv().getOrDefault("ProgramFiles(x86)", "C:\\Program Files (x86)"),
                System.getenv().getOrDefault("ProgramFiles", "C:\\Program Files"),
                "C:\\", "D:\\", "D:\\Program Files (x86)", "D:\\Program Files",
                System.getProperty("user.home") + "\\Desktop");
        for (String saDuJoErRaiz : saDuJoErRaices) {
            Path saDuJoErR = Paths.get(saDuJoErRaiz);
            if (!Files.isDirectory(saDuJoErR)) {
                continue;
            }
            // Solo se revisan las carpetas que se llaman "Nova..." (rapido, no recorre todo el disco)
            try (Stream<Path> saDuJoErCarpetas = Files.list(saDuJoErR)) {
                for (Path saDuJoErC : saDuJoErCarpetas.filter(Files::isDirectory)
                        .filter(saDuJoErP -> saDuJoErP.getFileName().toString().toLowerCase(Locale.ROOT).contains("nova")).toList()) {
                    try (Stream<Path> saDuJoErS = Files.find(saDuJoErC, 4, (saDuJoErP, saDuJoErAt) -> saDuJoErAt.isRegularFile()
                            && saDuJoErP.getFileName().toString().toLowerCase(Locale.ROOT).matches("novalct.*\\.exe"))) {
                        Optional<Path> saDuJoErExe = saDuJoErS.findFirst();
                        if (saDuJoErExe.isPresent()) {
                            log.info("NovaLCT encontrado en {}", saDuJoErExe.get());
                            return saDuJoErExe;
                        }
                    }
                }
            } catch (IOException | UncheckedIOException saDuJoErE) {
                // carpeta sin permiso: se sigue con la siguiente
            }
        }
        return Optional.empty();
    }

    public void saDuJoErAbrir() {
        Path saDuJoErExe = saDuJoErRuta().orElseThrow(() -> new SaDuJoErNegocioException(
                "No encontré NovaLCT. Usa \"Buscar NovaLCT.exe\" para indicarme dónde está."));
        try {
            new ProcessBuilder(saDuJoErExe.toString()).directory(saDuJoErExe.getParent().toFile()).start();
        } catch (IOException saDuJoErE) {
            throw new SaDuJoErNegocioException("No se pudo abrir NovaLCT: " + saDuJoErE.getMessage());
        }
    }

    /** Copia el archivo .rcfgx/.scr a la carpeta de la app y devuelve la ruta de la copia. */
    public String saDuJoErGuardarArchivo(File saDuJoErOrigen, String saDuJoErNombreModulo) {
        try {
            Path saDuJoErDestino = CARPETA.resolve(saDuJoErNombreModulo.replaceAll("[^A-Za-z0-9._-]", "_"));
            Files.createDirectories(saDuJoErDestino);
            Path saDuJoErCopia = saDuJoErDestino.resolve(saDuJoErOrigen.getName());
            Files.copy(saDuJoErOrigen.toPath(), saDuJoErCopia, StandardCopyOption.REPLACE_EXISTING);
            return saDuJoErCopia.toAbsolutePath().toString();
        } catch (IOException saDuJoErE) {
            throw new SaDuJoErNegocioException("No se pudo copiar el archivo: " + saDuJoErE.getMessage());
        }
    }

    public File saDuJoErCarpeta() {
        try {
            Files.createDirectories(CARPETA);
        } catch (IOException saDuJoErIgnorado) {
            // si no se puede crear, se abre la carpeta actual
        }
        return CARPETA.toAbsolutePath().toFile();
    }
}
