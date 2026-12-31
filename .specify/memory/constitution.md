<!--
INFORME DE IMPACTO (temporal: borrar antes de confirmar este archivo en git)

Versión: plantilla sin rellenar → 1.0.0 (primera adopción)

Principios (todos nuevos; la plantilla traía cinco huecos y se usan siete):
  I.   La tablet vieja manda
  II.  Una sola página, sin maquinaria
  III. Funciona sola, con o sin red
  IV.  La batería primero (NO NEGOCIABLE)
  V.   Las fotos y los datos son del usuario
  VI.  Lo crítico se prueba
  VII. Decir la verdad sobre el equipo

Secciones añadidas: Restricciones técnicas; Flujo de desarrollo y controles de calidad; Governance
Secciones eliminadas: ninguna

Pendientes: ningún hueco sin rellenar.
Desfase encontrado al revisar: FORMATO_24H está en CONFIG pero falta en la tabla de README.md.
-->

# Portarretrato Constitution

Portarretrato convierte una tablet Android antigua en un marco de fotos con calendario y reloj,
encendido y enchufado de forma permanente. Lo forman una página, `index.html`, y una app Android
(`android/`) que la muestra y cuida la batería.

En este documento, **DEBE** y **NO DEBE** equivalen a MUST y MUST NOT: son obligatorios.
**DEBERÍA** equivale a SHOULD: admite excepciones si se justifican por escrito en el plan.

## Core Principles

### I. La tablet vieja manda

- El JavaScript de `index.html` DEBE ser ES5 válido: `var` y funciones normales, sin `let`, `const`,
  flechas, plantillas de texto, clases ni `async`.
- Toda API que no exista en un navegador antiguo DEBE usarse solo tras comprobar que está disponible,
  y su ausencia NO DEBE producir errores ni impedir el arranque.
- El CSS DEBE declarar flexbox con y sin prefijo (`-webkit-box`, `-webkit-flex`, `flex`) y dimensionar
  la pantalla con `vh`, `vw` o porcentajes.
- Todo cambio visual DEBE funcionar en horizontal y en vertical.

**Por qué**: el equipo de destino es una Galaxy Tab 2. Un solo error de sintaxis moderna deja la
pantalla en negro, y en la pared no hay consola donde verlo.

### II. Una sola página, sin maquinaria

- La página DEBE ser un único `index.html` con CSS y JS en línea, que funcione al abrirlo en un
  navegador, sin compilar, sin servidor y sin gestor de paquetes.
- NO DEBE incorporar librerías, fuentes ni recursos cargados de terceros.
- `index.html` DEBE existir una sola vez en el repositorio. La app Android lo copia al compilar.
- Todo ajuste pensado para el usuario DEBE vivir en `CONFIG`, con un valor por defecto que funcione y
  su fila en la tabla de `README.md`.
- La app Android NO DEBE tener dependencias en tiempo de ejecución. Las de prueba se permiten.
- Una función nueva DEBERÍA resolverse con el código existente antes de añadir archivos o capas.

**Por qué**: el proyecto lo mantiene una persona y debe poder modificarse dentro de años sin
reconstruir un entorno. Dos copias de la página acabarían siendo distintas.

### III. Funciona sola, con o sin red

- Calendario, reloj y fotos guardadas DEBEN funcionar sin internet, sin Google, sin la app Android y
  sin root. Cada integración es opcional y su fallo NO DEBE afectar al resto.
- Los datos remotos DEBEN guardarse en caché, para seguir mostrando lo último recibido sin conexión.
- Una foto o una respuesta defectuosa DEBE omitirse y reintentarse más tarde, nunca detener la
  presentación.
- El portarretrato DEBE recuperarse sin intervención: volver al encender la tablet, cerrar los
  paneles abandonados y liberar memoria a diario.
- La memoria NO DEBE crecer con el número de fotos: las imágenes se leen de una en una.

**Por qué**: es un objeto de pared que pasa semanas sin que nadie lo toque, con muy poca memoria.

### IV. La batería primero (NO NEGOCIABLE)

- **Ante la duda, carga normal.** Si falta un dato, falla el ayudante, no hay root, el chip es otro o
  no obedece, la app DEBE devolver el control de la carga al sistema.
- `cargador.c` DEBE escribir únicamente el registro `0x05`, con los valores `0x08` (carga normal) o
  `0x04` (suspendida), y solo en un chip llamado `smb136-charger`. Si encuentra otro valor en ese
  registro, NO DEBE tocarlo.
- `cargador.c` DEBE restaurar `0x08` al cerrarse su entrada, al dejar de recibir órdenes o al recibir
  una señal de terminación. El ciclo del servicio DEBE ser bastante menor que ese plazo de espera.
- NO DEBE modificarse el voltaje de flotación (registro `0x02`): el kernel tomaría el corte anticipado
  como carga completa y descalibraría el medidor.
- Los límites de seguridad por voltaje y temperatura DEBEN mandar sobre el porcentaje y sobre `CONFIG`.
  Los valores del usuario DEBEN acotarse a rangos seguros en `Cuidador`.
- Hacer más permisivo un límite de seguridad, o escribir otro registro o valor, exige enmendar antes
  esta constitución, citando la fuente técnica y una medición en el equipo real.
- La página NO DEBE poder dar órdenes al chip. El puente `PortarretratoApp` solo expone el estado y
  unos límites que la app vuelve a acotar.

**Por qué**: es una batería de litio vieja, siempre enchufada y sin vigilancia; un error aquí puede
dañar el equipo o a alguien. Además, la página ejecuta código remoto cuando se activa JSONP, así que
no puede ser de confianza para esto. Este principio no admite excepciones en un plan.

### V. Las fotos y los datos son del usuario

- Las fotos elegidas en la galería DEBEN quedarse en el dispositivo. La página NO DEBE enviarlas a
  ningún servicio, ni incluir analítica o telemetría.
- Quitar o borrar fotos DEBE pedir confirmación y NO DEBE tocar los originales de la galería.
- La identidad del almacén DEBE mantenerse estable: base IndexedDB `portarretrato`, almacén `fotos`,
  origen `https://appassets.androidplatform.net` y `applicationId` `com.frako.portarretrato`. Cambiar
  cualquiera de ellos exige una migración que conserve las fotos.
- Si una operación borra fotos sin remedio, como reinstalar con otra firma, la documentación DEBE
  advertirlo antes del paso que lo provoca.
- Los valores reales de `URL_SCRIPT` y `CLAVE`, y las claves de firma, NO DEBEN subirse al repositorio.
- Los textos externos, como los títulos de eventos, DEBEN mostrarse con `textContent`, nunca como HTML.

**Por qué**: las fotos guardadas no tienen copia de seguridad en la app, y muestran a la familia de
quien usa el marco.

### VI. Lo crítico se prueba

- Las decisiones de carga DEBEN vivir en `Cuidador`, como lógica pura sin clases de Android.
- Todo cambio en `Cuidador` DEBE incluir pruebas en `CuidadorTest`. Todo cambio en `cargador.c` DEBE
  incluirlas en `probar_cargador.py`, contra el chip simulado.
- Un fallo de carga visto en el equipo real DEBE convertirse en una prueba con los valores medidos
  antes de corregirse.
- Ningún cambio en `android/` se da por terminado con pruebas en rojo, omitidas o debilitadas.
- La página no tiene pruebas automáticas. Sus cambios DEBEN verificarse a mano según la lista de
  controles de este documento.

**Por qué**: el control de carga no se puede ensayar a base de errores en una batería real. En la
página, el coste de una infraestructura de pruebas supera hoy el riesgo.

### VII. Decir la verdad sobre el equipo

- La interfaz DEBE mostrar lo que ocurre, no lo que se pidió: si la carga no se controla, o el
  medidor no es creíble, DEBE decirlo e indicar el motivo.
- Un valor dudoso DEBE presentarse como estimado.
- La documentación y los comentarios DEBEN distinguir lo medido en la tablet, lo tomado de una fuente
  y lo supuesto. Las constantes de hardware DEBEN indicar su origen.
- NO DEBE afirmarse que algo funciona en la tablet si solo se probó en un emulador, un simulador o un
  navegador de escritorio.

**Por qué**: el medidor real llegó a marcar 99 % con la batería a un 20-35 %. Creer un dato sin
contrastarlo ya habría dado decisiones equivocadas.

## Restricciones técnicas

| Ámbito | Restricción |
| --- | --- |
| Equipo de referencia | Galaxy Tab 2 7.0 (GT-P3113 / P3110), LineageOS 14.1, API 25 |
| Página | HTML, CSS y JS ES5 en `index.html`; IndexedDB para fotos y `localStorage` para caché y para el estado de alarma, temporizador y cronómetro |
| App | Java 11, `minSdk` 24, `targetSdk` 25, `armeabi-v7a`; sin publicación en Play Store |
| Ayudante nativo | C (`gnu11`) compilado con `-Wall -Wextra -Werror`; ejecutable aparte, como root |
| Google (opcional) | Apps Script propio por JSONP; `Codigo.gs` no está en este repositorio |
| Idioma | Interfaz, identificadores, comentarios y documentación de uso en español |

- Solo el ayudante nativo corre como root. La app y la página NO DEBEN ejecutar nada más con `su`.
- La página NO DEBE navegar fuera de sí misma dentro de la app.
- Cambiar una fila de esta tabla es una enmienda.

## Flujo de desarrollo y controles de calidad

1. Las funciones nuevas siguen Spec Kit: especificación, plan, tareas e implementación. Las
   correcciones pequeñas y la documentación pueden hacerse directamente, cumpliendo los principios.
2. Los planes DEBEN respetar la estructura actual (`index.html` y `android/`). NO DEBEN añadir `src/`,
   empaquetadores ni frameworks por venir en una plantilla.
3. Un cambio que altere el uso, los ajustes o la arquitectura DEBE actualizar en la misma entrega
   `README.md`, `android/README.md` o `CLAUDE.md`, según corresponda.

Antes de dar un cambio por terminado:

| Si cambia | Control obligatorio |
| --- | --- |
| `index.html` | Abrirlo en un navegador, en horizontal y vertical, sin errores en consola; revisar que el JS sea ES5; probar sin red y con `URL_SCRIPT` vacío |
| Almacén de fotos | Además, comprobar que las fotos guardadas con la versión anterior siguen ahí |
| `Cuidador` | `./gradlew testDebugUnitTest` |
| `cargador.c` | `pruebas/probar_cargador.py`, con el comando de `android/README.md` |
| Cualquier parte de `android/` | `./gradlew assembleRelease` sin errores |
| Control de carga | Además, verificar en la tablet que suspende, reanuda y restaura la carga al cerrar la app |

Si un control no puede hacerse, por ejemplo por no tener la tablet a mano, DEBE quedar escrito como
pendiente en la entrega.

## Governance

- **Autoridad**: esta constitución prevalece sobre cualquier otra práctica del proyecto. `CLAUDE.md`
  es la guía de desarrollo diaria; si la contradice, manda la constitución y se corrige `CLAUDE.md`.
- **Enmiendas**: se proponen con su motivo y su efecto sobre el código existente, y las aprueba la
  persona propietaria del repositorio. La misma entrega DEBE actualizar los documentos afectados y,
  si el código deja de cumplir, incluir un plan de migración.
- **Versiones**: MAJOR al eliminar un principio o redefinirlo de forma incompatible; MINOR al añadir un
  principio o sección, o ampliarlos de forma sustancial; PATCH para aclaraciones sin cambio de fondo.
- **Cumplimiento**: cada plan DEBE completar su *Constitution Check* antes de diseñar y repetirlo
  después. Toda excepción DEBE justificarse en *Complexity Tracking* con la alternativa más simple que
  se descartó. El principio IV no admite excepciones: solo una enmienda.
- **Revisión**: antes de integrar un cambio se comprueba contra los principios que toca. Un
  incumplimiento detectado en código ya existente se corrige o se registra como tarea.

**Version**: 1.0.1 | **Ratified**: 2026-12-31 | **Last Amended**: 2026-12-31
