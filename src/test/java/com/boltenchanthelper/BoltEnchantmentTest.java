package com.boltenchanthelper;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class BoltEnchantmentTest
{
	@Test
	public void inventoryVariantsShareTheCorrectSpell()
	{
		assertItems(BoltEnchantment.OPAL, 879, 21955);
		assertItems(BoltEnchantment.SAPPHIRE, 9337, 21963);
		assertItems(BoltEnchantment.JADE, 9335, 21957);
		assertItems(BoltEnchantment.PEARL, 880, 21959);
		assertItems(BoltEnchantment.EMERALD, 9338, 21965);
		assertItems(BoltEnchantment.TOPAZ, 9336, 21961);
		assertItems(BoltEnchantment.RUBY, 9339, 21967);
		assertItems(BoltEnchantment.DIAMOND, 9340, 21969, 34690);
		assertItems(BoltEnchantment.DRAGONSTONE, 9341, 21971);
		assertItems(BoltEnchantment.ONYX, 9342, 21973, 34702);
		assertEquals("Diamond ascension bolts", BoltEnchantment.DIAMOND.getVariantName(34690));
		assertEquals("Onyx ascension bolts", BoltEnchantment.ONYX.getVariantName(34702));
	}

	@Test
	public void rejectsEnchantedUnfinishedUntippedNotedAndStackModelItems()
	{
		// Enchanted regular/dragon/ascension; untipped bolts; gem tips; unfinished bolts;
		// reserved noted IDs and cache count-object definitions are not inventory inputs.
		int[] nonInputs = {
			9236, 9237, 9238, 9239, 9240, 9241, 9242, 9243, 9244, 9245,
			21932, 21934, 21936, 21938, 21940, 21942, 21944, 21946, 21948, 21950,
			34696, 34708, 34684, 21905, 9144, 9192, 9194, 9379, 9380,
			21956, 21958, 21960, 21962, 21964, 21966, 21968, 21970, 21972, 21974,
			34691, 34703, 34692, 34693, 34694, 34695, 34704, 34705, 34706, 34707,
			-1, 0
		};
		for (int itemId : nonInputs)
		{
			assertNull("Must not offer enchantment for item " + itemId,
				BoltEnchantment.forItemId(itemId));
		}
	}

	@Test
	public void costsMatchWikiSpellTablePerTenBolts()
	{
		// Independent fixtures transcribed from the full Wiki spell table; see docs/mechanics.md.
		assertCost(BoltEnchantment.OPAL, 4, 556, 2, 564, 1);
		assertCost(BoltEnchantment.SAPPHIRE, 7, 555, 1, 558, 1, 564, 1);
		assertCost(BoltEnchantment.JADE, 14, 557, 2, 564, 1);
		assertCost(BoltEnchantment.PEARL, 24, 555, 2, 564, 1);
		assertCost(BoltEnchantment.EMERALD, 27, 556, 3, 561, 1, 564, 1);
		assertCost(BoltEnchantment.TOPAZ, 29, 554, 2, 564, 1);
		assertCost(BoltEnchantment.RUBY, 49, 554, 5, 565, 1, 564, 1);
		assertCost(BoltEnchantment.DIAMOND, 57, 557, 10, 563, 2, 564, 1);
		assertCost(BoltEnchantment.DRAGONSTONE, 68, 557, 15, 566, 1, 564, 1);
		assertCost(BoltEnchantment.ONYX, 87, 554, 20, 560, 1, 564, 1);
		assertEquals(10, BoltEnchantment.BOLTS_PER_CAST);
	}

	private static void assertItems(BoltEnchantment expected, int... itemIds)
	{
		assertEquals(itemIds.length, expected.getVariants().size());
		for (int itemId : itemIds)
		{
			assertSame("Incorrect family for item " + itemId, expected, BoltEnchantment.forItemId(itemId));
		}
	}

	private static void assertCost(BoltEnchantment spell, int level, int... runeAndAmount)
	{
		Map<Integer, Integer> expected = new LinkedHashMap<>();
		for (int i = 0; i < runeAndAmount.length; i += 2)
		{
			expected.put(runeAndAmount[i], runeAndAmount[i + 1]);
		}
		Map<Integer, Integer> actual = new LinkedHashMap<>();
		for (BoltEnchantment.RuneCost cost : spell.getRuneCosts())
		{
			actual.put(cost.getItemId(), cost.getQuantity());
		}
		assertEquals(spell + " level", level, spell.getMagicLevel());
		assertEquals(spell + " rune cost", expected, actual);
	}
}
