package com.boltenchanthelper;

import java.util.Arrays;
import java.util.Collections;
import net.runelite.api.Item;
import org.junit.Test;
import static org.junit.Assert.*;

public class TooltipModelTest
{
    @Test
    public void inventoryUsesActualVariantsButOneCostRowPerGem()
    {
        TooltipModel model = TooltipModel.create(new Item[] {
            new Item(21969, 100), new Item(34690, 10), new Item(9340, 50), new Item(21967, 2)
        }, false, rune -> 42);
        assertEquals(2, model.getInventoryRows().size());
        assertEquals(BoltEnchantment.RUBY, model.getInventoryRows().get(0).getEnchantment());
        assertEquals(Collections.singletonList(21967), model.getInventoryRows().get(0).getIconIds());
        assertEquals(Arrays.asList(9340, 21969, 34690), model.getInventoryRows().get(1).getIconIds());
        assertTrue(model.getAllRows().isEmpty());
    }

    @Test
    public void fullListUsesExactlyTenRegularIconsEvenWithAscensionInventory()
    {
        TooltipModel model = TooltipModel.create(new Item[] {new Item(34702, 99)}, true, rune -> 0);
        assertEquals(Collections.singletonList(34702), model.getInventoryRows().get(0).getIconIds());
        assertEquals(10, model.getAllRows().size());
        int[] regularIds = {879, 9337, 9335, 880, 9338, 9336, 9339, 9340, 9341, 9342};
        for (int i = 0; i < regularIds.length; ++i)
        {
            assertEquals(Collections.singletonList(regularIds[i]), model.getAllRows().get(i).getIconIds());
        }
    }

    @Test
    public void excludesNotedEnchantedUnfinishedMissingAndZeroQuantityItems()
    {
        TooltipModel model = TooltipModel.create(new Item[] {
            null, new Item(-1, 0), new Item(9340, 0), new Item(9340, -1),
            new Item(9340 + 1, 0), new Item(9243, 100), new Item(21946, 50),
            new Item(9343, 20), new Item(34696, 20), new Item(34708, 20)
        }, false, rune -> 100);
        assertTrue(model.getInventoryRows().isEmpty());
        assertTrue(model.getRuneIds().isEmpty());
        assertTrue(TooltipModel.create(null, false, rune -> 0).getInventoryRows().isEmpty());
    }

    @Test
    public void countsAreASnapshotAndOnlyRequiredRuneIdsAreQueried()
    {
        java.util.Set<Integer> queried = new java.util.HashSet<>();
        TooltipModel model = TooltipModel.create(new Item[] {new Item(9340, 1)}, false, rune -> {
            queried.add(rune);
            return rune == 557 ? RuneSupply.INFINITE : 0;
        });
        assertEquals(new java.util.HashSet<>(Arrays.asList(557, 563, 564)), queried);
        assertEquals(queried, model.getRuneIds());
        assertEquals(RuneSupply.INFINITE, model.getInventoryRows().get(0).getAvailable(557));
        assertEquals(0, model.getInventoryRows().get(0).getAvailable(563));
    }

    @Test
    public void referenceListDefaultsOff()
    {
        assertFalse(new BoltEnchantHelperConfig() {}.showAllEnchantments());
    }
}
