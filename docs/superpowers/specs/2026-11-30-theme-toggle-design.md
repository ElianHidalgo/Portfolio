# Theme toggle — Design (small change)

Date: 2026-11-30
Status: approved by the owner in chat; built locally for review before any deploy.

## Intent

Let each visitor pick light or dark instead of always following the device.

## Design

- A round sun/moon button in the header next to the language link (moon in light, sun in dark).
- First visit follows the device (`prefers-color-scheme`); a click switches theme and stores the choice in `localStorage` (`theme`).
- An inline script in `index.html` applies the stored choice (`html[data-theme]`) and the `theme-color` metas before first paint: no flash. Its hash is added to the CSP automatically by `copy-root.mjs`.
- CSS: dark tokens apply under `prefers-color-scheme: dark` unless `data-theme="light"`, and always under `data-theme="dark"`. Components that vary by theme use `:host-context(html…)`.
- Accessibility: toggle button with `aria-pressed` (pressed = dark), label "Dark theme" / "Tema oscuro"; icon shown by CSS so it is right before the app starts; transitions off under reduced motion.

## Approaches

A two-state toggle (device default until the visitor chooses) was chosen over a three-way system/light/dark selector, which is more than a portfolio needs.

## Also in this change

The hero status pill now reads "Open to new opportunities" / "Disponible para nuevas oportunidades" (owner request: professional, not internship-specific).
