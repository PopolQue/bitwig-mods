# Grid: Blueprints

A [Patchbay](https://github.com/shaboogen-dev/Patchbay) mod for Bitwig Studio.

Save any selection of Grid modules as a blueprint, browse your blueprints with a preview of their modules, and copy one to the clipboard to paste it into any Note Grid, FX Grid or Poly Grid with Bitwig's own paste.

**Status:** `0.1.3`. Built for and tested on Bitwig Studio 6.1.4 (macOS).

What it does:

- **Save Selection as Blueprint**: right-click selected Grid modules (or use a shortcut or the Commander). A pop-up like Bitwig's preset save asks for:
  - a name (suggested from the modules, e.g. "2× LFO + ADSR")
  - an author
  - a category and tags (clickable boxes, or add your own)
  - notes

  The blueprint keeps the modules exactly as Bitwig saves them: wires, values and modulations included.
- **Blueprints panel**: its own column beside the browser (its button sits with the Browser's, or run **Show Blueprints**).
  - **Find:** search by name, tags, notes, author or module types. Filter by Poly, FX or Note Grid, by category and by tags. Sort by newest or A-Z.
  - **The list** scrolls. Each row shows the name and when it was saved, then what's in it (e.g. "2× LFO, ADSR · Modulation · #bass"). The author is shown when it isn't you.
  - **Preview:** click a blueprint to see it at the bottom of the panel, drawn like the Grid overview in the device panel and at the same size. It shows only the blueprint's modules. Previews stay out of your project: they never touch its undo history or the audio engine.
  - **Copy, Edit, Delete:** Copy puts the modules on the clipboard; paste them into any Grid with Bitwig's own Paste. Edit changes the name, author, category, tags and notes. Delete asks once more.
- **Copy Last Blueprint**: copies the newest blueprint without opening the panel.

Blueprints are plain `.gridbp` files in the mod's library folder (`~/Library/Application Support/Patchbay/mods/grid-blueprints/library/` on macOS, `%LOCALAPPDATA%\Patchbay\mods\grid-blueprints\library` on Windows, `~/.config/patchbay/mods/grid-blueprints/library/` on Linux; before Patchbay 1.0 this folder was under `BML/`); copy them to back up or share. A blueprint pastes in the Bitwig version that saved it (newer presets don't load in older Bitwig).

## Install

- **In Patchbay 1.0.0:** open **Settings › Sources → + Add Source…**, enter `PopolQue/bitwig-mods`, then install **Other: Grid Blueprints** from **Mods › Available** (Patchbay installs its required frameworks automatically).
- **Manual:**
  1. Download `grid-blueprints-0.1.3.zip` from the [0.1.3 release](https://github.com/PopolQue/bitwig-mods/releases/tag/grid-blueprints-v0.1.3).
  2. Drop the ZIP onto the Patchbay window (or use **Install from File…**).
  3. Make sure **Framework: Actions and Menus**, **Framework: Notifications**, **Framework: Interface** (previously **Framework: Panels**), and **Framework: Settings** are installed and ticked in Patchbay.
  4. Start Bitwig Studio from Patchbay.

## Known limits

- Tested mostly in Poly Grid; FX Grid and Note Grid have had little testing.
- Saving recognises a Grid by its device name, so it may refuse if you renamed the Grid device.
