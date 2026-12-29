# Bitwig mods

[Patchbay](https://github.com/shaboogen-dev/Patchbay) mods for the Grid in Bitwig Studio. Not official: not made or supported by Bitwig.

![The three mods in Bitwig's Grid: two oscillators renamed together, a Container opened in its own window, and the Blueprints panel with a preview of the selected blueprint](images/overview.png)

| Mod | What it does | Version |
| --- | --- | --- |
| [Grid: Smart Rename](bitwig-grid-smart-rename/) | Keeps the shared part of the names editable when several Grid modules are selected | 0.1.0, [released](https://github.com/PopolQue/bitwig-mods/releases/tag/grid-smart-rename-v0.1.0) |
| [Grid: Blueprints](bitwig-grid-blueprints/) | Saves selections of Grid modules, with a preview, to paste into any Grid | 0.1.1, [released](https://github.com/PopolQue/bitwig-mods/releases/tag/grid-blueprints-v0.1.1) |
| [Grid: Containers](bitwig-grid-containers/) | Collapses Grid modules into one module with its own jacks and knobs | 0.1.1, [released](https://github.com/PopolQue/bitwig-mods/releases/tag/grid-containers-v0.1.1) |

All three are built against Bitwig Studio 6.1.4 on macOS. They were also tried on 6.0, 6.1.1 and 6.1.10 (macOS), where Patchbay's map packs translate them; 6.1.10 needs a [newer map pack](https://github.com/shaboogen-dev/Patchbay/releases/tag/maps) than Patchbay 0.36.0-dev.17 comes with. The 6.2 beta has no map pack yet. Windows and Linux are untested.

## Working on a mod

Each folder is a mod of its own. From inside it:

- `scripts/test.sh` runs the tests that don't need Bitwig.
- `scripts/build.sh` builds the installable mod into `out/`.
- `scripts/check.sh` checks the build against Bitwig without starting it.
- `scripts/release.sh` does all of that and packages the ZIP into `releases/`.

Building needs JDK 25, Bitwig Studio 6.1.4 and a Patchbay install; the paths are in `scripts/env.sh`.
