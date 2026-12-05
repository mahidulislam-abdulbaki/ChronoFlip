# ADR 0004: Design tokens and visual system

- Status: Accepted for Phase 0
- Date: 2026-12-04

## Context

ChronoFlip needs a consistent Material 3 foundation, a flip-digit panel, dark/light themes, accessible contrast, scalable text and reduced-motion support. Blueprint v2.0 requires Bangla glyph rendering and accessibility from the design system onward.

## Decision

- Use Material 3 color schemes and semantic tokens; avoid scattering raw colors, typography and dimensions through feature screens.
- Initial seed palette: dark ink `#10131B`, dark surface `#202633`, mint accent `#9EE7D8`; light theme uses Material 3 light scheme. These are provisional product tokens, not a completed brand system.
- Define semantic roles (`background`, `surface`, `surfaceVariant`, `primary`, `onPrimary`, `onSurface`, `outline`, `error`) rather than feature-specific color names.
- Use an 8dp spacing rhythm with 4dp exceptions; minimum interactive target 48dp; support system font scaling.
- Keep animation optional and honor system/reduced-motion preference. Only changed digits should animate; hide seconds should stop second-level UI refresh.
- Verify Bangla script shaping/যুক্তাক্ষর on real API 26+ devices before selecting/bundling a font. Any bundled font must have a compatible license (e.g. OFL) and attribution.

## Consequences

- The current UI uses seed colors directly and does not yet have a formal token module; extraction is a later implementation task.
- Contrast, font-scale, TalkBack and glyph verification remain acceptance tests, not assumed successes.
