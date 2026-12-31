# Contrato de interfaz: alarma, temporizador y cronómetro

**Spec**: [../spec.md](../spec.md) | **Datos**: [../data-model.md](../data-model.md)

Lo que la página promete a quien la usa, a quien la configura y a la app Android que la contiene.

## 1. Ajustes (`CONFIG`)

| Opción | Por defecto | Efecto |
| --- | --- | --- |
| `MINUTOS_POSPONER` | `10` | Minutos que espera una alarma pospuesta. Se limita a entre 1 y 60. |

Se reutilizan `FORMATO_24H` y `LUNES_PRIMERO`. Los demás límites de la spec (10 alarmas, 10 minutos sonando, 5 minutos de margen) son
constantes del código, no ajustes.

## 2. Capas

De abajo arriba. Las tres últimas ocupan toda la pantalla y son opacas, salvo la confirmación, que oscurece lo que tiene debajo.

| Capa | `z-index` | Estado |
| --- | --- | --- |
| Pantalla principal | - | Ya existe; gana la fila de indicadores |
| Atenuación nocturna `#noche` | 5 | Ya existe, sin cambios |
| Panel `#panel` | 10 | Ya existe; gana tres botones |
| Herramienta `#herr` | 20 | Nueva |
| Confirmación `#confirma` | 25 | Nueva; sustituye a `window.confirm` |
| Aviso `#aviso` | 30 | Nueva |

El aviso queda por encima de la atenuación, así que se ve con brillo normal sin tocar el modo noche (FR-017).

## 3. Pantalla principal

- Fila `#cuentas`, entre el reloj y el pie. Solo existe cuando tiene algo que mostrar; la foto cede ese espacio y nada se superpone.
- Indicadores, cada uno con icono SVG en línea, en este orden:

| Indicador | Cuándo | Texto de ejemplo | Al tocarlo |
| --- | --- | --- | --- |
| Aviso pendiente | Hay avisos `sin_atender` o `perdido` | `7:00 am · Sonó y nadie la atendió ✕` | Lo cierra |
| Alarma | Hay una alarma encendida | `Mañana 7:00 am` o `Pospuesta 7:10 am` | Abre Alarmas |
| Temporizador | En marcha o en pausa | `14:32` o `14:32 en pausa` | Abre Temporizador |
| Cronómetro | En marcha o en pausa | `0:12:05` o `0:12:05 en pausa` | Abre Cronómetro |

- Con varios avisos pendientes se muestra el más antiguo y cuántos más hay. El texto distingue los dos casos: "Sonó y nadie la atendió" y
  "No sonó: el portarretrato estaba apagado o cerrado". Para un temporizador desatendido: "El temporizador sonó y nadie lo atendió".
- Tocar un indicador no abre el panel.

## 4. Pantallas de herramienta

Comunes a las tres: título, botón "Cerrar" y ninguna acción que dependa de deslizar. Los botones miden al menos 10vh en horizontal y 10vw
en vertical, unos 9 mm en la tablet.

| Pantalla | Contenido | Acciones |
| --- | --- | --- |
| Alarmas | Lista por hora: hora, días, nombre, encendida o no, y posposición si la hay | Nueva, tocar para editar, encender o apagar, cancelar posposición, probar sonido |
| Editar alarma | Nombre arriba, hora grande, teclado, a. m./p. m. en 12 horas, siete días | Guardar, borrar (con confirmación), cancelar |
| Temporizador | Libre: teclado y 1, 5, 10, 15 y 30 min. En uso: tiempo restante grande | Iniciar, pausar, reanudar, cancelar, probar sonido |
| Cronómetro | Tiempo grande con décimas | Iniciar, pausar, reanudar, reiniciar (solo en pausa) |

- **Guardar** solo se habilita con una hora válida. Con 10 alarmas, "Nueva" se deshabilita y dice por qué.
- Al guardar o encender, la lista indica cuánto falta: "Sonará mañana, en 7 h 32 min" (FR-009).
- Si no se pudo guardar: "No se pudo guardar la alarma en este equipo" y la pantalla sigue abierta (FR-030).
- El temporizador acepta valores como 90 segundos y los convierte (1:30). Fuera de 1 s a 23:59:59, "Iniciar" se deshabilita.
- **Cierre automático**: 60 segundos sin toques, o 5 minutos si muestra una cuenta en marcha (FR-004). Una edición sin guardar se descarta.

## 5. Aviso

- Texto: "Alarma", la hora y el nombre, o "Terminó el tiempo" y la duración. Con varios, una línea por cada uno.
- Tamaño de la hora: 22vh en horizontal y 20vw en vertical. En la tablet son cifras de unos 13 mm, para leerlas a 2 metros (SC-006).

| Avisos sonando | Botones |
| --- | --- |
| Solo alarmas | Detener, Posponer N min |
| Solo el temporizador | Detener, Repetir |
| Ambos | Detener, Posponer N min |

- Los botones ignoran los toques del primer medio segundo, para que un aviso que aparece bajo el dedo no se detenga por accidente.
- Un toque fuera de los botones no hace nada, salvo reintentar el sonido si estaba bloqueado.
- Sin sonido: "No se pudo reproducir el sonido. Toca la pantalla para intentarlo." (FR-022).
- Lo que hubiera debajo, incluida una edición a medias, sigue ahí al terminar.

## 6. App Android

`PortarretratoApp` **no cambia**: sigue ofreciendo solo `estadoBateria()` y `configurarBateria()` (principio IV). `Principal` promete a la
página:

| Garantía | Cómo |
| --- | --- |
| El sonido no necesita un toque previo | `setMediaPlaybackRequiresUserGesture(false)` |
| Los botones de volumen ajustan el sonido del aviso | `setVolumeControlStream(AudioManager.STREAM_MUSIC)` |

La página ya no usa `confirm()`, así que `onJsConfirm` se elimina. `Principal` vuelve a ocultar la barra de navegación después de usar el teclado. En un navegador sin la app, todo funciona igual salvo la primera
garantía.
