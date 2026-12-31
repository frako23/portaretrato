# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Digital photo frame ("Portarretrato") for an old Android tablet (Galaxy Tab 2): month calendar on the left, rotating photo slideshow plus clock on the right. The page is a single static file, [index.html](index.html) (inline CSS + JS), with no build step, package manager, linter, or test suite; to run it, open the file in a browser. [android/](android/README.md) wraps that same file in an Android app (Gradle, Java, no runtime dependencies) that also controls battery charging; it copies `index.html` into its assets at build time, so never duplicate the page there. UI strings and code identifiers are in Spanish.

## Constraints that shape all edits

- **ES5 only, no libraries.** The target browser is very old: use `var`, function expressions, no arrow functions/`let`/`const`/template strings/`Promise` (the one `navigator.getBattery().then` is guarded by feature detection). Use `c['continue']()` and `['delete']` bracket forms for reserved-word methods, as the existing code does.
- **CSS needs both prefixed and unprefixed flexbox** (`-webkit-box`, `-webkit-flex`, `flex`), and sizes use `vh`/`vw` so the layout scales to any screen. Portrait layout is overridden in the `@media (orientation: portrait)` block.
- All user-tunable settings live in the `CONFIG` object at the top of the script (photo interval, 12/24h, night-dimming hours, `URL_SCRIPT`/`CLAVE` for Google Calendar, etc.).

## Architecture (inside the single IIFE)

- **Clock loop**: `tic()` runs every second; it repaints the clock, rebuilds the calendar when the date changes (`pintarMes`), and once per minute refreshes night mode (`revisarNoche`, a black overlay at 0.8 opacity) and the "next event" footer (`pintarProximo`). It also reloads the page at 4:00 a.m. daily to free memory.
- **Photo store**: photos picked via the settings panel are downscaled to `CONFIG.TAMANO_MAX` on a canvas, with EXIF orientation applied manually (`orientacionExif` / `reducir`) when the browser doesn't auto-rotate, and saved as JPEG data URLs in IndexedDB (`portarretrato` DB, `fotos` store). The `fotos` array holds descriptors, not image data: `{clave}` for IndexedDB photos, `{src}` for `CONFIG.FOTOS_LOCALES`, and `{drive:true, src, alt}` for Google Drive photos. Image bytes are read lazily in `siguienteFoto`.
- **Slideshow**: `siguienteFoto` draws from a shuffled queue (`cola`, refilled via `barajar`) and crossfades between two stacked layers (`#fotoA` / `#fotoB`) in `mostrar`. Unloadable photos are skipped, with a 60s retry once 5 consecutive attempts fail.
- **Alarms, timer, stopwatch** (section "Alarma, temporizador y cronómetro"): state lives in localStorage `pr_tiempo`; `revisarTiempo` runs from `tic()`. Alarms don't store their next time: they store `desde` and `proximaAlarma` computes the first occurrence strictly after it. Layers by z-index: `#herr` 20 (tool screens), `#confirma` 25, `#aviso` 30 (ringing). Sound is generated with Web Audio (no files); `Principal` allows it without a user gesture. The 4:00 reload stays pending (`recargaPendiente`) while something rings or a tool screen is open. Never use `alert`, `confirm` or `prompt`: they freeze the page and would silence an alarm (use `confirmar`). Specs in `specs/001-alarma-cronometro-temporizador/`.
- **Photos over Wi-Fi** (Android app only; section "Recibir fotos por wifi", specs in `specs/002-recibir-fotos-wifi/`): `Recepcion.java` holds the rules (code, lockout, 10-minute expiry, per-photo state) and `ServidorFotos.java` the minimal HTTP server; neither may use Android classes, so they are unit-tested on the JVM. The server listens only while the `#recibir` screen is open. The laptop opens `android/app/src/main/assets/enviar.html` (the only page besides `index.html`; modern JS is fine there) and sends each photo already downscaled. `index.html` polls `/recepcion/...` URLs answered by `Principal.shouldInterceptRequest` — deliberately not `PortarretratoApp`, which is for the battery only. A photo is confirmed to the laptop only after `guardarFoto` sees the IndexedDB transaction complete.
- **Settings panel**: tapping anywhere toggles fullscreen and the bottom panel (add / remove current / delete all photos); it auto-closes after 20s of inactivity (`mantenerPanel`). Removal and deletion only affect IndexedDB photos.
- **Optional Google Calendar/Drive sync**: when `CONFIG.URL_SCRIPT` is set, the page fetches events and Drive photo IDs from an Apps Script web app (`Codigo.gs`, which is *not* in this repo) via JSONP (`jsonp`), sending `CONFIG.CLAVE` as a shared secret. Responses (`{events:[{start,end,title,allDay}], photos:[ids]}`) are cached in localStorage (`pr_datos`) and applied via `aplicarDatos`, which replaces only the Drive entries of `fotos`.
- **Battery indicator**: `iniciarBateria` uses the Android app's bridge if present (`window.PortarretratoApp`, held in `APP`), otherwise tries the standard Battery API, then the legacy `navigator.battery`, then Fully Kiosk's `window.fully` JS interface; it stays hidden if none exists.

## Android app (`android/`)

- Target: Galaxy Tab 2 7.0 (GT-P3113), LineageOS 14.1 (API 25). Build and test commands are in [android/README.md](android/README.md).
- `ServicioBateria` (foreground service, 20s loop) reads the battery, asks `Cuidador` (pure logic, unit-tested) whether to charge, and sends orders through `Ayudante` to `jni/cargador.c`, a root helper process that talks to the SMB136 charger over I2C.
- **Safety rules for `cargador.c`**: write only register `0x05`, only the values `0x08` (kernel default) and `0x04` (suspended), only on a chip named `smb136-charger`, and always restore `0x08` on EOF, timeout or signal. Do not lower the float voltage (`0x02`): the kernel would treat the early termination as "full" and corrupt the fuel gauge.
