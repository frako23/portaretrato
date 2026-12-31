# Guía de validación: alarma, temporizador y cronómetro

**Spec**: [spec.md](spec.md) | **Pantallas y textos**: [contracts/interfaz.md](contracts/interfaz.md) | **Datos**: [data-model.md](data-model.md)

Los comandos se ejecutan en Git Bash desde la raíz del repositorio. `adb` está en `platform-tools` del SDK de Android.

## 1. Versión de WebView de la tablet (una sola vez)

```bash
adb shell dumpsys package com.android.webview | grep versionName
```

Anótala en [research.md](research.md). Con 88 o más, aplica el límite del punto 5 de ese documento.

## 2. Comprobaciones automáticas

El JavaScript es ES5. Sin salida y con código 0, es válido; acorn se descarga a una caché y no se añade al repositorio:

```bash
node -e 'process.stdout.write(require("fs").readFileSync("index.html","utf8").match(/<script>([\s\S]*?)<\/script>/)[1])' | npx --yes acorn@8 --ecma5 --silent
```

No quedan diálogos que congelen la página. No debe mostrar nada:

```bash
grep -nE 'window\.(confirm|alert|prompt)|[^a-zA-Z.](confirm|alert|prompt)\(' index.html
```

La app compila y sus pruebas pasan:

```bash
cd android && ./gradlew testDebugUnitTest assembleRelease
```

## 3. En un navegador

Abre `index.html`, en horizontal y en vertical, con la consola a la vista. No debe haber errores.

| # | Pasos | Resultado esperado |
| --- | --- | --- |
| 1 | Crear una alarma para dentro de 2 minutos y volver a las fotos | Se ve en la fila de indicadores. A su hora suena y aparece el aviso |
| 2 | En el aviso, tocar fuera de los botones; después, "Posponer" | El toque no hace nada. Al posponer calla y muestra la nueva hora |
| 3 | Temporizador de 1 minuto con el botón rápido | 4 toques desde las fotos. Avisa al llegar a cero |
| 4 | Pausar, reanudar y cancelar el temporizador | Conserva el tiempo; al cancelar no avisa |
| 5 | Cronómetro en marcha, cerrar su pantalla, esperar y volver | El tiempo siguió corriendo |
| 6 | Tocar "Borrar todas" y dejar la confirmación abierta hasta que venza un temporizador | El aviso aparece encima. La confirmación se cancela sola |
| 7 | Dejar a medias una alarma nueva hasta que venza un temporizador | Al detener el aviso, la edición sigue ahí, si no pasaron 60 segundos |
| 8 | Poner `NOCHE_DESDE` y `NOCHE_HASTA` alrededor de la hora actual y dejar vencer un temporizador | El aviso se ve con brillo normal y después vuelve la atenuación |
| 9 | Repetir 1 y 3 sin red y con `URL_SCRIPT` vacío | Igual |

### Simular retrasos sin esperar

Con una alarma creada, pega esto en la consola. Equivale a volver tras un apagado:

```js
var e = JSON.parse(localStorage.pr_tiempo), min = 2;   // minutos de retraso
e.alarmas[0].pospuesta = Date.now() - min * 60000;
localStorage.pr_tiempo = JSON.stringify(e); location.reload();
```

| `min` | Resultado esperado |
| --- | --- |
| `2` | Avisa. Si el navegador bloquea el sonido, el aviso lo dice |
| `8` | No suena. Un indicador dice que se perdió y a qué hora era |

Datos dañados: `localStorage.pr_tiempo = '{roto'; location.reload()`. La página arranca con normalidad y sin alarmas.

## 4. En la tablet, con la app

```bash
adb install -r android/app/build/outputs/apk/release/app-release.apk
```

| # | Pasos | Resultado esperado |
| --- | --- | --- |
| 1 | Mirar las fotos guardadas antes y después de instalar | Son las mismas |
| 2 | Sin nada sonando, pulsar los botones de volumen | Cambia el volumen multimedia |
| 3 | Reiniciar la tablet con una alarma para dentro de 10 minutos y no tocar nada | Suena y se oye |
| 4 | Crear una alarma a las 4:00 y, en Ajustes de Android, poner la fecha de **mañana** a las 3:58 (si se atrasa el reloj no hay recarga) | Suena a las 4:00. La recarga ocurre después de detenerla, y las alarmas siguen ahí |
| 5 | Abrir "Agregar fotos" y dejar el selector abierto hasta que venza un temporizador de 1 minuto | Suena. El aviso se ve al volver |
| 6 | Escribir el nombre de una alarma con el teclado abierto mientras vence un temporizador | El teclado se oculta y el aviso se ve entero |
| 7 | Leer el aviso desde 2 metros, en horizontal y en vertical | Se lee |
| 8 | Temporizador y cronómetro de 60 minutos junto a un reloj de referencia | Diferencia menor de 2 s y de 1 s |
| 9 | Tocar la pantalla y mirar el estado de la batería en el panel | Igual que antes del cambio |

## 5. Prueba de una semana (SC-001 y SC-007)

Dos alarmas diarias, una de ellas a las 4:00, durante 7 días. Anota cada una. Las 14 deben sonar, y las fotos deben seguir pasando igual.

Lo que no se pueda hacer se anota como pendiente en la entrega, según la constitución.

## Pendiente

- Oír el sonido en la tablet (paso 3 del punto 4).
- Pasos 1 (con fotos guardadas), 4 (las 4:00 en la tablet; en el navegador sí se probó), 7 (leer a 2 metros) y 8 (60 minutos).
- La prueba de una semana (punto 5).
