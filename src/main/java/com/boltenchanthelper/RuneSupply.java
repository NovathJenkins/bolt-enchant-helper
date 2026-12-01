package com.boltenchanthelper;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Counts runes using the same live game script as the spellbook. This includes
 * carried pouches, combination runes and equipped sources without maintaining
 * a second, inevitably outdated list of item effects.
 */
@Singleton
public final class RuneSupply
{
    public static final int INFINITE = Integer.MAX_VALUE;
    public static final int UNKNOWN = -1;

    // magic_runecount(obj rune, obj weapon, obj shield) -> int.
    // Verified against the current cache and magic_spellbook_tooltip (2623).
    private static final int MAGIC_RUNECOUNT = 19;
    private static final Logger LOG = LoggerFactory.getLogger(RuneSupply.class);

    private final Client client;
    private volatile Map<Integer, Integer> counts = Collections.emptyMap();
    private boolean refreshing;
    private boolean warned;

    @Inject
    public RuneSupply(Client client)
    {
        this.client = client;
    }

    /** Returns a cached count; UNKNOWN is rendered as '?' rather than zero. */
    public int count(int runeItemId)
    {
        return counts.getOrDefault(runeItemId, UNKNOWN);
    }

    public void clear()
    {
        counts = Collections.emptyMap();
    }

    /**
     * Call from ClientTick or PostClientTick, never from a script event or rendering.
     * Running another script during a script event would corrupt the VM state.
     */
    public void refresh(Set<Integer> runeItemIds)
    {
        if (!client.isClientThread())
        {
            throw new IllegalStateException("Rune counts must refresh on the client thread");
        }
        if (refreshing)
        {
            return;
        }
        if (client.getGameState() != GameState.LOGGED_IN || runeItemIds.isEmpty())
        {
            clear();
            return;
        }

        ItemContainer equipment = client.getItemContainer(InventoryID.EQUIPMENT);
        int weapon = equippedItem(equipment, EquipmentInventorySlot.WEAPON);
        int shield = equippedItem(equipment, EquipmentInventorySlot.SHIELD);
        Map<Integer, Integer> updated = new HashMap<>();

        // Other plugins may inspect a previous script's result. Preserve it.
        int intSize = client.getIntStackSize();
        int objectSize = client.getObjectStackSize();
        int[] priorInts = Arrays.copyOf(client.getIntStack(), intSize);
        Object[] priorObjects = Arrays.copyOf(client.getObjectStack(), objectSize);
        refreshing = true;
        try
        {
            for (int runeId : runeItemIds)
            {
                int amount = UNKNOWN;
                try
                {
                    // Missing scripts must not accidentally reuse a stale result.
                    client.setIntStackSize(0);
                    client.runScript(MAGIC_RUNECOUNT, runeId, weapon, shield);
                    if (client.getIntStackSize() == 1 && client.getIntStack()[0] >= 0)
                    {
                        amount = client.getIntStack()[0];
                    }
                    else
                    {
                        warnOnce(null);
                    }
                }
                catch (RuntimeException ex)
                {
                    warnOnce(ex);
                }
                updated.put(runeId, amount);
            }
            counts = Collections.unmodifiableMap(updated);
        }
        finally
        {
            System.arraycopy(priorInts, 0, client.getIntStack(), 0, intSize);
            System.arraycopy(priorObjects, 0, client.getObjectStack(), 0, objectSize);
            client.setIntStackSize(intSize);
            client.setObjectStackSize(objectSize);
            refreshing = false;
        }
    }

    private static int equippedItem(ItemContainer equipment, EquipmentInventorySlot slot)
    {
        Item item = equipment == null ? null : equipment.getItem(slot.getSlotIdx());
        return item == null ? -1 : item.getId();
    }

    private void warnOnce(RuntimeException exception)
    {
        if (!warned)
        {
            warned = true;
            LOG.warn("Bolt Enchant Helper could not read the game's rune count; displaying '?'", exception);
        }
    }
}
