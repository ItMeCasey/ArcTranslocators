# Arc Effects Translocators — Mod Design Spec

A remake of the Translocator mod across standard Minecraft loaders/versions using the **Arc Effects** library. Supports **Items**, **Fluids**, and **Power**, each with **Import** and **Export** 3-pixel-deep faceplate attachments, connected by the **Translocator Linker** tool with visible Arc Effects beams.

---

## 1. Translocator Variants & Arc Effects Beams

6 faceplate variants total (3 transfer types × 2 directional roles), each modeled as a **3-pixel-deep** flat attachment on a block face:

| Type | Import Behavior | Export Behavior | Arc Effects Beam Style | Visual / Payload Cues |
| :--- | :--- | :--- | :--- | :--- |
| **Items** | Pulls items from adjacent inventory into the wireless link | Pushes received items into adjacent inventory | **Plasma beam** | Traveling item-stack/icon representation interpolated along the beam path |
| **Fluids** | Draws fluid from adjacent tank/source into the link | Pushes fluid into adjacent tank/sink | **Water beam** | Tinted dynamically to the transferred fluid's color/tint |
| **Power** | Extracts energy from adjacent generator/battery/cable | Inserts energy into adjacent machine/battery/cable | **Lightning effects** | High-energy jagged arc; thickness/intensity scales with throughput |

### Visual & Rendering Notes
- **Beam endpoints:** Anchored cleanly between `From` and `To` translocator faces (clamped cleanly at 1-block gaps so beams don't clip into adjacent inventories).
- **Idle vs. active:** Dim or hide beams when idle to keep large bases readable and performant.
- **Item representation:** Render instanced/batched item quads or mini-models interpolated along the beam (`t` from `0.0` to `1.0`) rather than spawning item entities.
- **Fluid colorization:** Pull tint from fluid properties/color map with a sensible fallback.

---

## 2. Linking Tool & Many-to-One Workflows

The **Translocator Linker** manages both wiring and configuration:

- **Shift + Right-Click a Translocator:** Sets it as the active **"From"** source (with HUD/action-bar feedback and in-world highlight).
- **Right-Click a Target Translocator (when "From" is set):** Links `From -> To` (supports **Many-to-One** relationships).
- **Shift + Right-Click Air:** Clears the active **"From"** selection and resets the highlight.
- **Right-Click a Translocator (no "From" set):** Opens the **Settings GUI**.

### Compatibility & Validation
- **Type matching:** Only link `Items <-> Items`, `Fluids <-> Fluids`, and `Power <-> Power`.
- **Same dimension:** Local short-range utility; no cross-dimensional teleporting.

---

## 3. Range Tiers & 1-Block Separation Rules

- **Minimum gap (1-block separation):** Works out of the box with zero upgrades (~2.0 blocks center-to-center).
- **Hard cap:** Never exceeds **8 blocks** (Euclidean distance).
- **Out-of-range behavior:** Soft-pause rather than deleting links (if a Range Upgrade is removed, show *Out of Range* and pause beam/transfer until back in range or re-upgraded).

| Range Chips | Max Link Distance | Notes |
| :--- | :--- | :--- |
| **0 (Base)** | **3 blocks** | Covers a 1-block air gap or tight corner |
| **1** | **5 blocks** | Bridges small machine bays or walkways |
| **2+** | **8 blocks (cap)** | Maximum allowed distance; extra chips do not exceed 8 blocks |

---

## 4. Settings GUI & Upgrade Modules

- **Upgrade Slots:** 4 slots total / stackable per type (**Speed**, **Capacity**, **Range**).
- **Redstone Mode:** Ignored / Requires Redstone / Inverted.
- **Many-to-One Arbitration:** Round-robin, priority order, or first-available.
- **Filters:** Whitelist/blacklist for Items & Fluids.
- **Link List:** View active incoming/outgoing links and unlink individually.

---

## 5. Transfer Rate & Upgrade Scaling Matrix

Based on **20 ticks/second**.

### Base Rates (0 Upgrades)

| Type | Operation Interval | Amount / Op | Internal Buffer | Effective Throughput |
| :--- | :--- | :--- | :--- | :--- |
| **Items** | 20 ticks (1.0 s) | 1 item | 1 stack (64) | **1 item/s** |
| **Fluids** | 20 ticks (1.0 s) | 250 mB | 4,000 mB (4 B) | **250 mB/s** |
| **Power** | 1 tick (continuous) | 250 FE/t | 10,000 FE | **5,000 FE/s** |

### Items — Throughput Matrix (Items per Second)
*Speed lowers interval: `0=20t` · `1=10t` · `2=5t` · `3=2t` · `4=1t`*  
*Capacity raises batch size: `0=1` · `1=4` · `2=16` · `3=32` · `4=64`*

| Speed \ Capacity | Cap 0 (1) | Cap 1 (4) | Cap 2 (16) | Cap 3 (32) | Cap 4 (64) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Speed 0 (20t / 1.0/s)** | 1 /s | 4 /s | 16 /s | 32 /s | 64 /s |
| **Speed 1 (10t / 2.0/s)** | 2 /s | 8 /s | 32 /s | 64 /s | 128 /s |
| **Speed 2 (5t / 4.0/s)** | 4 /s | 16 /s | 64 /s | 128 /s | 256 /s |
| **Speed 3 (2t / 10.0/s)** | 10 /s | 40 /s | 160 /s | 320 /s | 640 /s |
| **Speed 4 (1t / 20.0/s)** | 20 /s | 80 /s | 320 /s | 640 /s | **1,280 /s** |

### Fluids — Throughput Matrix (mB per Second)
*Speed lowers interval: `0=20t` · `1=10t` · `2=5t` · `3=2t` · `4=1t`*  
*Capacity raises batch size: `0=250 mB` · `1=1,000 mB` · `2=2,000 mB` · `3=4,000 mB` · `4=8,000 mB`*  
*(Buffer scales alongside Capacity: `4 B -> 8 B -> 16 B -> 32 B -> 64 B`)*

| Speed \ Capacity | Cap 0 (250 mB) | Cap 1 (1 B) | Cap 2 (2 B) | Cap 3 (4 B) | Cap 4 (8 B) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Speed 0 (20t)** | 250 mB/s | 1,000 mB/s | 2,000 mB/s | 4,000 mB/s | 8,000 mB/s |
| **Speed 1 (10t)** | 500 mB/s | 2,000 mB/s | 4,000 mB/s | 8,000 mB/s | 16,000 mB/s |
| **Speed 2 (5t)** | 1,000 mB/s | 4,000 mB/s | 8,000 mB/s | 16,000 mB/s | 32,000 mB/s |
| **Speed 3 (2t)** | 2,500 mB/s | 10,000 mB/s | 20,000 mB/s | 40,000 mB/s | 80,000 mB/s |
| **Speed 4 (1t)** | 5,000 mB/s | 20,000 mB/s | 40,000 mB/s | 80,000 mB/s | **160,000 mB/s** |

### Power — Throughput Matrix (FE per Tick)
*Speed acts as multiplier: `1x / 2x / 4x / 8x / 16x`*  
*Capacity raises base FE/t ceiling and internal buffer (`10k -> 40k -> 160k -> 640k -> 2.56M FE`)*

| Speed \ Capacity | Cap 0 (250) | Cap 1 (1k) | Cap 2 (4k) | Cap 3 (16k) | Cap 4 (64k) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Speed 0 (1x)** | 250 FE/t | 1,000 FE/t | 4,000 FE/t | 16,000 FE/t | 64,000 FE/t |
| **Speed 1 (2x)** | 500 FE/t | 2,000 FE/t | 8,000 FE/t | 32,000 FE/t | 128,000 FE/t |
| **Speed 2 (4x)** | 1,000 FE/t | 4,000 FE/t | 16,000 FE/t | 64,000 FE/t | 256,000 FE/t |
| **Speed 3 (8x)** | 2,000 FE/t | 8,000 FE/t | 32,000 FE/t | 128,000 FE/t | 512,000 FE/t |
| **Speed 4 (16x)** | 4,000 FE/t | 16,000 FE/t | 64,000 FE/t | 256,000 FE/t | **1,024,000 FE/t** |

---

## 6. Included Assets

- `01_concept_art_overview.png` — Initial industrial/sci-fi concept art overview
- `02_minecraft_style_concept_3px.png` — Minecraft-style 3px-deep faceplate concept sheet
- `03_ortho_item_translocator.png` — Orthographic sheet: Item Translocator (Import & Export, 3px deep)
- `04_ortho_fluid_translocator.png` — Orthographic sheet: Fluid Translocator (Import & Export, 3px deep)
- `05_ortho_power_translocator.png` — Orthographic sheet: Power Translocator (Import & Export, 3px deep)
- `06_ortho_linking_tool.png` — Orthographic sheet: Translocator Linker tool
- `07_upgrades_sprite_sheet_32x32.png` — 32x32px-style sprite sheet: Speed, Capacity, and Range upgrade modules
