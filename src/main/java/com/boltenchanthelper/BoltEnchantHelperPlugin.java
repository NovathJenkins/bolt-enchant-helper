package com.boltenchanthelper;

import com.google.inject.Provides;
import java.awt.Rectangle;
import java.awt.event.MouseWheelEvent;
import java.util.concurrent.atomic.AtomicInteger;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ScriptEvent;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.PostClientTick;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.input.MouseManager;
import net.runelite.client.input.MouseWheelListener;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

@PluginDescriptor(name = "Bolt Enchant Helper",
    description = "Show bolt enchantment rune costs for the bolts in your inventory",
    tags = {"magic", "enchant", "bolts", "runes", "spellbook"})
public class BoltEnchantHelperPlugin extends Plugin implements MouseWheelListener
{
    // Current native mouse-repeat / mouse-leave script. See docs/mechanics.md.
    static final int SPELL_TOOLTIP_SCRIPT = 2622;

    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private MouseManager mouseManager;
    @Inject private BoltEnchantHelperConfig config;
    @Inject private RuneSupply runeSupply;

    private final BoltTooltip tooltip = new BoltTooltip();
    private final AtomicInteger pendingScroll = new AtomicInteger();
    private volatile Rectangle scrollBounds;
    private Widget hoveredSpell;
    private int tooltipId = -1;
    private int panelHeight;

    @Provides
    BoltEnchantHelperConfig provideConfig(ConfigManager manager)
    {
        return manager.getConfig(BoltEnchantHelperConfig.class);
    }

    @Override
    protected void startUp()
    {
        mouseManager.registerMouseWheelListener(this);
    }

    @Override
    protected void shutDown()
    {
        mouseManager.unregisterMouseWheelListener(this);
        scrollBounds = null;
        clientThread.invoke(this::reset);
    }

    @Subscribe
    public void onScriptPreFired(ScriptPreFired event)
    {
        if (event.getScriptId() != SPELL_TOOLTIP_SCRIPT)
        {
            return;
        }
        ScriptEvent script = event.getScriptEvent();
        if (script == null || script.getSource() == null)
        {
            return;
        }
        Object[] args = script.getArguments();
        if (args == null || args.length != 9 || !(args[1] instanceof Integer)
            || !(args[5] instanceof Integer) || !(args[6] instanceof Integer))
        {
            // Fail closed if a game update changes the native listener's contract.
            return;
        }
        Widget source = script.getSource();
        boolean show = (Integer) args[1] == 1;
        if (source.getId() == InterfaceID.MagicSpellbook.XBOWS_ENCHANT && show)
        {
            hoveredSpell = source;
            tooltipId = (Integer) args[5];
            panelHeight = (Integer) args[6];
        }
        else if (source == hoveredSpell || show)
        {
            hoveredSpell = null;
        }
    }

    @Subscribe
    public void onPostClientTick(PostClientTick event)
    {
        Widget parent = tooltipId < 0 ? null : client.getWidget(tooltipId);
        net.runelite.api.Point mouse = client.getMouseCanvasPosition();
        if (client.getGameState() != GameState.LOGGED_IN || hoveredSpell == null
            || hoveredSpell.isHidden() || parent == null || parent.isHidden()
            || client.isMenuOpen() || mouse == null
            || !hoveredSpell.getBounds().contains(mouse.getX(), mouse.getY()))
        {
            tooltip.restore();
            scrollBounds = null;
            pendingScroll.set(0);
            return;
        }

        ItemContainer inventory = client.getItemContainer(InventoryID.INVENTORY);
        Item[] items = inventory == null ? null : inventory.getItems();
        boolean showAll = config.showAllEnchantments();
        TooltipModel selection = TooltipModel.create(items, showAll, runeSupply::count);
        // PostClientTick is outside CS2 execution. Never run a script from ScriptPre/PostFired.
        runeSupply.refresh(selection.getRuneIds());
        TooltipModel model = TooltipModel.create(items, showAll, runeSupply::count);
        tooltip.update(parent, model, panelHeight, pendingScroll.getAndSet(0));
        scrollBounds = tooltip.isScrollable() ? new Rectangle(hoveredSpell.getBounds()) : null;
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() != GameState.LOGGED_IN)
        {
            reset();
        }
    }

    @Override
    public MouseWheelEvent mouseWheelMoved(MouseWheelEvent event)
    {
        Rectangle bounds = scrollBounds;
        if (!event.isConsumed() && bounds != null && bounds.contains(event.getPoint()))
        {
            pendingScroll.addAndGet(event.getWheelRotation());
            event.consume();
        }
        return event;
    }

    private void reset()
    {
        tooltip.restore();
        runeSupply.clear();
        hoveredSpell = null;
        tooltipId = -1;
        scrollBounds = null;
        pendingScroll.set(0);
    }
}
