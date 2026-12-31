# Grid: Smart Rename for Multi-selection

A [Patchbay](https://github.com/shaboogen-dev/Patchbay) mod for Bitwig Studio.

With several Grid modules selected, Bitwig's Name field shows `(mixed)` as soon as their names differ. This mod keeps the shared part of the names editable instead:

| Selected names | Field shows | You type | Result |
| --- | --- | --- | --- |
| `LFO1 Rate`, `LFO1 AMT` | `LFO1 (mixed)` | `LFO2 (mixed)` | `LFO2 Rate`, `LFO2 AMT` |
| `Osc A Level`, `Osc B Level` | `Osc (mixed) Level` | `Sub (mixed) Gain` | `Sub A Gain`, `Sub B Gain` |

Text without the `(mixed)` marker renames every item to that text, just like stock Bitwig. One rename is one undo step.

**Status:** `0.1.2`. Bitwig applies the Name field on every keystroke, so the split between shared parts and each module's own part stays fixed while you type. Accidental single-keystroke breaks of the `(mixed)` marker (such as deleting `)`) are ignored so your per-module names aren't wiped, while replacing the field with a plain name (or clearing it first) renames every module to that plain name. Turn the feature off under Settings > Patchbay (shown as Settings > Mods before Patchbay 1.0).

## Install

- **In Patchbay 1.0.0:** open **Settings › Sources → + Add Source…**, enter `PopolQue/bitwig-mods`, then install **Other: Grid Smart Rename** from **Mods › Available** (Patchbay installs its required frameworks automatically).
- **Manual:**
  1. Download `grid-smart-rename-0.1.2.zip` from the [0.1.2 release](https://github.com/PopolQue/bitwig-mods/releases/tag/grid-smart-rename-v0.1.2).
  2. Drag and drop the `.zip` onto the Patchbay window (or use **Install from File…** / `Cmd+O` / `Ctrl+O`).
  3. Make sure **Framework: Settings** (`preferences-composition-framework`) and **Framework: Notifications** (`notifications-framework`) are installed and ticked in Patchbay.
  4. Launch Bitwig Studio from Patchbay.

Built against Bitwig Studio 6.1.4 (macOS) and translated by Patchbay's map packs for other supported Bitwig 6.x versions and platforms (Windows, macOS, Linux).
