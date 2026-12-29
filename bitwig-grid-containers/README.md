# Grid: Containers

A [Patchbay](https://github.com/shaboogen-dev/Patchbay) mod for Bitwig Studio.

**Status:** `0.1.1`. Built for Bitwig Studio 6.1.4 and tested on 6.0, 6.1.1, 6.1.4 and 6.1.10 (macOS). It adds its own data to your projects, so try it on a copy first.

Select Grid modules and run **Encapsulate** (right-click menu or Commander). They go into a **Container**, a Grid module of its own with a jack for each cable going in or out. Move, rename, copy, delete and save it like any other module; its contents go along. **Open** shows what is inside in a window of its own, where you can edit it and add modules. Drop a cable on **Inputs** or **Outputs** there to give the container a new jack. An empty Container is in the module palette, under I/O. **Knobs** puts up to eight of the parameters inside on the container. Containers can go into other containers, and **Rename Module…** names modules inside one. **Unpack** brings the modules back.

Without this mod, Bitwig shows the container as an empty module and its contents far below the patch (300 rows or more). Opening and saving such a project without the mod is safe: the container finds its contents again.

## Install

1. Download `grid-containers-0.1.1.zip` from the [0.1.1 release](https://github.com/PopolQue/bitwig-mods/releases/tag/grid-containers-v0.1.1).
2. Drop the ZIP onto the Patchbay window (or use **Add Mod…**).
3. Make sure **Framework: Actions and Menus** and **Framework: Notifications** are installed and enabled in Patchbay.
4. Start Bitwig Studio from Patchbay.

## Known limits

- Not tested yet: containers in saved presets, Alt-drag, and large patches.
- With container windows open, the **Rename Module…** dialog can open behind them.
