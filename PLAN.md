# Arc Translocators

Faceplates that move items, fluids and power wirelessly between nearby blocks, linked with visible arc beams.

- Mod id: `arctranslocators`
- First target: NeoForge 26.3, on Barely Core. Other loaders and versions are ported after the first release, when asked.
- License: MIT

## What it does
Arc Translocators adds 3-pixel-deep faceplates that move items, fluids and power wirelessly between blocks up to 8 blocks apart, linked with a Translocator Linker and drawn with Arc Effects beams. A remake of Translocators.

Casey's source spec and art: `arc_translocators_asset_pack.zip` in Downloads (DESIGN_SPEC.md plus 7 reference images). Copy them into `docs/design/` at the start of the first iteration.

## Content
- Item Translocator: Import and Export plates
- Fluid Translocator: Import and Export plates
- Power Translocator: Import and Export plates
- Translocator Linker (tool)
- Speed, Capacity and Range upgrade modules
- Guide book: vanilla book texture restyled to the theme, opening the mod's own screen with chapters, pictures and recipes (Casey, 2026-12-16). Craftable and also given to each player on first join. Covers plates, linking, upgrades.
- Recipes, early-mid cost: item plates iron/copper + redstone + ender pearl; fluid plates copper + bucket; power plates gold + redstone block; linker amethyst + gold; upgrades redstone, iron, gold plus a theme item each.

## How it plays
- Controls: sneak + right click a plate with the Linker sets From (action bar message and in-world highlight). Right click a target plate with From set links From -> To. Sneak + right click air clears From. Right click a plate with no From opens the settings screen.
- Links go Import -> Export, same type only, same dimension only. Many imports into one export and one import into many exports are both allowed.
- Upgrades live on the Import plate only and set speed, capacity and range for its links. Upgrade slots are disabled on Export plates.
- Three typed, stacking upgrade slots: Speed (up to 4), Capacity (up to 4), Range (up to 2).
- Range, Euclidean: 3 blocks at 0 Range, 5 at 1, 8 at 2 (hard cap). Out of range soft-pauses the link and shows Out of Range; the link is kept.
- Items: interval 20/10/5/2/1 ticks by Speed 0-4; batch 1/4/16/32/64 by Capacity 0-4; base buffer 64.
- Fluids: interval 20/10/5/2/1 ticks; batch 250/1000/2000/4000/8000 mB; buffer 4/8/16/32/64 buckets.
- Power: every tick; 250/1k/4k/16k/64k FE/t by Capacity, times 1/2/4/8/16 by Speed; buffer 10k/40k/160k/640k/2.56M FE.
- Settings screen: upgrade slots, redstone mode (ignored / requires / inverted), arbitration (round-robin / priority / first available), link list with per-link unlink, and for items and fluids 9 filter slots with whitelist/blacklist on both Import and Export.
- Edges: a full or unloaded destination pauses the transfer without loss; breaking a plate or its host block drops the plate, its upgrades and any buffered items and removes its links; no chunk loading; works on a dedicated server with several players.
- Beams: plasma for items with item icons traveling along them, water beam tinted to the fluid, lightning for power scaling with throughput. Beams curve naturally, never straight lines (Casey, 2026-12-16), and riding items follow the curve. Hidden while idle; holding the Linker shows nearby links dim.

## First iteration
Everything in the spec on NeoForge 26.3: all six plates, linker, settings screen, upgrades, filters, redstone, arbitration, range rules, beams, guide book. BEI/JEI/REI/EMI, SMWTI or Jade, ModJS and KubeJS integration before the first release, per the studio standard.

## Later
Ports to 26.4 and the other default loaders and versions, after the first release, when Casey asks.

## Dependencies
- Barely Core (required)
- Arc Effects (required)
- Moving items and fluid visuals along beams are built inside Arc Translocators, not added to Arc Effects.
- Optional: BEI, JEI, REI, EMI, SMWTI, Jade, ModJS, KubeJS where a build exists.

## Look
Casey's concept and orthographic sheets: dark obsidian and purple item plates, copper and cyan fluid plates, copper and gold/teal power plates, gold linker with an amethyst crystal, chip-style upgrade sprites (blue clock, orange chests, green signal). Models made with the minecraft-model-style skill, matching those sheets. Plates are exactly 3 pixels deep.

## Questions asked
- Q: Public or private repository? A: Public.
- Q: Include Minecraft 26.4 now? A: No, 26.3 first, port later.
- Q: What does it build on? A: Barely Core and Arc Effects (from the request's spec), nothing else.
- Q: Guide book? A: Yes, both craftable and given on first join.
- Q: 4 slots, 9 slots or typed stacking slots? A: 3 typed stacking slots, Speed 4, Capacity 4, Range 2.
- Q: Which link shapes? A: Both many-to-one and one-to-many.
- Q: Whose upgrades apply to a link? A: The Import plate's; upgrade slots are disabled on Export plates.
- Q: Where are items traveling along a beam built? A: Inside Translocators.
- Q: How expensive? A: Early-mid.
- Q: How many filter slots and where? A: 9, on both Import and Export.
- Q: Idle beams? A: Hidden; holding the Linker shows nearby links dim.
- Q: What is in the first version to play? A: Everything in the spec.

## Compatibility (required for the first release)

- [x] BEI, JEI, REI, EMI (whatever this Minecraft version and loader has): crafting recipes show in them; guide book clicks tested with BEI, JEI and REI on NeoForge 26.3 and EMI on NeoForge 1.21.1
- [x] SMWTI or Jade: SMWTI seen on NeoForge 26.3, Jade on NeoForge 26.4, 26.3, 26.2 and 26.1.2; not run on Forge or Fabric
- [x] ModJS global (run on NeoForge 26.3), then the KubeJS bridge (compiled; no KubeJS build for 26.3) and datapack JSON

## Changes after the first playtest (Casey, 2026-12-16)
- One translocator per type. Off (unlit) until linked; linking makes From the Import and the target the Export. No Import/Export button.
- Two translocators can share one block space (the one-block gap).
- Plate covers three quarters of the face. Settings open on any right click and have a manual on/off switch.
- Settings GUI sizes to its contents and uses Barely Core glyphs.
- Fluid beams drip but leave no rings on the ground.
