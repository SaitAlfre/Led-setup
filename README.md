<p align="center">
  <img src="src/main/resources/icono.png" width="88" alt="Icono de LED Setup">
</p>

<h1 align="center">LED Setup</h1>

<p align="center">
  Asistente de escritorio para configurar pantallas LED con tarjetas <b>Novastar</b>.<br>
  Calcula la pantalla, dibuja el cableado y setea la tarjeta por USB, con una foto o a mano. <b>100 % sin internet.</b>
</p>

<p align="center">
  <a href="https://github.com/SaitAlfre/Led-setup/releases/latest"><img src="https://img.shields.io/github/v/release/SaitAlfre/Led-setup?label=versi%C3%B3n&color=2ea44f" alt="Versión"></a>
  <a href="https://github.com/SaitAlfre/Led-setup/releases"><img src="https://img.shields.io/github/downloads/SaitAlfre/Led-setup/total?label=descargas&color=blue" alt="Descargas"></a>
  <img src="https://img.shields.io/badge/Windows-10%20%7C%2011-0078D6?logo=windows&logoColor=white" alt="Windows 10 y 11">
  <img src="https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white" alt="Java 17">
  <img src="https://img.shields.io/badge/JavaFX-21-4B7BEC" alt="JavaFX 21">
  <img src="https://img.shields.io/badge/Spring%20Boot-3.3-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot 3.3">
  <a href="LICENSE"><img src="https://img.shields.io/badge/licencia-derechos%20reservados-lightgrey" alt="Licencia"></a>
</p>

<p align="center">
  <a href="https://github.com/SaitAlfre/Led-setup/releases/latest/download/LED-Setup-Windows-Instalador.exe"><b>⬇️ Descargar para Windows</b></a>
  &nbsp;·&nbsp;
  <a href="docs/MANUAL.md">Manual de uso</a>
  &nbsp;·&nbsp;
  <a href="https://github.com/SaitAlfre/Led-setup/releases">Novedades</a>
</p>

<p align="center">
  <img src="capturas/1-cableado.png" width="860" alt="Mapa de cableado con un color por puerto">
</p>

## Descargar

| Sistema | Descarga | Tamaño | Cómo se usa |
|---|---|---|---|
| **Windows 10/11 (64 bits)** | [**LED-Setup-Windows-Instalador.exe**](https://github.com/SaitAlfre/Led-setup/releases/latest/download/LED-Setup-Windows-Instalador.exe) | ~190 MB | Ábrelo y sigue los pasos. No pide permisos de administrador y crea el acceso directo. |
| **Windows portable** | [**LED-Setup-Windows-Portable.zip**](https://github.com/SaitAlfre/Led-setup/releases/latest/download/LED-Setup-Windows-Portable.zip) | ~210 MB | Descomprime la carpeta (por ejemplo en una USB) y abre **LED Setup.exe**. |

- **Java ya viene incluido.** No hay que instalar Java, Maven ni nada más.
- **Funciona sin internet.** Los proyectos y el catálogo se guardan en `led-setup.db`, dentro de la carpeta de la app.
- Si Windows muestra «Windows protegió su PC», pulsa **Más información → Ejecutar de todos modos**. Aparece
  porque el instalador no tiene firma digital de pago.
- Todas las versiones anteriores están en [Releases](https://github.com/SaitAlfre/Led-setup/releases).

## Qué hace

- 🧮 **Calcula al instante** la resolución, los gabinetes, los puertos, la carga de cada puerto, el consumo y la corriente
  a partir del módulo (P2.5, P3, P4, P5, P10…), la medida y la tarjeta emisora.
- 🔀 **Dibuja el cableado** en zigzag con un color por puerto, también para pantallas con forma (lingotes, escalones, V o W),
  y avisa de los errores antes de ir a la obra.
- 🔌 **Habla con la tarjeta Novastar por USB**, sin NovaLCT: la busca, la lee y la setea con respaldo, relectura y vuelta atrás.
- 📷 **Setea con una foto**: numera cada gabinete con una marca, la cámara la lee (OpenCV, sin internet) y arma el mapa sola.
- 🛠️ **Diagnostica fallas**: con un patrón en la pantalla LED dice si el problema es de red, de energía o de configuración.
- 📄 **Exporta** un informe HTML, el mapa en PNG, las receptoras en CSV y el mapa y los *slices* para **Resolume**.

## Cómo se usa

| 1. Conectar | 2. Setear con foto o a mano | 3. Verificar |
|---|---|---|
| ![Conectar](capturas/0-ventana-principal.png) | ![Setear](capturas/b2-setear-directo.png) | ![Verificar](capturas/11-diagnostico.png) |
| Conecta el procesador por USB y pulsa **Buscar**. Solo lee la tarjeta, no cambia nada. | Con una foto de la pantalla o eligiendo el rango a mano. Se prueba en RAM y se **guarda** aparte. | Patrón de números en la pantalla LED y diagnóstico de fallas gabinete por gabinete. |

El paso a paso completo está en el **[Manual de uso](docs/MANUAL.md)**.

## Capturas

| Forma y piezas | Pasos en NovaLCT | Energía y materiales |
|---|---|---|
| ![Piezas](capturas/19-forma-piezas.png) | ![NovaLCT](capturas/2-pasos-novalct.png) | ![Energía](capturas/4-energia-materiales.png) |

| Revisión con errores | Mis proyectos | Mapa para Resolume |
|---|---|---|
| ![Errores](capturas/5-revision-con-errores.png) | ![Proyectos](capturas/6-mis-proyectos.png) | ![Resolume](capturas/16-resolume.png) |

## Documentación

- 📘 [Manual de uso](docs/MANUAL.md): ventanas, cálculos, conexión con la tarjeta, cámara y arquitectura.
- 🔧 [Prueba en hardware real](docs/PRUEBA-JAVA-EN-HARDWARE.md)
- 🧩 [Figura simulada con un solo gabinete](docs/2-FIGURA-SIMULADA-CON-1-GABINETE.md)

## Compilar desde el código

Requisitos: **JDK 17 o superior** (probado con JDK 21) y Maven (o el `mvnw` incluido).

```bash
mvn clean javafx:run      # ejecutar la app
mvn test                  # 124 pruebas unitarias y de integración
```

Para generar el instalador `.exe` y el `.zip` portable (con Java incluido) se necesita además
[Inno Setup 6](https://jrsoftware.org/isinfo.php):

```powershell
powershell -ExecutionPolicy Bypass -File instalador\construir.ps1
```

Los archivos quedan en `target\instalador\`.

## Tecnologías

Java 17 · JavaFX 21 + [AtlantaFX](https://github.com/mkpaz/atlantafx) · Spring Boot 3.3 · Spring Data JPA + SQLite ·
OpenCV 4.9 · jSerialComm · Lombok · JUnit 5. Arquitectura en capas: **vista FXML → controller → service → repository → SQLite**.

## Autores

Equipo **SaDuJoEr**:

- Sait Alfredo Gutierrez Velasquez
- Dubcek Leonel Quispe Vilca
- Jhosue Daniel Medina Paye
- Erick Maycol Quispe Valencia

## Licencia

© 2026 Equipo SaDuJoEr. **Todos los derechos reservados.** Se puede ver el código y usar las versiones publicadas,
pero no copiarlo, modificarlo ni distribuirlo sin autorización de los autores. Consulta el archivo [LICENSE](LICENSE).
