package com.boltenchanthelper;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class BoltEnchantHelperLauncher
{
    public static void main(String[] args) throws Exception
    {
        ExternalPluginManager.loadBuiltin(BoltEnchantHelperPlugin.class);
        RuneLite.main(args);
    }
}
