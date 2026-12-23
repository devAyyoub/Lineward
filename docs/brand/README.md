# Lineward visual identity

The single source for the brand. If anything in the console, in the README or on the project page disagrees with this file, this file governs.

The reasoning behind each decision is in [ADR-009](../adr/0009-visual-identity.md). The direction of the logo was set in [ADR-007](../adr/0007-project-name.md).

## The mark

A solid keyhole split by a horizontal slot. The slot is the **ward**, the internal obstacle in a lock that lets only the right key through, which is the second half of the name.

The mark is mass, not line. It has no strokes, no outlines and no rounded corners. That is why it survives at 16 pixels, and it is not negotiable.

| File | When it is used |
|---|---|
| `lineward-mark.svg` | General use from 24 px up: headers, README, compositions with the name. |
| `lineward-mark-reversed.svg` | The same mark in the dark theme `ink`, for a surface this file cannot style and whose theme is not ours to query. |
| `lineward-logo.svg` | The horizontal lockup: the mark with the name to its right, composed to the rules below. Use it wherever the name has to arrive with the mark and the typeface cannot be loaded, the repository README above all. |
| `lineward-logo-reversed.svg` | The lockup in the dark theme `ink`, paired with the one above. |
| `lineward-mark-simple.svg` | Below 24 px. It closes the slot, which at that size no longer fits and turns to mud. |
| `lineward-tile.svg` | The repository avatar and anywhere that demands a square surface. A solid pill with the keyhole cut out. |
| `favicon.svg` | The browser tab. It is the simplified version, and it switches to light ink in a dark theme on its own. |

All of them carry the colour written into the file. To use them inline inside a component, replace the `fill` with `currentColor` and drive the colour from CSS.

In the repository README the two inks are chosen with a `<picture>` element and a `prefers-color-scheme` source, which is the mechanism GitHub supports. The self switching trick the favicon uses, a `<style>` block inside the file, is not an option there: GitHub strips it, so a single near black mark would simply vanish against the dark theme.

## The lockup

`lineward-logo.svg` is the mark and the name together, and **the name in it is outlined rather than typed**. An SVG that GitHub serves cannot load a web font, so a live `<text>` element would be drawn in whatever face the reader happens to have, which is the one way a wordmark can be wrong everywhere at once without anybody noticing. The outlines come from Space Grotesk 500 at the tracking set below, so the file needs nothing installed and scales to any size.

It is composed to the proportions in the rules of use, measured against **the ink of the mark and not its square**. The square is padding: measuring the gap from its edge opens one a third wider than the rule asks for and makes the mark read smaller than the ratio sets. In the current file that is a mark 54 units tall, a gap of 18, and a canvas of 208 by 54.

Regenerating it after a change to the mark or the name is a matter of re-running the outline pass against the same font and weight. Do not edit the `d` attribute by hand.

## Colour

The names are the ones that will end up as CSS variables.

### Light theme

| Token | Value | Use |
|---|---|---|
| `ground` | `#F5F4F0` | Page background. Warm bone, never pure white. |
| `surface` | `#FFFFFF` | Cards and tables on top of the background. |
| `ink` | `#15161A` | Body text and the mark. Nearly black, slightly cool. |
| `ink-muted` | `#3A3B41` | Secondary text and descriptions. |
| `ink-subtle` | `#5A5B61` | Labels, captions and metadata. |
| `hairline` | `#DDDCD6` | Borders and separators. |
| `accent` | `#8A6229` | Muted brass. Links and occasional accents. |

### Dark theme

| Token | Value | Use |
|---|---|---|
| `ground` | `#15161A` | Page background. |
| `surface` | `#1D1E23` | Cards. |
| `ink` | `#F5F4F0` | Body text and the reversed mark. |
| `ink-muted` | `#C9CAD0` | Secondary text. |
| `ink-subtle` | `#A9AAB0` | Labels and metadata. |
| `hairline` | `#3A3B41` | Borders. |
| `accent` | `#C89A55` | Brass lightened so that it contrasts on a dark background. |

The accent is **not used for small text** in either theme. It is for links, underlines and marks, not for paragraphs.

## Type

| Role | Family | Settings |
|---|---|---|
| Name and headings | Space Grotesk 500 | `letter-spacing: -0.03em` on the name, `-0.02em` on headings |
| Body text and interface | Space Grotesk 400 | No adjustment |
| Labels, data, identifiers | IBM Plex Mono 400 and 500 | Uppercase with `letter-spacing: 0.14em` on labels |

The monospace is not decorative: Lineward shows identifiers, native entitlement values, audit hashes and timestamps, and all of that reads better at a fixed width.

⚠️ In the console, the fonts are self hosted or loaded with `next/font`. Google Fonts is not linked in production, so as not to depend on a third party and not to leak every visitor's IP address.

## Rules of use

- **Clear space:** half the height of the mark free on every side.
- **Minimum size:** 24 px for the version with the slot. Below that, the simplified one.
- **Horizontal composition:** the mark measures around 1.35 times the type size of the name, and the gap between the two is a third of the height of the mark.
- **One ink, always.** No gradients, no shadows, no outlines, no embossing.
- **It is not rotated, not stretched, not cropped** and not placed inside any shape other than the pill.

## Accessibility

The text values are chosen to meet WCAG AA, 4.5:1 for normal text.

`ink-subtle` (`#5A5B61`) is the lightest grey usable for small text on `ground`. A lighter grey falls below the threshold, which is the most common mistake when copying palettes from elsewhere.
