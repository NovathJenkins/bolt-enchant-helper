package com.boltenchanthelper;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(BoltEnchantHelperConfig.GROUP)
public interface BoltEnchantHelperConfig extends Config
{
    String GROUP = "boltenchanthelper";

    @ConfigItem(keyName = "showAllEnchantments", name = "Show all enchantments",
        description = "Add a list of all gem enchantments below your inventory requirements. Uses regular bolt icons.", position = 0)
    default boolean showAllEnchantments()
    {
        return false;
    }
}
