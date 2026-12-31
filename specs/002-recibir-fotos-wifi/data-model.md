# Modelo de datos: recibir fotos por wifi

**Spec**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md)

Casi todo vive en la memoria de la app y desaparece al cerrar la recepción. Lo único que se conserva son las fotos, en el almacén que ya
existe.

## Lo que se guarda

| Dónde | Cambio |
| --- | --- |
| IndexedDB `portarretrato`, almacén `fotos` | Ninguno. Una foto recibida es un texto `data:image/jpeg;base64,…`, como las de la galería. No se sube la versión de la base |
| `localStorage` | Ninguno |
| `sessionStorage` de la laptop | `llave`: se borra al cerrar la pestaña |

No se guarda de dónde vino una foto: FR-018 pide que sea una más.

## Recepción (memoria de la app)

| Campo | Regla |
| --- | --- |
| `abierta` | Empieza en falso cada vez que arranca la app o se carga la página |
| `codigo` | 6 cifras, con ceros a la izquierda. Nuevo en cada apertura |
| `lado` | `CONFIG.TAMANO_MAX`, limitado a entre 320 y 4096 |
| `llaves` | Una por equipo aceptado, de 32 caracteres hexadecimales |
| `fallos` | Códigos equivocados seguidos, entre todos los equipos. Un acierto lo pone a cero |
| `bloqueadaHasta` | Al quinto fallo, ahora + 1 minuto, y `fallos` vuelve a cero |
| `ultimaActividad` | Se actualiza al abrir, al aceptar un código, al llegar una foto completa y al guardarla |
| `enCurso` | Fotos que se están recibiendo o guardando ahora |
| `recibidas` | Cuántas se guardaron en esta recepción |
| `entregas` | Una por identificador de foto, con su resultado |

Los plazos se miden con un reloj que no cambia si se corrige la hora de la tablet.

### Cambios de estado

| De | A | Cuándo |
| --- | --- | --- |
| Cerrada | Abierta | La página lo pide. Genera código nuevo y vacía todo lo demás |
| Abierta | Cerrada | La persona toca "Cerrar" |
| Abierta | Cerrada | 10 minutos desde `ultimaActividad`, con `enCurso` en cero |
| Abierta | Cerrada | La página se carga de nuevo o la app se cierra |

Al cerrar se dejan de aceptar conexiones, códigos y fotos en el momento, y se cortan los envíos a medias. Si una foto ya estaba entregada a la
página, se espera su resultado hasta 5 segundos para poder confirmarlo.

Preguntar por el estado y equivocarse de código **no** cuentan como actividad.

## Entrega (una foto en camino)

Existe desde que el texto de la foto llegó **completo**. Si se corta antes, no se crea nada (FR-020).

| Campo | Regla |
| --- | --- |
| `id` | 32 caracteres hexadecimales, elegido por la laptop. No cambia al reintentar |
| `datos` | Texto de la foto. Máximo 8 MB. Se suelta en cuanto hay resultado |
| `estado` | Ver abajo |

| Estado | Significado | Si la laptop vuelve a enviar el mismo `id` |
| --- | --- | --- |
| `ESPERANDO` | Lista para que la página la recoja | Espera el mismo resultado |
| `GUARDANDO` | La página la recogió | Espera el mismo resultado |
| `GUARDADA` | En el almacén. Final | Responde "guardada" sin repetirla |
| `ILEGIBLE` | La página no pudo abrirla. Final | Responde lo mismo |
| `SIN_ESPACIO` | No cupo | Vuelve a `ESPERANDO` |
| `FALLO` | No se pudo guardar por otra causa | Vuelve a `ESPERANDO` |

La página recoge las entregas de una en una, por orden de llegada. En la app hay como mucho dos fotos en memoria a la vez; las demás esperan
su turno antes de leerse, para no agotar la memoria de la tablet.

## Envío (memoria de la página de envío, en la laptop)

Lista de fotos elegidas, cada una con su archivo, su `id`, su nombre y su estado:

| Estado | Pasa a |
| --- | --- |
| En espera | Enviándose; o Rechazada si no es JPG, PNG o WebP, o pasa de 30 MB |
| Enviándose | Guardada, Rechazada (con motivo) o Pendiente |
| Pendiente | Enviándose, al reintentar |
| Guardada, Rechazada | Finales |

Se envían de una en una. Un corte, un código caducado o la falta de espacio detienen la cola y dejan el resto en espera. Un archivo rechazado
no la detiene.

## Límites

| Límite | Valor | Origen |
| --- | --- | --- |
| Cifras del código | 6 | FR-007 |
| Fallos seguidos y bloqueo | 5 y 1 minuto | FR-009 |
| Cierre sin actividad | 10 minutos | FR-004 |
| Foto que deja de avanzar | 1 minuto | FR-020 |
| Archivo original | 30 MB, comprobado en la laptop | FR-012 |
| Texto recibido por foto | 8 MB | Criterio propio: con 1280 px se midieron unos 160 KB |
| Cabeceras de una petición | 8 KB y 10 segundos | Criterio propio |
| Conexiones a la vez | 8 | Criterio propio |
| Espera a que la página guarde | 1 minuto | Criterio propio |

Son constantes del código, no ajustes de `CONFIG`.
