# Guía de validación: recibir fotos por wifi

**Spec**: [spec.md](spec.md) | **Pantallas y peticiones**: [contracts/interfaz.md](contracts/interfaz.md) | **Datos**: [data-model.md](data-model.md)

Los comandos se ejecutan en Git Bash desde la raíz del repositorio. `adb` está en `platform-tools` del SDK de Android.

## 1. Comprobaciones automáticas

El JavaScript de `index.html` es ES5. Sin salida y con código 0, es válido:

```bash
node -e 'process.stdout.write(require("fs").readFileSync("index.html","utf8").match(/<script>([\s\S]*?)<\/script>/)[1])' | npx --yes acorn@8 --ecma5 --silent
```

La página de envío no carga nada de fuera. No debe mostrar nada:

```bash
grep -nE '(src|href)="?https?:|@import|url\(https?:' android/app/src/main/assets/enviar.html
```

Las pruebas pasan y la app compila:

```bash
cd android && ./gradlew testDebugUnitTest assembleRelease
```

Las pruebas nuevas cubren, sin tablet: código y bloqueo, llaves, cierre a los 10 minutos con un reloj simulado, reintento del mismo `id`,
cuerpo cortado o demasiado grande, formato no válido, rutas y métodos desconocidos, y puerto cerrado al terminar.

## 2. En un navegador, sin la app

Abre `index.html`, en horizontal y en vertical, con la consola a la vista y `URL_SCRIPT` vacío.

| # | Pasos | Resultado esperado |
| --- | --- | --- |
| 1 | Tocar la pantalla | El panel no ofrece "Recibir por wifi". Sin errores en la consola |
| 2 | Agregar fotos desde el panel | Igual que antes; las que ya había siguen ahí |

## 3. En la tablet: preparación

```bash
adb install -r android/app/build/outputs/apk/release/app-release.apk
adb shell ip -4 addr show wlan0        # comprueba el supuesto del nombre de la interfaz
```

Antes de instalar, anota cuántas fotos y alarmas hay. Después de instalar deben ser las mismas (SC-008).

En los comandos siguientes, `T` es la dirección que muestra la tablet:

```bash
T=http://192.168.1.50:8080
```

## 4. Enviar fotos (historia 1)

| # | Pasos | Resultado esperado |
| --- | --- | --- |
| 1 | Tocar la tablet y "Recibir por wifi" | Dirección, código y ayuda, legibles a 1 metro en horizontal y en vertical |
| 2 | Pedir a alguien que no lo conozca que envíe una foto | Lo logra en menos de 2 minutos (SC-001) |
| 3 | Escribir un código equivocado | Lo dice y no deja enviar |
| 4 | Enviar 3 fotos, una de ellas vertical hecha con el teléfono | Laptop y tablet dicen 3. La vertical se ve derecha |
| 5 | Cerrar la recepción y mirar la presentación | Salen las 3 antes de que se repita una foto |
| 6 | "Quitar esta foto" sobre una recibida | Se quita como cualquier otra |
| 7 | Repetir 1 y 4 en Edge, Chrome y Firefox, escribiendo la dirección con y sin `http://` | Funciona sin advertencias que lo impidan |
| 8 | Repetir 4 con el router sin internet | Igual |

## 5. Quién puede entrar (historia 2)

```bash
curl -m 5 $T/                                             # recepción cerrada: conexión rechazada
curl -s -o /dev/null -w '%{http_code}\n' -X POST -H 'X-Foto: 00' -d x $T/foto     # abierta, sin llave: 401
curl -s -o /dev/null -w '%{http_code}\n' $T/fotos         # 404
for i in 1 2 3 4 5 6; do curl -s -w ' %{http_code}\n' -X POST -H 'X-Codigo: 000000' $T/entrar; done   # cinco 403 y un 429
```

| # | Pasos | Resultado esperado |
| --- | --- | --- |
| 1 | Con una laptop ya aceptada, provocar el bloqueo con el bucle de arriba y enviar una foto | La foto entra |
| 2 | Cerrar y abrir la recepción | Código distinto. La laptop pide el nuevo |
| 3 | Dejarla abierta sin tocar nada | Se cierra entre los 10 y los 11 minutos (SC-006), y el primer `curl` falla |
| 4 | Reiniciar la tablet con la recepción abierta | Vuelve cerrada |

## 6. Álbum grande (historia 3)

Prepara una carpeta con 200 fotos, más un `.pdf`, un `.heic` y un `.jpg` vacío.

| # | Pasos | Resultado esperado |
| --- | --- | --- |
| 1 | Enviar 20 fotos de unos 5 MB y medir | Menos de 2 minutos (SC-002) |
| 2 | Enviar la carpeta entera y mirar el reloj de la tablet | La app no se cierra y el reloj no se detiene más de 2 segundos (SC-004) |
| 3 | A la mitad, apagar el wifi de la laptop 20 segundos, encenderlo y "Reintentar" | Solo se envían las que faltan |
| 4 | Contar | El panel de la tablet suma exactamente 200. Los otros tres archivos aparecen rechazados con su motivo |
| 5 | Cerrar la recepción en pleno envío | La laptop lo dice y conserva la lista. Con el código nuevo, continúa |

Memoria durante el paso 2: `adb shell dumpsys meminfo com.frako.portarretrato | grep TOTAL`, al principio y al final. No debe crecer con
cada foto.

La falta de espacio se prueba la última. Mira lo que queda libre con `adb shell df /data`, llénalo casi todo con
`adb shell dd if=/dev/zero of=/sdcard/relleno bs=1048576 count=<MB libres menos 20>`, envía fotos hasta que falle y deshazlo con
`adb shell rm /sdcard/relleno`. Las fotos guardadas deben seguir ahí.

## 7. Convivencia

| # | Pasos | Resultado esperado |
| --- | --- | --- |
| 1 | Temporizador de 1 minuto y, enseguida, un envío largo | El aviso suena y se ve encima. El envío continúa. Al detenerlo, la recepción sigue ahí |
| 2 | Abrir la recepción durante el modo noche | La dirección y el código se leen con brillo normal |
| 3 | Apagar el wifi de la tablet con la recepción abierta y volver a encenderlo | Lo dice, y al volver muestra la dirección |
| 4 | Recepción abierta al llegar a las 4:00 | La recarga ocurre después de cerrarla |
| 5 | Mirar el estado de la batería en el panel antes, durante y después | Sin cambios de comportamiento |

Lo que no se pueda hacer se anota como pendiente en la entrega, según la constitución.

## Estado al 2026-12-31

**Probado en la laptop**, con un banco que usa las clases Java reales y sirve `index.html` en Chromium con un puente de app simulado:
envío con código, formatos rechazados, orientación, bloqueo, cierre a los 10 minutos con el reloj adelantado, aviso de temporizador con la
recepción abierta, 200 fotos con un corte, un cierre a mitad y falta de espacio simulada (200 distintas, ninguna repetida), orden en la
presentación, y galería sin la app. Las pruebas automáticas y la compilación pasan.

**Pendiente, todo en la tablet** (T002, T022, T030, T038 y T043): el canal `/recepcion/` en WebView 81, el nombre de la interfaz de red,
el wifi real, las medidas de tiempo y memoria, la legibilidad a 1 metro, la falta de espacio real, Edge, Firefox y Safari, y que las fotos
y alarmas sigan ahí tras instalar. El banco no prueba `Principal.java`.

## Actualización tras probar en la tablet (2026-12-31)

Lo medido está en [research.md](research.md). Además, una recepción sin uso seguía abierta a los 9,5 minutos y estaba cerrada a los 605 s
(SC-006), y la persona propietaria la probó y confirmó que funciona.

Sigue sin comprobar: legibilidad a 1 metro, que alguien que no la conozca la use sin ayuda, Edge, Firefox y Safari (según cuál usara la
persona propietaria), falta de espacio real, reinicio con la recepción abierta, avisos y modo noche con la recepción abierta, y el reloj
durante un envío.
