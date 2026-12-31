# Investigación: recibir fotos por wifi

**Spec**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md) | **Fecha**: 2026-12-31

Cada hallazgo indica de dónde sale:

- **Medido**: probado en esta laptop con Chromium 159 y una página sin HTTPS (`isSecureContext = false`), que es como la laptop verá la
  página de envío. No es la tablet.
- **Fuente**: leído en documentación o código fuente.
- **Supuesto**: sin comprobar.

La tablet no estaba conectada al planificar. De la función anterior se sabe que su WebView es **81.0.4044.138**, medido en ella.

## 1. Cómo entra una foto en el portarretrato

**Decisión**: la app Android abre un servidor web propio, escrito con `ServerSocket` y sin librerías. La laptop le envía cada foto, la app se
la pasa a `index.html`, y `index.html` la guarda donde guarda las demás.

**Motivo**: una página no puede recibir conexiones, así que el servidor tiene que estar en la app. Y las fotos viven en la IndexedDB del
WebView, a la que la app no tiene acceso: solo la página puede guardarlas. El permiso `INTERNET`, el único necesario, ya está en el manifiesto.

**Alternativas descartadas**:

- NanoHTTPD u otra librería: la constitución prohíbe dependencias en tiempo de ejecución.
- Guardar las fotos como archivos de la app: crearía un segundo almacén, con otra forma de listar, quitar y borrar. FR-018 pide que una foto
  recibida sea igual que una de la galería.
- Compartir una carpeta de Windows o usar FTP: obliga a configurar la laptop, y FR-011 pide no instalar nada.

## 2. Quién reduce la foto

**Decisión**: la laptop. La página de envío la reduce a `CONFIG.TAMANO_MAX` y envía el mismo formato que ya se guarda: un texto
`data:image/jpeg;base64,…` con calidad 0,85, como hace `reducir`.

**Motivo**: la tablet tiene muy poca memoria, y decodificar una foto de 50 MP ocuparía unos 200 MB. Así no decodifica nunca el original.

| *Medido* | Tiempo de reducir (3 veces) | Se envía |
| --- | --- | --- |
| 12 MP, 4000×3000 | 164 a 244 ms | 163 KB |
| 50 MP, 8160×6120 | 414 a 454 ms | 147 KB |

Eran fotos generadas, de 1,4 y 4 MB. Una real puede dejar un envío mayor, pero el coste depende sobre todo de los megapíxeles.

- *Medido*: una foto con la marca de orientación 6 sale girada correctamente (400×300 pasa a 300×400). No hace falta `orientacionExif`.
- Enviar texto en vez de bytes pesa un 33 % más, que en una red local no se nota, y evita convertirlo en la tablet.
- La página del portarretrato vuelve a comprobar cada foto antes de guardarla: si no se puede abrir la rechaza, y si es mayor de lo
  permitido la reduce ella.

**Alternativa descartada**: enviar el original y usar `reducir` en la tablet. Son 100 MB para 20 fotos en vez de unos 4 MB, y arriesga que
Android cierre la app a mitad de un álbum (SC-004).

## 3. Cómo se comunican la app y la página

**Decisión**: direcciones propias bajo `https://appassets.androidplatform.net/recepcion/`, que `Principal` responde en
`shouldInterceptRequest`, igual que ya sirve `index.html`. La página las consulta con `XMLHttpRequest`. `PortarretratoApp` **no cambia**.

**Motivo**:

- El principio IV dice que `PortarretratoApp` "solo expone el estado y unos límites" de la batería, y no admite excepciones en un plan.
  Este canal es aparte y no toca nada de la carga.
- *Fuente*: `shouldInterceptRequest` se llama fuera del hilo de la interfaz
  ([código del SDK](https://developer.android.com/reference/android/webkit/WebViewClient)), y servir contenido propio desde ese dominio, con
  las reglas de mismo origen, es el uso para el que Google lo reserva
  ([WebViewAssetLoader](https://developer.android.com/reference/androidx/webkit/WebViewAssetLoader)).
- Las respuestas llegan de forma asíncrona. Una llamada a `PortarretratoApp` detendría el reloj mientras cruza cada foto.
- *Fuente*: el cuerpo de un POST no llega a `shouldInterceptRequest`. No importa: las fotos van de la app a la página, y todo lo demás cabe
  en la dirección.

La página pregunta cada 250 ms mientras la pantalla de recepción está abierta, y nunca con ella cerrada. No se deja una petición esperando
en la app, porque ocuparía hilos del WebView que necesitan las fotos de Drive.

**Supuesto**: que funcione igual en el WebView 81 de la tablet. Es el primer paso de la implementación.

**Alternativas descartadas**: ampliar `PortarretratoApp`, que exige enmendar el principio IV; y `evaluateJavascript`, que exige dejar una función
global a la vista del código remoto de `URL_SCRIPT`.

## 4. Cuándo se da una foto por guardada

**Decisión**: cuando la transacción de IndexedDB termina (`oncomplete`), no cuando la petición tiene éxito. `guardarFoto` cambia para eso, y
distingue la falta de espacio por el nombre del error (`QuotaExceededError`).

**Motivo**: *Fuente*: el éxito de la petición no garantiza que el dato quede guardado; la señal es el fin de la transacción
([MDN](https://developer.mozilla.org/en-US/docs/Web/API/IDBTransaction)). Hoy `guardarFoto` avisa antes. Con el cambio, la galería también
gana una confirmación correcta.

**Límite**: no hay una fuente clara de cómo avisa WebView 81 de la falta de espacio. Si la transacción falla por otro motivo, la laptop dice
que no se pudo guardar y permite reintentar.

## 5. Reintentar sin repetir

**Decisión**: la laptop pone a cada foto un identificador al azar, que no cambia al reintentar. La app recuerda el resultado de cada uno
mientras dure la recepción.

**Motivo**: si la conexión se corta después de guardar y antes de confirmar, el reintento recibe "guardada" sin guardarla otra vez (FR-016).
Si la foto anterior aún se está guardando, el reintento espera ese mismo resultado.

*Medido*: sin HTTPS no existe `crypto.randomUUID`; `crypto.getRandomValues` sí. Se usa la segunda.

## 6. Responder con error sin perder el motivo

**Decisión**: el servidor lee siempre el cuerpo completo, hasta el límite, aunque ya sepa que va a rechazar la foto.

**Motivo**: *Medido*: al responder 401 a un envío de 3 MB sin leerlo, el navegador mostró un error de red las 10 veces. Leyéndolo antes, vio
el 401 las 10 veces. Sin esto, la página no distinguiría "el código ya no vale" de "se cortó el wifi" (FR-015).

## 7. El código y quién puede enviar

**Decisión**:

- Código de 6 cifras de `SecureRandom`, nuevo en cada recepción.
- Al acertar, la laptop recibe una llave de 128 bits que acompaña a cada foto. La guarda en `sessionStorage`, así que recargar la página no
  obliga a repetir el código.
- El código y la llave viajan en cabeceras propias, no en el cuerpo ni en la dirección.

**Motivo**: con 5 intentos por minuto y cierre a los 10 minutos, probar a ciegas da como mucho unos 55 intentos sobre un millón. Las
cabeceras propias obligan al navegador a pedir permiso antes de enviarlas a otro sitio; el servidor no lo da, así que una web maliciosa
abierta en la laptop no puede probar códigos ni provocar el bloqueo.

**Límites conocidos**:

- Alguien en la misma red puede fallar 5 veces a propósito y bloquear el código durante un minuto. Quien ya entró no lo nota (FR-009).
- La red no está cifrada, como indica la spec.
- `index.html` ejecuta código remoto si se activa `URL_SCRIPT`, y ese código podría abrir la recepción y leer su código. Ya podía leer todas las
  fotos, y enviar algo sigue exigiendo estar en la red de la casa.

## 8. Navegadores de la laptop y direcciones sin HTTPS

**Decisión**: mostrar la dirección completa, con `http://`, y usar el puerto 8080, o el siguiente libre hasta el 8089.

**Motivo**:

- *Fuente*: Chrome activa por defecto "usar siempre conexiones seguras" desde la versión 154, pero solo en sitios públicos: las direcciones
  IP locales no muestran advertencia
  ([Google](https://blog.google/security/https-by-defau/),
  [guía de Chromium](https://chromium.googlesource.com/chromium/src/+/main/docs/security/ask-before-http/ask-before-http-adoption-guide.md)).
- *Fuente*: al escribir una IP sin protocolo, Chrome usa HTTP ([Chromium](https://blog.chromium.org/2021/03/)).
- *Fuente*: Firefox no debería cambiar a HTTPS una dirección privada escrita con `http://`
  ([error 1850773](https://bugzilla.mozilla.org/show_bug.cgi?id=1850773)). No se encontró una página oficial que lo confirme para la versión
  actual, así que se prueba en la guía. Si algún navegador intenta HTTPS, el servidor corta enseguida para que vuelva a HTTP.
- Android no permite usar el puerto 80 sin root, y la app solo puede usarlo para el ayudante de la batería.

`http://192.168.100.100:8080` son 27 caracteres, dentro de los 30 de SC-007.

**Alternativa descartada**: un nombre como `portarretrato.local`. Es más cómodo, pero depende de que la red y la laptop resuelvan esos nombres.

## 9. Dirección de la tablet

**Decisión**: buscar con `NetworkInterface` una dirección IPv4 privada, con preferencia por las interfaces `wlan`. Se consulta en cada
pregunta de la página, así que un cambio se ve enseguida (FR-005).

**Motivo**: no necesita permisos nuevos. *Supuesto*: la interfaz de la tablet se llama `wlan0`; si no, vale cualquier otra con dirección
privada.

**Límite**: si la dirección cambia a mitad de un envío, la laptop tiene que abrir la nueva y elegir otra vez las fotos que falten.

## 10. Qué archivos se aceptan

**Decisión**: mirar los primeros bytes del archivo, no su nombre. Se aceptan JPG, PNG y WebP; HEIC y AVIF se nombran en el mensaje.

**Motivo**: un HEIC renombrado a `.jpg` es habitual y daría un error incomprensible.

**Límite**: *medido*, una foto cortada por la mitad se abre igual, con la parte que falta en gris. No se detecta: la galería hace lo mismo. Lo
que sí se detecta siempre es un corte durante el envío, porque se compara con el tamaño anunciado (FR-020).

## 11. Dónde vive el cierre automático

**Decisión**: en la app, no en la página. El hilo que acepta conexiones revisa el plazo cada segundo.

**Motivo**: si la página se recargara o fallara, el servidor quedaría abierto (FR-003). La página solo pregunta y, cuando la recepción se
cierra, quita la pantalla. Al arrancar, la página ordena cerrar cualquier recepción anterior.

## Medido en la tablet (GT-P3113, 2026-12-31)

El envío se hizo por el cable USB (`adb forward`), porque la laptop tenía Proton VPN activo y cortaba el acceso a la red local. La app, el
servidor, el canal y el guardado son los reales; **falta el tramo wifi**.

- El canal `/recepcion/` funciona en WebView 81 (punto 3).
- La interfaz de red es `wlan0` y la pantalla muestra su dirección (punto 9).
- 20 fotos de 7,4 MB (12 MP): 13 s. 200 fotos de 12 MP con un corte a la mitad y un reintento: 104 s, 200 guardadas.
- Al final había 223 fotos, las enviadas (3 + 20 + 200). La app no se cerró.
- Memoria de la app (PSS total): 56 MB antes y 92 MB justo después de las 223 fotos. No se midió si vuelve a bajar.
- Sin medir: que el reloj no se detenga durante un envío (la pantalla de recepción lo tapa).
