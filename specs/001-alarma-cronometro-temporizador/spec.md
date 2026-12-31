# Feature Specification: Alarma, temporizador y cronómetro

**Feature Branch**: `001-alarma-cronometro-temporizador` (sin crear: no hay un hook de ramas configurado)

**Created**: 2026-12-31

**Status**: Draft

**Input**: User description: "quiero agregarle otras funcionalidades al porta retrato, quiero las funcionalidades basicas de alarma, cronometro y tiempo hacia atras, tambien quiero que investigues en internet otras cosas interesante que le podria agregar"

**Alcance**: esta especificación cubre las tres funciones pedidas. Las ideas investigadas están en [ideas.md](ideas.md); cada una que se elija tendrá su propia especificación.

En este documento, **DEBE** y **NO DEBE** equivalen a MUST y MUST NOT. Un **aviso** es la pantalla y el sonido con que el portarretrato anuncia que llegó la hora de una alarma o que terminó un temporizador.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Despertarse o recordar algo con una alarma (Priority: P1)

Una persona de la casa toca el portarretrato, abre "Alarmas", elige la hora y los días, y guarda. A esa hora el portarretrato suena y muestra un aviso grande, aunque sea de noche y la pantalla esté atenuada. La persona lo detiene o lo pospone con un toque.

**Why this priority**: es la función que más aprovecha un aparato siempre encendido y con reloj a la vista, y la única que debe funcionar sola, horas después de que alguien la configure. El aviso y el sonido que necesita sirven también para el temporizador.

**Independent Test**: crear una alarma para dentro de dos minutos, no tocar nada más y comprobar que suena, que se ve, y que se puede posponer y detener.

**Acceptance Scenarios**:

1. **Given** no hay alarmas, **When** la persona crea una para las 7:00 de lunes a viernes, **Then** aparece activada en la lista y la pantalla principal indica cuál es la próxima alarma.
2. **Given** una alarma activada para las 7:00, **When** llegan las 7:00 de uno de sus días, **Then** suena y aparece un aviso con la hora, su nombre si lo tiene, y los botones "Detener" y "Posponer".
3. **Given** el modo noche está atenuando la pantalla, **When** suena una alarma, **Then** el aviso se ve con el brillo normal y la atenuación vuelve al terminar.
4. **Given** una alarma sonando, **When** la persona toca "Posponer", **Then** el sonido para, la pantalla principal indica a qué hora volverá a sonar, y suena de nuevo a los 10 minutos.
5. **Given** una alarma sin días de repetición, **When** suena y se detiene, **Then** queda desactivada en la lista, sin borrarse.
6. **Given** una alarma sonando, **When** nadie la atiende en 10 minutos, **Then** deja de sonar y queda en pantalla el mensaje de que sonó y nadie la atendió, hasta que alguien lo cierre.
7. **Given** varias alarmas guardadas, **When** el portarretrato se reinicia o hace su recarga diaria, **Then** todas siguen en la lista con la misma configuración.

---

### User Story 2 - Contar tiempo hacia atrás (Priority: P2)

Alguien pone algo en el horno, toca el portarretrato, abre "Temporizador", elige 15 minutos e inicia. Las fotos siguen pasando con el tiempo restante a la vista, y al llegar a cero el portarretrato avisa.

**Why this priority**: es de uso diario y reutiliza el aviso de la alarma, pero alguien suele estar cerca cuando termina, así que un fallo es menos grave que el de una alarma.

**Independent Test**: iniciar un temporizador de un minuto, volver a las fotos, comprobar que el tiempo restante sigue visible y que avisa al llegar a cero.

**Acceptance Scenarios**:

1. **Given** la pantalla del temporizador, **When** la persona toca una duración rápida (1, 5, 10, 15 o 30 minutos) e inicia, **Then** empieza a contar hacia atrás desde ese valor.
2. **Given** la pantalla del temporizador, **When** la persona elige horas, minutos y segundos a mano, **Then** puede iniciar cualquier duración entre 1 segundo y 23 h 59 min 59 s.
3. **Given** un temporizador en marcha, **When** la persona vuelve a la pantalla principal, **Then** las fotos siguen pasando y el tiempo restante está visible y actualizado.
4. **Given** un temporizador en marcha, **When** la persona lo pausa y después lo reanuda, **Then** continúa desde el tiempo que quedaba.
5. **Given** un temporizador en marcha o en pausa, **When** la persona lo cancela, **Then** desaparece de la pantalla principal y no avisa.
6. **Given** un temporizador en marcha, **When** llega a cero, **Then** suena y aparece un aviso con la duración que tenía y los botones "Detener" y "Repetir", que vuelve a iniciar la misma duración.

---

### User Story 3 - Medir cuánto dura algo (Priority: P3)

Alguien hace ejercicio o juega con sus hijos y quiere medir el tiempo. Abre "Cronómetro", lo inicia, lo pausa y lo pone a cero.

**Why this priority**: es la más sencilla y la menos crítica. No necesita avisar ni sonar.

**Independent Test**: iniciar el cronómetro junto a otro de referencia, pausar y reanudar, y comparar las lecturas.

**Acceptance Scenarios**:

1. **Given** el cronómetro en cero, **When** la persona lo inicia, **Then** el tiempo avanza a la vista con décimas de segundo.
2. **Given** el cronómetro en marcha, **When** la persona lo pausa y lo reanuda, **Then** continúa desde el valor en que se detuvo.
3. **Given** el cronómetro en pausa, **When** la persona toca "Reiniciar", **Then** vuelve a cero y queda detenido.
4. **Given** el cronómetro en marcha, **When** la persona vuelve a la pantalla principal, **Then** el tiempo sigue corriendo y se ve allí, en horas, minutos y segundos.

---

### Edge Cases

- **Dos avisos a la vez**: si algo llega a su hora mientras otro aviso suena, se suma al mismo aviso, que los nombra a todos. "Detener" los detiene todos. "Posponer" pospone las alarmas y da por terminado el temporizador.
- **Recarga diaria de las 4:00**: no interrumpe un aviso que esté sonando ni pierde alarmas, posposiciones, temporizador o cronómetro. Una alarma puesta a las 4:00 suena.
- **Portarretrato apagado o cerrado a la hora de un aviso**: si vuelve antes de 5 minutos, avisa en ese momento. Si vuelve más tarde, no suena, pero muestra qué aviso se perdió y a qué hora era.
- **Diálogo olvidado**: si alguien dejó abierta una confirmación, como la de borrar fotos, o un formulario a medias, el aviso suena y se ve igualmente.
- **Selector de fotos abierto**: si la persona está eligiendo fotos de la galería, el aviso suena, y se ve al volver al portarretrato.
- **Sonido no disponible**: si el equipo no permite reproducir sonido, el aviso se ve igual y dice que no pudo sonar.
- **Volumen en cero**: el portarretrato no puede garantizar que se oiga; por eso ofrece un botón para probar el sonido al configurar la alarma.
- **Cambio de hora o corrección del reloj**: las alarmas siguen la hora que muestra el reloj del portarretrato. Una misma alarma no suena dos veces el mismo día porque el reloj retroceda.
- **Alarma creada para una hora que ya pasó hoy**: si no se repite, suena mañana, y así se indica al guardarla.
- **Alarma editada, desactivada o borrada mientras está pospuesta**: se cancela la posposición.
- **Guardado imposible**: si el equipo no deja guardar la alarma, se avisa a la persona en vez de mostrarla como guardada.
- **Cronómetro olvidado**: al llegar a 99 h 59 min 59 s se detiene y conserva el valor.

## Requirements *(mandatory)*

### Functional Requirements

**Acceso y pantalla principal**

- **FR-001**: La persona DEBE poder abrir alarmas, temporizador y cronómetro desde el panel que aparece al tocar la pantalla.
- **FR-002**: La pantalla principal DEBE mostrar, sin tapar la foto, el reloj ni el calendario: la próxima alarma activada o pospuesta, el tiempo restante del temporizador y el tiempo del cronómetro, cada uno solo cuando exista. En pausa, DEBE indicarlo.
- **FR-003**: Tocar uno de esos indicadores DEBE abrir su pantalla.
- **FR-004**: Las pantallas de estas funciones DEBEN cerrarse solas tras 60 segundos sin toques, o tras 5 minutos si muestran un temporizador o un cronómetro en marcha. Cerrarlas NO DEBE detener ninguna cuenta.
- **FR-005**: Las horas DEBEN mostrarse en 12 o 24 horas, y la semana empezar en domingo o lunes, según los ajustes que ya tiene el portarretrato.

**Alarmas**

- **FR-006**: La persona DEBE poder crear, editar, activar, desactivar y borrar alarmas, hasta un máximo de 10. Borrar DEBE pedir confirmación.
- **FR-007**: Cada alarma DEBE tener una hora y un minuto y, de forma opcional, días de la semana en que se repite y un nombre corto.
- **FR-008**: Una alarma sin días de repetición DEBE sonar una sola vez y quedar desactivada después.
  Una alarma que se repite NO DEBE sonar dos veces el mismo día porque el reloj se corrija.
- **FR-009**: Al guardar o activar una alarma, el portarretrato DEBE indicar cuánto falta para que suene.
- **FR-010**: La persona DEBE poder posponer una alarma que suena, tantas veces como quiera. La posposición DEBE durar 10 minutos por defecto y poder cambiarse en los ajustes.
- **FR-011**: La persona DEBE poder cancelar una posposición antes de que vuelva a sonar. Editar,
  desactivar o borrar la alarma también DEBE cancelarla.

**Temporizador**

- **FR-012**: La persona DEBE poder iniciar una cuenta hacia atrás con una duración rápida (1, 5, 10, 15 o 30 minutos) o elegida a mano, entre 1 segundo y 23 h 59 min 59 s.
- **FR-013**: La persona DEBE poder pausar, reanudar y cancelar el temporizador. Hay un solo temporizador a la vez.
- **FR-014**: Al terminar, el temporizador DEBE avisar y ofrecer repetir la misma duración.

**Cronómetro**

- **FR-015**: La persona DEBE poder iniciar, pausar, reanudar y poner a cero el cronómetro.
- **FR-016**: El cronómetro DEBE mostrar décimas de segundo en su pantalla, y horas, minutos y segundos en la principal.
  Al llegar a 99 h 59 min 59 s DEBE detenerse y conservar el valor.

**Avisos**

- **FR-017**: Un aviso DEBE verse por encima de cualquier otra cosa del portarretrato, con brillo normal aunque esté activo el modo noche, y la atenuación DEBE volver al terminar.
- **FR-018**: Un aviso DEBE sonar de forma repetida hasta que alguien lo atienda, con un máximo de 10 minutos. Si nadie lo atiende, DEBE quedar un mensaje visible hasta que alguien lo cierre.
- **FR-019**: Solo los botones del aviso DEBEN detenerlo o posponerlo. Un toque fuera de ellos NO DEBE tener efecto.
- **FR-020**: Ningún panel, formulario o confirmación abiertos DEBEN impedir o retrasar un aviso.
- **FR-021**: Si coinciden varios avisos, DEBEN agruparse en uno que los nombre a todos, sin perder ninguno.
  "Detener" DEBE detenerlos todos; "Posponer" DEBE posponer las alarmas y dar por terminado el temporizador.
- **FR-022**: Si el sonido no puede reproducirse, el aviso DEBE decirlo en pantalla.
- **FR-023**: La persona DEBE poder probar el sonido desde la pantalla de alarmas y desde la del temporizador.

**Continuidad y convivencia con lo existente**

- **FR-024**: Las alarmas, las posposiciones, el temporizador y el cronómetro DEBEN conservarse si el portarretrato se recarga, se cierra o se reinicia. El tiempo que estuvo cerrado DEBE contar para el temporizador y el cronómetro que estaban en marcha.
- **FR-025**: Si el portarretrato vuelve hasta 5 minutos después de la hora de un aviso, DEBE avisar al volver. Si pasaron más, DEBE mostrar qué aviso se perdió y a qué hora era, sin sonar.
- **FR-026**: La recarga diaria DEBE esperar a que termine el aviso que esté sonando.
- **FR-027**: Las tres funciones, incluido el sonido, DEBEN funcionar sin internet, sin Google y sin permisos especiales en la tablet.
- **FR-028**: El calendario, las fotos guardadas, el reloj, el modo noche y el cuidado de la batería DEBEN seguir funcionando igual que antes.
- **FR-029**: Todo DEBE poder usarse con el dedo en horizontal y en vertical, sin desplazar la pantalla para llegar a los botones de un aviso.
- **FR-030**: Si una alarma no puede guardarse, el portarretrato DEBE decirlo y NO DEBE mostrarla como guardada.

### Key Entities

- **Alarma**: hora y minuto, días de repetición (ninguno o varios), nombre opcional y si está activada. Puede tener una posposición pendiente, con la hora a la que volverá a sonar.
- **Temporizador**: duración elegida, tiempo restante y estado (en marcha, en pausa o terminado). Solo existe uno.
- **Cronómetro**: tiempo acumulado y estado (en cero, en marcha o en pausa). Solo existe uno.
- **Aviso**: una o varias alarmas o un temporizador que llegaron a su hora, con el momento previsto y su resultado (atendido, pospuesto, sin atender o perdido).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Con el portarretrato encendido y a la vista, el 100 % de las alarmas de una semana de prueba, con al menos dos al día y una entre las 3:55 y las 4:05, avisan en los 2 segundos siguientes a su hora.
- **SC-002**: Una persona que no lo ha usado antes crea una alarma en menos de 45 segundos, sin ayuda.
- **SC-003**: Desde las fotos, iniciar un temporizador con una duración rápida requiere 4 toques o menos.
- **SC-004**: Un temporizador de 60 minutos avisa con menos de 2 segundos de diferencia frente a un reloj de referencia, y un cronómetro de 60 minutos difiere menos de 1 segundo.
- **SC-005**: Tras un reinicio, una recarga diaria y un apagado de 10 minutos, se conservan todas las alarmas y las cuentas en marcha muestran el valor correcto, con 2 segundos de tolerancia.
- **SC-006**: El aviso de una alarma se lee a 2 metros, y se detiene con un solo toque.
- **SC-007**: Tras una semana de uso, las fotos guardadas son las mismas y siguen pasando con el intervalo configurado.
- **SC-008**: Las tres funciones superan sus escenarios de aceptación con el wifi apagado.

## Assumptions

- **"Tiempo hacia atrás" es un temporizador de cocina**: una cuenta de horas, minutos y segundos. La cuenta de días hasta una fecha, como un cumpleaños, está en [ideas.md](ideas.md).
- **La tablet está encendida y muestra el portarretrato**, que es su uso normal. No se intenta encender una tablet apagada para que suene.
- **La garantía de sonido vale para la app Android.** En un navegador normal, el sonido puede quedar bloqueado después de cada recarga hasta que alguien toque la pantalla. En ese caso el aviso se ve y lo dice (FR-022), y la documentación lo advertirá.
- **El volumen lo pone la persona** con los botones de la tablet. El portarretrato no lo cambia.
- **Un solo tono**, incluido en el portarretrato, para alarmas y temporizador.
- **Las alarmas son de la tablet**: no se sincronizan con el teléfono ni con Google, y cualquiera que toque el portarretrato puede cambiarlas.
- **El reloj de la tablet es correcto.** Las cuentas que siguen tras un reinicio dependen de él.
- **Valores elegidos por criterio propio**, fáciles de cambiar: 10 minutos de posposición, 10 minutos sonando como máximo, 5 minutos de margen para avisos atrasados, 10 alarmas como máximo.
- **Fuera de alcance**: vueltas parciales en el cronómetro, varios temporizadores a la vez, elegir tono o música, volumen que sube poco a poco, amanecer en pantalla, control por voz y alarmas creadas desde eventos del calendario.
