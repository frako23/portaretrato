# App Android del portarretrato

Muestra el [index.html](../index.html) de la raíz a pantalla completa, con la pantalla siempre encendida, y cuida la batería de la tablet mientras está enchufada. Está hecha para la **Galaxy Tab 2 7.0 (GT-P3113 / P3110) con LineageOS 14.1**.

## Instalar en la tablet

1. **Activa las opciones de desarrollador**: Ajustes > Acerca de la tablet > toca 7 veces "Número de compilación".
2. **Instala el root de LineageOS** (sin él la app funciona, pero no puede controlar la carga): copia [addonsu-14.1-arm-signed.zip](https://mirrorbits.lineageos.org/su/addonsu-14.1-arm-signed.zip) a la tablet, reinicia en TWRP e instálalo con *Install*.
3. En Ajustes > Opciones de desarrollador: **Acceso root > Aplicaciones y ADB**, y activa **Depuración USB**.
4. Conecta la tablet al PC e instala el APK:

   ```
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```

5. Abre **Portarretrato** y **acepta el permiso de root** ("recordar siempre").
6. Pulsa el botón de inicio y elige **Portarretrato > Siempre**. Así vuelve sola si algo la cierra. También se abre al encender la tablet.
7. Pon el bloqueo de pantalla en "Ninguno". Sin esto, al abrir la galería aparece la pantalla de bloqueo y la tablet se apaga a los pocos segundos.

## Recibir fotos por wifi

Toca la pantalla > **Recibir por wifi** y sigue las dos indicaciones. No necesita root ni internet.

- Si la laptop no puede abrir la dirección, comprueba que está en el mismo wifi. Las redes de invitados suelen aislar los equipos.
- La app usa el puerto 8080, o el siguiente libre hasta el 8089, y solo mientras la pantalla está abierta.
- Se cierra sola a los 10 minutos sin actividad. Tras 5 códigos equivocados no acepta ninguno durante 1 minuto.
- La laptop reduce cada foto a `TAMANO_MAX` antes de enviarla.
- Si la tablet cambia de dirección a mitad de un envío, abre la nueva y elige las fotos que falten.
- Con Google Drive activado, cada sincronización rehace el orden y las recién recibidas pueden tardar más en salir.

## Alarmas y temporizador

- La tablet tiene que estar encendida con el portarretrato en pantalla: la app no programa alarmas en Android.
- El volumen se ajusta con los botones de la tablet estando en el portarretrato (es el volumen multimedia). Compruébalo con **Probar sonido**.
- Si el selector de fotos está abierto, el aviso suena, pero solo se ve al volver al portarretrato.

## Si la pantalla se congela

- La app dibuja sin GPU (`hardwareAccelerated="false"` en el manifiesto) a propósito. El driver PowerVR de la Tab 2 a veces se atasca unos instantes (`IMGSRV: HW operation timeout occurred` en el registro) y, con la GPU activada, eso podía bloquear la app para siempre tras unas horas. A cambio, el fundido entre fotos es algo menos fluido.
- Sin GPU, el chip de pantalla intercambia el rojo y el azul (caras azuladas, círculo de hoy en azul). Por eso la ventana es un 0.2 % translúcida (`ventana.alpha` en `Principal`), que obliga al sistema a componerla antes. Las capturas de pantalla no muestran ese fallo: hay que mirar la tablet.
- Si aun así la interfaz deja de responder más de un minuto, el servicio de batería reinicia la app sola y anota `la interfaz no responde: se reinicia la app`.

## Comprobar que controla la carga

Con el cargador puesto, toca la pantalla: el panel muestra el estado de la batería. Cuando la carga lleva más de 2 minutos suspendida, dice cuál de estos casos es el tuyo:

| Mensaje | Significado |
| --- | --- |
| *En reposo: la tablet funciona con el cargador* | Lo ideal: la batería ni se carga ni se gasta. |
| *En reposo hasta 50 %, usando la batería (N mA)* | La placa no alimenta la tablet con la carga suspendida. La batería oscila entre los dos límites. |
| *En reposo, pero alta: desconecta el cargador…* | Estaba muy cargada y no baja sola. Hazlo una vez. |
| *≈24 % (el medidor marca 99 %)* | El medidor está descalibrado. La app estima la carga por el voltaje y se guía por él. |
| *Sin control de carga: …* | No hay root, el chip es otro o no obedeció. La carga queda como la maneja Android. |

Para ver el registro: `adb logcat -s Portarretrato`.

## Cómo cuida la batería

Una batería de litio siempre enchufada se degrada por pasar meses al 100 % y con calor. Cada 20 s la app decide ([Cuidador.java](app/src/main/java/com/frako/portarretrato/Cuidador.java)):

- Al arrancar o conectar el cargador carga hasta `BATERIA_MAX` (60 %), suspende la carga y no la reanuda hasta `BATERIA_MIN` (50 %). Con la carga suspendida el indicador no muestra el rayo: es lo normal. Se cambian en `CONFIG`, en [index.html](../index.html).
- Por voltaje, aunque el porcentaje diga otra cosa: no pasa de 4.10 V y siempre carga por debajo de 3.60 V.
- Si el medidor de la batería está descalibrado (difiere más de 20 puntos de lo que indica el voltaje), no usa los porcentajes: carga hasta 3.92 V y no la reanuda hasta 3.80 V, más o menos entre 65 % y 40 %. Es habitual en baterías viejas: una GT-P3113 real marcaba 99 % con 3.75 V, que es un 20-35 %.
- El voltaje salta con cada pico de consumo, así que usa la mediana de los últimos 5 minutos. Entre un cambio y otro espera al menos 10 minutos, salvo por los límites de voltaje y temperatura.
- Pausa la carga a 45 °C o más (sigue por debajo de 40 °C) y a 5 °C o menos (sigue por encima de 8 °C).

Un ejecutable pequeño, [cargador.c](app/src/main/jni/cargador.c), corre como root y cambia un solo registro (`0x05`) del chip de carga SMB136 por I2C, porque el kernel no ofrece otro control. Si la app se cierra, se cuelga o falla, restaura la carga normal. **Si alguna vez la tablet no carga, desconecta y vuelve a conectar el cable**: el kernel reescribe ese registro.

> El valor que suspende la carga (`0x04`) sale del driver del SMB137B, un chip hermano con el mismo mapa de registros; la hoja de datos pública del SMB136 no lo detalla. Por eso la app mide la corriente y, si la batería sigue cargando, devuelve el control al sistema y lo dice en el panel.

Aun así, revisa de vez en cuando que la batería no esté hinchada (la tapa o la pantalla se levantan). Si lo está, deja de usarla: ningún programa lo arregla.

## Compilar

Abre esta carpeta en Android Studio, o desde la terminal (con `JAVA_HOME` apuntando al `jbr` de Android Studio):

```
./gradlew assembleRelease
```

La primera vez descarga el NDK y CMake. El APK se firma con la clave de depuración de tu PC (`~/.android/debug.keystore`). Desde otro PC la firma será distinta y habrá que desinstalar la app antes, lo que **borra las fotos guardadas en ella**.

## Pruebas

```
./gradlew testDebugUnitTest                                                      # batería y recepción de fotos
docker run --rm -v "$PWD:/w:ro" node:24 python3 /w/pruebas/probar_cargador.py    # ayudante nativo, con un chip simulado
```
