package com.boltenchanthelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import net.runelite.api.Item;

/** Immutable, inventory-only rows; bolt material changes the icon, never the spell cost. */
public final class TooltipModel
{
    private final List<Row> inventoryRows;
    private final List<Row> allRows;
    private final boolean showAll;

    private TooltipModel(List<Row> inventoryRows, List<Row> allRows, boolean showAll)
    {
        this.inventoryRows = Collections.unmodifiableList(inventoryRows);
        this.allRows = Collections.unmodifiableList(allRows);
        this.showAll = showAll;
    }

    public static TooltipModel create(Item[] inventory, boolean showAll, IntUnaryOperator available)
    {
        Map<BoltEnchantment, Set<Integer>> carried = new EnumMap<>(BoltEnchantment.class);
        if (inventory != null)
        {
            for (Item item : inventory)
            {
                if (item == null || item.getQuantity() <= 0)
                {
                    continue;
                }
                BoltEnchantment enchantment = BoltEnchantment.forItemId(item.getId());
                if (enchantment != null)
                {
                    carried.computeIfAbsent(enchantment, key -> new HashSet<>()).add(item.getId());
                }
            }
        }

        List<Row> inventoryRows = new ArrayList<>();
        List<Row> allRows = new ArrayList<>();
        for (BoltEnchantment enchantment : BoltEnchantment.values())
        {
            Set<Integer> ids = carried.get(enchantment);
            if (ids != null)
            {
                List<Integer> icons = new ArrayList<>();
                for (int id : enchantment.getItemIds())
                {
                    if (ids.contains(id))
                    {
                        icons.add(id);
                    }
                }
                inventoryRows.add(new Row(enchantment, icons, available));
            }
            if (showAll)
            {
                // The reference list always uses just the regular variant, once per gem.
                allRows.add(new Row(enchantment,
                    Collections.singletonList(enchantment.getItemIds()[0]), available));
            }
        }
        return new TooltipModel(inventoryRows, allRows, showAll);
    }

    public Set<Integer> getRuneIds()
    {
        Set<Integer> ids = new HashSet<>();
        for (Row row : inventoryRows)
        {
            row.enchantment.getRuneCosts().forEach(cost -> ids.add(cost.getItemId()));
        }
        for (Row row : allRows)
        {
            row.enchantment.getRuneCosts().forEach(cost -> ids.add(cost.getItemId()));
        }
        return ids;
    }

    public List<Row> getInventoryRows() { return inventoryRows; }
    public List<Row> getAllRows() { return allRows; }
    public boolean isShowAll() { return showAll; }

    @Override
    public boolean equals(Object other)
    {
        if (this == other) { return true; }
        if (!(other instanceof TooltipModel)) { return false; }
        TooltipModel model = (TooltipModel) other;
        return showAll == model.showAll && inventoryRows.equals(model.inventoryRows) && allRows.equals(model.allRows);
    }

    @Override
    public int hashCode() { return Objects.hash(inventoryRows, allRows, showAll); }

    public static final class Row
    {
        private final BoltEnchantment enchantment;
        private final List<Integer> iconIds;
        private final Map<Integer, Integer> available;

        private Row(BoltEnchantment enchantment, List<Integer> iconIds, IntUnaryOperator counts)
        {
            this.enchantment = enchantment;
            this.iconIds = Collections.unmodifiableList(new ArrayList<>(iconIds));
            Map<Integer, Integer> snapshot = new HashMap<>();
            enchantment.getRuneCosts().forEach(cost -> snapshot.put(cost.getItemId(), counts.applyAsInt(cost.getItemId())));
            this.available = Collections.unmodifiableMap(snapshot);
        }

        public BoltEnchantment getEnchantment() { return enchantment; }
        public List<Integer> getIconIds() { return iconIds; }
        public int getAvailable(int runeId) { return available.getOrDefault(runeId, RuneSupply.UNKNOWN); }

        @Override
        public boolean equals(Object other)
        {
            if (this == other) { return true; }
            if (!(other instanceof Row)) { return false; }
            Row row = (Row) other;
            return enchantment == row.enchantment && iconIds.equals(row.iconIds) && available.equals(row.available);
        }

        @Override
        public int hashCode() { return Objects.hash(enchantment, iconIds, available); }
    }
}
