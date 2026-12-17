[![Discord](https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white)](https://discord.gg/w5VNh4C4Nz)

![Arc Translocators](https://raw.githubusercontent.com/ItMeCasey/ArcTranslocators/main/branding/banners/banner.png)

**Move items, fluids and power between blocks a few steps apart, with no pipes.**

Put a translocator on the side of a chest, tank or machine, put another on the block you want to send to, and link the two. A curved beam shows what is moving: items ride a plasma beam, fluids pour in their own color and power arcs across as lightning.

[Wiki](https://itmecasey.com/wiki/arctranslocators/)

![Features](https://raw.githubusercontent.com/ItMeCasey/ArcTranslocators/main/branding/banners/h_features.png)

- **Three translocators:** items, fluids and power (FE).
- **Many to one and one to many,** shared round robin, by priority, or first available.
- **Fits in a one-block gap:** two translocators can share the same block space.
- **Filters:** nine slots with whitelist or blacklist, on both ends.
- **Redstone control** and an on/off switch on every translocator.
- **Guide book** with chapters, pictures and recipes. Click an item in it to open your recipe viewer.

![How it works](https://raw.githubusercontent.com/ItMeCasey/ArcTranslocators/main/branding/banners/h_how.png)

1. Place a translocator on each block. It is off until it is linked.
2. Sneak and use the first one with the Translocator Linker. This is the From.
3. Use the second one with the Linker. The first becomes the Import and the second the Export.
4. Right click a translocator for its settings.

![Upgrades](https://raw.githubusercontent.com/ItMeCasey/ArcTranslocators/main/branding/banners/h_upgrades.png)

Upgrades go in the Import and apply to all of its links.

| Upgrade | Up to | Items | Fluids | Power |
|---|---|---|---|---|
| None | | 1 item/s | 250 mB/s | 250 FE/t |
| Speed | 4 | up to 20x as often | up to 20x as often | up to 16x |
| Capacity | 4 | up to 64 at once | up to 8 buckets at once | up to 64,000 FE/t |
| Fully upgraded | | 1,280 items/s | 160 buckets/s | 1,024,000 FE/t |

Range upgrades take a link from 3 blocks to 5, and then to 8.

![Compatibility](https://raw.githubusercontent.com/ItMeCasey/ArcTranslocators/main/branding/banners/h_compat.png)

Requires Barely Core and Arc Effects. Works with inventories, tanks and FE storage from other mods through the standard capabilities. Recipes show in BEI, JEI and REI.

![FAQ](https://raw.githubusercontent.com/ItMeCasey/ArcTranslocators/main/branding/banners/h_faq.png)

**Do links work across dimensions?** No.

**What happens if a link is too long?** It pauses until it is in range again. The link is kept.

**Do they load chunks?** No.

**What happens if the destination is full?** The translocator waits. Nothing is voided.

---

[Source and issues on GitHub](https://github.com/ItMeCasey/ArcTranslocators)
