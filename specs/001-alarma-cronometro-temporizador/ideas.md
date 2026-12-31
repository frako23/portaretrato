# Ideas para el portarretrato

Investigación del 2026-12-31. Ninguna de estas ideas está incluida en [spec.md](spec.md): cada una que se elija
necesita su propia especificación (`/speckit-specify`).

El esfuerzo es una estimación relativa, hecha a partir del código actual. No se ha probado nada en la tablet.

## Recomendadas, en este orden

| # | Idea | Qué se vería | Quién lo hace ya | Internet | Esfuerzo |
| --- | --- | --- | --- | --- | --- |
| 1 | **Clima** | Temperatura actual, máxima, mínima y probabilidad de lluvia junto al reloj | Datos gratuitos de [Open-Meteo](https://open-meteo.com/en/docs) | Sí, con lo último guardado si se cae | Medio |
| 2 | **Cuántos días faltan** | "Faltan 12 días para el cumpleaños de Ana" | [MMM-CountDown](https://awesome.ecosyste.ms/projects/github.com%2Fscottrepreneur%2Fawesome-mmm), para MagicMirror | No | Bajo |
| 3 | **Un día como hoy** | Fotos tomadas en esta misma fecha en años anteriores, con el año | [EspFrame](https://espframe.com/photo-sources): "On This Day photos from prior years" | No | Medio-alto |
| 4 | **Amanecer antes de la alarma** | La pantalla se aclara poco a poco antes de sonar | [Google Nest Hub](https://support.google.com/googlehome/answer/7071598?hl=en-GB) | No | Bajo, una vez hecha la alarma |

### 1. Clima

- Va primero porque sirve todos los días y no toca las fotos guardadas.
- Open-Meteo no pide clave ni registro para uso no comercial y admite consultas directas desde una página
  ([README](https://github.com/open-meteo/open-meteo/blob/main/README.md)). El límite es de 10.000 consultas al día
  ([términos](https://open-meteo.com/en/terms)); una cada 30 minutos son 48.
- Exige mostrar un enlace de atribución junto a los datos.
- También da la hora de salida y puesta del sol, que serviría para que el modo noche siga al sol en vez de un horario fijo.
- **A decidir**: hay que enviarle la ubicación. Basta con la de la ciudad, y debería venir desactivado.
- **Por comprobar**: que Android 7.1 acepte la conexión segura con ese servicio, y cómo encaja con el principio II de la
  constitución, que prohíbe recursos cargados de terceros.

### 2. Cuántos días faltan

- Cumpleaños, viajes o Navidad. Funciona sin internet y podría ocupar la línea del próximo evento cuando está vacía.
- **A decidir**: si las fechas se escriben en la tablet, en los ajustes, o se toman de Google Calendar.

### 3. Un día como hoy

- Es la idea que más cambia el portarretrato: las fotos dejan de ser solo aleatorias.
- También permitiría mostrar la fecha de cada foto, como hace [Fotoo](https://appgoblin.info/apps/com.bo.fotoo).
- **Inconveniente**: hoy la fecha se pierde al guardar la foto, porque se guarda una copia reducida sin sus datos. Las fotos
  ya guardadas no la tienen y habría que agregarlas otra vez. Además, cambia el almacén de fotos, que es lo más delicado de la página.

### 4. Amanecer antes de la alarma

- En el Nest Hub la duración es ajustable: entre 10 y 30 minutos, según [un artículo de 2020](https://9to5google.com/2020/09/15/google-nest-hub-alarms/).
- La página ya sabe atenuar la pantalla de noche; sería hacer lo contrario poco a poco.
- **Por comprobar**: si la pantalla de la tablet da luz suficiente para notarlo.

## Posibles, pero después

| Idea | Quién lo hace ya | Por qué esperar |
| --- | --- | --- |
| **Fotos enviadas por la familia** | [Aura](https://www.nbcnews.com/select/shopping/aura-vs-skylight-review-rcna204440), con un enlace para invitar | Ya se pueden mostrar fotos de Google Drive; quizá baste con compartir esa carpeta. Hay que revisarlo en `Codigo.gs`, que no está en este repositorio. |
| **Tareas de la casa y lista de compras** | [Skylight Calendar](https://reviewed.com/parenting/content/skylight-calendar-review-perfect-busy-families) | Solo es cómodo si se puede escribir desde el teléfono, y eso exige sincronizar. Esfuerzo alto. |
| **Frase al azar** | [MMM-Quote-of-the-Day](https://awesome.ecosyste.ms/projects/github.com%2Fscottrepreneur%2Fawesome-mmm), para MagicMirror | Fácil y sin internet con una lista propia, pero compite por espacio con el clima y las cuentas de días. |

## Descartadas por ahora

- **Panel de casa inteligente** (Home Assistant): solo tiene sentido si ya hay aparatos conectados en casa.
- **Asistente de voz, video o videollamadas**: demasiado para una tablet de esta edad.

## Qué tan firme es esto

Las páginas enlazadas se leyeron para esta investigación y dicen lo que aquí se les atribuye. Describen lo que ofrece cada
producto; no son pruebas de uso. No se encontraron datos sobre qué funciones usa más la gente, así que el orden de la lista es
una recomendación basada en utilidad diaria, esfuerzo y riesgo para este proyecto.
