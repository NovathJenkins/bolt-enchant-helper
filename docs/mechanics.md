# Bolt enchantment data

Verified 2026-12-01 for the main OSRS game. Each row is one spell family; all listed bolt materials share the same rune cost. Each cast enchants up to ten bolts, including ascension variants. Costs below always include one cosmic rune.

| Spell | Magic | Other runes per cast | Regular ID | Dragon ID | Ascension ID |
| --- | ---: | --- | ---: | ---: | ---: |
| Opal | 4 | 2 air | 879 | 21955 | — |
| Sapphire | 7 | 1 water, 1 mind | 9337 | 21963 | — |
| Jade | 14 | 2 earth | 9335 | 21957 | — |
| Pearl | 24 | 2 water | 880 | 21959 | — |
| Emerald | 27 | 3 air, 1 nature | 9338 | 21965 | — |
| Topaz | 29 | 2 fire | 9336 | 21961 | — |
| Ruby | 49 | 5 fire, 1 blood | 9339 | 21967 | — |
| Diamond | 57 | 10 earth, 2 law | 9340 | 21969 | 34690 |
| Dragonstone | 68 | 15 earth, 1 soul | 9341 | 21971 | — |
| Onyx | 87 | 20 fire, 1 death | 9342 | 21973 | 34702 |

The plugin recognizes these 22 actual unenchanted inventory IDs. It deliberately excludes enchanted bolts, untipped bolts, bolt tips, unfinished bolts, noted IDs, and cache-only stack-model definitions. Equipment and bank contents do not determine which enchantment families appear.

## Evidence

- [OSRS Wiki: Enchant Crossbow Bolt](https://oldschool.runescape.wiki/w/Enchant_Crossbow_Bolt?action=raw): full raw page read; supports levels, rune quantities, ten-bolt batches and the ten spell families. Community-verified game mechanics.
- [OSRS Wiki: Diamond enchantment](https://oldschool.runescape.wiki/w/Enchant_Crossbow_Bolt_%28Diamond%29?action=raw) and [Onyx enchantment](https://oldschool.runescape.wiki/w/Enchant_Crossbow_Bolt_%28Onyx%29?action=raw): full raw pages read; explicitly include ascension bolts in the ten-bolt batch rule.
- [RuneLite generated ItemID source](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/gameval/ItemID.java): source downloaded and relevant definitions read; provides inventory item names and IDs. Implementation evidence for item identity, not independent proof of server-side spell behavior.
- [Diamond ascension bolts](https://oldschool.runescape.wiki/w/Diamond_ascension_bolts?action=raw) and [Onyx ascension bolts](https://oldschool.runescape.wiki/w/Onyx_ascension_bolts?action=raw): full raw pages read; independently corroborate IDs 34690 and 34702. Ascension bolts are present in current OSRS; no RS3 item mapping is used.

Rendered Wiki fetches failed in the web tool; the public `action=raw` pages were successfully fetched and inspected. No revision IDs were captured, so these are access-date checks rather than immutable revision references. No live-game casting test is claimed by the data tests.

## Regression coverage

`BoltEnchantmentTest` checks all 22 input IDs, rejects enchanted and other non-input IDs, and compares the level and rune-cost data to fixtures transcribed from the Wiki table. Inventory filtering, rune availability and presentation have separate tests in the plugin.

## Native integration evidence

The initial build resolves RuneLite 1.13.9. The user's local game cache was inspected read-only on 2026-12-01; the implementation does not modify cache files.

- Current `magic_runecount` script **19** takes three integer arguments: rune item ID, equipped weapon ID, equipped shield ID. Its decoded byte length was 6,825, with 1,176 instructions; SHA-256 `c19c28c5cf1e371fc627392fcc35c2cc6de77cd629a31a463bf7735cbb29c600`. This differs from older one-argument script dumps.
- Current tooltip scripts **2622/2623** take eight integer arguments. The actual tooltip parent and available panel height are obtained from the native mouse-repeat event. The listener source is checked against **218:13**, the standard spellbook's crossbow enchantment button.
- The current signature is corroborated by RuneLite's [MagicSpellbookRedraw script at the inspected commit](https://github.com/runelite/runelite/blob/8fc9548c6bd9b8573b471d862998e6ec0a4fc3c6/runelite-client/src/main/scripts/MagicSpellbookRedraw.rs2asm), which installs the eight-argument mouse-repeat and mouse-leave handlers, including equipped inventory slots 3 and 5.
- Native tooltip children use fonts 494/495, orange title `ff981f`, description `af6a1a`, a translucent black background and brown borders. Rune icons are 35 by 32 pixels, with green/red available/required counts below. The renderer preserves the native title and description and derives their styling from the original widgets.
- Rune queries run at `PostClientTick`, after clientscript execution, never inside a script callback. RuneLite's [ClientTick event documentation](https://github.com/runelite/runelite/blob/8fc9548c6bd9b8573b471d862998e6ec0a4fc3c6/runelite-api/src/main/java/net/runelite/api/events/ClientTick.java) documents that ordering.
- Pouch, combination-rune, and equipped-source rules are delegated to the live native script. A failed/malformed rune query displays `?` rather than a stale or invented count. Tests verify the integration contract; live-game behavior has not been claimed as tested.

Native script IDs and signatures are game implementation details. The event argument shape and tooltip tree are checked before modification; an incompatible update should leave the native tooltip alone. The rune script itself should be rechecked if a future game update changes its signature.
