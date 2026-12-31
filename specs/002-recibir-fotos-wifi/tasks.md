---

description: "Lista de tareas: recibir fotos por wifi"
---

# Tasks: Recibir fotos por wifi

**Input**: Design documents from `/specs/002-recibir-fotos-wifi/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md),
[contracts/interfaz.md](contracts/interfaz.md), [quickstart.md](quickstart.md)

**Tests**: el plan pide pruebas automáticas para las reglas de acceso y el servidor (principio VI). En cada fase se escriben primero; que no
compilen porque falta la clase cuenta como fallo. Las dos páginas se verifican a mano, como indica la constitución.

**Organization**: por historia de usuario. La base abre y cierra una recepción vacía; cada historia le añade una capacidad.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: puede hacerse en paralelo (otro archivo y sin depender de tareas pendientes)
- **[Story]**: historia de `spec.md` a la que pertenece (US1, US2, US3)
- **(tablet)**: necesita la tablet conectada por USB. Si no está a mano, se deja sin marcar, se sigue con la próxima tarea y se anota como
  pendiente en la entrega

## Rutas abreviadas

- `JAVA/` = `android/app/src/main/java/com/frako/portarretrato/`
- `PRUEBAS/` = `android/app/src/test/java/com/frako/portarretrato/`

## Reglas para todas las tareas

- `index.html`: ES5, sin librerías. CSS con y sin prefijo `-webkit-`, sin `gap`, `grid` ni `inset`; tamaños en `vh`, `vw` o `%`, con su variante
  en `@media (orientation: portrait)`. Sin `alert`, `confirm` ni `prompt`. El código nuevo va en una sección propia, "Recibir fotos por wifi",
  entre "Alarma, temporizador y cronómetro" y "Google Calendar".
- `enviar.html`: un solo archivo, sin recursos externos. JavaScript actual, pero solo con lo que existe sin HTTPS: `crypto.getRandomValues` sí,
  `crypto.randomUUID` no.
- `Recepcion.java` y `ServidorFotos.java`: sin ninguna clase de Android, ni siquiera `Log` u `org.json`, que en las pruebas no funcionan. El
  JSON se escribe a mano. `java.util.Base64` no existe en la tablet (API 25) y no hace falta.
- No se tocan `Cuidador`, `ServicioBateria`, `Ayudante`, `cargador.c` ni la clase `Puente` de `Principal` (principio IV).
- Nombres, comentarios y textos en español.

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: comprobar el punto de partida y despejar la mayor incógnita del plan

- [X] T001 Ejecutar sobre el código actual las comprobaciones de `specs/002-recibir-fotos-wifi/quickstart.md` §1: `index.html` es ES5 y, en `android/`, `./gradlew testDebugUnitTest assembleRelease` termina en verde
- [X] T002 (tablet) Comprobar el canal entre la app y la página en el WebView real. Con código temporal en `JAVA/Principal.java`, responder a `/recepcion/prueba` con un texto de 1 MB; con código temporal en `index.html`, pedirlo 50 veces con `XMLHttpRequest` y escribir con `console.log` el tamaño, el tiempo y el mayor hueco entre dos `tic()` (se lee con `adb logcat -s chromium`). Se acepta si llegan completos y el reloj no se detiene más de 2 segundos. Anotar el resultado en `specs/002-recibir-fotos-wifi/research.md`, punto 3, junto con el nombre de la interfaz de red (`adb shell ip -4 addr`), punto 9. Quitar todo el código temporal. Si falla, parar y volver a la decisión 3

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: poder abrir y cerrar desde la tablet una recepción que todavía no acepta fotos

**⚠️ CRITICAL**: ninguna historia puede empezar hasta terminar esta fase

- [X] T003 [P] Crear `PRUEBAS/RecepcionTest.java` con un reloj simulado: empieza cerrada; al abrir genera un código de "6 cifras, con ceros a la izquierda", distinto entre aperturas; `lado` queda "limitado a entre 320 y 4096"; abrir con otra abierta la reemplaza; y el estado en JSON coincide con `contracts/interfaz.md` §4, abierta y cerrada
- [X] T004 [P] Crear `PRUEBAS/ServidorFotosTest.java` con conexiones reales a la propia máquina: `GET /` devuelve la página y las cabeceras de `contracts/interfaz.md` §3; una ruta desconocida da `404`; otro método, incluido `OPTIONS`, da `405` sin cabeceras `Access-Control-*`; lo que no es HTTP se corta sin respuesta; unas cabeceras de más de 8 KB se cortan; con el primer puerto ocupado usa el siguiente; y tras cerrar, la conexión se rechaza
- [X] T005 Crear `JAVA/Recepcion.java`, segura entre hilos, que recibe de fuera el reloj en milisegundos (en la app, `SystemClock.elapsedRealtime`): `abrir(lado)`, `cerrar()`, `abierta()` y `estadoJson(direccion)`. Código con `SecureRandom`. Definir aquí las constantes de la tabla "Límites" de `data-model.md`. Hasta que pase T003 (FR-003, FR-007)
- [X] T006 Crear `JAVA/ServidorFotos.java`, que recibe la `Recepcion`, la página de envío ya leída, el rango de puertos y los plazos, para que las pruebas usen otros. Un hilo acepta conexiones y otros las atienden, "8 conexiones a la vez"; cabeceras de "8 KB y 10 segundos" como máximo; una petición por conexión. Rutas fijas, respuestas y política de contenido según `contracts/interfaz.md` §3. Un fallo en una conexión solo afecta a esa conexión. Hasta que pase T004 (FR-003, FR-010)
- [X] T007 [P] Crear `android/app/src/main/assets/enviar.html` mínima: título "Enviar fotos al portarretrato", estilos y las tres zonas vacías (código, elegir, lista) de `contracts/interfaz.md` §2 (FR-011)
- [X] T008 En `JAVA/Principal.java`, atender en `Paginas.shouldInterceptRequest`, antes que los archivos, las rutas `/recepcion/abrir`, `/recepcion/estado` y `/recepcion/cerrar` de `contracts/interfaz.md` §4, con `Cache-Control: no-store`. Averiguar la dirección con `NetworkInterface`: IPv4 privada, activa, con preferencia por `wlan`, consultada en cada `estado`. Si ningún puerto entre 8080 y 8089 se abre, responder con `"error":"puerto"`. Cerrar todo en `onDestroy`. No añadir permisos al manifiesto (FR-003, FR-005)
- [X] T009 En `index.html`, hacer que `guardarFoto(datos, cb)` llame a `cb(clave, error)` una sola vez y cuando la transacción termine (`oncomplete`), con `clave = null` y `error` `'lleno'` (si el error es `QuotaExceededError`) o `'fallo'` cuando no se guardó, también si abrir la transacción lanza una excepción. `importar` no cambia (`contracts/interfaz.md` §5)
- [X] T010 En `index.html`, añadir el botón `#abrirRecibir` "Recibir por wifi" junto a "Agregar fotos", visible solo si existe `APP`, y la hoja `#recibir` en `#herr` con título, dirección, código en dos grupos y ayuda, con los tamaños y textos de `contracts/interfaz.md` §1, incluidos los de sin wifi y sin puerto. Adaptar `TITULOS` y `mostrarHoja`, que hoy recorre cuatro nombres fijos; `mantenerHerr`, para no cerrarla a los 60 segundos; y `cerrarHerr`, para pedir `recepcion/cerrar`. Preguntar `recepcion/estado` cada 250 ms, sin solapar peticiones, solo con la hoja abierta. Al arrancar, si existe `APP`, pedir `recepcion/cerrar`. Usar rutas relativas (FR-001, FR-002, FR-005, FR-006, FR-025)
- [X] T011 Preparar **fuera del repositorio** un banco de pruebas para la laptop: un `main` de Java que use las clases compiladas `Recepcion` y `ServidorFotos`, sirva `index.html` con un `PortarretratoApp` simulado y atienda `/recepcion/` igual que `Principal`. Con él y las pruebas en verde, comprobar que la hoja `#recibir` se abre y se cierra en 1024x600 y 600x1024, que `http://127.0.0.1:8080` responde solo mientras está abierta, y que `index.html` es ES5. Abierto sin la app, el botón no aparece y agregar, quitar y borrar fotos siguen funcionando con las que ya había

**Checkpoint**: la tablet muestra dirección y código, y el puerto solo existe con la pantalla abierta

---

## Phase 3: User Story 1 - Pasar fotos de la laptop al portarretrato (Priority: P1) 🎯 MVP

**Goal**: escribir el código en la laptop, arrastrar unas fotos y verlas en la presentación

**Independent Test**: con la tablet y la laptop en el mismo wifi, abrir la recepción, enviar tres fotos desde la laptop, cerrar la recepción y
comprobar que las tres salen en la presentación

### Tests for User Story 1

- [X] T012 [P] [US1] Ampliar `PRUEBAS/RecepcionTest.java`: el código correcto da una llave "de 32 caracteres hexadecimales" y el equivocado no; dos equipos reciben llaves distintas; una entrega pasa de `ESPERANDO` a `GUARDANDO` y a `GUARDADA` o `ILEGIBLE`; `pendiente` las da "de una en una, por orden de llegada"; `recibidas` solo cuenta las guardadas; y los datos se sueltan "en cuanto hay resultado"
- [X] T013 [P] [US1] Ampliar `PRUEBAS/ServidorFotosTest.java` con las respuestas de `contracts/interfaz.md` §3: `/entrar` da `200` con `llave` y `lado`, o `403`; `/estado` da `200` o `401`; `/foto` responde `200` solo después de que se comunique `guardada`, y `422` con `ilegible`; `400` sin `id` válido o si el texto no es `data:image/jpeg;base64,` seguido solo de base64; `411` sin tamaño y `413` con más de 8 MB; y un `401` a un envío de 3 MB llega entero al cliente, porque antes se leyó el cuerpo

### Implementation for User Story 1

- [X] T014 [US1] En `JAVA/Recepcion.java`, implementar `entrar(codigo)`, la validación de llaves y las entregas de `data-model.md`: crear una solo con el texto completo, `tomar(id)`, `resultado(id, r)` y esperar el resultado de un `id`. Llave de 128 bits con `SecureRandom`. Hasta que pase T012 (FR-007, FR-008, FR-014, FR-020)
- [X] T015 [US1] En `JAVA/ServidorFotos.java`, implementar `POST /entrar`, `GET /estado` y `POST /foto`. El código y la llave se leen de `X-Codigo` y `X-Llave`. El cuerpo se conserva como bytes, sin pasarlo a texto; se lee completo "hasta 8 MB, antes de responder con un error"; y "como mucho dos fotos en memoria a la vez": las demás esperan su turno antes de leerse. Hasta que pase T013 (FR-007, FR-010, FR-012, FR-020)
- [X] T016 [US1] En `JAVA/Principal.java`, atender `/recepcion/foto?id=…` y `/recepcion/resultado?id=…&r=…` según `contracts/interfaz.md` §4. La foto se entrega como `text/plain` directamente desde sus bytes (FR-018)
- [X] T017 [US1] En `index.html`, por cada `pendiente` y de una en una: pedir la foto, abrirla en un `Image`, comunicar `ilegible` si no se puede, reducirla con `reducir(img, 1)` si es mayor que `CONFIG.TAMANO_MAX`, guardarla con `guardarFoto`, añadirla a `fotos` y a `cola`, llamar a `actualizarVacio()` y, si no hay ninguna foto a la vista, a `siguienteFoto(0)`, y comunicar el resultado. Un error comunica `fallo` y no detiene las siguientes ni el reloj (FR-018, FR-019, FR-024)
- [X] T018 [US1] En `index.html`, mostrar en la hoja `#recibir` el estado: "Esperando fotos…", "Laptop conectada", "Recibiendo…" y "12 fotos recibidas", con el singular correcto. Solo se modifica el DOM si cambia el texto (FR-002)
- [X] T019 [P] [US1] En `android/app/src/main/assets/enviar.html`, crear la entrada del código (6 cifras, admite pegarlo con espacio, "Ese código no es correcto") y la elección de fotos: zona para arrastrar y botón con selección múltiple. Soltar archivos fuera de la zona no debe abrirlos en el navegador (FR-008, FR-012)
- [X] T020 [US1] En `android/app/src/main/assets/enviar.html`, preparar y enviar cada foto de una en una: comprobar "30 MB" y los primeros bytes (JPG, PNG y WebP; HEIC y AVIF se nombran en el mensaje), reducirla al `lado` recibido con calidad 0,85 respetando su orientación, y enviarla con un `id` de "32 caracteres hexadecimales" hecho con `crypto.getRandomValues`. Mostrar cuántas se guardaron y, por cada rechazada, su nombre con `textContent` y el motivo de `contracts/interfaz.md` §2, sin detener el resto (FR-012, FR-013, FR-014, FR-021)
- [X] T021 [US1] Verificar con el banco de T011 los seis escenarios de la historia 1 de `spec.md`, incluida una foto con orientación 6, y enviar un `.pdf`, un HEIC renombrado a `.jpg` y un `.jpg` vacío a `enviar.html`. Comprobar que las fotos siguen en `index.html` tras recargar. Repetir la comprobación de ES5
- [ ] T022 [US1] (tablet) Instalar con `adb install -r` y completar `quickstart.md` §3 y los pasos 1 a 6 de §4, leyendo la dirección y el código a 1 metro en horizontal y en vertical (SC-007). Anotar en `specs/002-recibir-fotos-wifi/research.md` lo medido

**Checkpoint**: se pueden pasar fotos de verdad. Para dejarla instalada de forma permanente falta la historia 2: hasta entonces, una recepción
olvidada queda abierta y retrasa la recarga diaria

---

## Phase 4: User Story 2 - Que solo entre quien yo quiero y solo cuando quiero (Priority: P2)

**Goal**: que la recepción se cierre sola, el código caduque y probar códigos a ciegas no sirva

**Independent Test**: abrir la recepción, no enviar nada durante 10 minutos y comprobar que se cierra sola y que la dirección ya no responde.
Abrirla de nuevo y comprobar que el código es otro

### Tests for User Story 2

- [X] T023 [P] [US2] Ampliar `PRUEBAS/RecepcionTest.java`: caduca a los "10 minutos desde `ultimaActividad`, con `enCurso` en cero", y no antes; la renuevan un código aceptado, una foto completa y una guardada, y no la renuevan `estado` ni un código equivocado; al quinto fallo seguido, ni el código correcto vale durante 1 minuto, pero las llaves ya dadas sí; un acierto pone `fallos` a cero; y tras cerrar y abrir no valen ni el código ni la llave anteriores
- [X] T024 [P] [US2] Ampliar `PRUEBAS/ServidorFotosTest.java` con plazos cortos: `/entrar` da `429` con `segundos` durante el bloqueo; al caducar, el puerto se cierra solo; un envío que deja de avanzar se corta, no crea entrega y no impide el cierre; cerrar corta los envíos a medias; y si la foto ya estaba entregada a la página, su resultado se acepta y se confirma después de cerrar, "hasta 5 segundos"

### Implementation for User Story 2

- [X] T025 [US2] En `JAVA/Recepcion.java`, implementar `ultimaActividad`, `enCurso`, `fallos`, `bloqueadaHasta` y la caducidad según `data-model.md`. Hasta que pase T023 (FR-004, FR-007, FR-009)
- [X] T026 [US2] En `JAVA/ServidorFotos.java`, revisar la caducidad cada segundo en el hilo que acepta conexiones y cerrar desde ahí; dar por cortada una foto que "deja de avanzar" 1 minuto; y ordenar el cierre: dejar de aceptar, cortar lo incompleto y esperar hasta 5 segundos el resultado de lo ya entregado. Hasta que pase T024 (FR-003, FR-004, FR-020)
- [X] T027 [US2] En `index.html`, cuando `estado` diga que la recepción se cerró, quitar la hoja `#recibir` y volver a la presentación. Al tocar "Cerrar" con una foto guardándose, la hoja se quita ya, pero se termina de guardar y se comunica su resultado. Comprobar que la recarga de las 4:00 espera mientras `pantalla` sea `'recibir'` y se hace al cerrarse (FR-004, FR-022, FR-023)
- [X] T028 [P] [US2] En `android/app/src/main/assets/enviar.html`, mostrar "Demasiados intentos. Espera N segundos" con cuenta atrás; guardar la llave en `sessionStorage` para que recargar no pida el código; y ante un `401`, decir "La recepción se cerró. Escribe el código nuevo." y pedirlo (FR-008, FR-009, FR-015)
- [X] T029 [US2] Verificar con el banco de T011 los seis escenarios de la historia 2 de `spec.md`, con un plazo de cierre acortado en el banco, y los comandos `curl` de `quickstart.md` §5 contra `http://127.0.0.1:8080`. Dejar vencer un temporizador de `index.html` con la recepción abierta: el aviso se ve encima y la recepción sigue ahí al detenerlo
- [ ] T030 [US2] (tablet) Completar `quickstart.md` §5, desde otro equipo de la red (SC-005) e incluido el cierre real a los 10 minutos (SC-006), y los pasos 1 a 5 de §7

**Checkpoint**: la recepción se puede dejar instalada sin vigilarla

---

## Phase 5: User Story 3 - Pasar un álbum entero sin perder ninguna (Priority: P3)

**Goal**: enviar 200 fotos viendo el avance, y recuperarse de un corte sin repetir ni perder ninguna

**Independent Test**: enviar 200 fotos, entre ellas un archivo dañado y un documento, cortar el wifi de la laptop a la mitad, reconectar,
reintentar y comprobar que hay exactamente una copia de cada foto válida

### Tests for User Story 3

- [X] T031 [P] [US3] Ampliar `PRUEBAS/RecepcionTest.java` con la última columna de la tabla de estados de `data-model.md`: el mismo `id` en `ESPERANDO` o `GUARDANDO` "espera el mismo resultado"; en `GUARDADA` "responde «guardada» sin repetirla" y sin sumar a `recibidas`; en `ILEGIBLE` responde lo mismo; y en `SIN_ESPACIO` o `FALLO` "vuelve a `ESPERANDO`"
- [X] T032 [P] [US3] Ampliar `PRUEBAS/ServidorFotosTest.java`: un cliente que se corta tras enviar la foto completa y la reintenta recibe `200` con una sola entrega; `507` con `lleno`, `500` con `fallo` y `503` si no hay resultado a tiempo; un resultado que llega después del `503` hace que el reintento reciba `200`; dos equipos enviando a la vez terminan los dos; y 200 fotos seguidas no dejan datos retenidos

### Implementation for User Story 3

- [X] T033 [US3] En `JAVA/Recepcion.java` y `JAVA/ServidorFotos.java`, implementar el reintento por `id` y las respuestas `500`, `503` y `507` de `contracts/interfaz.md` §3. Hasta que pasen T031 y T032 (FR-016, FR-017)
- [X] T034 [US3] En `index.html`, comunicar `lleno` cuando `guardarFoto` dé ese error y mostrar en `#recibir` "No queda espacio en la tablet. Las fotos ya guardadas siguen aquí." hasta que se guarde otra o se cierre (FR-017)
- [X] T035 [US3] En `android/app/src/main/assets/enviar.html`, convertir el resultado en la lista de `contracts/interfaz.md` §2: "Guardadas 34 de 200" y una fila por foto con los estados de `data-model.md` (en espera, enviándose, guardada, rechazada, pendiente). Permitir añadir fotos con un envío en marcha, y avisar antes de cerrar la pestaña si queda alguna sin enviar (FR-014)
- [X] T036 [US3] En `android/app/src/main/assets/enviar.html`, detener la cola ante un corte, un `401`, `500`, `503` o `507`, con el mensaje de cada caso y "Reintentar", que envía solo las que faltan con el mismo `id`. Conservar la lista al escribir un código nuevo. Sin envíos en marcha, preguntar `GET /estado` cada 5 segundos para avisar de que la recepción se cerró (FR-015, FR-016, FR-017)
- [X] T037 [US3] Verificar con el banco de T011 los cinco escenarios de la historia 3 de `spec.md`: 200 fotos generadas más un `.pdf`, un HEIC y un `.jpg` vacío; cortar la conexión a la mitad y reintentar; cerrar la recepción a la mitad y seguir con el código nuevo; y simular `lleno`. Al final, `index.html` tiene exactamente 200 fotos nuevas (SC-003). Repetir la comprobación de ES5
- [ ] T038 [US3] (tablet) Completar `quickstart.md` §6: 20 fotos en menos de 2 minutos (SC-002), 200 con el reloj a la vista (SC-004), memoria al principio y al final, y falta de espacio, la última. Anotar las medidas en `specs/002-recibir-fotos-wifi/research.md`

**Checkpoint**: las tres historias están completas

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: documentación y validación final

- [X] T039 [P] Actualizar `README.md`: la recepción en "Características" y "Uso", que solo existe con la app Android, que no conviene usarla en un wifi público porque las fotos viajan sin cifrar, y los formatos admitidos
- [X] T040 [P] Actualizar `android/README.md`: cómo usarla, qué hacer si la laptop no llega a la tablet (misma red, red de invitados), que se cierra sola a los 10 minutos, los límites conocidos (cambio de dirección a mitad de un envío, orden de las fotos con Drive) y las pruebas nuevas
- [X] T041 [P] Actualizar `CLAUDE.md`: arquitectura de la recepción (`Recepcion`, `ServidorFotos`, canal `/recepcion/` en vez de `PortarretratoApp` y por qué), que `enviar.html` es la única página aparte de `index.html` y la abre la laptop, y que `guardarFoto` avisa al terminar la transacción
- [X] T042 Ejecutar todas las comprobaciones de `quickstart.md` §1 y §2 sobre `index.html`, `enviar.html` y `android/`, y comprobar con `git diff` que no cambiaron `Cuidador`, `ServicioBateria`, `Ayudante`, `cargador.c`, `Puente` ni el manifiesto (FR-024)
- [ ] T043 (tablet) Completar lo que quede de `quickstart.md`: pasos 7 y 8 de §4 (navegadores y sin internet), la comparación de fotos y alarmas antes y después de instalar (SC-008), y el uso por alguien que no la conozca (SC-001). Anotar lo que no se pueda hacer, como Safari, al final de `specs/002-recibir-fotos-wifi/quickstart.md`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: sin dependencias. T002 puede esperar a tener la tablet, pero es el mayor riesgo del plan: conviene hacerla antes que nada.
- **Foundational (Phase 2)**: después de T001. Bloquea todas las historias.
- **User Stories (Phase 3-5)**: en orden, P1 → P2 → P3, porque comparten archivos.
- **Polish (Phase 6)**: después de las historias que se vayan a entregar.

### User Story Dependencies

- **US1**: solo depende de la base.
- **US2**: el cierre automático y el bloqueo solo dependen de la base y de `entrar` (T014, T015). Los casos con una foto a medias necesitan el
  resto de US1.
- **US3**: amplía el envío de US1. No depende de US2, salvo el mensaje de recepción cerrada (T028).

### Within Phase 2

```text
T003 → T005 ─┐
T004 ────────┴→ T006 → T008 ─┐
T007 (antes de T008) ────────┤
T009 → T010 ─────────────────┴→ T011
```

### Within Each User Story

Primero las pruebas, después `Recepcion`, `ServidorFotos`, `Principal`, las páginas y, al final, la verificación.

### Parallel Opportunities

Hay tres frentes en archivos distintos, unidos por el contrato: Java, `index.html` y `enviar.html`.

- Fase 2: T003, T004, T007 y T009 entre sí.
- Fase 3: T012 y T013 entre sí; T019 y T020, junto a T014-T018.
- Fase 4: T023 y T024 entre sí; T028, junto a T025-T027.
- Fase 5: T031 y T032 entre sí; T035 y T036, junto a T033 y T034.
- Fase 6: T039, T040 y T041 entre sí.

---

## Parallel Example: User Story 1

```text
Primero:  T012 en RecepcionTest.java          +  T013 en ServidorFotosTest.java
Después:  T014 → T015 → T016 (Java)           +  T017 → T018 en index.html  +  T019 → T020 en enviar.html
Al final: T021, que une los tres
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Fases 1 y 2: la tablet abre y cierra una recepción vacía.
2. Fase 3: envío de fotos con código.
3. **Parar y validar**: T021 y, con la tablet, T022.
4. Para usarla a diario, seguir con la fase 4 antes de dejarla instalada.

### Incremental Delivery

Cada historia añade una capacidad sin rehacer la anterior: enviar, después cerrarse sola y por último los álbumes grandes. Tras cada punto de
control, el portarretrato queda utilizable.

---

## Cobertura de requisitos

| Requisitos | Tareas |
| --- | --- |
| FR-001 a FR-006, abrir y cerrar | T005, T006, T008, T010, T018, T025 - T027 |
| FR-007 a FR-010, quién puede enviar | T005, T006, T014, T015, T025, T028 |
| FR-011 a FR-017, enviar | T007, T015, T019, T020, T028, T033 - T036 |
| FR-018 a FR-021, fotos recibidas | T009, T014 - T017, T020, T026 |
| FR-022 a FR-025, convivencia | T010, T017, T027, T029, T030, T042 |
| SC-001 a SC-008 | T010, T022, T029, T030, T037, T038, T043 |

## Notes

- Hacer un commit al cerrar cada punto de control, solo si la persona propietaria lo pide.
- Una tarea se marca hecha cuando su resultado se comprobó, no cuando se escribió el código.
- Si algo contradice a `data-model.md` o `contracts/interfaz.md`, corregir primero el documento.
