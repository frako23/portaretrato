# Investigación: alarma, temporizador y cronómetro

**Spec**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md) | **Fecha**: 2026-12-31

Cada hallazgo indica de dónde sale:

- **Medido**: probado en un emulador con Android 7.1.1 (API 25) y WebView 52, con una app mínima hecha para esto. No es la tablet.
- **Fuente**: leído en documentación o código fuente.
- **Supuesto**: sin comprobar.

La tablet no estaba conectada al planificar. Las mediciones hechas después en ella están abajo.

## Medido en la tablet (GT-P3113, 2026-12-31)

- WebView **81.0.4044.138**. Es anterior a Chrome 88, así que el límite de temporizadores del punto 5 no aplica.
- "Probar sonido" abre una pista de audio de la app, activa, por el altavoz (volumen multimedia 11 de 15). **Nadie ha confirmado de oído que se escuche.**
- Tras reiniciar y sin tocar la pantalla, una alarma mostró el aviso a su hora, con la pista de audio activa y sin mensaje de sonido bloqueado.
- Los botones de volumen, sin nada sonando, cambian el volumen multimedia y no el del timbre.
- Con el selector de fotos abierto, un temporizador sonó. La pantalla de bloqueo estaba activada: apareció encima del selector y la tablet se apagó; el aviso se vio al volver.
- Con el teclado abierto, el aviso lo oculta. La barra de navegación se quedaba puesta; se corrigió en `Principal.java` y se comprobó cerrando el teclado.
- El estado de la batería en el panel se muestra igual que antes. No había fotos guardadas, así que no se pudo comprobar que se conservan.

## 1. Cómo hacer sonar el aviso

**Decisión**: Web Audio en la propia página. Se genera un tono de 2 segundos en memoria y se reproduce en bucle. En la app se activa
además `setMediaPlaybackRequiresUserGesture(false)`.

**Motivo**:

| Prueba, sin tocar la pantalla | Ajuste por defecto | Con `false` |
| --- | --- | --- |
| Web Audio, primera carga y tras `location.reload()` | Suena | Suena |
| Etiqueta `<audio>`, primera carga y tras recarga | Rechazado (`NotAllowedError`) | Suena |

- *Medido*: la tabla anterior, en WebView 52. "Suena" significa que el audio avanza (`state = running` y `currentTime` crece); el
  emulador no tenía salida de sonido, así que falta oírlo en la tablet.
- *Fuente*: en un WebView moderno ocurre lo mismo. En Chromium 119, con el ajuste por defecto, Web Audio solo exige un toque en marcos
  de otro dominio ([aw_settings.cc](https://raw.githubusercontent.com/chromium/chromium/119.0.6045.193/android_webview/browser/aw_settings.cc),
  [audio_context.cc](https://raw.githubusercontent.com/chromium/chromium/119.0.6045.193/third_party/blink/renderer/modules/webaudio/audio_context.cc)).
- Esto corrige el temor anotado al especificar: la recarga de las 4:00 no deja muda la alarma en la app. El ajuste en `false` se mantiene
  porque lo deja explícito y cuesta una línea.
- El bucle lo mantiene el motor de audio: sigue sonando aunque el JavaScript se retrase.
- No añade archivos y funciona sin internet.

**Alternativas descartadas**:

- `<audio>` con un sonido incrustado: es el que se bloquea por defecto.
- Sonido desde Android, con un método nuevo en `PortarretratoApp`: el principio IV limita ese puente al estado y los límites de la batería,
  y el sonido no existiría en un navegador.
- `AlarmManager` de Android: sonaría con la app cerrada, pero duplica la lógica fuera de la página y exige ampliar el puente. La spec solo
  cubre el portarretrato en pantalla.

## 2. Sonido en un navegador normal

**Decisión**: intentar sonar, comprobar al segundo si `state` es `running` y, si no, decirlo en el aviso y reintentar con cada toque.

**Motivo**: *Fuente*: desde Chrome 71, un `AudioContext` creado antes de que la persona interactúe queda en `suspended`
([Chrome](https://developer.chrome.com/blog/autoplay)). No hay forma de evitarlo desde la página. Cumple FR-022.

**Límite**: la página sabe si el audio está en marcha, no si se oye. Con el volumen en cero no puede avisar; por eso existe el botón de
prueba (FR-023).

## 3. Botones de volumen de la tablet

**Decisión**: llamar a `setVolumeControlStream(AudioManager.STREAM_MUSIC)` en `Principal`.

**Motivo**: *Fuente*: antes de Android 9, si no hay nada sonando, los botones cambian el volumen del timbre, no el multimedia
([Android](https://developer.android.com/media/platform/output)). La tablet usa Android 7.1: sin esto, alguien subiría el volumen antes de
dormir y la alarma sonaría igual de baja.

## 4. Confirmaciones que congelan la página

**Decisión**: sustituir los dos `window.confirm` actuales ("Quitar esta foto" y "Borrar todas") por una confirmación propia en la página, y
usar la misma para borrar alarmas. Se cancela sola tras 20 segundos sin respuesta.

**Motivo**: *Medido*: con `confirm` abierto 8 segundos, la página pasó 9 segundos sin ejecutar nada. Una confirmación olvidada de noche
impediría la alarma (FR-020). `onJsConfirm` deja de usarse en `Principal.java` y se elimina.

**Alternativa descartada**: cerrar el diálogo desde Android al cabo de un tiempo. No sirve en un navegador y deja dos comportamientos.

## 5. Funcionamiento con otra pantalla delante

**Decisión**: no añadir nada para el selector de fotos.

**Motivo**: *Medido*: con otra actividad delante durante 25 segundos, la página siguió ejecutándose cada segundo, con 1,05 segundos de
hueco máximo ya estabilizada, y pudo empezar a sonar.

**Límites conocidos**:

- *Fuente*: desde Chrome 88, una página oculta más de 5 minutos y en silencio puede revisar el reloj solo una vez por minuto
  ([Chrome](https://developer.chrome.com/blog/timer-throttling-in-chrome-88)). Si la tablet tiene un WebView así de nuevo y alguien deja
  abierto el selector más de 5 minutos, el aviso podría retrasarse hasta un minuto. Que aplique a WebView es un *supuesto*.
- *Supuesto*: si a Android le falta memoria con el selector abierto, puede cerrar la página. Al volver se aplica FR-025.

## 6. Dónde guardar el estado

**Decisión**: `localStorage`, clave `pr_tiempo`, con el formato de [data-model.md](data-model.md).

**Motivo**: son menos de 5 KB, la lectura es inmediata al arrancar y ya existen `guardarLS` y `leerLS`. *Medido*: lo guardado sobrevivió a
cerrar el proceso a la fuerza unos 4 segundos después. No se probó un corte de corriente.

**Alternativas descartadas**:

- Un almacén nuevo en la base `portarretrato`: obliga a subir su versión y a migrar, y un fallo ahí pone en riesgo las fotos.
- Otra base IndexedDB: segura, pero asíncrona y con más código para diez alarmas.

**Consecuencia**: la constitución reservaba `localStorage` para caché. Se amplió con la enmienda 1.0.1 ([plan.md](plan.md), *Complexity Tracking*).

## 7. Cómo decidir que una alarma vence

**Decisión**: no guardar la próxima hora, sino el momento desde el que cuenta la alarma (`desde`), y calcular la próxima en cada revisión.
Las reglas están en [data-model.md](data-model.md#cuándo-suena).

**Motivo**: resuelve con una sola regla la recarga, los apagados, los cambios de zona y un reloj que retrocede.

*Comprobado* con un prototipo desechable en Node, en las zonas de Caracas, Nueva York y Madrid: alarma única y repetida, reloj hacia atrás,
varios días apagado, margen de 5 minutos, posposición y reloj muy adelantado. Con una alarma diaria a la 1:30 y otra a las 2:30 durante 275
días, con sus cambios de hora, sonaron exactamente 275 veces cada una.

**Alternativa descartada**: comparar cada minuto si la hora coincide con la de la alarma. Es más corto, pero pierde la alarma si ese minuto cae
en una recarga, y la repite si el reloj retrocede.

## 8. Medir el tiempo

**Decisión**: `Date.now()` para todo, con la revisión dentro del `tic()` que ya existe. Un intervalo aparte de 100 ms refresca las décimas
solo mientras la pantalla del cronómetro está abierta y en marcha.

**Motivo**: el temporizador y el cronómetro deben sobrevivir a un reinicio (FR-024), y `performance.now()` empieza de cero en cada carga. Los
valores salen de restar momentos, no de contar tics, así que no acumulan retraso. La spec asume que el reloj de la tablet es correcto.

## 9. Elegir la hora

**Decisión**: un teclado numérico propio, compartido por la alarma y el temporizador. Los dígitos entran por la derecha, como en una
calculadora.

**Motivo**: cualquier hora son 4 toques como máximo, más a. m. o p. m. `<input type="time">` abre un diálogo de Android por encima de la
página, que taparía un aviso (FR-017), y su aspecto depende de la versión. El nombre de la alarma sí usa el teclado de Android; al aparecer un
aviso se le quita el foco para que se oculte.

## 10. Recarga diaria

**Decisión**: a las 4:00 se anota que hay una recarga pendiente, y se hace en cuanto no haya un aviso sonando ni una pantalla de estas
funciones abierta.

**Motivo**: hoy `tic()` recarga solo en el minuto exacto de las 4:00. Si se omitiera por un aviso, no se liberaría memoria hasta el día
siguiente. Las pantallas se cierran solas en 5 minutos como máximo, así que la espera está acotada.
