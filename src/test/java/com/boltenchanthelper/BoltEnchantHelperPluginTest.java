package com.boltenchanthelper;

import java.awt.Rectangle;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Point;
import net.runelite.api.ScriptEvent;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.PostClientTick;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.input.MouseManager;
import org.junit.Test;
import static org.junit.Assert.*;

public class BoltEnchantHelperPluginTest
{
    private static final int TOOLTIP_ID = InterfaceID.MagicSpellbook.TOOLTIP;

    @Test
    public void unrelatedScriptsAndSpellsDoNotActivateThePlugin() throws Exception
    {
        Fixture f = new Fixture();
        f.plugin.onScriptPreFired(f.event(99, f.bolt.widget, f.arguments(1)));
        f.plugin.onScriptPreFired(f.event(2622, f.other.widget, f.arguments(1)));
        f.tick();
        assertNull(field(f.plugin, "hoveredSpell"));
        assertEquals(-1, field(f.plugin, "tooltipId"));
        assertTrue(f.scriptCalls.isEmpty());
        assertSame(f.nativeChildren, f.parent.children);
    }

    @Test
    public void malformedOrNestedHooksAreIgnored() throws Exception
    {
        Fixture f = new Fixture();
        f.plugin.onScriptPreFired(new ScriptPreFired(2622));
        f.plugin.onScriptPreFired(f.event(2622, null, f.arguments(1)));
        f.plugin.onScriptPreFired(f.event(2622, f.bolt.widget, null));
        f.plugin.onScriptPreFired(f.event(2622, f.bolt.widget, new Object[7]));
        f.plugin.onScriptPreFired(f.event(2622, f.bolt.widget, new Object[10]));
        for (int index : new int[]{1, 5, 6})
        {
            Object[] args = f.arguments(1);
            args[index] = "unexpected";
            f.plugin.onScriptPreFired(f.event(2622, f.bolt.widget, args));
        }
        f.tick();
        assertNull(field(f.plugin, "hoveredSpell"));
        assertTrue(f.scriptCalls.isEmpty());
    }

    @Test
    public void capturesEightArgumentHookThenQueriesOnlyAfterScriptCallback() throws Exception
    {
        Fixture f = new Fixture();
        f.hover();
        assertSame(f.bolt.widget, field(f.plugin, "hoveredSpell"));
        assertEquals(TOOLTIP_ID, field(f.plugin, "tooltipId"));
        assertEquals(300, field(f.plugin, "panelHeight"));
        assertTrue("No nested CS2 calls from ScriptPreFired", f.scriptCalls.isEmpty());

        f.tick();

        // Ruby bolts need fire, blood and cosmic runes; no other rune is queried.
        Set<Integer> requested = new HashSet<>();
        for (Object[] call : f.scriptCalls)
        {
            assertEquals(19, call[0]);
            assertEquals(4, call.length);
            requested.add((Integer) call[1]);
        }
        assertEquals(new HashSet<>(Arrays.asList(554, 565, 564)), requested);
        assertTrue(((BoltTooltip) field(f.plugin, "tooltip")).isApplied());
    }

    @Test
    public void noInventoryDoesNotQueryRuneScriptByDefault() throws Exception
    {
        Fixture f = new Fixture();
        f.items = null;
        f.hover();
        f.tick();
        assertTrue(f.scriptCalls.isEmpty());
        assertTrue(((BoltTooltip) field(f.plugin, "tooltip")).isApplied());
    }

    @Test
    public void leavingOrHoveringAnotherSpellRestoresTheNativeTree() throws Exception
    {
        for (boolean anotherSpell : new boolean[]{false, true})
        {
            Fixture f = new Fixture();
            f.hover();
            f.tick();
            int calls = f.scriptCalls.size();
            f.plugin.onScriptPreFired(f.event(2622,
                anotherSpell ? f.other.widget : f.bolt.widget,
                f.arguments(anotherSpell ? 1 : 0)));
            f.tick();
            assertEquals(calls, f.scriptCalls.size());
            assertSame(f.nativeChildren, f.parent.children);
            assertFalse(((BoltTooltip) field(f.plugin, "tooltip")).isApplied());
        }
    }

    @Test
    public void openMenuHiddenSpellAndMouseMovementSuppressUpdates() throws Exception
    {
        for (int condition = 0; condition < 4; condition++)
        {
            Fixture f = new Fixture();
            f.hover();
            f.tick();
            int calls = f.scriptCalls.size();
            if (condition == 0) { f.menuOpen = true; }
            if (condition == 1) { f.bolt.values.put("Hidden", true); }
            if (condition == 2) { f.mouse = new Point(100, 100); }
            if (condition == 3) { f.parentAvailable = false; }
            f.tick();
            assertEquals(calls, f.scriptCalls.size());
            assertSame(f.nativeChildren, f.parent.children);
        }
    }

    @Test
    public void logoutClearsHoverRuneCountsAndScrollState() throws Exception
    {
        Fixture f = new Fixture();
        f.hover();
        f.tick();
        ((AtomicInteger) field(f.plugin, "pendingScroll")).set(4);
        set(f.plugin, "scrollBounds", new Rectangle(0, 0, 20, 20));
        GameStateChanged changed = new GameStateChanged();
        changed.setGameState(GameState.LOGIN_SCREEN);
        f.plugin.onGameStateChanged(changed);

        assertSame(f.nativeChildren, f.parent.children);
        assertNull(field(f.plugin, "hoveredSpell"));
        assertEquals(-1, field(f.plugin, "tooltipId"));
        assertNull(field(f.plugin, "scrollBounds"));
        assertEquals(0, ((AtomicInteger) field(f.plugin, "pendingScroll")).get());
        assertEquals(RuneSupply.UNKNOWN, f.supply.count(564));
    }

    @Test
    public void shutdownUnregistersListenerAndRestoresAppliedTooltip() throws Exception
    {
        Fixture f = new Fixture();
        f.plugin.startUp();
        assertTrue(((List<?>) field(f.mouseManager, "mouseWheelListeners")).contains(f.plugin));
        f.hover();
        f.tick();

        f.plugin.shutDown();

        assertFalse(((List<?>) field(f.mouseManager, "mouseWheelListeners")).contains(f.plugin));
        assertSame(f.nativeChildren, f.parent.children);
        assertNull(field(f.plugin, "hoveredSpell"));
        assertEquals(-1, field(f.plugin, "tooltipId"));
        assertFalse(((BoltTooltip) field(f.plugin, "tooltip")).isApplied());
        assertEquals(RuneSupply.UNKNOWN, f.supply.count(564));
    }

    private static Object field(Object target, String name) throws Exception
    {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void set(Object target, String name, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static final class Fixture
    {
        final FakeWidget bolt = new FakeWidget(InterfaceID.MagicSpellbook.XBOWS_ENCHANT, WidgetType.GRAPHIC);
        final FakeWidget other = new FakeWidget(218 << 16 | 50, WidgetType.GRAPHIC);
        final FakeWidget parent = new FakeWidget(TOOLTIP_ID, WidgetType.LAYER);
        final Widget[] nativeChildren = new Widget[5];
        final List<Object[]> scriptCalls = new ArrayList<>();
        final int[] stack = new int[100];
        final Object[] objectStack = new Object[100];
        int stackSize;
        int objectSize;
        Item[] items = {new Item(9339, 100)};
        Point mouse = new Point(15, 15);
        boolean menuOpen;
        boolean parentAvailable = true;
        final BoltEnchantHelperPlugin plugin = new BoltEnchantHelperPlugin();
        final Client client;
        final RuneSupply supply;
        final MouseManager mouseManager;

        Fixture() throws Exception
        {
            for (int i = 0; i < 5; i++)
            {
                FakeWidget child = new FakeWidget(TOOLTIP_ID, i < 3 ? WidgetType.RECTANGLE : WidgetType.TEXT);
                child.values.put("OriginalWidth", 180);
                child.values.put("OriginalHeight", i == 4 ? 28 : 15);
                child.values.put("Text", i == 3 ? "Crossbow Bolt Enchantments" : "View bolt enchantments");
                nativeChildren[i] = child.widget;
            }
            parent.children = nativeChildren;
            client = (Client) Proxy.newProxyInstance(Client.class.getClassLoader(),
                new Class<?>[]{Client.class}, (proxy, method, args) ->
                {
                    switch (method.getName())
                    {
                        case "isClientThread": return true;
                        case "getGameState": return GameState.LOGGED_IN;
                        case "getWidget": return parentAvailable ? parent.widget : null;
                        case "getMouseCanvasPosition": return mouse;
                        case "isMenuOpen": return menuOpen;
                        case "getItemContainer":
                            if (args[0] != InventoryID.INVENTORY || items == null) { return null; }
                            return Proxy.newProxyInstance(ItemContainer.class.getClassLoader(),
                                new Class<?>[]{ItemContainer.class}, (p, m, a) ->
                                {
                                    if (m.getName().equals("getItems")) { return items; }
                                    throw new UnsupportedOperationException(m.getName());
                                });
                        case "getIntStack": return stack;
                        case "getIntStackSize": return stackSize;
                        case "setIntStackSize": stackSize = (Integer) args[0]; return null;
                        case "getObjectStack": return objectStack;
                        case "getObjectStackSize": return objectSize;
                        case "setObjectStackSize": objectSize = (Integer) args[0]; return null;
                        case "runScript":
                            scriptCalls.add(((Object[]) args[0]).clone());
                            stack[0] = 100;
                            stackSize = 1;
                            return null;
                        default: throw new UnsupportedOperationException(method.getName());
                    }
                });
            supply = new RuneSupply(client);
            ClientThread clientThread = new ClientThread();
            set(clientThread, "client", client);
            Constructor<MouseManager> constructor = MouseManager.class.getDeclaredConstructor(RuneLiteConfig.class);
            constructor.setAccessible(true);
            mouseManager = constructor.newInstance((Object) null);
            set(plugin, "client", client);
            set(plugin, "clientThread", clientThread);
            set(plugin, "mouseManager", mouseManager);
            set(plugin, "runeSupply", supply);
            set(plugin, "config", new BoltEnchantHelperConfig() {});
        }

        Object[] arguments(int show)
        {
            return new Object[]{2622, show, 0, -2147483645, -1, TOOLTIP_ID, 300, -1, -1};
        }

        ScriptPreFired event(int scriptId, Widget source, Object[] arguments)
        {
            ScriptEvent script = (ScriptEvent) Proxy.newProxyInstance(ScriptEvent.class.getClassLoader(),
                new Class<?>[]{ScriptEvent.class}, (proxy, method, args) ->
                {
                    if (method.getName().equals("getSource")) { return source; }
                    if (method.getName().equals("getArguments")) { return arguments; }
                    throw new UnsupportedOperationException(method.getName());
                });
            ScriptPreFired fired = new ScriptPreFired(scriptId);
            fired.setScriptEvent(script);
            return fired;
        }

        void hover() { plugin.onScriptPreFired(event(2622, bolt.widget, arguments(1))); }
        void tick() { plugin.onPostClientTick(new PostClientTick()); }
    }

    /** Minimal native widget tree; rendering correctness has separate tests. */
    private static final class FakeWidget implements InvocationHandler
    {
        final Map<String, Object> values = new HashMap<>();
        Widget[] children;
        final Widget widget;

        FakeWidget(int id, int type)
        {
            values.put("Id", id);
            values.put("Type", type);
            values.put("Bounds", new Rectangle(10, 10, 30, 30));
            widget = (Widget) Proxy.newProxyInstance(Widget.class.getClassLoader(),
                new Class<?>[]{Widget.class}, this);
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args)
        {
            String name = method.getName();
            if (name.equals("getChildren")) { return children; }
            if (name.equals("setChildren")) { children = (Widget[]) args[0]; return null; }
            if (name.equals("createChild"))
            {
                FakeWidget child = new FakeWidget((Integer) values.get("Id"), (Integer) args[1]);
                int length = children == null ? 0 : children.length;
                children = children == null ? new Widget[1] : Arrays.copyOf(children, length + 1);
                children[length] = child.widget;
                return child.widget;
            }
            if (name.startsWith("set"))
            {
                values.put(name.substring(3), args == null ? null : args[0]);
                return method.getReturnType() == Widget.class ? widget : null;
            }
            if (name.startsWith("get") || name.startsWith("is"))
            {
                String key = name.substring(name.startsWith("get") ? 3 : 2);
                Object value = values.get(key);
                if (value != null) { return value; }
                if (method.getReturnType() == int.class) { return 0; }
                if (method.getReturnType() == boolean.class) { return false; }
                return null;
            }
            if (name.equals("hashCode")) { return System.identityHashCode(widget); }
            if (name.equals("equals")) { return widget == args[0]; }
            if (name.equals("toString")) { return "FakeWidget"; }
            if (name.startsWith("revalidate")) { return null; }
            throw new UnsupportedOperationException(name);
        }
    }
}
