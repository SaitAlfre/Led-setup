# Prueba 2: figura simulada con el único gabinete real

Hay un solo gabinete real (MRV210 de 128×128 en el puerto 1). La figura completa se arma en la
app, y ese gabinete hace de **una pieza de la figura**: la app escribe solo su receptora, con la
X/Y que le toca dentro de la figura. Los demás gabinetes son simulados y no se escriben.

**Qué demuestra:** que la app calcula bien la posición de cada gabinete dentro de la figura (lingotes,
centro, esquinas) y que la tarjeta muestra la parte correcta del video.
**Qué NO demuestra:** la cadena real de varias receptoras, ni el orden del cable entre gabinetes.

Requisito: la prueba 1 aprobada (el 1×1 funciona desde la app Java).

## Preparación

1. En **Mis proyectos**, abre el ejemplo **"Escenario con lingotes"**, con dos lingotes laterales (RI y LO) y un bloque central (Main).
   - Si no existe, dibuja uno en el paso 2 → Dibujar forma: dos lingotes de 1×5 a los lados y un centro de 6×4.
2. A la izquierda, cambia la emisora a **MCTRL300** y la receptora a **MRV210**, y pulsa Guardar.
3. Paso 1, **Buscar tarjeta**: debe decir 1 receptora y mostrar el aviso "Solo hay 1 gabinete conectado…".
4. En el PC, la salida de video que entra a la MCTRL300 debe tener al menos el tamaño de la figura (1280×640). La ventana del patrón (paso 4) tiene que quedar en esa salida, desde la esquina 0,0.

## Ejecución (repetir para 3 posiciones)

Prueba estas posiciones, una por vez:

- **a)** el primero del lingote derecho: P1-1;
- **b)** uno del centro: por ejemplo P1-13;
- **c)** el último del lingote izquierdo: P1-34.

Para cada una:

1. Paso 3: marca **"Simular la figura con el único gabinete real"** y elige el gabinete en la lista.
2. La vista previa debe decir:
   - Puerto 1: área 1280×640 en X 0, Y 0.
   - Una sola receptora: "= gabinete REAL", con su X/Y.
   - Puerto 2: sin uso.

   **Explícale al usuario lo que se va a escribir y espera su sí.**
3. Marca la casilla de configuración no probada y pulsa **Setear ahora**. **No guardes.**
4. Paso 4: muestra el patrón de números/recorrido a pantalla completa en la salida de la MCTRL300.
   - El gabinete físico debe mostrar **la etiqueta y el número de ese gabinete** (por ejemplo P1-13), completa y bien orientada.
   - Saca una foto de la pantalla LED y otra del monitor de la PC.
5. Anota si coincide.

## Al terminar

- Pulsa **Restaurar respaldo** y elige el primer respaldo de esta prueba, o vuelve a setear el proyecto 1×1 de la prueba 1. La tarjeta debe quedar en el 1×1 probado.
- No guardes en la tarjeta ningún estado de esta prueba, salvo que el usuario lo pida.

## Qué anotar

Para cada posición:

- el gabinete elegido;
- la X/Y de la vista previa;
- lo que mostró el gabinete físico (foto);
- el registro completo.
