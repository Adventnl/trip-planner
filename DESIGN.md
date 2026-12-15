---
version: alpha
name: Day Atlas
description: Native Android travel planning with a photographic library and a flat workspace.
colors:
  primary: "#0066cc"
  on-dark-action: "#2997ff"
  focus: "#0071e3"
  selected: "#e8f2fc"
  canvas: "#ffffff"
  paper: "#f5f5f7"
  ink: "#1d1d1f"
  muted: "#59595e"
  tile: "#272729"
  toolbar: "#000000"
  hairline: "#e0e0e0"
typography:
  display:
    fontFamily: sans-serif
    fontSize: "40px"
    fontWeight: 600
    letterSpacing: "-0.012em"
  headline:
    fontFamily: sans-serif
    fontSize: "34px"
    fontWeight: 600
    letterSpacing: "-0.012em"
  body:
    fontFamily: sans-serif
    fontSize: "17px"
    fontWeight: 400
    letterSpacing: "-0.01em"
  action:
    fontFamily: sans-serif
    fontSize: "15px"
    fontWeight: 400
    letterSpacing: "-0.015em"
  caption:
    fontFamily: sans-serif
    fontSize: "14px"
    fontWeight: 400
    letterSpacing: "-0.01em"
rounded:
  tile: "0px"
  utility: "18px"
  pill: "9999px"
spacing:
  tight: "8px"
  standard: "12px"
  panel: "24px"
  section: "32px"
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.canvas}"
    typography: "{typography.action}"
    rounded: "{rounded.pill}"
    padding: "9px 14px"
  button-plain:
    textColor: "{colors.primary}"
    typography: "{typography.action}"
    rounded: "{rounded.pill}"
    padding: "9px 14px"
  button-outlined:
    textColor: "{colors.primary}"
    typography: "{typography.action}"
    rounded: "{rounded.pill}"
    padding: "9px 14px"
  button-selected:
    backgroundColor: "{colors.selected}"
    textColor: "{colors.primary}"
    rounded: "{rounded.pill}"
    padding: "9px 14px"
  field:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.pill}"
    padding: "12px 16px"
  activity-card:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.utility}"
  planner-tabs:
    backgroundColor: "{colors.paper}"
    padding: "4px 8px"
---

# Design System · Day Atlas

## Overview

**Creative North Star: "Travel editorial"**

The trip library gives destination photography room to breathe. The planner uses a black toolbar, neutral surfaces and tight Android system type so the map, dates and activities read clearly.

**Key Characteristics**

- Edge-to-edge window with safe system insets.
- Full-width destination photography with a charcoal caption block.
- Blue actions and capsule-shaped controls on a flat workspace.

## Colors

**Action Blue** fills primary buttons and labels secondary actions. **Sky Blue** labels actions on the black toolbar and charcoal cover. **Pale Blue** marks selected tabs and journey actions, and **Focus Blue** outlines focused controls.

**White** is the main working surface. **Paper** distinguishes saved-trip lists, activity cards, fields and tabs. **Ink** carries headings and body text, **Muted** carries metadata, and **Hairline** divides rows and defines quiet borders.

## Typography

Use Android system sans-serif and preserve the system font scale. The library title uses 40sp and major headings use 32–34sp. Standard labels use 17sp. Actions use 15sp, and metadata commonly uses 13–15sp. Headings and emphasized labels use weight 600 on Android 9 and later, with system bold on older versions.

The YAML and component previews express Android dp and sp values as nominal CSS pixel equivalents. Apply dp to geometry and sp to text in the native app.

## Layout

Below 720dp, the map sits above the scrolling panel and the planner tabs sit at the bottom. At 720dp and wider, a 104dp navigation rail sits alongside the map and panel. The toolbar spans the top. The window uses system-bar and cutout insets for its interactive content.

The map-visible panel uses 24dp horizontal and 20dp vertical padding. The library photo fills the library width and uses a centered crop at 224dp high on narrow screens and 320dp on wide screens.

## Elevation & Depth

Toolbar, panels and shared actions are flat. Surface fills and 1dp dividers mark boundaries. White map overlays use a hairline border to remain legible over map detail.

## Shapes

The destination tile has square edges. Activity cards and multiline fields use 18dp corners. Actions, single-line fields and map controls use fully rounded ends.

## Components

- **Actions** use a solid blue pill for primary actions, a blue outline for secondary controls such as the day arrows, or blue text for simple links. Shared actions have a 48dp minimum target on each axis, a focus outline and a ripple. Pressing scales the control to 95%.
- **Fields** use a paper fill and a hairline border at rest. Focus turns the field white and shows a 2dp blue outline. Field captions remain visible above the input. Forms use native dialogs and date and time pickers.
- **Planner tabs** distribute Day, Places, Hotels and Trip across the bottom bar on phones and down the paper rail on wider screens. The current tab uses a pale blue pill and semibold blue text.
- **Activity cards** place the time above the activity name and metadata, with a trailing options action. Route status and estimated duration appear in separate journey actions between stops.
- **Map controls** place connection recovery and zoom over the map and show a selected place near the bottom. The connection action hides once Amap is ready.
- **Destination tile** pairs a center-cropped photo with a white heading and a blue action on charcoal. The photo is decorative and the adjacent text identifies the destination.

### Cover provenance

The Shanghai cover is generated editorial artwork stored at `@app/src/main/res/drawable-nodpi/shanghai_cover.webp`.

**Generation prompt**

Generate one horizontal editorial travel photograph for the Shanghai example in an Android travel planner. 3:2 wide, documentary-style photorealism. View across the Huangpu River from the Bund, accurately recognizable Pudong skyline including Oriental Pearl Tower and Shanghai Tower, subject across middle of frame so a centered 16:9 crop retains it. Cool overcast late blue hour, restrained slate and charcoal colors, lights just beginning to glow, rippled river in the foreground. Elegant and quiet, finely resolved, atmospheric but legible. No text, watermarks, graphics, frames or UI.

## Do's and Don'ts

- Use blue for actions, focus and selection.
- Keep the destination photo full width and center cropped.
- Keep map controls within the safe display area.
- Avoid decorative badges and redundant state labels.
