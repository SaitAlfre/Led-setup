# Prueba de la app Java en hardware real (Buscar tarjeta y Setear)

Objetivo: comprobar que **la app Java por sí sola** (sin Node, sin NovaLCT, sin internet) hace lo mismo
que los scripts probados el 13/11/2026 con la MCTRL300 y una MRV210 de 128×128.

## Reglas de seguridad (no cambian)

- Antes de empezar: respaldo de NovaLCT con **Guardar en archivo** (.scr). La app también guarda su propio respaldo.
- Prohibido: reset de fábrica, actualizar firmware, `sendNcpCabinetConfig`, `WriteSender_HWScreenData`.
- La app no toca brillo ni firmware. Solo escribe carga de receptora, área de puerto y posiciones X/Y.
- El guardado de la emisora **no se repite**: si no confirma, se apaga y enciende y se vuelve a buscar.
- **No** probar varias receptoras, zigzag ni figuras sin pedirlo antes: solo el 1×1 está probado.

## Preparación

1. Cierra NovaLCT (ocupa el mismo puerto COM).
2. Abre la app (`Iniciar con consola (si algo falla).bat` para ver errores, o `mvn javafx:run` en IntelliJ).
3. Crea un proyecto **1×1**: módulo P5 exterior, 2×4 módulos por gabinete (128×128 px),
   ancho 0,64 m, alto 0,64 m, emisora MCTRL300, receptora MRV210 (o la que tengas), rectangular.

## A. Buscar tarjeta (solo lectura)

1. Paso **1 Conectar** → elige el puerto (la CP210x sale primero, por ejemplo COM3) → **Buscar tarjeta**.
2. Debe decir: `MCTRL300 en COM3: 2 puertos, 1 receptora`, `Puerto 1: 1 × 128×128 px`, brillo 25.88 %.
3. Debe aparecer en verde: `Puerto 1: el proyecto tiene 1 gabinetes y respondieron 1 receptoras`.
4. Anota si tardó (normal: unos 5 s) y cualquier error tal cual.

## B. Setear (sin guardar)

1. Paso **3 Setear**: la vista previa debe decir `Puerto 1: área 128×128 en X 0, Y 0`, receptora 1 en X 0, Y 0;
   `Puerto 2: sin uso (área 0×0)`, y en verde "Es la configuración probada".
2. **Setear ahora** → lee el diálogo → **Sí, continuar**.
3. El registro debe terminar con `✔ Seteo aplicado y comprobado. Falta guardarlo en la tarjeta.`
4. Mira la pantalla con el patrón (paso 4) y confirma que la imagen está bien.
5. Anota la ruta del respaldo (`respaldos-tarjeta/respaldo-AAAAMMDD-HHMMSS.properties`).

## C. Guardar y comprobar persistencia

1. **Guardar en la tarjeta** → **Sí, continuar**.
2. Anota qué dice: `La emisora confirmó el guardado` **o** `NO confirmó… resultado incierto`. Ambos son válidos; no reintentes.
3. Apaga y enciende la pantalla y la emisora. Vuelve a **Buscar tarjeta** y confirma que sigue 1×1 en 0,0.

## D. Restaurar respaldo (opcional, reversible)

1. **Restaurar respaldo…** → elige el respaldo del punto B → confirma.
2. Debe quedar como antes de B. Si estaba bien, **Setear ahora** otra vez para volver al 1×1.
   (No guardes el estado restaurado si no lo necesitas.)

## Qué reportar a Claude

- Capturas de los pasos 1 y 3 y el texto completo del registro.
- Resultado de cada punto A–D (OK / error con el mensaje exacto).
- El archivo de respaldo `.properties` generado.
- Si la emisora confirmó o no el guardado y si persistió tras apagar.
