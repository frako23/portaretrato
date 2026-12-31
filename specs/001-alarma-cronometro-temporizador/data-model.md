# Modelo de datos: alarma, temporizador y cronómetro

**Spec**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md)

Todo el estado es un solo objeto, guardado como JSON en `localStorage` con la clave `pr_tiempo`. No usa ni modifica la base
IndexedDB `portarretrato`, donde están las fotos, ni la clave `pr_datos`.

```js
{
  v: 1,                  // versión del formato
  alarmas: [ /* Alarma, máximo 10 */ ],
  temporizador: { /* Temporizador */ },
  cronometro: { /* Cronómetro */ },
  avisos: [ /* Aviso */ ]
}
```

Todos los momentos son milisegundos desde 1970 (`Date.now()`). Las duraciones también van en milisegundos.

## Alarma

| Campo | Tipo | Regla |
| --- | --- | --- |
| `id` | número | Único. Es el mayor existente más 1. |
| `h` | entero 0-23 | Siempre en 24 horas; `CONFIG.FORMATO_24H` solo cambia cómo se muestra. |
| `m` | entero 0-59 | |
| `dias` | 7 valores `0`/`1` | El índice es `Date.getDay()`: 0 = domingo. Todos en `0` = no se repite. |
| `nombre` | texto, 0-30 caracteres | Se muestra con `textContent`, nunca como HTML. |
| `activa` | booleano | |
| `desde` | momento | Solo cuentan las horas programadas **posteriores** a este momento. |
| `pospuesta` | momento o `0` | Cuándo vuelve a sonar. `0` = sin posposición. |

**Encendida** (así se ve en la lista) = `activa` o `pospuesta > 0`.

### Cuándo suena

La próxima vez no se guarda: se calcula en cada revisión con la hora local, para seguir al reloj si cambia la zona horaria.

- `proxima(alarma)` = primera hora `h:m` estrictamente posterior a `desde` que caiga en un día marcado, o en cualquier día si no se
  repite.
- La alarma vence si `activa` y `proxima(alarma) <= ahora`, o si `pospuesta > 0` y `pospuesta <= ahora`.
- Al vencer por horario: `desde` pasa a ser la hora programada que venció. Si no se repite, además `activa = false`.
- Al vencer por posposición: `pospuesta = 0`.

Consecuencias:

- Si el reloj retrocede después de sonar, `desde` queda por delante y la alarma no suena dos veces ese día (FR-008).
- Si el portarretrato estuvo apagado varios días, se recorren las horas vencidas y solo queda la última: suena si aún está dentro del
  margen, o se anota como perdida (FR-025). En las que se repiten, la búsqueda empieza como mucho 8 días atrás.
- **Protección**: si `desde` está más de 24 horas en el futuro, el reloj estuvo mal. Se corrige a `ahora`, para que la alarma no quede
  muda durante meses.

### Cambios de estado

| Acción | Efecto |
| --- | --- |
| Crear, editar o activar | `activa = true`, `desde = ahora`, `pospuesta = 0` |
| Desactivar | `activa = false`, `pospuesta = 0` |
| Cancelar la posposición | `pospuesta = 0`; `activa` no cambia |
| Posponer desde el aviso | `pospuesta = ahora + CONFIG.MINUTOS_POSPONER` |
| Borrar | Se elimina de la lista, tras confirmar |

## Temporizador

Solo existe uno.

| Campo | Tipo | Regla |
| --- | --- | --- |
| `estado` | `'libre'`, `'marcha'`, `'pausa'` | |
| `duracion` | 1.000 - 86.399.000 | La elegida. Se conserva para "Repetir". |
| `fin` | momento | Solo en marcha. |
| `resta` | duración | Solo en pausa. |

```text
libre --iniciar--> marcha --pausar--> pausa --reanudar--> marcha
marcha --fin <= ahora--> libre, y crea un Aviso
marcha o pausa --cancelar--> libre
```

- En marcha, el tiempo restante es `fin - ahora`, limitado entre 0 y `duracion`. Se muestra redondeado hacia arriba al segundo.
- Al reanudar, `fin = ahora + resta`.

## Cronómetro

Solo existe uno.

| Campo | Tipo | Regla |
| --- | --- | --- |
| `estado` | `'cero'`, `'marcha'`, `'pausa'` | |
| `inicio` | momento | Solo en marcha: inicio del último tramo. |
| `acumulado` | duración | Suma de los tramos anteriores. |

```text
cero --iniciar--> marcha --pausar--> pausa --reanudar--> marcha
pausa --reiniciar--> cero
marcha --llega a 99:59:59--> pausa, con ese valor
```

- El tiempo es `acumulado`, más `ahora - inicio` si está en marcha. Nunca es negativo.

## Aviso

| Campo | Tipo | Regla |
| --- | --- | --- |
| `tipo` | `'alarma'`, `'temporizador'` | |
| `alarma` | `id` | Solo si es de una alarma. |
| `texto` | texto | Nombre de la alarma, o duración del temporizador. |
| `momento` | momento | Cuándo debía avisar. |
| `sono` | momento o `0` | Cuándo empezó a sonar. `0` si nunca sonó. |
| `estado` | `'sonando'`, `'sin_atender'`, `'perdido'` | |

```text
vence hace 5 min o menos  --> sonando
vence hace más de 5 min   --> perdido
sonando --Detener, Posponer o Repetir--> se elimina
sonando --10 min desde `sono`--> sin_atender
sin_atender o perdido --la persona lo cierra--> se elimina
```

- Los avisos en `sonando` se muestran juntos en una sola pantalla (FR-021). Cada uno cumple sus 10 minutos por separado, y el sonido
  sigue mientras quede alguno.
- Los avisos se guardan. Si la tablet se apaga mientras suena una alarma y vuelve antes de 5 minutos de `momento`, sigue sonando; si
  vuelve más tarde, pasa a `sin_atender`.
- Se conservan como máximo 10 avisos sin cerrar; al superarlos se descarta el más antiguo.

## Guardado y lectura

- Se guarda en cada cambio de estado, nunca en cada segundo.
- Guardar devuelve si se pudo o no. Si falla al crear o editar una alarma, se deshace el cambio y se dice en pantalla (FR-030).
- Al leer, cada campo se valida contra las reglas de arriba. Un dato inválido se descarta sin afectar a los demás, y un JSON
  ilegible equivale a no tener nada guardado. El reloj, el calendario y las fotos arrancan igual.
