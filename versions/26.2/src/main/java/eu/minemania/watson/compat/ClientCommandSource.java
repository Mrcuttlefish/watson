package eu.minemania.watson.compat;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.permissions.PermissionSet;

/** A command source without a server */
public abstract class ClientCommandSource extends CommandSourceStack
{
    protected ClientCommandSource(CommandSource output, LocalPlayer player)
    {
        super(output, player.position(), player.getRotationVector(), null, PermissionSet.NO_PERMISSIONS, player.getName().getString(), player.getDisplayName(), null, player);
    }
}
