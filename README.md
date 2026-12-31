# Portarretrato

Portarretrato digital para una tablet Android antigua (Galaxy Tab 2): calendario mensual a la izquierda, y a la derecha una presentación de fotos con reloj.

La página es un único archivo estático, [index.html](index.html) (CSS y JS en línea). No requiere compilación, dependencias ni servidor.

También hay una **app Android** en [android/](android/README.md) que muestra esa misma página, mantiene la pantalla encendida y controla la carga para no gastar la batería con la tablet siempre enchufada.

## Características

- Calendario del mes con navegación y próximo evento.
- Reloj (12/24 h, con o sin segundos).
- Presentación de fotos aleatoria con fundido cruzado.
- Fotos guardadas en el dispositivo (IndexedDB), reducidas automáticamente y con orientación EXIF corregida.
- Recibir fotos de una laptop por wifi, desde su navegador y sin instalar nada (solo con la app Android).
- Modo noche: atenúa la pantalla en un horario configurable.
- Alarmas (hasta 10, con días de repetición y nombre), temporizador y cronómetro. Funcionan sin internet y se conservan si la tablet se reinicia.
- Sincronización opcional con Google Calendar y Google Drive mediante Apps Script.
- Indicador de batería (si el navegador o Fully Kiosk lo permiten).
- Se recarga a las 4:00 a. m. para liberar memoria.

## Uso

1. Abre `index.html` en un navegador (el objetivo es Chrome o Fully Kiosk Browser en la tablet).
2. Toca la pantalla para entrar a pantalla completa y mostrar el panel inferior.
3. Desde el panel puedes agregar fotos, quitar la actual o borrarlas todas. El panel se cierra solo tras 20 s sin actividad.
4. Desde el mismo panel se abren **Alarmas**, **Temporizador** y **Cronómetro**. La próxima alarma y las cuentas en marcha se ven bajo el reloj; tócalas para abrirlas.
5. Una alarma o un temporizador que llega a su hora ocupa toda la pantalla y suena hasta 10 minutos. Usa **Probar sonido** para ajustar el volumen antes.

El portarretrato tiene que estar encendido y en pantalla. En un navegador normal (sin la app Android), el sonido puede quedar bloqueado después de cada recarga hasta que toques la pantalla; el aviso lo dice.

## Pasar fotos desde una laptop

Solo con la app Android, con la tablet y la laptop en el mismo wifi:

1. Toca la pantalla y elige **Recibir por wifi**. Aparecen una dirección y un código de 6 cifras.
2. Abre la dirección en el navegador de la laptop y escribe el código.
3. Arrastra las fotos (JPG, PNG o WebP, hasta 30 MB cada una). Las HEIC de iPhone hay que convertirlas a JPG.
4. Toca **Cerrar** en la tablet. Las nuevas son las siguientes en salir.

La recepción solo está abierta mientras se ve esa pantalla, y se cierra sola tras 10 minutos sin actividad. Desde la laptop solo se pueden añadir fotos. **No la uses en un wifi público**: las fotos y el código viajan sin cifrar.

## Configuración

Todos los ajustes están en el objeto `CONFIG` al inicio del script de [index.html](index.html):

| Opción | Descripción |
| --- | --- |
| `SEGUNDOS_POR_FOTO` | Segundos entre fotos. |
| `AJUSTE_FOTO` | `'contain'` (foto completa) o `'cover'` (llena el recuadro recortando). |
| `FORMATO_24H` | Horas en formato de 24 horas. |
| `MOSTRAR_SEGUNDOS` | Mostrar segundos en el reloj. |
| `LUNES_PRIMERO` | La semana empieza el lunes. |
| `TAMANO_MAX` | Tamaño máximo (px) al guardar fotos. |
| `NOCHE_DESDE` / `NOCHE_HASTA` | Horas del modo noche; `-1` en ambas lo desactiva. |
| `CUIDAR_BATERIA` | Solo en la app Android con root: controla la carga de la batería. |
| `BATERIA_MAX` / `BATERIA_MIN` | Carga hasta el primero y no vuelve a cargar hasta bajar al segundo. |
| `FOTOS_LOCALES` | Rutas de fotos junto al archivo, ej. `['fotos/1.jpg']`. |
| `URL_SCRIPT` | URL `/exec` del Apps Script (Google Calendar/Drive). Vacío = desactivado. |
| `CLAVE` | Clave compartida con el Apps Script. |
| `MINUTOS_ACTUALIZAR` | Cada cuántos minutos se sincroniza con Google. |
| `MINUTOS_POSPONER` | Minutos que espera una alarma pospuesta (1 a 60). |

## Google Calendar / Drive (opcional)

Si `URL_SCRIPT` está definido, la página consulta un Apps Script publicado como web app (`Codigo.gs`, que no está en este repositorio) mediante JSONP, enviando `CLAVE` como secreto compartido. La respuesta tiene la forma:

```json
{ "events": [{ "start": "...", "end": "...", "title": "...", "allDay": false }], "photos": ["idDrive1", "idDrive2"] }
```

Los datos se guardan en `localStorage` (`pr_datos`), así que la app sigue mostrando lo último sincronizado sin conexión.

## Notas de desarrollo

- Solo ES5 y sin librerías: `var`, funciones normales, sin `let`/`const`/flechas/plantillas/`Promise`.
- El CSS usa flexbox con y sin prefijo `-webkit-`, y unidades `vh`/`vw` para adaptarse a cualquier pantalla. El modo vertical se define en el bloque `@media (orientation: portrait)`.
- Textos de la interfaz e identificadores del código están en español.
