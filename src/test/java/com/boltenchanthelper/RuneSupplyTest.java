package com.boltenchanthelper;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import org.junit.Test;
import static org.junit.Assert.*;

public class RuneSupplyTest
{
    @Test
    public void usesNativeCountsAndPassesActualEquippedSources()
    {
        FakeClient fake = new FakeClient();
        fake.weapon = 1387;
        fake.shield = 20714;
        fake.results.put(554, Integer.MAX_VALUE);
        fake.results.put(564, 137);
        RuneSupply supply = new RuneSupply(fake.client);

        supply.refresh(ids(554, 564));

        assertEquals(RuneSupply.INFINITE, supply.count(554));
        assertEquals(137, supply.count(564));
        assertEquals(RuneSupply.UNKNOWN, supply.count(555));
        assertArrayEquals(new Object[]{19, 554, 1387, 20714}, fake.invocations.get(0));
        assertArrayEquals(new Object[]{19, 564, 1387, 20714}, fake.invocations.get(1));
    }

    @Test
    public void refreshReplacesPriorCountsAndRepresentsNoEquipmentAsMinusOne()
    {
        FakeClient fake = new FakeClient();
        fake.results.put(554, 50);
        fake.results.put(564, 1);
        RuneSupply supply = new RuneSupply(fake.client);
        supply.refresh(ids(554, 564));

        fake.results.put(564, 0);
        supply.refresh(ids(564));

        assertEquals(0, supply.count(564));
        assertEquals(RuneSupply.UNKNOWN, supply.count(554));
        assertArrayEquals(new Object[]{19, 564, -1, -1}, fake.invocations.get(2));
    }

    @Test
    public void preservesTheExistingInterpreterResult()
    {
        FakeClient fake = new FakeClient();
        fake.stack[0] = 73;
        fake.stack[1] = 91;
        fake.stackSize = 2;
        fake.objects[0] = "previous result";
        fake.objectSize = 1;
        fake.results.put(564, 5);

        new RuneSupply(fake.client).refresh(ids(564));

        assertEquals(2, fake.stackSize);
        assertArrayEquals(new int[]{73, 91}, Arrays.copyOf(fake.stack, 2));
        assertEquals(1, fake.objectSize);
        assertEquals("previous result", fake.objects[0]);
    }

    @Test
    public void failedOrMissingScriptsCannotDisplayAnOldCount()
    {
        FakeClient fake = new FakeClient();
        fake.stack[0] = 999;
        fake.stackSize = 1;
        fake.results.put(554, 20);
        RuneSupply supply = new RuneSupply(fake.client);
        supply.refresh(ids(554));
        assertEquals(20, supply.count(554));

        fake.missing = true;
        supply.refresh(ids(554));
        assertEquals(RuneSupply.UNKNOWN, supply.count(554));
        assertEquals(999, fake.stack[0]);

        fake.missing = false;
        fake.fail = true;
        supply.refresh(ids(554));
        assertEquals(RuneSupply.UNKNOWN, supply.count(554));
        assertEquals(999, fake.stack[0]);
        assertEquals(1, fake.stackSize);
    }

    @Test
    public void malformedResultsAreUnknown()
    {
        FakeClient fake = new FakeClient();
        fake.results.put(564, -123);
        RuneSupply supply = new RuneSupply(fake.client);
        supply.refresh(ids(564));
        assertEquals(RuneSupply.UNKNOWN, supply.count(564));

        fake.results.put(564, 30);
        fake.returnSize = 2;
        supply.refresh(ids(564));
        assertEquals(RuneSupply.UNKNOWN, supply.count(564));
    }

    @Test
    public void logoutAndClearDropCachedCountsWithoutExecutingScripts()
    {
        FakeClient fake = new FakeClient();
        fake.results.put(564, 7);
        RuneSupply supply = new RuneSupply(fake.client);
        supply.refresh(ids(564));
        fake.state = GameState.LOGIN_SCREEN;
        supply.refresh(ids(564));
        assertEquals(RuneSupply.UNKNOWN, supply.count(564));
        assertEquals(1, fake.invocations.size());

        fake.state = GameState.LOGGED_IN;
        supply.refresh(ids(564));
        supply.clear();
        assertEquals(RuneSupply.UNKNOWN, supply.count(564));
    }

    @Test(expected = IllegalStateException.class)
    public void refusesToRunOutsideTheClientThread()
    {
        FakeClient fake = new FakeClient();
        fake.clientThread = false;
        new RuneSupply(fake.client).refresh(ids(564));
    }

    private static LinkedHashSet<Integer> ids(Integer... ids)
    {
        return new LinkedHashSet<>(Arrays.asList(ids));
    }

    private static final class FakeClient
    {
        private final int[] stack = new int[100];
        private final Object[] objects = new Object[100];
        private int stackSize;
        private int objectSize;
        private int weapon = -1;
        private int shield = -1;
        private boolean clientThread = true;
        private boolean missing;
        private boolean fail;
        private int returnSize = 1;
        private GameState state = GameState.LOGGED_IN;
        private final Map<Integer, Integer> results = new HashMap<>();
        private final List<Object[]> invocations = new ArrayList<>();
        private final ItemContainer equipment = (ItemContainer) Proxy.newProxyInstance(
            ItemContainer.class.getClassLoader(), new Class<?>[]{ItemContainer.class},
            (proxy, method, args) ->
            {
                if (method.getName().equals("getItem"))
                {
                    int slot = (Integer) args[0];
                    int id = slot == 3 ? weapon : slot == 5 ? shield : -1;
                    return id < 0 ? null : new Item(id, 1);
                }
                throw new UnsupportedOperationException(method.getName());
            });
        private final Client client = (Client) Proxy.newProxyInstance(
            Client.class.getClassLoader(), new Class<?>[]{Client.class},
            (proxy, method, args) ->
            {
                switch (method.getName())
                {
                    case "isClientThread": return clientThread;
                    case "getGameState": return state;
                    case "getItemContainer": return equipment;
                    case "getIntStack": return stack;
                    case "getIntStackSize": return stackSize;
                    case "setIntStackSize": stackSize = (Integer) args[0]; return null;
                    case "getObjectStack": return objects;
                    case "getObjectStackSize": return objectSize;
                    case "setObjectStackSize": objectSize = (Integer) args[0]; return null;
                    case "runScript":
                        Object[] scriptArgs = (Object[]) args[0];
                        invocations.add(scriptArgs.clone());
                        if (fail) { throw new IllegalStateException("script unavailable"); }
                        if (missing) { return null; }
                        stack[0] = results.getOrDefault((Integer) scriptArgs[1], 0);
                        stackSize = returnSize;
                        objectSize = 0;
                        objects[0] = null;
                        return null;
                    default: throw new UnsupportedOperationException(method.getName());
                }
            });
    }
}
