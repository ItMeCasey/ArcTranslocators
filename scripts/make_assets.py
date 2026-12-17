"""Every model, texture, blockstate, item definition, recipe, loot table and string of the mod. Rerun after editing.

The plates are drawn as 16x16 maps of the front, one character per pixel; each character has a material and a height above
the back of the plate. Runs of the same character become one box, and every box face is painted into a shared atlas.
"""
import json
import random
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "neoforge-26.3" / "src" / "main" / "resources"
ASSETS = RES / "assets" / "arctranslocators"
DATA = RES / "data" / "arctranslocators"
ID = "arctranslocators"
PPU = 4
FACES = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}

# color, grain, bevel
MATERIALS = {
    "obsidian": ((42, 36, 54), 4, True), "obsidian_hi": ((66, 56, 82), 4, True), "obsidian_deep": ((22, 18, 30), 3, False),
    "violet": ((184, 80, 228), 9, False), "violet_hi": ((238, 186, 252), 6, False), "violet_dark": ((140, 56, 196), 8, False),
    "copper": ((206, 114, 78), 7, True), "copper_hi": ((230, 152, 104), 6, True), "copper_dark": ((150, 76, 52), 6, True),
    "teal": ((96, 188, 192), 7, False), "teal_hi": ((170, 232, 230), 5, False), "teal_dark": ((40, 108, 122), 5, False),
    "void": ((28, 46, 50), 3, False), "rust": ((166, 94, 60), 6, True), "rust_dark": ((112, 58, 38), 5, True),
    "char": ((64, 53, 47), 4, False), "slate": ((76, 96, 90), 4, True), "ink": ((38, 38, 38), 3, False),
    "spark": ((255, 226, 92), 10, False), "amber": ((240, 164, 48), 9, False),
    "gold": ((232, 188, 88), 7, True), "gold_dark": ((184, 134, 52), 6, True), "steel": ((78, 72, 84), 5, True),
    "leather": ((104, 62, 34), 7, True), "leather_dark": ((74, 42, 22), 6, True),
}
GLOWS = {"violet", "violet_hi", "violet_dark", "spark"}


def box(start, end, material):
    return {"from": start, "to": end, "material": material}


def shade(color, amount):
    return tuple(max(0, min(255, int(c + amount))) for c in color[:3])


def patch(material, width, height, rng):
    base, grain, bevel = MATERIALS[material]
    image = Image.new("RGBA", (width, height))
    for y in range(height):
        for x in range(width):
            image.putpixel((x, y), shade(base, rng.randint(-grain, grain)) + (255,))
    if bevel and width > 2 and height > 2:
        d = ImageDraw.Draw(image)
        d.line([0, 0, width - 1, 0], fill=shade(base, 34) + (255,))
        d.line([0, 0, 0, height - 1], fill=shade(base, 22) + (255,))
        d.line([0, height - 1, width - 1, height - 1], fill=shade(base, -30) + (255,))
        d.line([width - 1, 0, width - 1, height - 1], fill=shade(base, -20) + (255,))
    return image


def face_size(element, face):
    a, b = FACES[face]
    return tuple(max(1, int(round((element["to"][i] - element["from"][i]) * PPU))) for i in (a, b))


def bake(elements):
    keys = sorted({(e["material"], *face_size(e, f)) for e in elements for f in FACES}, key=lambda k: (-k[2], -k[1], k[0]))
    size = 64
    while True:
        spots, x, y, row = {}, 0, 0, 0
        for key in keys:
            _, w, h = key
            if x + w > size:
                x, y, row = 0, y + row, 0
            spots[key] = (x, y)
            x, row = x + w, max(row, h)
        if y + row <= size and max(k[1] for k in keys) <= size:
            break
        size *= 2
    atlas = Image.new("RGBA", (size, size))
    for key, spot in spots.items():
        atlas.paste(patch(key[0], key[1], key[2], random.Random(f"{key}")), spot)
    unit = 16 / size
    out = []
    for e in elements:
        faces = {}
        for f in FACES:
            w, h = face_size(e, f)
            x, y = spots[(e["material"], w, h)]
            faces[f] = {"uv": [x * unit, y * unit, (x + w) * unit, (y + h) * unit], "texture": "#atlas"}
        element = {"from": e["from"], "to": e["to"], "faces": faces}
        if e["material"] in GLOWS:
            element["light_emission"] = 15
        out.append(element)
    return atlas, out


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8", newline="\n")


def save(image, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


# ---- plates. A map is the front as seen by the player: column = x, row = z, plate lying on the floor.

def from_map(rows, legend):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), rows
    elements, open_runs = [], {}
    for z in range(17):
        runs = {}
        if z < 16:
            x = 0
            while x < 16:
                c, start = rows[z][x], x
                while x < 16 and rows[z][x] == c:
                    x += 1
                runs[(c, start, x)] = True
        for key, z0 in list(open_runs.items()):
            if key not in runs:
                c, x0, x1 = key
                material, height = legend[c]
                elements.append(box([x0, 1, z0], [x1, height, z], material))
                del open_runs[key]
        for key in runs:
            open_runs.setdefault(key, z)
    return elements


def mirrored(quarter):
    """A full map from its top-left 8x8, mirrored both ways."""
    top = [row + row[::-1] for row in quarter]
    return top + top[::-1]


def plate(back, rows, legend):
    elements = [box([0, 0, 0], [16, 1, 16], back)] + from_map(rows, legend)
    # three quarters of the face, centered: the block behind stays visible around it
    for e in elements:
        for corner in ("from", "to"):
            x, y, z = e[corner]
            e[corner] = [2 + x * 0.75, y, 2 + z * 0.75]
    return elements


OBS = {"o": ("obsidian_hi", 2.6), "d": ("obsidian_deep", 1.6), "f": ("obsidian", 2.2), "p": ("violet", 2.0), "P": ("violet_hi", 2.4),
       "v": ("violet_dark", 1.9), "b": ("obsidian", 3)}
ITEM_IMPORT = mirrored(["oooooooo", "opffdddd", "ofvfdddd", "offvfpff", "odddppfb", "oddppppb", "odddffvP", "odddfbPP"])
ITEM_EXPORT = mirrored(["oooooooo", "odddddpp", "odpppdpp", "odppddff", "odpdpdfP", "oddddfPd", "oppffPdd", "oppfPddd"])

CU = {"c": ("copper", 2.2), "h": ("copper_hi", 2.6), "k": ("copper_dark", 2.5), "r": ("copper_dark", 2.8), "t": ("teal", 2.3),
      "T": ("teal_hi", 2.4), "u": ("teal_dark", 1.9), "v": ("void", 1.5), "H": ("copper_hi", 3)}
FLUID_IMPORT = mirrored(["hhhhhhut", "hccccchH", "hcrccckk", "hcccccku", "hcccccku", "hcccccku", "uuccccku", "tTccccku"])
FLUID_EXPORT = mirrored(["hhhhhhhh", "hccccccc", "hcrccccc", "hccccccc", "hccccccc", "hcccccHH", "hccccHHu", "hccccHuv"])

PW = {"R": ("rust", 2.6), "D": ("rust_dark", 2.3), "G": ("amber", 3), "S": ("spark", 2.0), "A": ("amber", 1.9), "i": ("ink", 2.3),
      "s": ("slate", 2.4), "x": ("char", 1.4), "X": ("spark", 3)}
POWER_IMPORT = mirrored(["RRRRRisS", "RGRRRisS", "RRDDDDxS", "RRDxSSSS", "RRDxSxxx", "iiDxSxSS", "ssxxSxSx", "SSSSSASx"])
POWER_EXPORT = mirrored(["RRRRRisS", "RGRRRisS", "RRDDDDxS", "RRDxSSSS", "RRDxSxxA", "iiDxSxxx", "ssXXSxxx", "SSXXSxxx"])

PLATES = {
    "item_import_translocator": ("obsidian", ITEM_IMPORT, OBS), "item_export_translocator": ("obsidian", ITEM_EXPORT, OBS),
    "fluid_import_translocator": ("copper_dark", FLUID_IMPORT, CU), "fluid_export_translocator": ("copper_dark", FLUID_EXPORT, CU),
    "power_import_translocator": ("rust_dark", POWER_IMPORT, PW), "power_export_translocator": ("rust_dark", POWER_EXPORT, PW),
}

def unlit(rows, legend, swaps):
    return rows, {key: (swaps.get(material, material), height) for key, (material, height) in legend.items()}


PLATES.update({
    "item_off_translocator": ("obsidian", *unlit(ITEM_IMPORT, OBS, {"violet": "obsidian_hi", "violet_hi": "steel", "violet_dark": "obsidian_hi"})),
    "fluid_off_translocator": ("copper_dark", *unlit(FLUID_IMPORT, CU, {"teal": "char", "teal_hi": "steel", "teal_dark": "ink"})),
    "power_off_translocator": ("rust_dark", *unlit(POWER_IMPORT, PW, {"spark": "slate", "amber": "rust", "gold": "rust"})),
})

# FACING is the side the host block is on; the model is drawn lying on the floor (host below).
TURNS = {"down": {}, "up": {"x": 180}, "north": {"x": 270}, "south": {"x": 90}, "west": {"x": 90, "y": 90}, "east": {"x": 90, "y": 270}}


def linker():
    e = [box([6, 0, 7], [10, 0.9, 9], "gold"), box([5.4, 0.9, 7], [6.6, 2.6, 9], "gold"), box([9.4, 0.9, 7], [10.6, 2.6, 9], "gold"),
         box([6, 2.6, 6], [10, 3.6, 10], "gold")]
    for i in range(6):
        inset = 0 if i % 2 else 0.15
        e.append(box([6.8 + inset, 3.6 + i * 0.75, 6.8 + inset], [9.2 - inset, 4.35 + i * 0.75, 9.2 - inset],
                     "leather" if i % 2 else "leather_dark"))
    e += [box([5.8, 8.1, 5.8], [10.2, 8.5, 10.2], "steel"), box([5.7, 8.5, 5.7], [10.3, 9.7, 10.3], "gold"),
          box([6.3, 9.7, 6.3], [9.7, 10.7, 9.7], "copper"), box([5.7, 10.7, 5.7], [10.3, 11.9, 10.3], "gold"),
          box([5.6, 11.9, 5.6], [10.4, 12.3, 10.4], "steel"),
          box([7.4, 9.9, 5.6], [8.6, 10.5, 6.3], "teal"), box([7.4, 9.9, 9.7], [8.6, 10.5, 10.4], "teal"),
          box([6.6, 12.3, 6.6], [9.4, 18.4, 9.4], "violet"), box([7.1, 18.4, 7.1], [8.9, 19.3, 8.9], "violet_hi"),
          box([7.6, 19.3, 7.6], [8.4, 20, 8.4], "violet_hi")]
    for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        def arm(out0, out1, y0, y1, material):
            if dx:
                a, b = sorted((8 + dx * out0, 8 + dx * out1))
                return box([a, y0, 7.5], [b, y1, 8.5], material)
            a, b = sorted((8 + dz * out0, 8 + dz * out1))
            return box([7.5, y0, a], [8.5, y1, b], material)
        e += [arm(2.4, 3.2, 11.2, 12.8, "gold_dark"), arm(3.2, 4, 12.3, 14, "gold_dark"), arm(3.7, 4.6, 13.6, 16.6, "gold"),
              arm(2.6, 3.7, 15.9, 16.62, "gold")]
    return e


LINKER_DISPLAY = {
    "gui": {"rotation": [20, 35, -45], "translation": [0, -1.2, 0], "scale": [0.78, 0.78, 0.78]},
    "ground": {"translation": [0, 2, 0], "scale": [0.45, 0.45, 0.45]},
    "fixed": {"rotation": [0, 0, -45], "scale": [0.75, 0.75, 0.75]},
    "thirdperson_righthand": {"rotation": [20, 0, 0], "translation": [0, 3, 1], "scale": [0.6, 0.6, 0.6]},
    "thirdperson_lefthand": {"rotation": [20, 0, 0], "translation": [0, 3, 1], "scale": [0.6, 0.6, 0.6]},
    "firstperson_righthand": {"rotation": [0, -20, 10], "translation": [1.5, 1, 0], "scale": [0.3, 0.3, 0.3]},
    "firstperson_lefthand": {"rotation": [0, 20, -10], "translation": [1.5, 1, 0], "scale": [0.3, 0.3, 0.3]},
}


def chip(dark, edge, mid, light, pin, emblem):
    image = Image.new("RGBA", (32, 32))
    d = ImageDraw.Draw(image)
    for i in range(4):
        at = 9 + i * 4
        for rect in ([at, 1, at + 2, 6], [at, 25, at + 2, 30], [1, at, 6, at + 2], [25, at, 30, at + 2]):
            d.rectangle(rect, fill=edge)
        for p in ((at + 1, 3), (at + 1, 28), (3, at + 1), (28, at + 1)):
            d.point(p, fill=pin)
    d.rectangle([6, 5, 25, 26], fill=dark)
    d.rectangle([5, 6, 26, 25], fill=dark)
    d.rectangle([7, 7, 24, 24], fill=light)
    d.rectangle([9, 9, 23, 23], fill=mid)
    emblem(d, dark, pin)
    return image


def clock(d, dark, pin):
    d.ellipse([10, 10, 21, 21], fill=(218, 254, 246), outline=dark)
    d.line([16, 12, 16, 16], fill=dark)
    d.line([16, 16, 19, 16], fill=dark)


def chests(d, dark, pin):
    for x, y in ((15, 10), (10, 15)):
        d.rectangle([x, y, x + 8, y + 7], fill=(240, 138, 26), outline=(132, 58, 14))
        d.line([x, y + 3, x + 8, y + 3], fill=(132, 58, 14))
        d.line([x + 4, y + 2, x + 4, y + 4], fill=(255, 222, 120))


def signal(d, dark, pin):
    color = (178, 242, 140)
    d.arc([8, 10, 24, 26], 220, 320, fill=color, width=2)
    d.arc([11, 14, 21, 24], 220, 320, fill=color, width=2)
    d.rectangle([15, 19, 17, 21], fill=color)


def client_jar():
    for jar in sorted((ROOT.parent).glob("*/neoforge-26.3/build/moddev/artifacts/*26.3*.jar")):
        with zipfile.ZipFile(jar) as z:
            if "assets/minecraft/textures/item/written_book.png" in z.namelist():
                return jar
    raise SystemExit("no 26.3 client jar with textures found; build a mod's neoforge-26.3 first")


def book():
    """The vanilla written book, recolored: obsidian-violet cover, gold kept on the pages and clasp."""
    with zipfile.ZipFile(client_jar()) as z:
        with z.open("assets/minecraft/textures/item/written_book.png") as f:
            image = Image.open(f).convert("RGBA")
    import colorsys
    for y in range(image.height):
        for x in range(image.width):
            r, g, b, a = image.getpixel((x, y))
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if a and s > 0.3 and not 0.09 < h < 0.18:
                nr, ng, nb = colorsys.hsv_to_rgb(0.77, min(1, s * 1.05), v * 0.85)
                image.putpixel((x, y), (int(nr * 255), int(ng * 255), int(nb * 255), a))
    return image


def shaped(result, pattern, key, category="misc"):
    write(DATA / "recipe" / f"{result}.json", {"type": "minecraft:crafting_shaped", "category": category,
          "pattern": pattern, "key": {k: f"minecraft:{v}" for k, v in key.items()}, "result": {"id": f"{ID}:{result}"}})


def recipes():
    shaped("item_translocator", ["IRI", "CEC"], {"I": "iron_ingot", "R": "redstone", "C": "copper_ingot", "E": "ender_pearl"}, "redstone")
    shaped("fluid_translocator", ["CBC", "CRC"], {"C": "copper_ingot", "B": "bucket", "R": "redstone"}, "redstone")
    shaped("power_translocator", ["GBG", "CRC"], {"G": "gold_ingot", "B": "redstone_block", "C": "copper_ingot", "R": "redstone"}, "redstone")
    shaped("translocator_linker", [" A ", "GAG", " S "], {"A": "amethyst_shard", "G": "gold_ingot", "S": "stick"}, "equipment")
    shaped("speed_upgrade", [" R ", "RCR", " R "], {"R": "redstone", "C": "clock"}, "redstone")
    shaped("capacity_upgrade", [" I ", "ICI", " I "], {"I": "iron_ingot", "C": "chest"}, "redstone")
    shaped("range_upgrade", [" G ", "GEG", " G "], {"G": "gold_ingot", "E": "ender_pearl"}, "redstone")
    write(DATA / "recipe" / "guide_book.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
          "ingredients": ["minecraft:book", "minecraft:amethyst_shard"], "result": {"id": f"{ID}:guide_book"}})


LANG = {
    "itemGroup.arctranslocators": "Arc Translocators",
    "block.arctranslocators.item_translocator": "Item Translocator",
    "block.arctranslocators.fluid_translocator": "Fluid Translocator",
    "block.arctranslocators.power_translocator": "Power Translocator",
    "item.arctranslocators.translocator_linker": "Translocator Linker",
    "item.arctranslocators.speed_upgrade": "Speed Upgrade",
    "item.arctranslocators.capacity_upgrade": "Capacity Upgrade",
    "item.arctranslocators.range_upgrade": "Range Upgrade",
    "item.arctranslocators.guide_book": "Arc Translocators Guide",
    "message.arctranslocators.from": "From: %s, %s, %s",
    "message.arctranslocators.cleared": "From cleared",
    "message.arctranslocators.linked": "Linked",
    "message.arctranslocators.linked_out_of_range": "Linked, out of range",
    "message.arctranslocators.already_linked": "Already linked",
    "message.arctranslocators.links_full": "No more links fit on this plate",
    "message.arctranslocators.wrong_type": "Different types",
    "message.arctranslocators.both_import": "Both are Imports",
    "message.arctranslocators.both_export": "Both are Exports",
    "message.arctranslocators.other_dimension": "Different dimensions",
    "message.arctranslocators.from_missing": "The From plate is gone",
    "gui.arctranslocators.upgrade.0": "Speed",
    "gui.arctranslocators.upgrade.1": "Cap.",
    "gui.arctranslocators.upgrade.2": "Range",
    "gui.arctranslocators.arbitration.0": "Round robin",
    "gui.arctranslocators.arbitration.1": "Priority",
    "gui.arctranslocators.arbitration.2": "First available",
    "gui.arctranslocators.guide": "Guide",
    "gui.arctranslocators.filter": "Filter",
    "gui.arctranslocators.import": "Import",
    "gui.arctranslocators.export": "Export",
    "gui.arctranslocators.off": "Off",
    "gui.arctranslocators.previous": "Previous",
    "gui.arctranslocators.next": "Next",
    "gui.arctranslocators.whitelist": "Whitelist",
    "gui.arctranslocators.blacklist": "Blacklist",
    "gui.arctranslocators.links": "Links: %s",
    "gui.arctranslocators.link": "%s, %s, %s",
    "gui.arctranslocators.link.out_of_range": "%s, %s, %s  Out of Range",
    "gui.arctranslocators.link.up": "Up",
    "gui.arctranslocators.link.remove": "Remove",
    "book.arctranslocators.chapter.start": "Start",
    "book.arctranslocators.chapter.plates": "Plates",
    "book.arctranslocators.chapter.linking": "Linking",
    "book.arctranslocators.chapter.sharing": "Settings",
    "book.arctranslocators.chapter.upgrades": "Upgrades",
    "book.arctranslocators.chapter.recipes": "Recipes",
    "book.arctranslocators.start.1.title": "Arc Translocators",
    "book.arctranslocators.start.1": "Faceplates that move items, fluids and power between blocks a few steps apart.",
    "book.arctranslocators.start.2.title": "Import and Export",
    "book.arctranslocators.start.2": "A translocator is off until you link it. The first one becomes the Import and takes things out of its block. The second becomes the Export and puts things into its block.",
    "book.arctranslocators.plates.items.title": "Items",
    "book.arctranslocators.plates.items": "Moves items between chests, barrels, furnaces and any other inventory.",
    "book.arctranslocators.plates.fluids.title": "Fluids",
    "book.arctranslocators.plates.fluids": "Moves fluids between tanks. The beam takes the color of the fluid.",
    "book.arctranslocators.plates.power.title": "Power",
    "book.arctranslocators.plates.power": "Moves FE between generators, batteries and machines.",
    "book.arctranslocators.linking.1.title": "Making a link",
    "book.arctranslocators.linking.1": "Sneak + use a plate with the Linker to set it as From. Then use a plate of the same type and the other direction.",
    "book.arctranslocators.linking.2.title": "The Linker",
    "book.arctranslocators.linking.2": "Sneak + use a plate: set From.\n\nUse another plate: link.\n\nSneak + use the air: clear From.\n\nRight click a translocator any time for its settings.\n\nHolding the Linker shows the links around you.",
    "book.arctranslocators.sharing.1.title": "Sharing",
    "book.arctranslocators.sharing.1": "Many Imports can feed one Export, and one Import can feed many Exports.\n\nRound robin takes turns.\n\nPriority follows the list of links, top first.\n\nFirst available takes whoever is ready.",
    "book.arctranslocators.sharing.2.title": "Filters",
    "book.arctranslocators.sharing.2": "Item and fluid plates have nine filter slots, on Imports and Exports.\n\nClick a slot with an item, or a bucket for fluids. Click it with nothing to clear it.\n\nAn empty filter lets everything through.",
    "book.arctranslocators.sharing.3.title": "Redstone",
    "book.arctranslocators.sharing.3": "A plate can ignore redstone, run only with a signal, or run only without one.\n\nThe signal is read at the plate itself.",
    "book.arctranslocators.upgrades.1.title": "Upgrades",
    "book.arctranslocators.upgrades.1": "Upgrades go in Import plates and apply to all of that plate's links.\n\nSpeed, up to 4: moves more often.\n\nCapacity, up to 4: moves more at once.\n\nRange, up to 2: reaches farther.",
    "book.arctranslocators.upgrades.items.title": "Item rates",
    "book.arctranslocators.upgrades.items": "Every 20 / 10 / 5 / 2 / 1 ticks\nfor Speed 0 to 4.\n\n1 / 4 / 16 / 32 / 64 items\nfor Capacity 0 to 4.\n\nNo upgrades: 1 item a second.\nFully upgraded: 1,280 a second.",
    "book.arctranslocators.upgrades.fluids.title": "Fluid rates",
    "book.arctranslocators.upgrades.fluids": "Every 20 / 10 / 5 / 2 / 1 ticks\nfor Speed 0 to 4.\n\n250 mB, then 1 / 2 / 4 / 8 buckets\nfor Capacity 0 to 4.\n\nNo upgrades: 250 mB a second.\nFully upgraded: 160 buckets a second.",
    "book.arctranslocators.upgrades.power.title": "Power rates",
    "book.arctranslocators.upgrades.power": "250 / 1k / 4k / 16k / 64k FE a tick\nfor Capacity 0 to 4.\n\nSpeed multiplies that by\n1 / 2 / 4 / 8 / 16.\n\nFully upgraded: 1,024,000 FE a tick.",
    "book.arctranslocators.upgrades.range.title": "Range",
    "book.arctranslocators.upgrades.range": "No Range upgrade: 3 blocks.\nOne: 5 blocks.\nTwo: 8 blocks.\n\nA link that is too long pauses until it is in range again.",
}


def guide_pictures():
    """Square crops of the client tour's frames, for the guide book. Kept as they are when no frames exist."""
    frames = ROOT / "neoforge-26.3" / "run" / "screenshots"
    crops = {"overview": ("01_beams", 219, 50, 360), "links": ("02_beams_side", 200, 40, 370), "item": ("03_item_import_close", 276, 60, 300),
             "fluid": ("04_fluid_export_close", 276, 60, 300), "power": ("05_power_import_close", 276, 60, 300)}
    for name, (frame, x, y, size) in crops.items():
        source = frames / f"translocators_{frame}.png"
        if source.exists():
            image = Image.open(source).convert("RGBA")
            k = image.width / 854
            box_ = tuple(int(v * k) for v in (x, y, x + size, y + size))
            save(image.crop(box_).resize((256, 256), Image.LANCZOS), ASSETS / "textures" / "gui" / "guide" / f"{name}.png")


def main():
    guide_pictures()
    for name, (back, rows, legend) in PLATES.items():
        atlas, elements = bake(plate(back, rows, legend))
        save(atlas, ASSETS / "textures" / "block" / f"{name}.png")
        write(ASSETS / "models" / "block" / f"{name}.json", {"parent": "minecraft:block/block", "ambientocclusion": False,
              "textures": {"atlas": f"{ID}:block/{name}", "particle": f"{ID}:block/{name}"}, "elements": elements,
              "display": {"gui": {"rotation": [60, 45, 0], "translation": [0, 2.5, 0], "scale": [0.68, 0.68, 0.68]}}})
    for kind in ("item", "fluid", "power"):
        name = f"{kind}_translocator"
        parts = []
        for mode in ("off", "import", "export"):
            for side, turn in TURNS.items():
                for on in ("true", "false"):
                    look = mode if on == "true" else "off"
                    parts.append({"when": {"facing": side, "mode": mode, "on": on},
                                  "apply": {"model": f"{ID}:block/{kind}_{look}_translocator", **turn}})
        for other in PLATES:
            second = other.replace("_translocator", "")
            for side, turn in TURNS.items():
                for on in ("true", "false"):
                    model = other if on == "true" else second.split("_")[0] + "_off_translocator"
                    parts.append({"when": {"second": second, "second_facing": side, "second_on": on},
                                  "apply": {"model": f"{ID}:block/{model}", **turn}})
        write(ASSETS / "blockstates" / f"{name}.json", {"multipart": parts})
        write(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"{ID}:block/{kind}_import_translocator"}})
        write(DATA / "loot_table" / "blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [{"rolls": 1,
              "condition": {"type": "minecraft:survives_explosion"}, "entries": [{"type": "minecraft:item", "name": f"{ID}:{name}"}]}],
              "random_sequence": f"{ID}:blocks/{name}"})
    atlas, elements = bake(linker())
    save(atlas, ASSETS / "textures" / "item" / "translocator_linker.png")
    write(ASSETS / "models" / "item" / "translocator_linker.json", {"textures": {"atlas": f"{ID}:item/translocator_linker",
          "particle": f"{ID}:item/translocator_linker"}, "gui_light": "front", "elements": elements, "display": LINKER_DISPLAY})
    flat = {"speed_upgrade": chip((32, 58, 96), (42, 92, 126), (70, 140, 174), (114, 208, 222), (196, 234, 238), clock),
            "capacity_upgrade": chip((168, 60, 8), (176, 82, 28), (220, 118, 34), (255, 180, 76), (255, 206, 126), chests),
            "range_upgrade": chip((30, 86, 40), (48, 108, 52), (80, 160, 62), (158, 226, 98), (222, 246, 148), signal),
            "guide_book": book()}
    for name, image in flat.items():
        save(image, ASSETS / "textures" / "item" / f"{name}.png")
        write(ASSETS / "models" / "item" / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{ID}:item/{name}"}})
    for name in [*flat, "translocator_linker"]:
        write(ASSETS / "items" / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"{ID}:item/{name}"}})
    write(ASSETS / "lang" / "en_us.json", LANG)
    recipes()
    write(RES / "data" / "minecraft" / "tags" / "block" / "mineable" / "pickaxe.json", {"values": [f"{ID}:{k}_translocator" for k in ("item", "fluid", "power")]})
    print("assets written")


if __name__ == "__main__":
    main()
