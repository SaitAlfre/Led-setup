# LED Setup (Java · Spring Boot + JavaFX)

Asistente de escritorio para configurar pantallas LED con tarjetas **Novastar**.
Eliges el módulo (P2.5, P3, P4, P5, P10…), la medida y la tarjeta emisora, y la app
calcula al instante la resolución, los gabinetes, los puertos y el consumo, dibuja el
cableado en zigzag con un color por puerto y te da los pasos para **NovaLCT** con los
valores listos para copiar.

**Funciona 100 % sin internet:** los cálculos son locales y los proyectos y el catálogo
se guardan en un archivo SQLite (`led-setup.db`) en tu PC.

![Asistente](capturas/a2-forma-mapa.png)

## Cómo ejecutarla

### Opción 1: versión portable (sin IntelliJ, sin Maven, sin internet)

Descomprime `LED-Setup-portable-windows.zip` y haz doble clic en **Iniciar LED Setup.bat**.
Solo necesita Java 17 o superior instalado (sirve el JDK que ya usas).

### Opción 2: en IntelliJ (igual que el proyecto anterior)

Requisitos: **JDK 17 o superior** (probado con JDK 21) y Maven (o el `mvnw` incluido).

Abre la carpeta, recarga Maven y ejecuta **Maven > Plugins > javafx > javafx:run**.
El proyecto viene configurado con JDK 21 (`.idea/misc.xml`); si IntelliJ no lo encuentra,
elígelo en *File > Project Structure > SDK*.

```bash
mvn clean javafx:run       # ejecutar
mvn test                   # 25 pruebas (unitarias y de integración)
```

> La **primera vez** Maven descarga las librerías (necesita internet una sola vez).
> Después todo funciona sin conexión. Para compilar sin internet usa `mvn -o javafx:run`.

## Cómo se usa: ventana simple

Al abrir se ve casi solo botones, como en NovaLCT. Solo el paso que toca va en azul.

1. **Conectar**: **Buscar tarjeta** (no cambia la pantalla; ver abajo). Al encontrarla se encienden los otros dos
   botones y aparecen en grande: **Setear con foto** y **Setear a mano**.
2. **Setear con foto**: si la tarjeta coincide con una pantalla conocida, **Setear esta pantalla**. Si no:
   **1 Numerar → 2 Abrir foto → 3 Setear mapa → mirar el LED → 4 Guardar**. Gris, webcam y destello están en
   **Opciones**; «Colocar a mano» aparece solo si falta algún gabinete.
3. **Setear a mano**: viene lleno con lo que leyó Buscar; se cambia el rango (gabinetes a lo ancho y alto, píxeles,
   cable y dónde empieza) y se pulsa **Setear** (RAM) y luego **Guardar**. Lo que se escribe está en **Detalles** y
   en la confirmación.

**Modo completo…** (abajo a la izquierda) abre en otra ventana todo lo de antes: el asistente de 4 pasos, Mis
proyectos, Catálogo y Ayuda. Desde su paso 3, **Setear este proyecto…** lleva la forma del proyecto a «Setear a mano».

## Modo completo: asistente de 4 pasos

A la izquierda pones los datos de tu pantalla (módulo, módulos por gabinete, emisora y receptora).
A la derecha sigues los pasos con **Siguiente**:

1. **Conectar**: la búsqueda se hace en la ventana simple («Ir a Conectar»). **Buscar tarjeta** no cambia la pantalla: envía la orden de descubrimiento de emisoras (`0x01000000 = 00`) y luego lee emisora, puertos, receptoras por puerto, carga, brillo y señal, y lo compara con tu proyecto. No escribe áreas, X/Y ni brillo y no guarda.
2. **Forma**: mapa de cableado y, para lingotes o figuras, **Dibujar forma**.
3. **Setear**: **Setear este proyecto…** lleva la forma a «Setear a mano» de la ventana simple, donde se ve exactamente lo que se escribirá, se confirma y se setea directo (respaldo, relectura y vuelta atrás); **Guardar en la tarjeta** es un botón aparte. Debajo sigue la alternativa manual con NovaLCT.
4. **Verificar**: patrón en la pantalla LED y diagnóstico de fallas.

Receptoras y Materiales quedan como pestañas extra; cliente, voltaje y notas en "Más datos".

## Qué hace

| Pestaña | Contenido |
|---|---|
| **Diseñar pantalla** | Formulario a la izquierda; a la derecha 6 indicadores (resolución, medida real, gabinetes, puertos, consumo, corriente) que se recalculan con cada tecla. |
| · Forma y piezas | Para pantallas que no son un rectángulo: pantalla general + lingotes, escalones, V o W. Dibujas cada pieza con el ratón (o plantilla **Pantalla + 2 lingotes** / **Escalera**), eliges la esquina por donde entra el cable (clic derecho) y ordenas la lista como pasa el cable. Cada gabinete se pinta con el color de su puerto, así se ve dónde se corta. |
| · Cableado | Mapa con un color por puerto, flechas en el orden del cable, círculo blanco donde entra el cable, botón **Ver desde atrás** (como lo ve el técnico al conectar). Al pasar el ratón muestra la X e Y de cada gabinete. Columna **Revisión** con errores (rojo), avisos (amarillo) y lo que está bien (verde). |
| · Pasos en NovaLCT | Arriba: detecta si **NovaLCT está instalado** y lo abre con un botón; carpeta con los archivos `.rcfgx` guardados por módulo; y el **robot experimental** que escribe los valores en NovaLCT con el teclado (5 s para hacer clic en el primer campo, luego escribe y pasa con Tab). Abajo: 9 pasos con los valores exactos (chip, escaneo, tamaño de receptora, filas/columnas, puerto por puerto). Cada valor se copia con un clic. |
| · Receptoras | Tabla con puerto, orden, columna, fila, X, Y, ancho y alto de cada tarjeta receptora (para la configuración compleja de NovaLCT). |
| · Prueba de fallas | Primero confirmas los requisitos (NovaLCT instalado, pantalla encendida, cableado según el mapa, PC enviando video). Luego la app pone en la pantalla LED un **patrón de números**, un **recorrido gabinete por gabinete** (en el orden del cable) o colores sólidos. Marcas en el mapa qué gabinete se ve apagado o con colores raros y la app dice si es **falla de red** (cable o receptora donde se corta la señal), **falla de energía** (fuente o breaker de un gabinete) o **configuración** (archivo del módulo). |
| · Energía y materiales | Área, píxeles, módulos, receptoras, cables de red, fuentes 5 V, consumo máximo y promedio, corriente, circuitos de 16 A, kWh en 8 h, peso, distancia de visión, brillo. |
| **Mis proyectos** | Lista con buscador; abrir (doble clic), duplicar y eliminar. |
| **Catálogo** | CRUD de módulos, tarjetas emisoras y tarjetas receptoras. Cada módulo puede llevar su archivo de NovaLCT (`.rcfgx`); la app lo copia a la carpeta `configuraciones` y la guía dice "cargar desde archivo". Si cambias un valor, todos los cálculos se actualizan. |
| **Ayuda** | Cómo se usa, qué hace y qué no, y glosario (pitch, escaneo, gabinete…). |

**Exportar:** informe completo en HTML (se abre sin internet en el navegador y se imprime o
guarda como PDF), imagen PNG del mapa, tabla de receptoras en CSV para Excel, **mapa para
Resolume** (PNG del tamaño exacto de la pantalla, 1 píxel = 1 LED, con cada gabinete numerado y cada
pieza marcada en amarillo) y **slices para Resolume** (texto con el nombre, X, Y, ancho y alto de cada
pieza, listo para escribir en *Advanced Output*).

**Ejemplo P5 128×128:** el proyecto "Pantalla P5 evento" usa módulos P5 de 320×160 mm (64×32 px)
en gabinetes de 2×4 módulos = 640×640 mm = **128×128 px por receptora**, que es lo que se escribe en NovaLCT.

### Reglas de cálculo

- Gabinetes = medida pedida ÷ medida del gabinete, redondeado al más cercano (avisa si la medida real difiere más de 5 cm).
- Cada puerto gigabit carga hasta **650 000 píxeles** (editable en `application.properties`).
- Los puertos toman **columnas (o filas) completas** y la carga se reparte parejo; cada puerto vuelve a empezar desde la esquina elegida. Si una columna no entra en un puerto, el zigzag se corta en partes iguales.
- **Pantallas por piezas:** dentro de cada pieza el cable hace zigzag desde la esquina que eliges; las piezas se recorren en el orden de la lista. Un puerto toma **piezas completas** mientras entren; si la siguiente no entra, empieza un puerto nuevo; solo una pieza más grande que un puerto se corta en partes iguales. Avisa si dos piezas se enciman.
- Revisa: puertos de la emisora, capacidad total y ancho/alto máximo de la emisora, tamaño máximo de la receptora, puerto por encima del 95 % y si **entra en un procesador de 1920×1080** (y cuántos gabinetes caben como máximo).
- Diagnóstico de fallas: la señal va de la emisora al gabinete 1 de cada puerto y cada receptora la pasa al siguiente. Si desde un gabinete en adelante todo está apagado, la señal se corta ahí (red). Si uno está apagado pero los siguientes encienden, la señal pasó: es energía. Colores raros = configuración de la receptora.
- Fuentes de 5 V 40 A (200 W) cargadas al 80 %; circuitos de 16 A al 80 %.

## Qué se puede hacer con la tarjeta Novastar (y qué no)

- **Sí:** calcular todo lo que se escribe en NovaLCT, dibujar el cableado, avisar errores antes de ir a la obra y generar el informe.
- **Sí, directo por USB (nuevo):** la app habla con la emisora con **jSerialComm** (115200 baudios, 8N1), sin NovaLCT, sin Node y sin internet. El protocolo se portó a Java desde la librería abierta `@novastar/codec` (MIT, no oficial), y la secuencia es la que se probó en hardware real el 13/11/2026 (MCTRL300 + una MRV210 de 128×128).
- **Qué escribe "Setear":** carga de cada receptora (solo si cambia), área de cada puerto (ancho, alto, X, Y) y la tabla de posiciones X/Y de las receptoras (X primero y después Y, 2 bytes cada uno, relativos al inicio del puerto). **No** toca brillo ni firmware, **no** hace reset de fábrica y **no** escribe el dibujo de NovaLCT (puede seguir mostrando el anterior).
- **Seguridad:** antes de escribir vuelve a leer la tarjeta y guarda un respaldo en `respaldos-tarjeta/`; después relee y, si algo no coincide, vuelve al estado anterior. Guardar en la memoria de la tarjeta es un paso aparte. Si la emisora no confirma el guardado (en la prueba real no confirmó, pero sí quedó guardado), la app lo marca como **incierto**, **no lo repite** y pide apagar, encender y volver a buscar.
- **Simular la figura (con 1 solo gabinete):** si solo responde una receptora y el proyecto tiene varios gabinetes, en «Setear a mano» eliges cuál gabinete de la figura es el real; la app setea solo ese, con el área de toda la figura y su X/Y, para que muestre su parte del video. Comprueba posiciones dentro de la figura, no la cadena real de varias receptoras.
- **Probado en hardware:** 1 receptora en el puerto 1. **Pendiente de prueba:** varias receptoras, zigzag entre ellas, varios puertos y figuras; la app pide una casilla de confirmación extra para esos casos.
- Además quedan dos caminos manuales: **cargar los archivos que NovaLCT mismo guardó** (configuras el P5 bien una vez y queda para siempre) y un **robot experimental** que solo escribe con el teclado los valores en los campos que tú eliges; tú revisas y pulsas Enviar. No hace clics a ciegas ni crea archivos de NovaLCT inventados.
- **Resolume:** el archivo de Advanced Output no tiene formato publicado. Con un preset guardado desde tu Resolume se puede agregar la exportación directa de slices.

Los valores del catálogo son **típicos de fichas técnicas**; cada proveedor varía un poco,
por eso todo se puede editar en *Catálogo*.

## Detectar con cámara (seteo sin dibujar, 100 % sin internet)

La tarjeta sabe por el cable **cuántas** receptoras hay en cada puerto, en qué **orden** y de qué tamaño, pero no
**dónde** está cada gabinete. La app lo averigua con una foto:

1. **Numerar**: con respaldo y solo en RAM, pone un mapa temporal donde cada receptora muestra un pedazo distinto
   del video, y dibuja ahí «P:01 #009» y una **marca ArUco** (un código tipo QR) única. Las marcas van en gris (no
   blanco a tope) para que la cámara no se encandile.
2. **Fotos**: ráfaga con la webcam (5 fotos con distinto gris) o fotos del celular, una o varias, en cualquier orden.
3. **Análisis** (OpenCV dentro del .jar, sin internet ni entrenamiento, menos de 1 s por foto): encuentra las marcas,
   corrige la perspectiva, separa paredes, une fotos que se cruzan y arma la cuadrícula. El orden del cable lo da la
   tarjeta, así que el zigzag sale solo.
4. **Faltantes**: **destello** (con la webcam quieta, enciende solo ese gabinete y ve dónde se prendió) o **a mano**
   (clic en su lugar).
5. **3 Setear mapa** en RAM (mismas guardas: 650 000 px por puerto, relectura, vuelta atrás), mirar el LED (cada
   gabinete muestra su número en su lugar) y **Guardar** aparte.
6. **Recordar pantalla**: la próxima vez, si la huella de la tarjeta coincide, se setea sin numerar ni foto.

Todo lo que muestra el panel de la cámara (nombre de cada foto, marcas leídas, tiempo de análisis, errores, avisos
y faltantes) queda también en `registros/led-setup.log` con el prefijo `[Cámara]`.

Las marcas leídas con forma imposible (lado corto menor que 0,45 del largo; en fotos reales fueron lecturas falsas
diminutas de la textura del LED) se nombran en el registro como «descartadas por forma deformada» y no se usan.

Límites: gabinetes del mismo tamaño, no girados; la cámara tiene que ver las marcas. Probado con fotos simuladas
(perspectiva, desenfoque, píxeles LED, sol, dos paredes, varias fotos) y tarjeta simulada. **En hardware real
(19/11/2026), con una MCTRL300 y un solo gabinete P5 128×128:** Numerar → foto real del celular → 1 de 1 → Setear
mapa → Recordar pantalla → Setear esta pantalla, todo con los botones de la app. Prueba 5 (19/11): grises 170, 120,
90 y 255 dan 1 de 1; pantalla recordada tras reabrir la app; Cancelar y restaurar; original tras reiniciar el
hardware. Falta en hardware: webcam, destello, zigzag, varios gabinetes y dos puertos ocupados (necesitan más
gabinetes) y fotos con distancia, ángulo y luz medidos.

## Arquitectura (igual que el proyecto del profesor)

```
src/main/java/com/ejemplo/pantallasled/
├── SaDuJoErLauncher.java                 Punto de entrada (main)
├── SaDuJoErJavaFxApplication.java        Arranca Spring y carga main-view.fxml con controladores de Spring
├── SaDuJoErLedSetupApplication.java      @SpringBootApplication
├── model/        Entidades JPA: Modulo, TarjetaEmisora, TarjetaReceptora, Proyecto
│                 Enums: Ambiente, SentidoCableado, Esquina, NivelAlerta
│                 Records de resultado: ResultadoPantalla, Gabinete, Alerta, PasoNovaLct
│                 PantallaGuardada (pantallas detectadas con la cámara)
├── repository/   Interfaces JpaRepository
├── service/      CalculadoraPantalla, RecorridoCableado (zigzag y puertos), GuiaNovaLct,
│                 ProyectoService, CatalogoService, ExportadorService, Validacion, ParametrosTecnicos,
│                 DiagnosticoFallas (red / energía / configuración), NovaLctService (buscar y abrir NovaLCT),
│                 TarjetaNovastarService (buscar, planificar, setear, guardar, restaurar)
├── controller/   MainController, DisenadorController, ProyectosController, CatalogoController,
│                 PruebaFallasController, NovaLctController,
│                 ConexionTarjetaController (Buscar tarjeta), SeteoTarjetaController (Setear),
│                 CamaraController (Detectar con cámara)
├── camara/       PlanNumeracion, DibujoPatron (marcas ArUco), DetectorMarcas (OpenCV), AnalizadorFotos
│                 (paredes, perspectiva, varias fotos), Destello, MapaDesdeCeldas, CamaraWeb,
│                 PantallasGuardadasService (pantallas ya armadas)
├── novastar/     Protocolo Novastar en Java: PaqueteNovastar (trama + suma), DecodificadorNovastar,
│                 ConexionNovastar (serie, trozos de 256, timeouts), Direcciones, SesionNovastar,
│                 PuertoSerial (jSerialComm), ModelosEmisora
├── tarjeta/      InfoTarjeta, PlanSeteo, ResultadoSeteo, RespaldoTarjeta
├── ui/           MapaCableado (Canvas), VentanaPatron (patrón de prueba a pantalla completa),
│                 VentanaNumeracion (numeración de la cámara en el monitor de la emisora),
│                 EscritorTeclado (robot), Notificador, EstadoSesion, Spinners, Formatos,
│                 ColoresPuerto, AbridorArchivos
├── config/       CatalogoInicial (módulos, emisoras, receptoras y 2 proyectos de ejemplo)
└── exception/    NegocioException

src/main/resources/
├── application.properties   SQLite, JPA y valores técnicos (650 000 px por puerto, fuente de 200 W)
├── view/*.fxml              main, disenador, prueba-fallas, novalct-acciones, tarjeta-conexion,
│                            tarjeta-seteo, proyectos, catalogo, ayuda
└── css/app.css
```

Flujo: **vista FXML → controller → service → repository → SQLite**.
Los cálculos (`CalculadoraPantalla`) no tocan la base de datos: son funciones puras, por eso
responden al instante y se prueban fácil (`src/test`).

## Capturas

| Buscar tarjeta (paso 1, con tarjeta simulada) | Setear directo (paso 3) |
|---|---|
| ![Buscar](capturas/b1-buscar-tarjeta.png) | ![Setear](capturas/b2-setear-directo.png) |

| Vista desde atrás | Pasos en NovaLCT |
|---|---|
| ![Atrás](capturas/1b-desde-atras.png) | ![NovaLCT](capturas/2-pasos-novalct.png) |

| Revisión con errores | Energía y materiales |
|---|---|
| ![Errores](capturas/5-revision-con-errores.png) | ![Energía](capturas/4-energia-materiales.png) |

| Mis proyectos | Catálogo |
|---|---|
| ![Proyectos](capturas/6-mis-proyectos.png) | ![Catálogo](capturas/7-catalogo.png) |

| Prueba de fallas | Patrón en la pantalla LED |
|---|---|
| ![Diagnóstico](capturas/11-diagnostico.png) | ![Patrón](capturas/12-patron-numeros.png) |

| Forma y piezas (lingotes) | Cableado por piezas |
|---|---|
| ![Piezas](capturas/19-forma-piezas.png) | ![Cableado piezas](capturas/21-cableado-con-pieza-nueva.png) |

| NovaLCT y robot | Mapa para Resolume |
|---|---|
| ![Robot](capturas/15-pasos-robot.png) | ![Resolume](capturas/16-resolume.png) |

## Ideas para los siguientes avances

- Exportar directo el preset de Advanced Output de Resolume (necesita un preset de ejemplo).
- Modo aprender: NovaLCT muestra un número por receptora y tú tocas en el mapa dónde lo ves (para pantallas que nadie dibujó).
- Probar en hardware varias receptoras en zigzag, varios puertos y figuras (hoy solo 1 receptora está probada).
- Escribir también el dibujo de NovaLCT (mapa lógico) para que NovaLCT muestre lo mismo que la tarjeta.
- Instalador `.exe` con Java incluido (jpackage) para PCs sin Java.
- Mapa de cableado de energía (qué gabinetes van en cada circuito).
- Presupuesto: precio por módulo, receptora y fuente.
