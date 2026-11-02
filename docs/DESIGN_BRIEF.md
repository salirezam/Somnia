# Somnia design brief

Read this together with the `frontend-design` skill before designing any screen. The skill is written for web pages. Apply its principles to Jetpack Compose and Material 3.

## What it is
A bedtime-story app for one family. A parent uses it to pick stories and voices. A tired child may hear it in a dark room. The main job is to get a story playing quickly and then get out of the way.

## Design direction (starting point, to be refined in the plan step)
- **Feel:** quiet, hand-made, warm. A softly lit room, not a tech product.
- **Dark first:** dark theme by default (it is used at night); a light theme comes second. No pure white screens, no bright blue.
- **Color:** a deep, slightly blue-violet night base with one warm lamp-light accent. The accent is used for play and the current item only. Avoid purple-to-pink gradients.
- **Type:** Farsi is the main language. Pick the Farsi typeface first (for example Vazirmatn or Estedad), then a Latin face that matches its weight and proportions. Story text is large and calm, with generous line height.
- **Shape:** vary corner radius with hierarchy. Do not make everything the same rounded card.
- **Motion:** small and slow. Fade down when the sleep timer ends. No bouncy animations.
- **Right-to-left first:** layouts are designed in Farsi, then checked in English, never the other way around.

## Avoid (common AI-generated defaults)
- Identical rounded cards with the same soft shadow on every screen.
- Gradient washes as decoration, glassmorphism, neon glow.
- Stock moon-and-star emoji spread over the UI as decoration.
- ALL-CAPS labels above every heading, "WORD · WORD" meta strings, arrows added to buttons.
- Fade-and-slide entrance on every list item.
- Filler copy. Use plain verbs: "Play story", "Add story", "Record voice".

## Quality floor
- Touch targets of at least 48 dp. Large, simple controls on the player screen.
- Text contrast that passes WCAG AA, including in dark mode.
- Works with TalkBack, system font scaling, and Farsi digits.
- Player controls reachable with one hand on the S24 Ultra, and usable in the dark.

## Process
1. Write a short design plan: palette of 4–6 named hex colors, type roles, a layout idea for each main screen.
2. Check the plan against this brief and revise anything that looks like a default.
3. Build in Compose. Review it on the phone in a dark room.
