# Implementation Plan: Recibir fotos por wifi

**Branch**: `main` (no hay un hook de ramas configurado) | **Date**: 2026-12-31 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/002-recibir-fotos-wifi/spec.md`

## Summary

Añadir al portarretrato una recepción de fotos por wifi: la tablet muestra una dirección y un código, y la laptop envía las fotos desde su
navegador. La app Android abre un servidor web propio, sin librerías, solo mientras la pantalla de recepción está abierta.

La laptop reduce cada foto antes de enviarla, así que la tablet nunca decodifica el original. La app se la pasa a `index.html`, que la guarda en
el mismo almacén que las de la galería, y solo entonces se confirma a la laptop. El puente `PortarretratoApp` y el cuidado de la batería no
cambian.

## Technical Context

**Language/Version**: Java 11 en la app; JavaScript ES5 en `index.html`; JavaScript actual en la página de envío, que solo abre la laptop

**Primary Dependencies**: ninguna. `ServerSocket`, `SecureRandom` y `NetworkInterface` de Android

**Storage**: la base IndexedDB `portarretrato` existente, sin cambios de formato. El resto, en memoria ([data-model.md](data-model.md))

**Testing**: JUnit con conexiones reales a la propia máquina y reloj simulado, con `./gradlew testDebugUnitTest assembleRelease`. Las páginas y la
tablet, a mano con [quickstart.md](quickstart.md)

**Target Platform**: Galaxy Tab 2 7.0 con LineageOS 14.1 (API 25) y WebView 81; en la laptop, Chrome, Edge, Firefox o Safari de los últimos dos
años

**Project Type**: página única dentro de una app Android, más una página que la app sirve a la laptop

**Performance Goals**: 20 fotos en menos de 2 minutos (SC-002) y el reloj nunca detenido más de 2 segundos (SC-004)

**Constraints**: sin internet, sin librerías, sin permisos nuevos, dos fotos en memoria como mucho, y sin ampliar `PortarretratoApp`

**Scale/Scope**: una tablet, una o dos laptops a la vez, envíos de 200 fotos; una pantalla nueva en la tablet y una página en la laptop

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Antes de investigar | Después de diseñar |
| --- | --- | --- |
| I. La tablet vieja manda | Cumple | Cumple. `index.html` sigue en ES5; la pantalla nueva usa las clases existentes, en horizontal y vertical. La página de envío no se abre en la tablet |
| II. Una sola página, sin maquinaria | En duda: hace falta otra página | Cumple. `index.html` sigue siendo único y funciona sin servidor. Los archivos nuevos se justifican en *Complexity Tracking* |
| III. Funciona sola, con o sin red | Cumple | Cumple. Es opcional y no aparece sin la app. La recepción se cierra sola, y su fallo no detiene reloj, calendario ni fotos |
| IV. La batería primero | En duda: el puente solo admite estado y límites | Cumple. `PortarretratoApp` no cambia; el canal nuevo es otro y no llega a la batería. No se tocan `Cuidador`, `ServicioBateria`, `Ayudante` ni `cargador.c` |
| V. Las fotos y los datos son del usuario | Cumple | Cumple. Las fotos solo entran: ninguna petición permite leerlas. Almacén y origen no cambian. El código no se guarda ni va al repositorio |
| VI. Lo crítico se prueba | Cumple | Cumple. Las reglas de acceso van en una clase sin Android, con pruebas. La lógica de carga no cambia |
| VII. Decir la verdad sobre el equipo | Cumple | Cumple. "Guardada" significa guardada. La investigación separa lo medido de lo supuesto |
| Restricciones técnicas | Cumple | Cumple. `minSdk`, dependencias y uso de root, sin cambios |

**Resultado**: pasa, sin enmiendas.

## Project Structure

### Documentation (this feature)

```text
specs/002-recibir-fotos-wifi/
├── spec.md
├── plan.md                  # Este archivo
├── research.md              # Decisiones, con lo medido y lo supuesto
├── data-model.md            # Recepción, entregas, estados y límites
├── contracts/interfaz.md    # Pantallas, peticiones de la laptop y canal con la app
├── quickstart.md            # Cómo comprobar que funciona
├── checklists/requirements.md
└── tasks.md                 # Lo crea /speckit-tasks
```

### Source Code (repository root)

```text
index.html                                        # Botón, pantalla de recepción y guardado de lo recibido
android/app/src/main/
├── assets/enviar.html                            # Nuevo: la página que ve la laptop
└── java/com/frako/portarretrato/
    ├── Recepcion.java                            # Nuevo: reglas (código, bloqueo, llaves, plazos, entregas)
    ├── ServidorFotos.java                        # Nuevo: conexiones y HTTP
    └── Principal.java                            # Rutas /recepcion/, dirección de la tablet y cierre al salir
android/app/src/test/java/com/frako/portarretrato/
├── RecepcionTest.java                            # Nuevo
└── ServidorFotosTest.java                        # Nuevo
README.md                                         # Uso y advertencia sobre redes públicas
android/README.md                                 # Cómo funciona, límites y pruebas
CLAUDE.md                                         # Arquitectura: página de envío y canal /recepcion/
```

**Structure Decision**: se mantiene la estructura actual. La página de envío va en `android/` porque solo existe con la app; la tarea que copia
`index.html` a los recursos no cambia.

### Reparto de responsabilidades

| Pieza | Decide | No sabe |
| --- | --- | --- |
| `Recepcion` | Si un código vale, si toca cerrar, qué pasa con cada foto. Recibe el reloj desde fuera | Nada de red ni de Android |
| `ServidorFotos` | Leer peticiones con sus límites, responder, abrir y cerrar el puerto | Nada de Android: recibe la página de envío ya leída |
| `Principal` | Unir las dos con la página y averiguar la dirección | Las reglas |
| `index.html` | Comprobar, guardar y mostrar la foto | Quién la envió |
| `enviar.html` | Elegir, reducir, enviar y reintentar | Qué fotos hay en la tablet |

### Cambios dentro de `index.html`

| Zona | Cambio |
| --- | --- |
| HTML y CSS | Botón `#abrirRecibir` en `#panel` y hoja `#recibir` en `#herr` |
| `guardarFoto` | Avisa al terminar la transacción y dice si faltó espacio. `importar` no cambia |
| `mostrarHoja`, `mantenerHerr`, `cerrarHerr` | Admiten la hoja nueva, sin su cierre a los 60 segundos, y cierran la recepción al salir |
| Sección nueva | Preguntar por el estado, recoger, comprobar y guardar cada foto, y comunicar el resultado |
| Arranque | Ordena cerrar cualquier recepción anterior |

### Orden recomendado

1. **Comprobar el supuesto principal** en la tablet: que `index.html` recibe un texto de 1 MB por `/recepcion/` y sigue marcando la hora. Si falla,
   hay que volver a la decisión 3 de [research.md](research.md).
2. **Reglas y servidor**, con sus pruebas, sin tablet.
3. **Historia 1 (P1)**: pantalla de la tablet, código y envío de unas pocas fotos. Se puede entregar sola, porque ya incluye el código y el cierre
   a mano.
4. **Historia 2 (P2)**: cierre automático, bloqueo por fallos y sus mensajes.
5. **Historia 3 (P3)**: avance por foto, cortes, reintentos y falta de espacio.
6. **Documentación y validación** en la tablet.

## Riesgos

| Riesgo | Qué se hace |
| --- | --- |
| El canal entre la app y la página no se ha probado en el WebView 81 de la tablet | Primer paso, antes de construir el resto |
| La memoria de la tablet no aguanta 200 fotos seguidas | La laptop las reduce, hay dos en memoria como mucho y se sueltan al guardarse. Se mide en la guía |
| El router aísla los equipos | No se puede detectar desde la tablet. Lo dice la ayuda de la pantalla |
| Firefox o Safari se comportan distinto con una IP sin HTTPS | Firefox se prueba en la guía. Safari queda pendiente si no hay un Mac |
| Un servidor escrito a mano tiene un fallo de seguridad | Pocas rutas fijas, límites en todo, sin acceso a archivos, abierto solo unos minutos y con pruebas de peticiones mal formadas |
| Con Drive activado, cada sincronización rehace el orden de las fotos | Ya ocurre con las de la galería. Las recibidas podrían tardar más en salir (FR-019); se documenta |

## Complexity Tracking

> **Fill ONLY if Constitution Check has violations that must be justified**

No hay incumplimientos. El principio II pide justificar los archivos nuevos (es un "DEBERÍA"):

| Violation | Why Needed | Simpler Alternative Rejected Because |
| --- | --- | --- |
| Segunda página, `enviar.html` | La ve otro equipo, con otra función y sin acceso a las fotos | Meterla en `index.html` cargaría la página de la tablet con código que nunca usa, y enviaría a la laptop el código del portarretrato, incluida la `CLAVE` de Google |
| Dos clases nuevas en vez de ampliar `Principal` | Las reglas de acceso son la parte crítica y se prueban sin tablet, como `Cuidador` | Dentro de `Principal` dependerían de Android y no podrían probarse |
