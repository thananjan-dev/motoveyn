---
trigger: model_decision
description: Apply the Impeccable design craft skill whenever designing, creating, or modifying UI screens, layouts, themes, components, or Figma designs.
---

# Always Run Impeccable on Design & UI Work

Whenever designing, creating, auditing, or modifying UI in this project (Jetpack Compose screens, themes, components, visual assets, or Figma designs):

1. Read and follow the **Impeccable** skill (`~/.agents/skills/impeccable/SKILL.md`) and its `craft-floor.md` checklist before editing UI.
2. Enforce Light Mode and OLED Dark Mode contrast (`onInkPrimary`, `onAccent`, system bar icon contrast, and themed input fields).
3. After UI edits, run `impeccable doctor --json` and verify visual quality on-device when possible.
