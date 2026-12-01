package com.boltenchanthelper;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Item;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import org.junit.Test;
import static org.junit.Assert.*;

public class BoltTooltipTest
{
    @Test
    public void restoresExactNativeTreeAndPreservesNativeText()
    {
        Widget parent = fakeWidget(WidgetType.LAYER);
        Widget[] original = nativeTree(parent);
        BoltTooltip renderer = new BoltTooltip();
        TooltipModel model = model(false, 100);
        renderer.update(parent, model, 261, 0);

        assertTrue(renderer.isApplied());
        assertEquals(original[3].getText(), parent.getChildren()[3].getText());
        assertEquals(original[4].getText(), parent.getChildren()[4].getText());
        assertEquals(original[3].getFontId(), parent.getChildren()[3].getFontId());
        assertEquals(200, original[0].getOriginalY());
        assertTrue(parent.getChildren()[0].getOriginalY()
            + parent.getChildren()[0].getOriginalHeight() <= 256);

        Widget[] applied = parent.getChildren();
        renderer.update(parent, model(false, 100), 261, 0);
        assertSame("Unchanged model keeps its widgets", applied, parent.getChildren());
        renderer.restore();
        assertSame(original, parent.getChildren());
        assertFalse(renderer.isApplied());
    }

    @Test
    public void neverRestoresOverAnotherSpellsNativeTree()
    {
        Widget parent = fakeWidget(WidgetType.LAYER);
        nativeTree(parent);
        BoltTooltip renderer = new BoltTooltip();
        renderer.update(parent, model(false, 100), 261, 0);
        Widget[] replacement = nativeTree(parent);
        replacement[3].setText("Level 1: Wind Strike");
        renderer.restore();
        assertSame(replacement, parent.getChildren());
        assertEquals("Level 1: Wind Strike", parent.getChildren()[3].getText());
    }

    @Test
    public void clipsRowsAndRetainsDeltaScrollingAcrossNativeRedraws()
    {
        Widget parent = fakeWidget(WidgetType.LAYER);
        nativeTree(parent);
        BoltTooltip renderer = new BoltTooltip();
        renderer.update(parent, model(true, 100), 261, 2);
        Widget body = body(parent);
        assertTrue(renderer.isScrollable());
        assertTrue(body.getScrollHeight() > body.getOriginalHeight());
        assertEquals(64, body.getScrollY());
        assertTrue(texts(parent).contains("Scroll wheel: more enchantments"));

        nativeTree(parent);
        renderer.update(parent, model(true, 99), 261, 0);
        assertEquals("Changing rune counts does not reset the list", 64, body(parent).getScrollY());
        renderer.update(parent, model(true, 99), 261, Integer.MAX_VALUE);
        assertEquals(body(parent).getScrollHeight() - body(parent).getOriginalHeight(),
            body(parent).getScrollY());
        renderer.update(parent, model(true, 99), 261, Integer.MIN_VALUE);
        assertEquals(0, body(parent).getScrollY());
        renderer.update(parent, model(false, 99), 261, 0);
        assertFalse(renderer.isScrollable());
        assertEquals(0, body(parent).getScrollY());
    }

    @Test
    public void displaysAllCarriedVariantsWithUnknownOrInfiniteRuneCounts()
    {
        Widget parent = fakeWidget(WidgetType.LAYER);
        nativeTree(parent);
        TooltipModel model = TooltipModel.create(new Item[]{new Item(9340, 10),
            new Item(21969, 20), new Item(34690, 30)}, false,
            rune -> rune == 557 ? Integer.MAX_VALUE : -1);
        new BoltTooltip().update(parent, model, 261, 0);
        List<Widget> widgets = descendants(parent);
        for (int itemId : new int[]{9340, 21969, 34690, 557, 563, 564})
        {
            assertTrue("Missing item graphic " + itemId,
                widgets.stream().anyMatch(widget -> widget.getType() == WidgetType.GRAPHIC
                    && widget.getItemId() == itemId));
        }
        assertTrue(texts(parent).contains("*/10"));
        assertTrue(texts(parent).contains("?/2"));
        assertTrue(widgets.stream().anyMatch(widget -> "*/10".equals(widget.getText())
            && widget.getTextColor() == 0x00ff00));
    }

    @Test
    public void formatsNativeCountBoundariesAndClampsOverflowingScrollDeltas()
    {
        assertEquals("?", BoltTooltip.availableText(-1));
        assertEquals("0", BoltTooltip.availableText(0));
        assertEquals("9999", BoltTooltip.availableText(9999));
        assertEquals("10K", BoltTooltip.availableText(10_000));
        assertEquals("10M", BoltTooltip.availableText(10_000_000));
        assertEquals("*", BoltTooltip.availableText(Integer.MAX_VALUE));
        assertEquals(500, BoltTooltip.scrollOffset(10, Integer.MAX_VALUE, 500));
        assertEquals(0, BoltTooltip.scrollOffset(500, Integer.MIN_VALUE, 500));
    }

    private static TooltipModel model(boolean showAll, int available)
    {
        return TooltipModel.create(new Item[]{new Item(9340, 10)}, showAll, rune -> available);
    }

    private static Widget body(Widget parent)
    {
        return Arrays.stream(parent.getChildren())
            .filter(widget -> widget.getType() == WidgetType.LAYER).findFirst().get();
    }

    private static Widget[] nativeTree(Widget parent)
    {
        parent.setChildren(null);
        for (int i = 0; i < 3; i++)
        {
            parent.createChild(-1, WidgetType.RECTANGLE).setPos(5, 200).setSize(180, 56)
                .setTextColor(i == 0 ? 0 : i == 1 ? 0x2e2b23 : 0x726451)
                .setOpacity(i == 0 ? 42 : 0);
        }
        parent.createChild(-1, WidgetType.TEXT).setPos(7, 202).setSize(177, 15)
            .setText("Crossbow Bolt Enchantments").setFontId(495).setTextColor(0xff981f);
        parent.createChild(-1, WidgetType.TEXT).setPos(7, 218).setSize(175, 28)
            .setText("Enchant your gem-tipped bolts.").setFontId(494).setTextColor(0xaf6a1a);
        return parent.getChildren();
    }

    private static List<String> texts(Widget parent)
    {
        List<String> texts = new ArrayList<>();
        for (Widget child : descendants(parent))
        {
            if (child.getType() == WidgetType.TEXT) { texts.add(child.getText()); }
        }
        return texts;
    }

    private static List<Widget> descendants(Widget parent)
    {
        List<Widget> widgets = new ArrayList<>();
        Widget[] children = parent.getChildren();
        if (children != null)
        {
            for (Widget child : children)
            {
                widgets.add(child);
                widgets.addAll(descendants(child));
            }
        }
        return widgets;
    }

    /** A stateful widget double exercises ownership and layout without a game client. */
    private static Widget fakeWidget(int type)
    {
        InvocationHandler handler = new InvocationHandler()
        {
            private final Map<String, Object> values = new HashMap<>();
            {
                values.put("Type", type);
            }

            @Override
            public Object invoke(Object proxy, Method method, Object[] args)
            {
                String name = method.getName();
                if (name.equals("createChild"))
                {
                    int childType = (Integer) args[args.length - 1];
                    Widget child = fakeWidget(childType);
                    Widget[] previous = (Widget[]) values.get("Children");
                    Widget[] next = previous == null ? new Widget[1]
                        : Arrays.copyOf(previous, previous.length + 1);
                    next[next.length - 1] = child;
                    values.put("Children", next);
                    return child;
                }
                if (name.equals("setPos"))
                {
                    values.put("OriginalX", args[0]);
                    values.put("OriginalY", args[1]);
                }
                else if (name.equals("setSize"))
                {
                    values.put("OriginalWidth", args[0]);
                    values.put("OriginalHeight", args[1]);
                }
                else if (name.startsWith("set") && args != null && args.length == 1)
                {
                    values.put(name.substring(3), args[0]);
                }
                else if (name.startsWith("get"))
                {
                    Object value = values.get(name.substring(3));
                    if (value != null) { return value; }
                }
                if (method.getReturnType() == Widget.class) { return proxy; }
                if (method.getReturnType() == int.class) { return 0; }
                if (method.getReturnType() == boolean.class) { return false; }
                return null;
            }
        };
        return (Widget) Proxy.newProxyInstance(Widget.class.getClassLoader(),
            new Class<?>[]{Widget.class}, handler);
    }
}
