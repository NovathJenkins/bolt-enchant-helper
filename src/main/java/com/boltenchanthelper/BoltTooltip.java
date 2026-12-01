package com.boltenchanthelper;

import java.util.List;
import java.util.Objects;
import net.runelite.api.widgets.ItemQuantityMode;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;

/** Adds native widgets to the spell's information panel without changing its actions. */
final class BoltTooltip
{
    private static final int ROW_HEIGHT = 76;
    private static final int SECTION_HEIGHT = 18;
    private static final int FOOTER_HEIGHT = 15;
    private static final int SCROLL_PIXELS = 32;
    private static final int FONT_SMALL = 494;
    private static final int GOLD = 0xff981f;
    private static final int MUTED = 0xaf6a1a;

    private Widget parent;
    private Widget[] originalChildren;
    private Widget ownedFirstChild;
    private TooltipModel lastModel;
    private int lastPanelHeight;
    private int scrollY;
    private boolean scrollable;

    void update(Widget tooltip, TooltipModel model, int panelHeight, int scrollSteps)
    {
        if (tooltip == null || model == null)
        {
            restore();
            return;
        }

        boolean ownTree = tooltip == parent && ownsCurrentTree();
        if (ownTree && Objects.equals(model, lastModel)
            && panelHeight == lastPanelHeight && scrollSteps == 0)
        {
            return;
        }

        if (!ownTree)
        {
            if (tooltip != parent)
            {
                restore();
            }
            Widget[] children = tooltip.getChildren();
            if (!isNativeTooltip(children))
            {
                return;
            }
            parent = tooltip;
            originalChildren = children;
        }

        if (!sameContent(lastModel, model))
        {
            scrollY = 0;
        }

        Widget background = originalChildren[0];
        Widget title = originalChildren[3];
        Widget description = originalChildren[4];
        int width = positive(background.getOriginalWidth(), 180);
        int oldTop = background.getOriginalY();
        int titleHeight = positive(title.getOriginalHeight(), 15);
        int descriptionHeight = positive(description.getOriginalHeight(), 28);
        int headerHeight = 4 + titleHeight + descriptionHeight + 3;
        int inventoryHeight = model.getInventoryRows().isEmpty() ? 30
            : model.getInventoryRows().size() * ROW_HEIGHT;
        int contentHeight = SECTION_HEIGHT + inventoryHeight;
        if (model.isShowAll())
        {
            contentHeight += SECTION_HEIGHT + model.getAllRows().size() * ROW_HEIGHT;
        }

        int maximumHeight = Math.max(headerHeight + 46,
            positive(panelHeight, 261) - 10);
        scrollable = headerHeight + contentHeight + 4 > maximumHeight;
        int footerHeight = scrollable ? FOOTER_HEIGHT : 0;
        int viewportHeight = Math.min(contentHeight,
            Math.max(1, maximumHeight - headerHeight - footerHeight - 4));
        int height = headerHeight + viewportHeight + footerHeight + 4;
        int top = oldTop > 5 ? Math.max(5, positive(panelHeight, 261) - height - 5) : oldTop;
        int left = background.getOriginalX();

        parent.setChildren(null);
        Widget fill = rectangle(parent, left, top, width, height,
            background.getTextColor(), true, background.getOpacity());
        ownedFirstChild = fill;
        rectangle(parent, left + 1, top + 1, width - 1, height - 1,
            originalChildren[1].getTextColor(), false, originalChildren[1].getOpacity());
        rectangle(parent, left, top, width - 1, height - 1,
            originalChildren[2].getTextColor(), false, originalChildren[2].getOpacity());
        copyText(parent, title, left + 2, top + 2, width - 3, titleHeight);
        copyText(parent, description, left + 2, top + 3 + titleHeight,
            width - 5, descriptionHeight);

        // A layer supplies a real clipping rectangle. Its scroll position moves only
        // the rows; the original title, description and scroll hint remain fixed.
        Widget body = widget(parent, WidgetType.LAYER,
            left + 3, top + headerHeight, width - 6, viewportHeight);
        body.setScrollWidth(width - 6);
        body.setScrollHeight(contentHeight);
        scrollY = scrollOffset(scrollY, scrollSteps, contentHeight - viewportHeight);
        body.setScrollY(scrollY);
        body.setNoClickThrough(false);
        body.setNoScrollThrough(false);
        int bodyWidth = width - 6;
        int y = section(body, "In your inventory", 0, bodyWidth);
        if (model.getInventoryRows().isEmpty())
        {
            text(body, "No unenchanted bolts<br>in your inventory.", 2, y,
                bodyWidth - 4, 28, FONT_SMALL, MUTED);
            y += 30;
        }
        else
        {
            for (TooltipModel.Row row : model.getInventoryRows())
            {
                renderRow(body, row, y, bodyWidth, false);
                y += ROW_HEIGHT;
            }
        }
        if (model.isShowAll())
        {
            y = section(body, "All bolt enchantments", y, bodyWidth);
            for (TooltipModel.Row row : model.getAllRows())
            {
                renderRow(body, row, y, bodyWidth, true);
                y += ROW_HEIGHT;
            }
        }
        if (scrollable)
        {
            text(parent, "Scroll wheel: more enchantments", left + 3,
                top + headerHeight + viewportHeight + 2, width - 6, FOOTER_HEIGHT,
                FONT_SMALL, MUTED);
        }
        // Absolute child sizes make nested dynamic widgets independent of the
        // containing spellbook's responsive alignment modes.
        body.revalidateScroll();
        parent.revalidateScroll();
        lastModel = model;
        lastPanelHeight = panelHeight;
    }

    void restore()
    {
        if (ownsCurrentTree())
        {
            parent.setChildren(originalChildren);
            parent.revalidateScroll();
        }
        parent = null;
        originalChildren = null;
        ownedFirstChild = null;
        lastModel = null;
        scrollY = 0;
        scrollable = false;
    }

    boolean isApplied()
    {
        return ownsCurrentTree();
    }

    boolean isScrollable()
    {
        return isApplied() && scrollable;
    }

    private boolean ownsCurrentTree()
    {
        if (parent == null || ownedFirstChild == null)
        {
            return false;
        }
        Widget[] children = parent.getChildren();
        return children != null && children.length > 0 && children[0] == ownedFirstChild;
    }

    private static boolean isNativeTooltip(Widget[] children)
    {
        return children != null && children.length >= 5
            && children[0] != null && children[1] != null && children[2] != null
            && children[3] != null && children[4] != null
            && children[0].getType() == WidgetType.RECTANGLE
            && children[3].getType() == WidgetType.TEXT
            && children[4].getType() == WidgetType.TEXT;
    }

    private static int section(Widget container, String label, int y, int width)
    {
        text(container, label, 0, y, width, SECTION_HEIGHT, FONT_SMALL, GOLD);
        return y + SECTION_HEIGHT;
    }

    private static void renderRow(Widget container, TooltipModel.Row row,
        int y, int width, boolean allList)
    {
        BoltEnchantment enchantment = row.getEnchantment();
        List<Integer> icons = row.getIconIds();
        int iconCount = allList ? 1 : Math.min(3, icons.size());
        int iconWidth = iconCount * 24;
        for (int i = 0; i < iconCount; i++)
        {
            int itemId = allList ? enchantment.getItemIds()[0] : icons.get(i);
            item(container, itemId, 3 + i * 24, y, 24, 24);
        }
        text(container, enchantment.getDisplayName() + " (" + enchantment.getMagicLevel() + ")",
            iconWidth + 5, y, width - iconWidth - 8, 25, FONT_SMALL, GOLD);

        List<BoltEnchantment.RuneCost> costs = enchantment.getRuneCosts();
        int gap = (width - costs.size() * 35) / (costs.size() + 1);
        for (int i = 0; i < costs.size(); i++)
        {
            BoltEnchantment.RuneCost cost = costs.get(i);
            int x = gap + i * (35 + gap);
            item(container, cost.getItemId(), x, y + 25, 35, 32);
            int available = row.getAvailable(cost.getItemId());
            int color = available < 0 ? MUTED
                : available >= cost.getQuantity() ? 0x00ff00 : 0xff0000;
            text(container, availableText(available) + "/" + cost.getQuantity(),
                x - 4, y + 57, 43, 14, FONT_SMALL, color);
        }
        rectangle(container, 6, y + ROW_HEIGHT - 2, width - 12, 1, 0x2e2b23, true, 0);
    }

    static String availableText(int available)
    {
        if (available < 0)
        {
            return "?";
        }
        if (available == Integer.MAX_VALUE)
        {
            return "*";
        }
        // Match the game's compact rune quantities while leaving room for /cost.
        if (available >= 10_000_000)
        {
            return available / 1_000_000 + "M";
        }
        if (available >= 10_000)
        {
            return available / 1_000 + "K";
        }
        return Integer.toString(available);
    }

    static int scrollOffset(int current, int steps, int maximum)
    {
        return (int) Math.max(0L, Math.min(Math.max(0, maximum),
            (long) current + (long) steps * SCROLL_PIXELS));
    }

    private static boolean sameContent(TooltipModel previous, TooltipModel current)
    {
        if (previous == null || previous.isShowAll() != current.isShowAll()
            || previous.getInventoryRows().size() != current.getInventoryRows().size())
        {
            return false;
        }
        for (int i = 0; i < previous.getInventoryRows().size(); i++)
        {
            TooltipModel.Row before = previous.getInventoryRows().get(i);
            TooltipModel.Row after = current.getInventoryRows().get(i);
            if (before.getEnchantment() != after.getEnchantment()
                || !before.getIconIds().equals(after.getIconIds()))
            {
                return false;
            }
        }
        return true;
    }

    private static int positive(int value, int fallback)
    {
        return value > 0 ? value : fallback;
    }

    private static Widget widget(Widget container, int type, int x, int y, int width, int height)
    {
        Widget widget = container.createChild(-1, type);
        widget.setPos(x, y);
        widget.setSize(width, height);
        widget.revalidate();
        return widget;
    }

    private static Widget rectangle(Widget container, int x, int y, int width, int height,
        int color, boolean filled, int opacity)
    {
        Widget widget = widget(container, WidgetType.RECTANGLE, x, y, width, height);
        widget.setTextColor(color).setFilled(filled).setOpacity(opacity);
        return widget;
    }

    private static Widget text(Widget container, String value, int x, int y,
        int width, int height, int font, int color)
    {
        Widget widget = widget(container, WidgetType.TEXT, x, y, width, height);
        widget.setText(value).setFontId(font).setTextColor(color).setTextShadowed(false)
            .setXTextAlignment(1).setYTextAlignment(1).setLineHeight(12);
        return widget;
    }

    private static void copyText(Widget container, Widget original, int x, int y,
        int width, int height)
    {
        Widget widget = text(container, original.getText(), x, y, width, height,
            original.getFontId(), original.getTextColor());
        widget.setXTextAlignment(original.getXTextAlignment())
            .setYTextAlignment(original.getYTextAlignment())
            .setLineHeight(original.getLineHeight())
            .setTextShadowed(original.getTextShadowed());
    }

    private static void item(Widget container, int itemId, int x, int y, int width, int height)
    {
        widget(container, WidgetType.GRAPHIC, x, y, width, height)
            .setItemId(itemId).setItemQuantity(-1).setItemQuantityMode(ItemQuantityMode.NEVER);
    }
}
