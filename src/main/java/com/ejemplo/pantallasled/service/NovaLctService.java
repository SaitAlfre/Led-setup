package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.exception.NegocioException;
import com.ejemplo.pantallasled.model.Ajuste;
import com.ejemplo.pantallasled.repository.AjusteRepository;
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
public class NovaLctService {

    static final String CLAVE_RUTA = "novalct.ruta";
    /** Carpeta (junto a la app) donde se guardan las copias de los archivos de NovaLCT. */
    public static final Path CARPETA = Paths.get("configuraciones");

    private final AjusteRepository ajustes;

    /** Ruta guardada o encontrada de NovaLCT.exe, si existe. */
    public Optional<Path> ruta() {
        Optional<Path> guardada = ajustes.findById(CLAVE_RUTA).map(Ajuste::getValor)
                .map(Paths::get).filter(Files::isRegularFile);
        if (guardada.isPresent()) {
            return guardada;
        }
        Optional<Path> encontrada = buscar();
        encontrada.ifPresent(this::guardarRuta);
        return encontrada;
    }

    public void guardarRuta(Path exe) {
        ajustes.save(new Ajuste(CLAVE_RUTA, exe.toAbsolutePath().toString()));
    }

    /** Busca NovaLCT en las carpetas donde normalmente se instala (solo Windows). */
    Optional<Path> buscar() {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            return Optional.empty();
        }
        List<String> raices = List.of(
                System.getenv().getOrDefault("ProgramFiles(x86)", "C:\\Program Files (x86)"),
                System.getenv().getOrDefault("ProgramFiles", "C:\\Program Files"),
                "C:\\", "D:\\", "D:\\Program Files (x86)", "D:\\Program Files",
                System.getProperty("user.home") + "\\Desktop");
        for (String raiz : raices) {
            Path r = Paths.get(raiz);
            if (!Files.isDirectory(r)) {
                continue;
            }
            // Solo se revisan las carpetas que se llaman "Nova..." (rapido, no recorre todo el disco)
            try (Stream<Path> carpetas = Files.list(r)) {
                for (Path c : carpetas.filter(Files::isDirectory)
                        .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).contains("nova")).toList()) {
                    try (Stream<Path> s = Files.find(c, 4, (p, at) -> at.isRegularFile()
                            && p.getFileName().toString().toLowerCase(Locale.ROOT).matches("novalct.*\\.exe"))) {
                        Optional<Path> exe = s.findFirst();
                        if (exe.isPresent()) {
                            log.info("NovaLCT encontrado en {}", exe.get());
                            return exe;
                        }
                    }
                }
            } catch (IOException | UncheckedIOException e) {
                // carpeta sin permiso: se sigue con la siguiente
            }
        }
        return Optional.empty();
    }

    public void abrir() {
        Path exe = ruta().orElseThrow(() -> new NegocioException(
                "No encontré NovaLCT. Usa \"Buscar NovaLCT.exe\" para indicarme dónde está."));
        try {
            new ProcessBuilder(exe.toString()).directory(exe.getParent().toFile()).start();
        } catch (IOException e) {
            throw new NegocioException("No se pudo abrir NovaLCT: " + e.getMessage());
        }
    }

    /** Copia el archivo .rcfgx/.scr a la carpeta de la app y devuelve la ruta de la copia. */
    public String guardarArchivo(File origen, String nombreModulo) {
        try {
            Path destino = CARPETA.resolve(nombreModulo.replaceAll("[^A-Za-z0-9._-]", "_"));
            Files.createDirectories(destino);
            Path copia = destino.resolve(origen.getName());
            Files.copy(origen.toPath(), copia, StandardCopyOption.REPLACE_EXISTING);
            return copia.toAbsolutePath().toString();
        } catch (IOException e) {
            throw new NegocioException("No se pudo copiar el archivo: " + e.getMessage());
        }
    }

    public File carpeta() {
        try {
            Files.createDirectories(CARPETA);
        } catch (IOException ignorado) {
            // si no se puede crear, se abre la carpeta actual
        }
        return CARPETA.toAbsolutePath().toFile();
    }
}
