# Implementation Plan: Alarma, temporizador y cronómetro

**Branch**: `main` (no hay un hook de ramas configurado) | **Date**: 2026-12-31 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/001-alarma-cronometro-temporizador/spec.md`

## Summary

Añadir al portarretrato alarmas, un temporizador y un cronómetro que funcionen sin internet y sobrevivan a reinicios. Todo se resuelve
dentro de `index.html`: una sección nueva de código, revisada desde el `tic()` que ya corre cada segundo, con el estado en `localStorage` y
el sonido generado con Web Audio. La app Android solo cambia dos ajustes, sin ampliar su puente con la página.

Tres cosas del código actual cambian porque impedirían una alarma fiable: los `window.confirm`, que congelan la página; la recarga de las
4:00, que debe esperar a que termine un aviso; y los botones de volumen, que en Android 7.1 no ajustan el sonido del aviso.

## Technical Context

**Language/Version**: JavaScript ES5, HTML y CSS en línea; Java 11 en la app Android

**Primary Dependencies**: ninguna. Web Audio y `localStorage` del navegador, usados solo tras comprobar que existen

**Storage**: `localStorage`, clave nueva `pr_tiempo` ([data-model.md](data-model.md)). La base IndexedDB `portarretrato` no se toca

**Testing**: la página, a mano con [quickstart.md](quickstart.md) más una comprobación automática de ES5. La app, con
`./gradlew testDebugUnitTest assembleRelease`

**Target Platform**: Galaxy Tab 2 7.0 con LineageOS 14.1 (API 25), dentro de la app. También un navegador normal, sin garantía de sonido.
La versión de WebView de la tablet está por medir; el diseño se comprobó en WebView 52 y contra el código de Chromium 119

**Project Type**: página única de un solo archivo, con una app Android que la contiene

**Performance Goals**: avisar en menos de 2 segundos (SC-001) y no añadir trabajo visible al fundido de las fotos. Una revisión por segundo;
10 por segundo solo con el cronómetro a la vista

**Constraints**: sin internet, sin librerías ni archivos nuevos, sin ampliar `PortarretratoApp`, en horizontal y en vertical

**Scale/Scope**: una tablet, hasta 10 alarmas, un temporizador y un cronómetro; 4 pantallas nuevas, un aviso y una confirmación

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Antes de investigar | Después de diseñar |
| --- | --- | --- |
| I. La tablet vieja manda | Cumple | Cumple. ES5 comprobable con un comando; Web Audio y `localStorage` con detección previa; sin `gap`, `grid` ni `<input type="time">` |
| II. Una sola página, sin maquinaria | Cumple | Cumple. Sin archivos ni librerías; el tono se genera en memoria. `MINUTOS_POSPONER` va en `CONFIG` y en `README.md` |
| III. Funciona sola, con o sin red | Cumple | Cumple. Las pantallas y la confirmación se cierran solas; un dato dañado o un fallo de esta sección no detiene reloj, calendario ni fotos |
| IV. La batería primero | Cumple | Cumple. No toca `Cuidador`, `ServicioBateria`, `Ayudante` ni `cargador.c`. El puente no cambia: el sonido sale de la página |
| V. Las fotos y los datos son del usuario | Cumple | Cumple. Almacén de fotos intacto; quitar y borrar siguen pidiendo confirmación; el nombre de la alarma se muestra con `textContent` |
| VI. Lo crítico se prueba | Cumple | Cumple. Sin cambios en la lógica de carga. La página se verifica a mano con la guía |
| VII. Decir la verdad sobre el equipo | Cumple | Cumple. El aviso dice si no pudo sonar, y distingue "nadie la atendió" de "no sonó". La investigación separa lo medido de lo supuesto |
| Restricciones técnicas | No cumplía: `localStorage` figuraba solo "para caché" | Cumple desde la enmienda 1.0.1, aprobada el 2026-12-31. Ver *Complexity Tracking* |

**Resultado**: pasa, sin excepciones.

## Project Structure

### Documentation (this feature)

```text
specs/001-alarma-cronometro-temporizador/
├── spec.md
├── ideas.md                 # Otras funciones investigadas, fuera de este plan
├── plan.md                  # Este archivo
├── research.md              # Decisiones, con lo medido y lo supuesto
├── data-model.md            # Estado guardado y reglas de cuándo suena
├── contracts/interfaz.md    # Ajustes, capas, pantallas, textos y app Android
├── quickstart.md            # Cómo comprobar que funciona
├── checklists/requirements.md
└── tasks.md                 # Lo crea /speckit-tasks
```

### Source Code (repository root)

```text
index.html                                        # Casi todo el cambio
android/app/src/main/java/com/frako/portarretrato/
└── Principal.java                                # Dos ajustes nuevos; se quita onJsConfirm
README.md                                         # Uso, MINUTOS_POSPONER y la fila que falta de FORMATO_24H
android/README.md                                 # Volumen y sonido de la alarma
CLAUDE.md                                         # Arquitectura: sección nueva y clave pr_tiempo
.specify/memory/constitution.md                   # Enmienda 1.0.1, ya aplicada
```

**Structure Decision**: se mantiene la estructura actual, como exige la constitución. No hay carpeta `src/` ni pruebas nuevas.

### Cambios dentro de `index.html`

| Zona | Cambio |
| --- | --- |
| CSS y HTML | Fila `#cuentas`; capas `#herr`, `#confirma` y `#aviso`; tres botones en `#panel` |
| `CONFIG` | `MINUTOS_POSPONER` |
| `guardarLS` | Devuelve si pudo guardar. Quien ya la usa no cambia |
| `tic()` | Revisa vencimientos y actualiza indicadores, protegido para que un error no detenga el reloj; la recarga de las 4:00 pasa a quedar pendiente |
| Quitar y borrar fotos | Usan la confirmación propia en vez de `window.confirm` |
| Sección nueva | Estado, vencimientos, sonido, aviso, indicadores y las cuatro pantallas |

### Orden recomendado

1. **Base**: confirmación propia, recarga pendiente, estado guardado y los dos ajustes de `Principal`. Ya mejora lo que hay.
2. **Alarma (P1)**: vencimientos, sonido, aviso y sus dos pantallas. Se puede entregar sola.
3. **Temporizador (P2)**: reutiliza el aviso y el teclado numérico.
4. **Cronómetro (P3)**: independiente de los avisos.
5. **Documentación y validación** en la tablet.

## Riesgos

| Riesgo | Qué se hace |
| --- | --- |
| No se ha oído el sonido en la tablet: el emulador no tenía salida de audio | Probarlo en el paso 2, antes de construir el resto de las pantallas |
| Se desconoce la versión de WebView de la tablet | Primer paso de la guía. El diseño cubre los dos extremos revisados |
| Un corte de corriente segundos después de guardar una alarma podría perderla | No se midió. Se comprueba en la tablet y, si ocurre, se documenta |
| Con el selector de fotos abierto, el aviso podría retrasarse o esperar a que se cierre | Límite conocido, descrito en [research.md](research.md), punto 5 |

## Complexity Tracking

> **Fill ONLY if Constitution Check has violations that must be justified**

Sin excepciones vigentes. Había una, resuelta con una enmienda; se conserva el motivo:

| Violation | Why Needed | Simpler Alternative Rejected Because |
| --- | --- | --- |
| Guardar alarmas, temporizador y cronómetro en `localStorage`, que la tabla de *Restricciones técnicas* reservaba "para caché" | Deben conservarse tras un reinicio (FR-024) y no son caché: no se pueden volver a descargar | IndexedDB, que sí está permitido para fotos, exige subir la versión de la base `portarretrato` y arriesga las fotos; una base aparte añade código asíncrono para menos de 5 KB |

**Enmienda aplicada** (1.0.0 → 1.0.1, aprobada por la persona propietaria el 2026-12-31): en la fila *Página*, "`localStorage` para caché"
pasa a ser "`localStorage` para caché y para el estado de alarma, temporizador y cronómetro". El código existente ya la cumple.
