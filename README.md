# Bitwig mods

[Patchbay](https://github.com/shaboogen-dev/Patchbay) mods for the Grid in Bitwig Studio. Not official: not made or supported by Bitwig.

![The three mods in Bitwig's Grid: two oscillators renamed together, a Container opened in its own window, and the Blueprints panel with a preview of the selected blueprint](images/overview.png)

| Mod | What it does | Version |
| --- | --- | --- |
| [Grid: Smart Rename](grid-smart-rename/) | Keeps the shared part of the names editable when several Grid modules are selected | 0.1.2, [released](https://github.com/PopolQue/bitwig-mods/releases/tag/grid-smart-rename-v0.1.2) |
| [Grid: Blueprints](grid-blueprints/) | Saves selections of Grid modules, with a preview, to paste into any Grid | 0.1.3, [released](https://github.com/PopolQue/bitwig-mods/releases/tag/grid-blueprints-v0.1.3) |
| [Grid: Containers](grid-containers/) | Collapses Grid modules into one module with its own jacks and knobs | 0.1.3, [released](https://github.com/PopolQue/bitwig-mods/releases/tag/grid-containers-v0.1.3) |

All three are built against Bitwig Studio 6.1.4 on macOS and checked with [Patchbay 1.0.0](https://github.com/shaboogen-dev/Patchbay/releases/tag/1.0.0) across Bitwig 6.0–6.1.10 (live-tested on macOS 6.0, 6.1.1, 6.1.4 and 6.1.10). Patchbay 1.0.0 downloads the map for your Bitwig version from its **Maps** page. The 6.2 beta has no map pack yet. Windows and Linux are untested live (all symbols map cleanly in Patchbay's maps).

## Install

- **Patchbay 1.0.0:** open **Settings › Sources → + Add Source…**, enter `PopolQue/bitwig-mods`, then install from **Mods › Available** (Patchbay installs and ticks required frameworks automatically).
- **Patchbay Launcher:** listed in the recommended source list ([arius77R/bitwig-mods-list](https://github.com/arius77R/bitwig-mods-list)).
- **Manual:** download a mod ZIP from [Releases](https://github.com/PopolQue/bitwig-mods/releases) and drop it onto the Patchbay window (or use **Install from File…**).

## Working on a mod

Each folder is a mod of its own. From inside it:

- `scripts/test.sh` runs the tests that don't need Bitwig.
- `scripts/build.sh` builds the installable mod into `out/`.
- `scripts/check.sh` checks the build against Bitwig without starting it.
- `scripts/release.sh` does all of that and packages the ZIP into `releases/`.

Building needs JDK 25, Bitwig Studio 6.1.4 and a Patchbay 1.0.0 install (with the macOS 6.1.4 map pack); the paths are in `scripts/env.sh` (override with `PATCHBAY=...`).
