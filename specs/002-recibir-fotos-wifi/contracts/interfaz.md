# Contrato de interfaz: recibir fotos por wifi

**Spec**: [../spec.md](../spec.md) | **Datos**: [../data-model.md](../data-model.md)

Hay tres fronteras: lo que ve la persona, lo que la laptop pide a la tablet y lo que la página del portarretrato pide a la app.

## 1. Pantalla de la tablet

**Entrada**: botón "Recibir por wifi" en el panel, junto a "Agregar fotos". Solo existe dentro de la app Android.

**Pantalla**: una hoja más de `#herr` (`z-index` 20), por encima de la atenuación nocturna y por debajo de los avisos.

| Elemento | Contenido |
| --- | --- |
| Título y botón | "Recibir por wifi" y "Cerrar" |
| Paso 1 | "En el navegador de tu laptop abre" y la dirección: `http://192.168.1.50:8080` |
| Paso 2 | "Escribe este código" y las 6 cifras, en dos grupos: `482 913` |
| Estado | "Esperando fotos…", "Laptop conectada", "Recibiendo…" o "12 fotos recibidas" |
| Ayuda | "Los dos equipos tienen que estar en el mismo wifi. En una red de invitados puede no funcionar." |

| Situación | Qué muestra |
| --- | --- |
| Sin wifi | "Conecta la tablet al wifi para recibir fotos." En lugar de la dirección y el código. Al conectarse aparecen solos |
| No se pudo abrir ningún puerto | "No se pudo abrir la recepción. Ciérrala y vuelve a intentarlo." |
| Sin espacio | "No queda espacio en la tablet. Las fotos ya guardadas siguen aquí." |

- El código mide al menos 13vh en horizontal y 14vw en vertical; la dirección, 7vh y 5vw. En la tablet,
  las cifras de la dirección quedan en unos 4,5 mm de alto en horizontal y 3 mm en vertical, para leerlas a 1 metro (SC-007).
- No se aplica el cierre a los 60 segundos de las demás hojas: se cierra cuando la app cierra la recepción, y entonces vuelve la presentación.
- Mientras está abierta, la recarga de las 4:00 espera, como con cualquier otra hoja.

## 2. Página de envío (laptop)

Un archivo único, `enviar.html`, sin recursos externos. Tres momentos:

1. **Código**: un campo de 6 cifras y "Entrar". Errores: "Ese código no es correcto" y "Demasiados intentos. Espera N segundos".
2. **Elegir**: zona para arrastrar y botón "Elegir fotos". Se pueden añadir más con un envío en marcha.
3. **Lista**: "Guardadas 34 de 200" y una fila por foto con su nombre y su resultado.

| Situación | Mensaje | Acción |
| --- | --- | --- |
| No es una foto admitida | "No es una foto JPG, PNG o WebP" | Sigue con la siguiente |
| HEIC o AVIF | "Formato HEIC: conviértela a JPG" | Sigue con la siguiente |
| Más de 30 MB | "Pasa de 30 MB" | Sigue con la siguiente |
| No se puede abrir | "El archivo está dañado" | Sigue con la siguiente |
| Sin conexión | "Se perdió la conexión con la tablet. Comprueba que la pantalla de recepción sigue abierta." | "Reintentar" |
| Recepción nueva | "La recepción se cerró. Escribe el código nuevo." | Pide el código y conserva la lista |
| Sin espacio | "La tablet no tiene espacio. Quedan N fotos sin enviar." | "Reintentar" |

- Los nombres de archivo se muestran con `textContent`.
- Con fotos sin enviar, el navegador avisa antes de cerrar la pestaña.
- Cuando no está enviando, pregunta `GET /estado` cada 5 segundos, para decir enseguida que la recepción se cerró (FR-015).

## 3. Laptop → tablet (HTTP)

`http://<tablet>:<puerto>`, con el puerto 8080 o el primero libre hasta el 8089. Una petición por conexión (`Connection: close`).

| Petición | Cabeceras | Respuesta |
| --- | --- | --- |
| `GET /` | | `200`, la página de envío |
| `POST /entrar` | `X-Codigo: 482913` | `200` `{"llave":"…","lado":1280}` · `403` código equivocado · `429` `{"segundos":42}` |
| `GET /estado` | `X-Llave` | `200` `{"recibidas":12}` · `401` |
| `POST /foto` | `X-Llave`, `X-Foto: <id>`, `Content-Length` | Ver abajo |

Cuerpo de `POST /foto`: el texto `data:image/jpeg;base64,` seguido solo de caracteres base64. La respuesta llega cuando la foto está guardada:

| Código | Significado | Qué hace la laptop |
| --- | --- | --- |
| `200` | Guardada, ahora o en un intento anterior | Guardada |
| `400` | Falta el `id` o el texto no tiene ese formato | Rechazada |
| `401` | La llave no vale en esta recepción | Pide el código |
| `411`, `413` | Sin tamaño, o más de 8 MB | Rechazada |
| `422` | La tablet no pudo abrirla | Rechazada |
| `500` | No se pudo guardar | Pendiente |
| `503` | La página no respondió en 1 minuto, o se está cerrando | Pendiente |
| `507` | Sin espacio | Pendiente, y detiene la cola |

Garantías del servidor:

- Solo escucha con la recepción abierta. Cerrada, la conexión se rechaza.
- No existe ninguna petición para listar, leer o borrar fotos, ni para nada más (FR-010). Otra ruta da `404`; otro método, `405`.
- Lee el cuerpo completo, hasta 8 MB, antes de responder con un error. Si es mayor, puede cortar.
- No envía cabeceras que permitan el acceso desde otras webs, y no responde a `OPTIONS`.
- Lo que no parezca HTTP se corta sin respuesta.
- Todas las respuestas llevan `Cache-Control: no-store` y `X-Content-Type-Options: nosniff`. La página, además, una política de contenido que
  solo le permite hablar con la tablet y no ser incrustada.

## 4. Página del portarretrato → app

`GET https://appassets.androidplatform.net/recepcion/…`, respondido por `Principal`. Solo lo alcanza la página de dentro de la app.

| Ruta | Efecto | Respuesta |
| --- | --- | --- |
| `abrir?lado=1280` | Abre una recepción nueva; si había una, la cierra | El estado |
| `estado` | Ninguno | El estado |
| `foto?id=…` | Marca la foto como `GUARDANDO` | El texto de la foto, o `404` |
| `resultado?id=…&r=…` | `r`: `guardada`, `ilegible`, `lleno` o `fallo` | El estado |
| `cerrar` | Cierra | El estado |

**Estado**:

```json
{ "abierta": true, "direccion": "http://192.168.1.50:8080", "codigo": "482913",
  "equipos": 1, "recibiendo": true, "recibidas": 12, "pendiente": "9f2c…" }
```

- `direccion` es `null` sin wifi. `pendiente` es la próxima foto por recoger, o `null`.
- Cerrada: `{"abierta":false}`, con `"error":"puerto"` si no pudo abrirse.
- `PortarretratoApp` **no cambia** (principio IV). Este canal no da acceso a la batería.

La página pregunta `estado` cada 250 ms solo con la pantalla abierta, y llama a `cerrar` al arrancar. Por cada `pendiente`: pide la foto, comprueba
que se abre, la reduce si es mayor que `TAMANO_MAX`, la guarda, la añade a la presentación y comunica el resultado.

## 5. Cambios internos que otros usan

`guardarFoto(datos, cb)` pasa a llamar a `cb(clave, error)` cuando la transacción termina. `clave` sigue siendo `null` si falló, así que `importar`
no cambia. `error` es `'lleno'` o `'fallo'`.

## 6. Ajustes (`CONFIG`)

Ninguno nuevo. Se reutiliza `TAMANO_MAX`.
