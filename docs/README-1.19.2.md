# Bundle Mod — Minecraft 1.19.2 (Forge)

Restores normal access to the **vanilla** `minecraft:bundle` item on Minecraft 1.19.2 Forge
without enabling any experimental data pack.

- **mod id**: `bundlemod`
- **version**: `1.0.0`
- **loader**: Forge 1.19.2 (`loaderVersion="[43,)"`, Forge 43.3.13 built/tested, range `[43,)`)
- **minecraft**: `[1.19.2,1.20)`
- **output**: `out/bundlemod-1.0.0-mc1.19.2-forge.jar`

## Vanilla 1.19.2 already has the bundle (verified)

Using the Mojang 1.19.2 client jar, official client mappings and `javap`:

- `net.minecraft.world.item.BundleItem` (`bzf`) exists with the full 1.19.2 logic:
  `MAX_WEIGHT=64`, bundle-in-bundle weight 4, shulker boxes rejected, fullness bar,
  `getTooltipImage()`, `appendHoverText()` adding the grey `item.minecraft.bundle.fullness`
  `x/64` line.
- `net.minecraft.world.inventory.tooltip.BundleTooltip` (`byj`) and
  `net.minecraft.client.gui.screens.inventory.tooltip.ClientBundleTooltip` (`enw`) exist;
  `ClientTooltipComponent.create()` already maps `BundleTooltip` to `ClientBundleTooltip`
  unconditionally (no Forge patch needed).
- Textures/models are present in vanilla:
  `assets/minecraft/textures/item/bundle.png`, `bundle_filled.png`,
  `assets/minecraft/textures/gui/container/bundle.png`, `models/item/bundle.json`,
  `models/item/bundle_filled.json`.
- `Items.BUNDLE` is registered, but its `Item.Properties.tab(...)` helper always returns
  `Optional.empty()` in 1.19.2, so `Item.category == null`: the item is in no creative tab,
  cannot be searched in creative, and has no recipe. The tooltip grid/capacity rendering is
  identical to 1.20.1 and is reused as-is — this mod ships no item, texture or tooltip code.

## What the mod does

All creative-inventory work is client-side only; the recipes/advancements are ordinary
data-pack JSON.

### 1. Creative tab injection (no Mixin, no Forge tab event)

Forge 43.3.13 has no `BuildCreativeModeTabContentsEvent` / `CreativeModeTabEvent`; 1.19.2
uses the static `CreativeModeTab` objects (`CreativeModeTab.TABS[12]`, `TAB_TOOLS` id 8,
`TAB_SEARCH` id 5, no `CreativeModeTabs` class).

`BundleClientSetup.install()` (client only) does:

1. Sets the private final `Item.category` of `Items.BUNDLE` to `CreativeModeTab.TAB_TOOLS`
   via reflection (official name `category` in dev, SRG `f_41377_` in production, plus a
   field-type fallback). This makes vanilla `Item.allowedIn` accept the bundle in the Tools
   tab and in the search tab (`TAB_SEARCH`), and enables vanilla's blue tab label in the
   search-tab tooltip.
2. Replaces `CreativeModeTab.TABS[8]` with a thin `CreativeModeTab(8, "tools")` subclass
   (Forge's constructor registers it via `addGroupSafe`; the slot is assigned explicitly too)
   whose `fillItemList` first delegates to the original `TAB_TOOLS.fillItemList` and then
   removes any bundle entries and inserts one stack directly after `Items.FIRE_CHARGE`
   (appended at the end if Fire Charge is absent). Icon, recipe folder, background suffix and
   enchantment categories are copied from the original tab.

### 2. Recipes and recipe-unlock advancements

- `data/bundlemod/recipes/bundle_classic.json` — 2 string + 6 rabbit hide (modern classic).
- `data/bundlemod/recipes/bundle_modern.json` — 1 string + 1 leather.
- `data/bundlemod/advancements/recipes/tools/bundle_*.json` — unlock advancements.

The 1.19.2 recipe format uses `result: {"item": ...}` with key entries `{"item": ...}`; the
`category` and `show_notification` fields (1.20.1+) are omitted because 1.19.2 vanilla
recipes do not use them.

### 3. Blue creative-tab label in tooltips

- **Search tab**: vanilla `CreativeModeInventoryScreen.renderTooltip` already inserts the
  item's own category display name (`itemGroup.tools`, `ChatFormatting.BLUE`) at text index 1
  when `selectedTab == TAB_SEARCH`. With `Item.category == TAB_TOOLS` the bundle gets this
  line automatically (for search results, and the player inventory/hotbar while the search
  tab is open).
- **Category tabs**: vanilla 1.19.2 shows no blue line there. `ClientTooltipHandler` listens
  to Forge `ItemTooltipEvent` on the client and, for the bundle while a
  `CreativeModeInventoryScreen` is open, the search tab is not selected and the hovered slot
  is not a creative-grid slot (`CustomCreativeSlot`, detected by class name), inserts
  `Component.translatable("itemGroup.tools").withStyle(ChatFormatting.BLUE)` at tooltip
  index 1. That means: player inventory / hotbar → blue line; creative-grid slot of a
  category tab → no blue line; matches the 1.20.1 rule. The hovered slot is read from
  `AbstractContainerScreen.hoveredSlot` via reflection (`hoveredSlot` / SRG `f_97734_`).
- The vanilla tooltip renderer inserts the bundle slot-grid image component at component
  index 1, so the visual order is: title → bundle grid → blue tab line → grey `x/64`.
- Text uses the vanilla key `itemGroup.tools`: in 1.19.2 this is **"Tools" / "工具"** (not
  the 1.20.1 wording "Tools & Utilities" / "工具与实用物品").

## Differences from the 1.20.1 mod

| Topic | 1.20.1 | 1.19.2 |
| --- | --- | --- |
| Creative tabs | `CreativeModeTabs`, `BuildCreativeModeTabContentsEvent` | static `CreativeModeTab.TABS`, no event: `Item.category` + `TABS[8]` replacement |
| Tab id/name | `TOOLS_AND_UTILITIES`, "Tools & Utilities" | `TAB_TOOLS` (id 8), "Tools" / "工具" |
| Item ↔ tab | item can be in several tabs | `Item` has a single `category` |
| Blue label | native, any non-search / non-creative-grid hover | native only on the search tab; category-tab inventory/hotbar added by `ClientTooltipEvent` |
| Bundle item/tooltip/textures | vanilla | vanilla (identical) |
| Recipes/advancements | same JSON with `category`/`show_notification` | same JSON without those fields |

## Build

Requires Gradle 8.8 and JDK 17. The first build downloads ForgeGradle, Forge 43.3.13 and
Minecraft 1.19.2 artifacts plus mappings, so an internet connection is required.

```bash
cd BundleMod1192
gradle --no-daemon --console=plain build
```

Output: `build/libs/bundlemod-1.0.0.jar` (Forge 1.19.2). On unusual build environments where
the JDK reports read-only file systems and ForgeGradle's AccessTransformer step fails with
`ReadOnlyFileSystemException`, the build environment needs a workaround; normal desktop JDKs
are not affected.

## Runtime smoke test (dedicated server)

Installed a real Forge 1.19.2-43.3.13 dedicated server (temporary directory) and started it with the built jar in `mods/`:

- FML: `Found valid mod file bundlemod-1.0.0-mc1.19.2-forge.jar with {bundlemod} mods - versions {1.0.0}`
- FML created `FMLModContainer` for `com.basem.bundlemod.BundleMod` and the server reached
  `Done (29.516s)! For help, type "help"` and stopped cleanly on `stop`.
- No errors/warnings from `bundlemod` (no recipe/advancement parsing errors). `ClientTooltipHandler`
  and `BundleClientSetup` are client-only and are not loaded on a dedicated server.
- Note: this locally installed Forge server reported `Loaded 7 recipes` (its vanilla data pack did
  not appear to provide the full 1089 vanilla recipe set), so recipe presence was not counted
  in-game; recipe JSON structure was verified against 1.19.2 vanilla recipe files instead.
- Client-side behaviour (creative tab injection, search entry, blue tooltip line) was verified
  statically and later in a running dev client (see the 2026-12-16 update below).

## Output

- `out/bundlemod-1.0.0-mc1.19.2-forge.jar` — 16,252 bytes, SHA-256 `17ded1b3afa7adba275a030bf76b6dd1a2c5b0456500bd4ce10a668edd66fd3b`

## 2026-12-16 update — handheld ground pickup + client verification

- Added `BundleSupport.java` (standalone re-implementation of 1.19.2 `BundleItem`'s private `add` / `getWeight` / `getContentWeight`, same weight rules and NBT layout) and `BundlePickupHandler.java`.
- `BundlePickupHandler` listens to `PlayerInteractEvent.RightClickItem`: while holding a `minecraft:bundle`, if the player is aiming at a dropped `ItemEntity` within 4.5 blocks (ray traced, blocked by solid blocks), the click is consumed and as many items as fit are moved from the entity into the bundle (partial pickup leaves the remainder; if nothing fits the bundle is not dumped). If no dropped item is targeted, the vanilla `BundleItem.use` dump-all runs unchanged.
- Registered on the common Forge event bus in `BundleMod`'s constructor, so it works on both client and server; the pickup itself runs server-side only (client cancels to avoid prediction).
- Rebuilt jar: 16,252 bytes, SHA-256 `17ded1b3afa7adba275a030bf76b6dd1a2c5b0456500bd4ce10a668edd66fd3b`.
- **Client verification (2026-12-16):** the user tested the dev client (creative inventory / Tools tab / search / tooltips / blue labels / store-retrieve / handheld pickup) and reported "1.19.2正常完美 good".

### Recipe self-test (2026-12-16)

- Temporary `RecipeSelfTest` (removed before final build) loaded the dedicated server's recipes and simulated crafting in a 3x3 `CraftingContainer`.
- `bundlemod:bundle_classic` (3x3, `-#- / # # / ###`; string + rabbit hide) → matched=true, result `minecraft:bundle` x1.
- `bundlemod:bundle_modern` (1x2 vertical; string + leather) → matched=true, result `minecraft:bundle` x1.
- Log ended with `DONE bundleRecipes=2`; no recipe parse errors. Final jar contents are unchanged (only MANIFEST timestamp differs from the rebuilt test jar).
