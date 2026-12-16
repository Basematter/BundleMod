# Bundle Mod for Minecraft 1.16.5 (Forge 36.2.42)

Deliverable: `bundlemod-1.0.0-mc1.16.5-forge.jar` (mod id `bundlemod`, version `1.0.0`).
- Size: 33,093 bytes
- SHA-256: `2803fe591ad5eb890130cde8257cb11f76131b2578203f4a16d251be13a0a686`
- Source project: `../BundleMod1165/` (Gradle 8.8 + ForgeGradle 6.0.x + Forge 36.2.42, snapshot mappings 20210309-1.16.5, Java 8 toolchain)

## Revision history

- r6 (this jar, 33,093 bytes; final): **license metadata only** — `mod_license` changed from `All Rights Reserved` to `MIT` so all three versions (and the new public source repository) are consistently MIT-licensed. Gameplay code and behaviour are unchanged from r5. Rebuilt jar: 33,093 bytes, SHA-256 `2803fe591ad5eb890130cde8257cb11f76131b2578203f4a16d251be13a0a686`.

- r5 (33,101 bytes):
  - **Dump changed from "drop at the feet" to "toss slightly forward"** (user request: 倒出物别堆在脚下、稍微往前抛一点): `BundleItem.dropContents` now spawns each stored stack 0.3 blocks in front of the player at height +0.35 with a modest forward velocity of ~0.30 along the look vector, a small upward velocity (0.12–0.18) and a tiny random spread (±0.06 per axis). Items land about one block ahead, do not pile up at the feet and do not fly all over the place.
  - Handheld pickup, mouse-release fix, vanilla-style tooltip, creative duplication fix and all other r3/r4 behaviour are unchanged.
  - User-verified in the 1.16.5 dev client: after the r5 change the user confirmed the dump behavior is good ("1.16.5正常"). The r4 cursor/duplication/pickup fixes were verified earlier in the same client.

- r4 (32,888 bytes):
  - **Fixed the "bundle jumps into the item slot on mouse release" bug** (user-reported, root cause found with tick logs): a right-click press was consumed via `GuiScreenEvent.MouseClickedEvent.Pre` + `event.setCanceled(true)`, but the later button **release** still ran vanilla `ContainerScreen.mouseReleased`; because the cursor is non-empty and the clicked slot had just been emptied by the bundle, the release-time `PICKUP` put the bundle into that slot and cleared the cursor (~2 ticks after the press). Fix: `GuiScreenEvent.MouseReleasedEvent.Pre` now cancels the matching release (`swallowRelease` set when a bundle right-click is consumed). With this the bundle stays on the cursor and several stacks can be inserted one after another.
  - **New QoL: handheld bundle pickup** (user request): while holding the bundle in the selected hotbar slot / offhand, right-clicking while aiming at a dropped item entity (ray trace up to 4.5 blocks, blocked by solid blocks) absorbs as many items as fit from that entity into the bundle (partial pickup leaves the rest on the ground; if nothing fits the click is consumed and the bundle is NOT dumped). When no dropped item is targeted, right-clicking air still dumps all contents.
  - **Dumping contents now drops at the player's feet** (user request): `dropContents` spawns each stored stack as an `ItemEntity` at the player's position with (almost) no forward/random velocity instead of `player.dropItem(stack, true, false)` which tossed items forward and scattered them.
  - Verification: user-verified in the 1.16.5 dev client (creative inventory, category tabs, item insertion, mouse-release regression and dump-at-feet); the tick diagnostics used to find the release bug were removed before this final build. Temporary `[bundlemod-click]` / `[bundlemod-tick]` logging is not present in this jar.

- r1 (33,272 bytes): first complete build.
- r2 (33,296 bytes): fixed the missing centered tooltip title draw call.
- r3 (30,909 bytes):
  - **Fixed the creative-mode item duplication bug.** Removed `BundleCreativeSyncPacket` (class and registration). In 1.16.5 the creative cursor is a client-only concept; the old packet set the server-side cursor (`player.inventory.setItemStack` + `updateHeldItem`), so closing the creative screen made the server drop the cursor bundle while the client kept/discarded another copy. The creative screen now never touches the server cursor.
  - **Creative screen interaction rewritten**:
    - every right click that involves a bundle is consumed (`event.setCanceled(true)`);
    - creative *Inventory* tab real slots (`CreativeScreen$CreativeSlot` wrapping client `player.container` slots) and the creative tab hotbar slots 45..53 (`player.inventory`): the client computes `BundleInteraction`, applies `slot.putStack(...)` + client-only `mc.player.inventory.setItemStack(...)`, then calls **`mc.player.container.detectAndSendChanges()`**; the `CreativeCraftingListener` registered by `CreativeScreen` forwards every changed `player.container` slot to the server via `CCreativeInventoryActionPacket` automatically. No custom packet and no server-cursor write;
    - creative tab / search virtual slots (slotNumber 0..44, TMP_INVENTORY): the slot is never modified (creative items are infinite). If the cursor is a bundle, a copy of the hovered item is stored into the cursor bundle (capacity rules applied); cursor update is client-only and no packet is sent. If the cursor is an item and the slot is a virtual bundle, nothing happens (click consumed);
    - crafting grid/result/trash and other special slots: nothing happens (click consumed).
  - **Tooltip switched to the vanilla 1.20.1/1.16.5 look** (user request): removed the rounded ModernUI-style background, white stroke, shadow, centered title and separator. Now: vanilla dark purple background `0xF0100010` with purple gradient border (`0x505000FF` → `0x5028007F`) and 1px cut corners (exact structure of Forge 1.16.5 `GuiUtils.drawHoveringText`, drawn at z = 400 so underlying GUI items are covered); white **left-aligned** title at (x, y); 18x20 slot grid starting at (x, y+10); optional blue source line; gray `x/64` line (line height 10, blue line before capacity). Positioning stays mouse +12/-12 with screen-edge clamping.

## Features

- **Item** `bundlemod:bundle` ("收纳袋" / "Bundle"), max stack size 1; textures reuse the 1.20.1 `bundle.png` / `bundle_filled.png`; the `bundlemod:filled` item model property switches between the two models.
- **Capacity** (identical to 1.20.1): 64 weight; 64-stackable item = 1, 16-stackable = 4, unstackable = 64; a bundle weighs 4 + its own contents; bee nest/beehive with bees = 64; shulker boxes cannot be stored; at most 16 empty bundles inside one bundle.
- **NBT**: root/tag `Items` list of ItemStack compounds, newest stack first. Storing merges with a matching existing stack (except bundles, which are stored as separate entries); removal takes the first entry.
- **Right-click interaction** (1.20.1 semantics):
  - cursor bundle + right-click empty slot: take one stored stack out into the slot;
  - cursor bundle + right-click item slot: store as many items as fit (shulker boxes rejected, click consumed);
  - empty cursor + right-click bundle in slot: take one stored stack onto the cursor;
  - item on cursor + right-click bundle in slot: store items into the bundle;
  - cursor bundle + slot bundle: cursor bundle absorbs the slot bundle (1.20.1 precedence);
  - implemented server-authoritatively for survival/regular containers (`BundleClickPacket(windowId, slotId)`) and client-authoritatively for the creative screen (see r3 above).
- **Handheld use**: right-clicking while aiming at a dropped item entity absorbs it into the held bundle (up to capacity; ray trace 4.5 blocks, not through solid blocks; the click is consumed without dumping if nothing fits). Right-clicking air (no dropped item targeted) **tosses all stored contents slightly forward** (about one block ahead, small random spread; server-side; sound `ITEM_BUCKET_EMPTY`) and clears `Items`.
- **Bar**: blue-purple capacity bar (0x6666FF) under the item icon, width `min(1 + 12*weight/64, 13)` of 13, hidden when empty (implemented with Forge 1.16.5's `showDurabilityBar` / `getDurabilityForDisplay` / `getRGBDurabilityForDisplay` hooks).
- **Tooltip**: self-drawn by cancelling `RenderTooltipEvent.Pre`. Vanilla background + title + separator-free layout + 1.20.1 sprite UVs: SLOT(0,0,18,20), BLOCKED_SLOT(0,40,18,20), BORDER_VERTICAL(0,18,1,20), BORDER_HORIZONTAL_TOP(0,20,18,1), BORDER_HORIZONTAL_BOTTOM(0,60,18,1), BORDER_CORNER_TOP(0,20,1,1), BORDER_CORNER_BOTTOM(0,60,1,1) on `textures/gui/container/bundle.png` (128x128). Grid `gridX = max(2, ceil(sqrt(n+1)))`, `gridY = ceil((n+1)/gridX)` (≤3 stacks = 2 columns; 1 stack = 2x1). Item icons + counts + durability bars, first-slot 50% white highlight, X blocked slots when weight >= 64, blue creative-tab source line ("工具与实用物品" / "Tools & Utilities") shown everywhere except hovering a creative-grid slot on a category tab, gray `x/64`.
- **Creative tab**: registered with `ItemGroup.TOOLS`; `fillItemGroup` inserts the bundle right after the fire charge (the 1.20.1 position) and lists it in the search tab. No Mixin. `zh_cn`/`en_us` language files override `itemGroup.tools` to "工具与实用物品" / "Tools & Utilities".
- **Recipes** (1.16.5 shaped JSON + recipe advancements):
  - `bundlemod:bundle_classic`: 2 string + 6 rabbit hide (`-#-` / `# #` / `###`);
  - `bundlemod:bundle_modern`: 1 string + 1 leather (vertical `-` / `#`).
- **Persistence**: contents persist in item NBT. When a dropped bundle entity despawns (`ItemExpireEvent`), its contents are dropped first.

## Known differences from 1.20.1

- No bundle sound events in 1.16.5: `ENTITY_ITEM_PICKUP` for insert/remove, `ITEM_BUCKET_EMPTY` for dropping all contents.
- Destruction of a dropped bundle by lava/fire/cactus does not drop its contents (only age-based despawn does).
- The tooltip fully replaces the bundle tooltip, so extra tooltip lines added by other mods are not shown.
- In languages other than `zh_cn`/`en_us` the blue source line shows the localized vanilla 1.16.5 tab name ("Tools"/"工具" etc.).
- A server-only install shows the item, slots and entities but not the custom tooltip (dual-side install recommended).
- Creative-screen interactions are client-authoritative (the client mirrors changed real slots via the vanilla creative slots packet) because 1.16.5's creative inventory uses client-side virtual slots; regular containers and the survival inventory are server-authoritative.

## Verification performed

- `gradle clean build` (Gradle 8.8, Java 17 runtime, Java 8 toolchain) succeeds. Final jar: 22 entries, 8 classes, no test classes, no `BundleCreativeSyncPacket`.
- Reobfuscation checked with `javap`: `func_150895_a` (fillItemGroup), `func_77659_a` (onItemRightClick), `func_77624_a` (addInformation), Forge hooks `showDurabilityBar`/`getDurabilityForDisplay`/`getRGBDurabilityForDisplay` kept unmangled.
- Creative click bytecode checked: `Slot.func_75215_d` (putStack), `PlayerInventory.func_70437_b` (setItemStack, client cursor only), `PlayerContainer.func_75142_b` (detectAndSendChanges), `ItemStack.func_77989_b` (areItemStacksEqual); no calls to the removed creative sync packet.
- Tooltip bytecode checked: `FontRenderer.func_238405_a_` (drawStringWithShadow) called 3 times (title, blue source line, capacity line); `GuiUtils.drawGradientRect` called 9 times (vanilla background/border structure).
- Dedicated-server runtime self-test from r1 (temporary test class removed before delivery): 51 PASS / 2 FAIL, with both failures caused by the test script itself (`ItemGroup.fill` is stripped on dedicated servers; wrong NBT path in an assertion). A dedicated-server startup crash caused by a client lambda in the common mod class (`ClientWorld` in a method signature rejected by Forge's runtime dist cleaner) was found and fixed by moving client setup into `ClientSetup`. The r3/r4 changes touch client-side interaction code (plus the bundle item's use logic for handheld pickup/dump-at-feet); the server path (`BundleClickPacket` + `handleServerBundleClick`) is otherwise unchanged.
- Final client test (r4, 1.16.5 dev client, user-driven): after the mouse-release fix, several right-clicks in a row on inventory/hotbar stacks (creative category tabs and Inventory tab) kept the bundle on the cursor every time (tick diagnostics: cursor=bundle, clicked slot=air for all 20 watched ticks); the item count was stored into the bundle. The previous r3 creative duplication and cursor-placement reports were confirmed fixed by the user; handheld pickup and dump-at-feet were also exercised by the user. The diagnostic logging/watch code used during debugging was removed before the final build.

## Build

Requires Gradle 8.8, JDK 17 (Gradle runtime) and a JDK 8 toolchain (the project targets Java 8
for Minecraft 1.16.5; Gradle can auto-detect a local JDK 8 — e.g. list it in
`org.gradle.java.installations.paths` in `~/.gradle/gradle.properties`). The first build
downloads ForgeGradle, Forge 36.2.42 and Minecraft 1.16.5 artifacts plus snapshot mappings, so
an internet connection is required.

```bash
cd BundleMod1165
gradle --no-daemon --console=plain clean build
```

Output: `build/libs/bundlemod-1.0.0.jar` (1.16.5 Forge). Note: the `mods.toml` inside the jar
is generated from `gradle.properties` (`mod_license=MIT`).
