package com.boltenchanthelper;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Standard-spellbook bolt enchantments, ordered by required Magic level.
 * Item IDs identify actual unenchanted inventory items, never noted items,
 * enchanted outputs, unfinished bolts, or the cache's stack-model variants.
 * See docs/mechanics.md for the source of the spell costs and item IDs.
 */
public enum BoltEnchantment
{
	OPAL("Opal", 4, variants("Opal", 879, 21955),
		rune(556, "Air", 2), rune(564, "Cosmic", 1)),
	SAPPHIRE("Sapphire", 7, variants("Sapphire", 9337, 21963),
		rune(555, "Water", 1), rune(558, "Mind", 1), rune(564, "Cosmic", 1)),
	JADE("Jade", 14, variants("Jade", 9335, 21957),
		rune(557, "Earth", 2), rune(564, "Cosmic", 1)),
	PEARL("Pearl", 24, variants("Pearl", 880, 21959),
		rune(555, "Water", 2), rune(564, "Cosmic", 1)),
	EMERALD("Emerald", 27, variants("Emerald", 9338, 21965),
		rune(556, "Air", 3), rune(561, "Nature", 1), rune(564, "Cosmic", 1)),
	TOPAZ("Topaz", 29, variants("Topaz", 9336, 21961),
		rune(554, "Fire", 2), rune(564, "Cosmic", 1)),
	RUBY("Ruby", 49, variants("Ruby", 9339, 21967),
		rune(554, "Fire", 5), rune(565, "Blood", 1), rune(564, "Cosmic", 1)),
	DIAMOND("Diamond", 57, variants("Diamond", 9340, 21969, 34690),
		rune(557, "Earth", 10), rune(563, "Law", 2), rune(564, "Cosmic", 1)),
	DRAGONSTONE("Dragonstone", 68, variants("Dragonstone", 9341, 21971),
		rune(557, "Earth", 15), rune(566, "Soul", 1), rune(564, "Cosmic", 1)),
	ONYX("Onyx", 87, variants("Onyx", 9342, 21973, 34702),
		rune(554, "Fire", 20), rune(560, "Death", 1), rune(564, "Cosmic", 1));

	public static final int BOLTS_PER_CAST = 10;

	private static final Map<Integer, BoltEnchantment> BY_ITEM_ID;

	static
	{
		Map<Integer, BoltEnchantment> byItemId = new HashMap<>();
		for (BoltEnchantment enchantment : values())
		{
			for (int itemId : enchantment.variants.keySet())
			{
				if (byItemId.put(itemId, enchantment) != null)
				{
					throw new IllegalStateException("Duplicate bolt item ID: " + itemId);
				}
			}
		}
		BY_ITEM_ID = Collections.unmodifiableMap(byItemId);
	}

	private final String displayName;
	private final int magicLevel;
	private final Map<Integer, String> variants;
	private final List<RuneCost> runeCosts;

	BoltEnchantment(String displayName, int magicLevel, Map<Integer, String> variants,
		RuneCost... runeCosts)
	{
		this.displayName = displayName;
		this.magicLevel = magicLevel;
		this.variants = variants;
		this.runeCosts = Collections.unmodifiableList(Arrays.asList(runeCosts));
	}

	public String getDisplayName()
	{
		return displayName;
	}

	public int getMagicLevel()
	{
		return magicLevel;
	}

	/** Rune requirements for one cast, regardless of which bolt variant is used. */
	public List<RuneCost> getRuneCosts()
	{
		return runeCosts;
	}

	/** Immutable inventory item ID to full item name map, in regular/dragon/ascension order. */
	public Map<Integer, String> getVariants()
	{
		return variants;
	}

	public int[] getItemIds()
	{
		return variants.keySet().stream().mapToInt(Integer::intValue).toArray();
	}

	public String getVariantName(int itemId)
	{
		return variants.get(itemId);
	}

	/** Returns null for items that cannot be enchanted, including already enchanted bolts. */
	public static BoltEnchantment forItemId(int itemId)
	{
		return BY_ITEM_ID.get(itemId);
	}

	private static Map<Integer, String> variants(String gem, int regular, int dragon,
		int... ascension)
	{
		Map<Integer, String> variants = new LinkedHashMap<>();
		variants.put(regular, gem + " bolts");
		variants.put(dragon, gem + " dragon bolts");
		for (int itemId : ascension)
		{
			variants.put(itemId, gem + " ascension bolts");
		}
		return Collections.unmodifiableMap(variants);
	}

	private static RuneCost rune(int itemId, String name, int quantity)
	{
		return new RuneCost(itemId, name, quantity);
	}

	public static final class RuneCost
	{
		private final int itemId;
		private final String runeName;
		private final int quantity;

		private RuneCost(int itemId, String runeName, int quantity)
		{
			this.itemId = itemId;
			this.runeName = runeName;
			this.quantity = quantity;
		}

		public int getItemId()
		{
			return itemId;
		}

		public String getRuneName()
		{
			return runeName;
		}

		public int getQuantity()
		{
			return quantity;
		}
	}
}
