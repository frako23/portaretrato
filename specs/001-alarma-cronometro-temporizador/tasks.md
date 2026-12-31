---

description: "Lista de tareas: alarma, temporizador y cronómetro"
---

# Tasks: Alarma, temporizador y cronómetro

**Input**: Design documents from `/specs/001-alarma-cronometro-temporizador/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md),
[contracts/interfaz.md](contracts/interfaz.md), [quickstart.md](quickstart.md)

**Tests**: la spec no pide pruebas automáticas y la constitución (principio VI) indica verificar la página a mano. Cada fase termina con una
tarea de verificación basada en `quickstart.md`.

**Organization**: por historia de usuario. El sonido, el aviso y el teclado numérico están en la base común porque los usan dos historias.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: puede hacerse en paralelo (otro archivo y sin depender de tareas pendientes)
- **[Story]**: historia de `spec.md` a la que pertenece (US1, US2, US3)
- **(tablet)**: necesita la tablet conectada por USB. Si no está a mano, se deja sin marcar, se sigue con la próxima tarea y se anota como
  pendiente en la entrega

## Reglas para todas las tareas de `index.html`

- ES5: `var` y funciones normales. Nombres, comentarios y textos en español. Sin librerías ni archivos nuevos.
- CSS con y sin prefijo `-webkit-`, sin `gap`, `grid` ni `inset`. Tamaños en `vh`, `vw` o `%`, con su variante en
  `@media (orientation: portrait)`.
- Textos de la persona siempre con `textContent`. No usar `alert`, `confirm`, `prompt` ni `<input type="time">`.
- El código nuevo va en una sección propia, `Alarma, temporizador y cronómetro`, entre "Panel de ajustes" y "Google Calendar".

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: comprobar el punto de partida y despejar la incógnita de la tablet

- [X] T001 Ejecutar las comprobaciones de `specs/001-alarma-cronometro-temporizador/quickstart.md` §2 sobre el código actual: el JavaScript de `index.html` es ES5 y `android/` compila con sus pruebas en verde. La búsqueda de diálogos debe encontrar exactamente dos `window.confirm`, que elimina T004
- [X] T002 [P] (tablet) Leer la versión de WebView con el comando de `quickstart.md` §1 y anotarla, como medida, al inicio de `specs/001-alarma-cronometro-temporizador/research.md`. Si es 88 o mayor, indicar que aplica el límite de su punto 5

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: quitar lo que impediría un aviso fiable y construir lo que comparten las historias

**⚠️ CRITICAL**: ninguna historia puede empezar hasta terminar esta fase, salvo las tareas marcadas (tablet)

- [X] T003 En `index.html`, añadir `MINUTOS_POSPONER: 10` a `CONFIG` con su comentario (se limita a entre 1 y 60 al usarlo); definir como constantes de la sección nueva `MAX_ALARMAS = 10`, `MAX_AVISOS = 10`, `SONANDO_MAX = 600000` y `MARGEN = 300000`; y hacer que `guardarLS` devuelva `true` si guardó y `false` si falló, sin cambiar a quien ya la usa
- [X] T004 En `index.html`, crear la capa `#confirma` (`z-index` 25, oscurece lo que tiene debajo) y la función `confirmar(texto, alAceptar)`, con botones Aceptar y Cancelar y cancelación automática a los 20 segundos. Usarla en los manejadores de `#quitar` y `#borrar` en lugar de `window.confirm`, con los mismos textos. Al aceptar "Quitar", borrar la foto que se mostraba al preguntar, aunque la presentación haya avanzado (FR-020)
- [X] T005 [P] En `android/app/src/main/java/com/frako/portarretrato/Principal.java`, dentro de `onCreate`, llamar a `s.setMediaPlaybackRequiresUserGesture(false)` y a `setVolumeControlStream(AudioManager.STREAM_MUSIC)`, con un comentario que explique el motivo de cada una (`research.md`, puntos 1 y 3). Eliminar `onJsConfirm` y los imports que queden sin uso (`AlertDialog`, `JsResult`). No añadir métodos a `Puente`
- [X] T006 En `index.html`, crear el estado `tiempo` con `leerTiempo()` y `guardarTiempo()` sobre la clave `pr_tiempo`, con el formato de `data-model.md`. `guardarTiempo()` devuelve si pudo guardar. Al leer, descartar solo lo inválido según estas reglas: `h` "entero 0-23"; `m` "entero 0-59"; `dias` "7 valores `0`/`1`"; `nombre` "texto, 0-30 caracteres"; `duracion` "1.000 - 86.399.000"; estados del temporizador `'libre'`, `'marcha'`, `'pausa'`; del cronómetro `'cero'`, `'marcha'`, `'pausa'`; de los avisos `'sonando'`, `'sin_atender'`, `'perdido'`; "máximo 10" alarmas y "como máximo 10 avisos". Un JSON ilegible equivale a no tener nada guardado
- [X] T007 En `index.html`, crear `revisarTiempo(ahora)` y llamarla en cada `tic()` después de pintar el reloj, dentro de un `try/catch` para que un error no detenga reloj, calendario ni fotos. Cambiar la recarga de las 4:00: `tic()` anota `recargaPendiente = true` con la condición actual, y la recarga se hace cuando no haya ningún aviso `sonando` ni una pantalla `#herr` abierta (FR-026)
- [X] T008 En `index.html`, crear `sonar()`, `callar()` y `probarSonido()` con Web Audio (`window.AudioContext || window.webkitAudioContext`): un tono de 2 segundos generado en un `AudioBuffer`, en bucle con `loop = true`. `callar()` detiene la fuente y cierra el contexto si existe `close`. Un segundo después de `sonar()`, comprobar si `state` es `'running'` y exponer el resultado para el aviso. `probarSonido()` suena 3 segundos y dice en pantalla si no pudo. Si la API no existe, no debe haber errores (FR-018, FR-022, FR-023)
- [X] T009 En `index.html`, crear la capa `#aviso` (`z-index` 30, opaca, a pantalla completa) con una línea por aviso, la hora a 22vh en horizontal y 20vw en vertical, la zona de botones y el mensaje de sonido bloqueado, según `contracts/interfaz.md` §5. Los botones se ven sin desplazar la pantalla en 1024x600 y 600x1024 (FR-017, FR-029)
- [X] T010 En `index.html`, implementar el ciclo de vida de los avisos de `data-model.md`: `crearAviso(tipo, texto, momento, idAlarma)` lo deja `sonando` si venció hace `MARGEN` o menos y `perdido` si hace más; `revisarAvisos(ahora)`, llamada desde `revisarTiempo`, pasa a `sin_atender` cada aviso a los `SONANDO_MAX` de su `sono` y mantiene el sonido mientras quede alguno `sonando`. Al arrancar, un aviso `sonando` cuyo `momento` fue hace más de `MARGEN` pasa a `sin_atender`; si no, sigue sonando. Al superar `MAX_AVISOS` se descarta el más antiguo sin atender. Guardar en cada cambio (FR-018, FR-021, FR-024, FR-025)
- [X] T011 En `index.html`, dar comportamiento a `#aviso`: botón Detener, que elimina todos los avisos `sonando`; botones ignorados durante el primer medio segundo; toques fuera de los botones sin efecto, salvo reintentar el sonido bloqueado; y quitar el foco del campo activo al aparecer, para que se oculte el teclado de Android. Dejar preparado el segundo botón, que definen T021 y T027 (FR-019, FR-020)
- [X] T012 En `index.html`, añadir la fila `#cuentas` entre `#reloj` y `#pie`, oculta cuando está vacía, y `pintarCuentas(ahora)`, llamada desde `revisarTiempo`, que solo modifica el DOM si cambió el texto. Incluir el indicador de avisos pendientes con los dos textos de `contracts/interfaz.md` §3, cuántos más hay y cierre al tocarlo. Tocar un indicador no abre el panel (`stopPropagation`) (FR-002, FR-018, FR-025)
- [X] T013 En `index.html`, crear la capa `#herr` (`z-index` 20, opaca) con título, botón Cerrar y un contenedor para la pantalla activa, y las funciones `abrirHerr(nombre)`, `cerrarHerr()` y `mantenerHerr()`. Se cierra sola a los 60 segundos sin toques, o a los 5 minutos si muestra una cuenta en marcha, sin detenerla. Al abrirla se cierra el panel. Botones de al menos 10vh en horizontal y 10vw en vertical (FR-003, FR-004, FR-029)
- [X] T014 En `index.html`, crear el teclado numérico compartido: botones 0-9 y borrar, con un solo manejador, dígitos que entran por la derecha, longitud máxima configurable (4 para la alarma, 6 para el temporizador) y una función que avisa de cada cambio. Al editar un valor existente, el primer dígito lo reemplaza
- [X] T015 Verificar la base en un navegador, en 1024x600 y 600x1024, con `quickstart.md` §2: ES5 válido y ningún diálogo nativo en `index.html`. Escribir a mano en `pr_tiempo` un aviso `sonando` reciente y otro antiguo, y comprobar sonido, Detener, indicador de perdido y datos dañados. Comprobar que quitar y borrar fotos sigue funcionando y que las guardadas siguen ahí
- [ ] T016 (tablet) Compilar con `./gradlew assembleRelease` en `android/`, instalar con `adb install -r` y comprobar que el sonido **se oye** sin tocar la pantalla y que los botones de volumen lo ajustan sin nada sonando. Es el mayor riesgo del plan: hacerlo antes de la fase 3 si la tablet está disponible. Anotar el resultado en `research.md`, punto 1

**Checkpoint**: el portarretrato funciona como antes, sin diálogos que lo congelen, y puede avisar

---

## Phase 3: User Story 1 - Despertarse o recordar algo con una alarma (Priority: P1) 🎯 MVP

**Goal**: crear alarmas únicas o por días que suenen solas, y poder detenerlas o posponerlas

**Independent Test**: crear una alarma para dentro de dos minutos, no tocar nada más y comprobar que suena, que se ve, y que se puede posponer
y detener

- [X] T017 [US1] En `index.html`, implementar `proximaAlarma(a)` y `vencerAlarmas(ahora)`, llamada desde `revisarTiempo`, con las reglas de `data-model.md` ("Cuándo suena"): primera hora "estrictamente posterior a `desde`"; al vencer, `desde` pasa a la hora programada y, si no se repite, `activa = false`; de varias horas vencidas solo queda la última; búsqueda de "como mucho 8 días atrás" en las que se repiten; corrección de `desde` si está "más de 24 horas en el futuro"; y vencimiento de `pospuesta`. Usar `new Date(año, mes, día + n, h, m)` para respetar los cambios de hora (FR-008, FR-025)
- [X] T018 [US1] En `index.html`, crear los textos de las alarmas: hora según `FORMATO_24H` reutilizando `horaCorta`, resumen de días según `LUNES_PRIMERO` ("Lun a vie", "Todos los días", "Una vez"), y cuánto falta ("Sonará mañana, en 7 h 32 min") (FR-005, FR-009)
- [X] T019 [US1] En `index.html`, crear la pantalla Alarmas dentro de `#herr`: lista ordenada por hora con hora, días, nombre, interruptor y posposición; botones Nueva y Probar sonido. Encender aplica `activa = true`, `desde = ahora`, `pospuesta = 0`; apagar aplica `activa = false`, `pospuesta = 0`; cancelar la posposición no cambia `activa`. Con 10 alarmas, Nueva se deshabilita y dice por qué. La lista puede desplazarse; el resto de la pantalla no (FR-006, FR-011, FR-023)
- [X] T020 [US1] En `index.html`, crear la pantalla Editar alarma: nombre arriba (`maxlength` 30, con `user-select: text`), hora grande con el teclado de T014, a. m./p. m. solo en formato de 12 horas, siete botones de día en el orden de `LUNES_PRIMERO`, y Guardar, Borrar (con `confirmar`) y Cancelar. Guardar solo se habilita con una hora válida: 0-23 en 24 horas o 1-12 en 12 horas, y minutos 0-59. `id` es "el mayor existente más 1". Si `guardarTiempo()` falla, deshacer el cambio, decir "No se pudo guardar la alarma en este equipo" y seguir en la pantalla (FR-006, FR-007, FR-030)
- [X] T021 [US1] En `index.html`, añadir al aviso el botón "Posponer N min" cuando haya al menos una alarma `sonando`: cada alarma recibe `pospuesta = ahora + CONFIG.MINUTOS_POSPONER` en minutos, limitado a entre 1 y 60, y se eliminan todos los avisos `sonando`, incluido el del temporizador. Se puede posponer sin límite de veces (FR-010, FR-021)
- [X] T022 [US1] En `index.html`, añadir el botón "Alarmas" a `#panel` y el indicador de próxima alarma a `pintarCuentas`: la más cercana entre las encendidas, como "Mañana 7:00 am" o "Pospuesta 7:10 am". Tocarlo abre Alarmas (FR-001, FR-002, FR-003)
- [X] T023 [US1] Verificar en un navegador `index.html` con los pasos 1 y 2 de `quickstart.md` §3, el 9 solo para la alarma, "Simular retrasos" con `min` 2 y 8, los siete escenarios de la historia 1 de `spec.md`, y el modo noche del paso 8 con una alarma en vez de un temporizador. Repetir la comprobación de ES5

**Checkpoint**: la alarma funciona completa y se puede entregar sola

---

## Phase 4: User Story 2 - Contar tiempo hacia atrás (Priority: P2)

**Goal**: iniciar una cuenta hacia atrás en pocos toques, verla junto a las fotos y recibir un aviso al terminar

**Independent Test**: iniciar un temporizador de un minuto, volver a las fotos, comprobar que el tiempo restante sigue visible y que avisa al
llegar a cero

- [X] T024 [US2] En `index.html`, implementar los estados del temporizador de `data-model.md`: iniciar, pausar, reanudar (`fin = ahora + resta`) y cancelar; tiempo restante `fin - ahora`, "limitado entre 0 y `duracion`" y "redondeado hacia arriba al segundo"; y `vencerTemporizador(ahora)`, llamada desde `revisarTiempo`, que pasa a `libre` y crea el aviso con `momento = fin`. Guardar en cada cambio (FR-012, FR-013, FR-024)
- [X] T025 [US2] En `index.html`, crear la pantalla Temporizador dentro de `#herr`. Libre: teclado de T014 en horas, minutos y segundos, y botones de 1, 5, 10, 15 y 30 minutos que rellenan la duración. En uso: tiempo restante grande, Pausar o Reanudar, y Cancelar. Convertir valores como 90 segundos en 1:30; Iniciar se deshabilita fuera de 1 s a 23:59:59. Incluir Probar sonido (FR-012, FR-013, FR-023)
- [X] T026 [US2] En `index.html`, añadir el botón "Temporizador" a `#panel` y su indicador a `pintarCuentas`: "14:32" o "14:32 en pausa". Tocarlo abre su pantalla. Desde las fotos, iniciar una duración rápida son 4 toques (FR-001, FR-002, FR-003, SC-003)
- [X] T027 [US2] En `index.html`, añadir al aviso el botón "Repetir" cuando solo esté `sonando` el temporizador: elimina el aviso e inicia la misma `duracion`. Si también suena una alarma, se muestra "Posponer" en su lugar (FR-014, FR-021)
- [X] T028 [US2] Verificar en un navegador `index.html` con los pasos 3, 4, 6, 7, 8 y 9 de `quickstart.md` §3, los seis escenarios de la historia 2 de `spec.md`, una alarma y un temporizador que coincidan, y una recarga con el temporizador en marcha y en pausa. Repetir la comprobación de ES5

**Checkpoint**: alarma y temporizador funcionan por separado y a la vez

---

## Phase 5: User Story 3 - Medir cuánto dura algo (Priority: P3)

**Goal**: cronómetro con iniciar, pausar, reanudar y reiniciar, que sigue corriendo con su pantalla cerrada

**Independent Test**: iniciar el cronómetro junto a otro de referencia, pausar y reanudar, y comparar las lecturas

- [X] T029 [US3] En `index.html`, implementar los estados del cronómetro de `data-model.md`: iniciar, pausar, reanudar y reiniciar; tiempo igual a `acumulado` más `ahora - inicio` si está en marcha, "nunca es negativo"; y parada en 99:59:59 conservando el valor, comprobada desde `revisarTiempo`. Guardar en cada cambio (FR-015, FR-016, FR-024)
- [X] T030 [US3] En `index.html`, crear la pantalla Cronómetro dentro de `#herr`: tiempo grande con décimas, Iniciar, Pausar o Reanudar, y Reiniciar solo en pausa. Un intervalo de 100 ms refresca las décimas únicamente con esta pantalla abierta y en marcha, y se detiene al cerrarla (FR-015, FR-016)
- [X] T031 [US3] En `index.html`, añadir el botón "Cronómetro" a `#panel` y su indicador a `pintarCuentas`: "0:12:05" o "0:12:05 en pausa". Tocarlo abre su pantalla (FR-001, FR-002, FR-003)
- [X] T032 [US3] Verificar en un navegador `index.html` con el paso 5 de `quickstart.md` §3, los cuatro escenarios de la historia 3 de `spec.md` y una recarga con el cronómetro en marcha y en pausa. Repetir la comprobación de ES5

**Checkpoint**: las tres funciones están completas

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: documentación y validación en el equipo real

- [X] T033 [P] Actualizar `README.md`: las tres funciones en "Características" y "Uso"; filas de `MINUTOS_POSPONER` y de `FORMATO_24H`, que faltaba, en la tabla de ajustes; y la advertencia de que en un navegador normal el sonido puede quedar bloqueado tras cada recarga hasta tocar la pantalla
- [X] T034 [P] Actualizar `android/README.md`: cómo ajustar y probar el volumen de la alarma, que la tablet debe estar encendida con el portarretrato en pantalla, y el límite del selector de fotos abierto (`research.md`, punto 5)
- [X] T035 [P] Actualizar `CLAUDE.md`: sección de arquitectura sobre alarma, temporizador y cronómetro (clave `pr_tiempo`, regla de `desde`, capas y su `z-index`, sonido con Web Audio), la recarga pendiente de las 4:00 y la prohibición de `alert`, `confirm` y `prompt`
- [X] T036 Revisar `index.html` completo en 1024x600 y 600x1024 con las tres cuentas activas a la vez: nada tapa la foto, el reloj ni el calendario, el panel cabe con sus botones nuevos y no hay errores en consola. Probar también sin red, con `URL_SCRIPT` vacío y sin la app (FR-002, FR-027, FR-028, FR-029)
- [X] T037 Ejecutar todas las comprobaciones de `quickstart.md` §2 sobre `index.html` y `android/`: ES5, sin diálogos nativos, y `./gradlew testDebugUnitTest assembleRelease` en verde
- [ ] T038 (tablet) Instalar la app de `android/app/build/outputs/apk/release/` con `adb install -r` y completar los 9 pasos de `quickstart.md` §4. Anotar en `research.md` lo medido en la tablet, y corregir lo que falle
- [ ] T039 (tablet) Hacer la prueba de una semana de `quickstart.md` §5 y anotar el resultado en `specs/001-alarma-cronometro-temporizador/quickstart.md` (SC-001, SC-007)

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: sin dependencias. T002 puede esperar a tener la tablet.
- **Foundational (Phase 2)**: después de T001. Bloquea todas las historias, salvo T016.
- **User Stories (Phase 3-5)**: después de T015. Se hacen en orden, P1 → P2 → P3, porque comparten `index.html`.
- **Polish (Phase 6)**: después de las historias que se vayan a entregar.

### User Story Dependencies

- **US1**: solo depende de la base.
- **US2**: solo depende de la base. T027 comparte el segundo botón del aviso con T021; si US2 se hiciera antes, bastaría con "Repetir".
- **US3**: solo depende de T003, T006, T007, T012 y T013.

### Within Phase 2

```text
T003 → T006 → T007 → T010 → T011 → T012 → T013 → T014 → T015 → T016
T003 → T004 ─────────────────────────────────────────────┘
T008 y T009 antes de T010
T005 en cualquier momento, antes de T016
```

### Within Each User Story

Primero las reglas, después las pantallas, luego los indicadores y al final la verificación.

### Parallel Opportunities

Pocas, porque 24 de las 39 tareas modifican `index.html` y deben ir una tras otra:

- T002 y T005, junto a cualquier tarea de la página.
- T033, T034 y T035 entre sí.

---

## Parallel Example: User Story 1

Dentro de US1 no hay tareas en paralelo: todas modifican `index.html`. Los dos grupos aprovechables están fuera de las historias:

```text
Fase 2:  T004 en index.html              +  T005 en Principal.java
Fase 6:  T033 en README.md               +  T034 en android/README.md  +  T035 en CLAUDE.md
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Fases 1 y 2: base sin diálogos que congelen la página, con sonido y aviso.
2. Fase 3: la alarma completa.
3. **Parar y validar**: T023 y, con la tablet, T016.
4. Si se entrega solo esto, hacer antes T033-T037 limitadas a la alarma.

### Incremental Delivery

Cada historia añade una función sin cambiar las anteriores: alarma, después temporizador y por último cronómetro. Tras cada punto de control el
portarretrato queda utilizable.

---

## Cobertura de requisitos

| Requisitos | Tareas |
| --- | --- |
| FR-001 a FR-005, acceso y pantalla principal | T012, T013, T018, T022, T026, T031 |
| FR-006 a FR-011, alarmas | T017 - T021 |
| FR-012 a FR-014, temporizador | T024, T025, T027 |
| FR-015 y FR-016, cronómetro | T029, T030 |
| FR-017 a FR-023, avisos | T004, T008 - T012, T019, T021, T025, T027 |
| FR-024 a FR-026, continuidad | T006, T007, T010, T017, T024, T029 |
| FR-027 a FR-030, convivencia | T009, T013, T015, T020, T036 |
| SC-001 a SC-008 | T023, T026, T028, T032, T036, T038, T039 |

## Notes

- Hacer un commit al cerrar cada punto de control, solo si la persona propietaria lo pide.
- Una tarea se marca hecha cuando su resultado se comprobó, no cuando se escribió el código.
- Si algo contradice a `data-model.md` o `contracts/interfaz.md`, corregir primero el documento.
