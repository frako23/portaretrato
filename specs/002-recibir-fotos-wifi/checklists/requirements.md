# Specification Quality Checklist: Recibir fotos por wifi

**Purpose**: Validate specification completeness and quality before proceeding to planning
**Created**: 2026-12-31
**Feature**: [spec.md](../spec.md)

## Content Quality

- [x] No implementation details (languages, frameworks, APIs)
- [x] Focused on user value and business needs
- [x] Written for non-technical stakeholders
- [x] All mandatory sections completed

## Requirement Completeness

- [x] No [NEEDS CLARIFICATION] markers remain
- [x] Requirements are testable and unambiguous
- [x] Success criteria are measurable
- [x] Success criteria are technology-agnostic (no implementation details)
- [x] All acceptance scenarios are defined
- [x] Edge cases are identified
- [x] Scope is clearly bounded
- [x] Dependencies and assumptions identified

## Feature Readiness

- [x] All functional requirements have clear acceptance criteria
- [x] User scenarios cover primary flows
- [x] Feature meets measurable outcomes defined in Success Criteria
- [x] No implementation details leak into specification

## Notes

- Validado en 2 iteraciones. En la primera, FR-016 no decía si la garantía de no repetir valía entre recepciones
  distintas, y una transferencia colgada podía mantener abierta la recepción para siempre (FR-004). Se acotó FR-016 y se
  añadió a FR-020 el límite de 1 minuto sin avance.
- Items marked incomplete require spec updates before `/speckit-clarify` or `/speckit-plan`

### Para el plan

Hallazgos en el código actual y en la constitución que afectan a requisitos concretos:

- **Dónde vive la página de envío (FR-011)**: el principio II exige que la página del portarretrato sea un único
  `index.html`. La página de envío es otra, la ve la laptop y solo tiene sentido con la app, así que iría en `android/`. El
  plan debe justificarlo en el *Constitution Check*.
- **Sin librerías (FR-003)**: la app no puede tener dependencias en tiempo de ejecución, así que hay que escribir el
  servidor con lo que trae Android. El permiso `INTERNET` ya está en el manifiesto.
- **Entregar la foto a la página (FR-018)**: las fotos viven en la IndexedDB del WebView, así que la app no puede
  guardarlas: tiene que pasárselas a `index.html`, y la confirmación a la laptop (FR-014) debe esperar a que
  `guardarFoto` termine.
- **`importar` no sirve tal cual (FR-013, FR-017)**: recibe archivos del selector, informa solo en el panel y no distingue
  un archivo ilegible de la falta de espacio. `guardarFoto` da por buena la foto en `onsuccess`, antes de que termine la
  transacción.
- **Reducir en la laptop o en la tablet (SC-002, SC-004)**: `reducir` decodifica la foto entera, y la tablet tiene muy poca
  memoria. Conviene estudiar si la página de envío puede reducirla antes de mandarla, y medirlo.
- **Pantalla nueva (FR-004, FR-023)**: `mantenerHerr` cierra las pantallas de herramienta a los 60 s; la recepción necesita
  su propio plazo. La recarga de las 4:00 ya espera mientras `pantalla` tenga valor.
- **Puente con la página (FR-010)**: `index.html` ejecuta código remoto si se activa `URL_SCRIPT`. Lo que se añada a
  `PortarretratoApp` debe limitarse a abrir, cerrar y consultar la recepción.
- **Pruebas**: la lógica del servidor (código, intentos, cierre, lectura de peticiones) puede ser Java puro y probarse sin
  la tablet, como `Cuidador`.
