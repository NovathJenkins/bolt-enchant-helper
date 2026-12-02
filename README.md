# Bolt Enchant Helper

![Enchant Crossbow Bolt spell icon](icon.png)

A standalone RuneLite plugin that adds native-style rune requirements beneath the **Crossbow Bolt Enchantments** spell tooltip on the standard spellbook.

## Behavior

- By default, only unenchanted, gem-tipped bolts in your **inventory** appear.
- Each gem gets one cost row. Regular, dragon, and ascension variants share that row's rune requirements; the carried variants determine the bolt icons.
- Rune icons show **available / required per cast**, with green/red counts and the game's `*` indicator for an equipped unlimited supply. One cast enchants up to ten bolts.
- Available counts come from the game's own rune-counting script, including carried rune pouches, combination runes, and equipped rune sources.
- **Show all enchantments** is off by default. Enabling it appends all ten enchantments, once each, using only regular bolt icons.
- Long lists scroll with the mouse wheel while the cursor stays over the enchant spell. The tooltip shows a scroll hint when necessary.
- Already enchanted bolts, untipped bolts, unfinished bolts, noted items, bank contents, and equipped ammunition do not populate the inventory list.
- The plugin changes only the tooltip. Casting remains the normal game interaction.

Supports all ten regular and dragon gem families, plus diamond and onyx ascension bolts. See [mechanics and sources](docs/mechanics.md).

## Installation

Search **Bolt Enchant Helper** in RuneLite's Plugin Hub and install it there. The initial submission was [approved and merged](https://github.com/runelite/plugin-hub/pull/21687).

Enable **Bolt Enchant Helper** in the plugin settings, then hover Crossbow Bolt Enchantments with unenchanted tipped bolts in your inventory. For development, use the build instructions below. Copying a JAR into a normal RuneLite installation does not install the plugin.

For development client login with a Jagex Account, follow RuneLite's [instructions](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts). No account credentials are bundled here.

## Build from source

Use a JDK 11–21 and the included Gradle wrapper:

```powershell
.\gradlew.bat test shadowJar
.\gradlew.bat run
```

The default dependency is RuneLite `latest.release`. For the version used for the initial build:

```powershell
.\gradlew.bat -PruneLiteVersion=1.13.9 test shadowJar
```

The development launcher is `build/libs/bolt-enchant-helper-0.1.0-all.jar`. After building, Windows users can also double-click **Launch Bolt Enchant Helper.cmd**; it uses the Java runtime supplied with RuneLite. The source project and Java package are standalone.

## In-game acceptance checks

1. Carry diamond dragon bolts and Earth/Law/Cosmic runes. Hover the enchant spell: the dragon icon should accompany costs of 10 Earth, 2 Law, and 1 Cosmic.
2. Swap to regular or ascension diamond bolts: the icon should change and the costs should stay identical. Carry multiple variants together: one shared diamond cost row should show their icons.
3. Add a second gem family, then remove or enchant it: its row should appear and disappear with inventory changes.
4. Move runes into a carried rune pouch, equip a supplying staff, and try combination runes. Counts should agree with the game. Remove supplies: insufficient counts should turn red.
5. Enable Show all enchantments: the appended list should contain exactly ten regular bolt icons. Scroll while hovering the spell to see the bottom entries.
6. Check an empty inventory, resize modes, RuneLite spell reordering, another spell's tooltip, and disabling the plugin while hovering.

Initial validation on 2026-12-01: **28 tests passed** against RuneLite **1.13.9**; both JARs built successfully. The packaged launcher also passed a `--help` smoke check using the installed RuneLite Java 11 runtime. The user subsequently tested the development client in game and reported that it was working well.

Automated tests cover the data, inventory selection, rune-query integration, and tooltip state/layout. The user report confirms basic in-game behavior; it does not establish that every pouch, equipment, resize, or scrolling scenario above has been exercised.

The listing icon is the original Enchant Crossbow Bolt spell sprite (game cache sprite 358), exported at its native 24×24 size with transparency. RuneScape artwork is © Jagex Ltd; the repository's BSD license applies to the plugin code.
