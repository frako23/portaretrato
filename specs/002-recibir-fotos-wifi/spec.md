# Feature Specification: Recibir fotos por wifi

**Feature Branch**: `002-recibir-fotos-wifi` (sin crear: no hay un hook de ramas configurado)

**Created**: 2026-12-31

**Status**: Draft

**Input**: User description: "programalo", en respuesta a la opción de subida directa propuesta para "quiero conectarme por wifi con mi laptop para transferirle fotos": abrir en el navegador de la laptop una dirección de la tablet, arrastrar las fotos y que salgan solas en la presentación, con una clave para que nadie más en la red pueda subir cosas.

En este documento, **DEBE** y **NO DEBE** equivalen a MUST y MUST NOT. La **recepción** es el modo en que el portarretrato acepta fotos por wifi: empieza cuando alguien la abre en la tablet y termina al cerrarla. La **página de envío** es lo que se ve en el navegador de la laptop al abrir la dirección de la tablet.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Pasar fotos de la laptop al portarretrato (Priority: P1)

Una persona de la casa toca el portarretrato y elige "Recibir por wifi". La tablet muestra una dirección y un código. La persona abre esa dirección en el navegador de su laptop, escribe el código, arrastra unas fotos y las ve pasar en el portarretrato, sin instalar nada ni elegirlas otra vez en la tablet.

**Why this priority**: es la función pedida. Por sí sola ya sustituye al cable y a las aplicaciones de terceros. El código forma parte de ella porque, sin él, cualquiera en la red podría poner fotos en la pared.

**Independent Test**: con la tablet y la laptop en el mismo wifi, abrir la recepción, enviar tres fotos desde la laptop, cerrar la recepción y comprobar que las tres salen en la presentación.

**Acceptance Scenarios**:

1. **Given** la tablet está conectada al wifi, **When** la persona elige "Recibir por wifi" en el panel, **Then** la tablet muestra la dirección que hay que abrir y un código de 6 cifras.
2. **Given** la recepción abierta, **When** la persona abre la dirección en la laptop y escribe el código correcto, **Then** puede arrastrar fotos o elegirlas con un botón.
3. **Given** el código aceptado, **When** la persona envía varias fotos, **Then** quedan guardadas en el portarretrato y tanto la laptop como la tablet dicen cuántas llegaron.
4. **Given** unas fotos recién recibidas, **When** se cierra la recepción, **Then** entran en la presentación sin reiniciar nada, y salen todas antes de que se repita una foto.
5. **Given** la recepción abierta, **When** alguien escribe un código equivocado, **Then** la página de envío lo dice y no permite enviar.
6. **Given** una foto tomada con el teléfono en vertical, **When** se recibe, **Then** se ve derecha.

---

### User Story 2 - Que solo entre quien yo quiero y solo cuando quiero (Priority: P2)

La persona termina de pasar las fotos y cierra la recepción, o se olvida de cerrarla. En los dos casos el portarretrato deja de aceptar fotos y vuelve a ser un marco, sin quedar abierto a la red durante semanas.

**Why this priority**: el portarretrato está siempre encendido y nadie lo vigila. Dejar la entrada abierta es el mayor riesgo de esta función, aunque el código de la historia 1 ya cubre el caso inmediato.

**Independent Test**: abrir la recepción, no enviar nada durante 10 minutos y comprobar que se cierra sola y que la dirección ya no responde. Abrirla de nuevo y comprobar que el código es otro.

**Acceptance Scenarios**:

1. **Given** nadie ha abierto la recepción, **When** alguien abre la dirección de la tablet desde otro equipo, **Then** el portarretrato no responde.
2. **Given** la recepción abierta, **When** la persona toca "Cerrar" en la tablet, **Then** deja de aceptar fotos en el momento y vuelve la presentación.
3. **Given** la recepción abierta, **When** pasan 10 minutos sin que llegue una foto ni se acepte un código, **Then** se cierra sola.
4. **Given** una recepción cerrada, **When** se abre otra, **Then** el código es nuevo y el anterior no sirve, tampoco en la laptop que ya lo había usado.
5. **Given** la recepción abierta, **When** se escriben 5 códigos equivocados seguidos, **Then** no se acepta ningún código durante 1 minuto, y quien ya estaba dentro puede seguir enviando.
6. **Given** una laptop con el código aceptado, **When** usa la página de envío, **Then** solo puede añadir fotos: no ve, descarga ni borra las que ya hay.

---

### User Story 3 - Pasar un álbum entero sin perder ninguna (Priority: P3)

La persona vuelve de un viaje y arrastra 200 fotos de golpe. Ve cómo avanza, puede dejar la laptop trabajando y, si alguna falla o se corta el wifi, sabe cuáles faltan y las reintenta sin repetir las demás.

**Why this priority**: la historia 1 basta para unas pocas fotos. Con muchas, un fallo en silencio obligaría a compararlas una por una.

**Independent Test**: enviar 200 fotos, entre ellas un archivo dañado y un documento, cortar el wifi de la laptop a la mitad, reconectar, reintentar y comprobar que hay exactamente una copia de cada foto válida.

**Acceptance Scenarios**:

1. **Given** un envío en curso, **When** la persona mira la laptop, **Then** ve cuántas fotos van, cuántas faltan y el resultado de cada una.
2. **Given** un envío con un archivo que no es una foto o está dañado, **When** le llega el turno, **Then** se marca con su motivo y el resto continúa.
3. **Given** un envío en curso, **When** se corta la conexión, **Then** la laptop lo dice y ofrece reintentar, y las fotos ya confirmadas se conservan.
4. **Given** un envío interrumpido, **When** la persona reintenta con la misma recepción abierta, **Then** solo se envían las que faltan y ninguna queda repetida.
5. **Given** un envío en curso, **When** la tablet se queda sin espacio, **Then** la laptop y la tablet lo dicen, el envío se detiene y las fotos ya guardadas siguen intactas.

---

### Edge Cases

- **Tablet sin wifi**: al abrir la recepción, dice que hace falta conectarse a una red en lugar de mostrar una dirección que no sirve.
- **Wifi sin internet**: funciona igual. Solo hace falta que los dos equipos estén en la misma red.
- **La laptop no llega a la tablet**: puede estar en otra red o en una red de invitados que aísla los equipos. La ayuda aparece en la tablet, junto a la dirección, porque en ese caso la laptop solo muestra el error de su navegador.
- **La dirección de la tablet cambia con la recepción abierta**: la pantalla muestra la nueva dirección, o avisa de que se perdió el wifi.
- **Una alarma o un temporizador llega a su hora durante un envío**: el aviso suena y se ve por encima, como siempre. El envío continúa y la recepción sigue ahí al atenderlo.
- **Recarga diaria de las 4:00**: espera a que se cierre la recepción. Como esta se cierra sola, la recarga nunca se pierde.
- **La tablet se reinicia o la app se cierra a mitad de un envío**: las fotos confirmadas se conservan, ninguna queda a medias y la recepción vuelve cerrada.
- **Dos equipos envían a la vez**: se aceptan los dos con el mismo código, y las fotos se guardan de una en una.
- **La laptop se cierra o se suspende a mitad de un envío**: se conserva lo recibido y la recepción se cierra sola a los 10 minutos.
- **Formato que la tablet no puede mostrar**, como HEIC de iPhone: se rechaza con un mensaje que nombra el formato y sugiere convertir la foto a JPG.
- **Foto demasiado grande**: por encima de 30 MB se rechaza y se dice el límite.
- **Modo noche**: la dirección y el código se leen con normalidad aunque la pantalla esté atenuada por la hora.
- **La misma foto enviada otro día**: se guarda otra vez, igual que ocurre hoy al elegir dos veces la misma foto de la galería.
- **Navegador normal, sin la app Android**: la opción no aparece, porque una página no puede recibir conexiones.

## Requirements *(mandatory)*

### Functional Requirements

**Abrir y cerrar la recepción**

- **FR-001**: La persona DEBE poder abrir la recepción desde el panel que aparece al tocar la pantalla. La opción solo DEBE aparecer donde pueda funcionar.
- **FR-002**: Con la recepción abierta, la tablet DEBE mostrar la dirección que hay que abrir, el código, cuántas fotos han llegado y un botón para cerrar.
- **FR-003**: El portarretrato NO DEBE aceptar conexiones de otros equipos mientras la recepción esté cerrada, y DEBE arrancar siempre con ella cerrada.
- **FR-004**: La recepción DEBE cerrarse al tocar "Cerrar" y, por sí sola, tras 10 minutos sin que llegue una foto ni se acepte un código. NO DEBE cerrarse sola mientras se está recibiendo una foto.
- **FR-005**: Si la tablet no está conectada a una red wifi, DEBE decirlo en vez de mostrar una dirección. Si la dirección cambia o se pierde el wifi con la recepción abierta, la pantalla DEBE reflejarlo.
- **FR-006**: La pantalla de recepción DEBE recordar que los dos equipos tienen que estar en la misma red y que una red de invitados puede impedirlo.

**Quién puede enviar**

- **FR-007**: Enviar fotos DEBE exigir el código que muestra la tablet. El código DEBE ser de 6 cifras, imprevisible y distinto en cada recepción, y dejar de servir al cerrarla.
- **FR-008**: Un equipo que ya escribió el código correcto DEBE poder seguir enviando hasta que se cierre la recepción, sin escribirlo otra vez para cada foto.
- **FR-009**: Tras 5 códigos equivocados seguidos, el portarretrato DEBE rechazar todo código durante 1 minuto. Los equipos ya aceptados NO DEBEN verse afectados.
- **FR-010**: Desde otro equipo solo DEBE poderse añadir fotos. NO DEBE ser posible ver, descargar ni borrar las guardadas, ni cambiar alarmas, ajustes o el cuidado de la batería.

**Enviar fotos**

- **FR-011**: La página de envío DEBE funcionar en el navegador de la laptop sin instalar nada y sin internet.
- **FR-012**: La persona DEBE poder arrastrar varias fotos a la vez o elegirlas con un botón. DEBEN admitirse envíos de al menos 200 fotos y archivos de hasta 30 MB.
- **FR-013**: DEBEN aceptarse fotos JPG, PNG y WebP. Lo que no sea una foto que la tablet pueda mostrar DEBE rechazarse con un motivo comprensible, sin detener el resto del envío.
- **FR-014**: La página de envío DEBE mostrar el avance y el resultado de cada foto. Una foto solo DEBE darse por enviada cuando la tablet confirma que está guardada.
- **FR-015**: Si se corta la conexión o se cierra la recepción, la página de envío DEBE decirlo y conservar la lista de lo que falta, para reintentarlo. Tras abrir una recepción nueva, DEBE pedir el código nuevo.
- **FR-016**: Reintentar NO DEBE enviar de nuevo las fotos ya confirmadas. Mientras siga abierta la misma recepción, tampoco DEBE dejar una repetida si la conexión se cortó justo antes de la confirmación.
- **FR-017**: Si la tablet no tiene espacio, DEBE detenerse el envío y decirse en la laptop y en la tablet, sin perder las fotos ya guardadas.

**Fotos recibidas**

- **FR-018**: Una foto recibida DEBE quedar igual que una agregada desde la galería: con el mismo tamaño máximo, derecha, guardada en el portarretrato, y con las mismas opciones para quitarla o borrarla.
- **FR-019**: Las fotos recibidas DEBEN entrar en la presentación sin reiniciar, y salir todas antes de que se repita una foto.
- **FR-020**: Una foto que no llegó completa NO DEBE guardarse ni aparecer en la presentación. Si una foto deja de avanzar durante 1 minuto, DEBE darse por cortada, para que no mantenga abierta la recepción.
- **FR-021**: Las fotos DEBEN ir directamente de la laptop a la tablet, sin pasar por ningún servicio externo. Los archivos originales de la laptop NO DEBEN modificarse.

**Convivencia con lo existente**

- **FR-022**: Los avisos de alarmas y temporizador DEBEN sonar y verse a su hora con la recepción abierta, y NO DEBEN interrumpir un envío.
- **FR-023**: La recarga diaria DEBE esperar a que se cierre la recepción.
- **FR-024**: Las fotos ya guardadas, el calendario, el reloj y el cuidado de la batería DEBEN seguir funcionando igual que antes, con la recepción abierta o cerrada. Un fallo de la recepción NO DEBE afectarlos.
- **FR-025**: La pantalla de recepción DEBE poder leerse y usarse en horizontal y en vertical, también con el modo noche activo.

### Key Entities

- **Recepción**: periodo en que la tablet acepta fotos. Tiene una dirección, un código, el momento de la última actividad y la cuenta de fotos recibidas. Solo puede haber una abierta, y no se conserva al reiniciar.
- **Equipo aceptado**: laptop que escribió el código correcto. Deja de estarlo al cerrarse la recepción.
- **Envío**: conjunto de fotos que una persona arrastra de una vez, con el resultado de cada una.
- **Foto enviada**: archivo elegido en la laptop, con su nombre y su estado (en espera, enviándose, guardada o rechazada con motivo). Una vez guardada es una foto más del portarretrato.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Una persona que no lo ha usado antes pasa su primera foto en menos de 2 minutos desde que toca la tablet, sin ayuda y sin instalar nada.
- **SC-002**: 20 fotos de unos 5 MB quedan guardadas en menos de 2 minutos con el wifi de la casa.
- **SC-003**: En un envío de 200 fotos con un corte de wifi a la mitad y un reintento, el portarretrato acaba con exactamente una copia de cada foto válida.
- **SC-004**: Durante ese envío de 200 fotos la app no se cierra, y el reloj no se detiene más de 2 segundos seguidos.
- **SC-005**: Con la recepción cerrada, el 100 % de los intentos de conexión desde otro equipo de la red fracasa. Con ella abierta y sin el código, no entra ninguna foto.
- **SC-006**: Una recepción olvidada se cierra sola entre 10 y 11 minutos después de la última actividad.
- **SC-007**: La dirección y el código se leen a 1 metro de la tablet, y la dirección se escribe en la laptop con 30 caracteres o menos.
- **SC-008**: Tras instalar esta versión sobre la anterior, siguen estando todas las fotos y alarmas que había.

## Assumptions

- **El sentido es de la laptop a la tablet.** Sacar fotos del portarretrato queda fuera.
- **La recepción se abre a mano cada vez**, en lugar de estar siempre disponible. Obliga a tocar la tablet, pero evita dejar una entrada abierta en un equipo antiguo y sin actualizaciones de seguridad que está encendido todo el año.
- **La red de la casa es de confianza.** Las fotos y el código viajan sin cifrar dentro del wifi: alguien que ya esté en esa red y la espíe podría verlos. Cifrarlos obligaría a aceptar advertencias de seguridad en el navegador cada vez. No conviene usarlo en un wifi público, y la documentación lo advertirá.
- **Hace falta la app Android** del portarretrato y que esté en pantalla, que es su uso normal. No hace falta root.
- **La laptop tiene un navegador actual** (Chrome, Edge, Firefox o Safari de los últimos dos años). La página de envío probablemente funcione también desde un teléfono, pero solo se comprobará en la laptop.
- **Las fotos se reducen al guardarse**, como las de la galería (1280 px por defecto). El portarretrato no sirve como copia de seguridad.
- **La documentación de uso se actualiza** en la misma entrega.
- **Valores elegidos por criterio propio**, fáciles de cambiar: código de 6 cifras, 5 intentos y 1 minuto de espera, 10 minutos sin actividad, 30 MB por foto.
- **Fuera de alcance**: carpetas completas, videos, convertir HEIC, detectar fotos repetidas entre envíos distintos, ver o administrar el portarretrato desde la laptop, enviar desde fuera de la casa y sincronizar una carpeta de forma automática.
