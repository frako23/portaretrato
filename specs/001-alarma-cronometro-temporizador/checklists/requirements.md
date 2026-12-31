# Specification Quality Checklist: Alarma, temporizador y cronómetro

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

- Validado en 2 iteraciones. En la primera, tres casos límite no tenían requisito: alarma repetida por corrección del
  reloj, posposición de una alarma editada y tope del cronómetro. Se añadieron a FR-008, FR-011 y FR-016. También se
  precisó en FR-021 qué hacen "Detener" y "Posponer" con avisos agrupados.
- Items marked incomplete require spec updates before `/speckit-clarify` or `/speckit-plan`

### Para el plan

Hallazgos en el código actual que afectan a requisitos concretos:

- **Sonido sin toque previo (FR-018, FR-024)**: `Principal.java` no cambia la política de reproducción del WebView, que por
  defecto exige un toque. *Resuelto en [research.md](../research.md), punto 1*: con Web Audio la alarma suena también tras la recarga de
  las 4:00. Falta oírlo en la tablet.
- **Confirmaciones (FR-020)**: "Quitar esta foto" y "Borrar todas" usan `window.confirm`, que detiene la página mientras
  está abierto. Una confirmación olvidada impediría que sonara la alarma.
- **Recarga diaria (FR-026)**: `tic()` llama a `location.reload()` solo en el minuto 4:00. Si se omite por un aviso, hay que
  hacerla después, no saltarla hasta el día siguiente.
