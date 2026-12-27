package eu.minemania.watson.chat.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import eu.minemania.watson.compat.VersionCompat;
import fi.dy.masa.malilib.config.options.ConfigString;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.commands.CommandSourceStack;

/**
 * Holds the client side commands. They are executed from Watson's own dispatcher, and only get copied
 * into the dispatcher of the server connection so that the chat screen can offer tab completion.
 */
public class Command
{
    public static CommandDispatcher<CommandSourceStack> commandDispatcher = new CommandDispatcher<>();

    /** Creates all the commands again, for example after the command prefix changed. */
    public static void registerCommands()
    {
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        ClientCommandManager.clearClientSideCommands();
        WatsonCommand.register(dispatcher);
        RefreshCommand.register(dispatcher);
        AnnoCommand.register(dispatcher);
        CalcCommand.register(dispatcher);
        HighlightCommand.register(dispatcher);
        commandDispatcher = dispatcher;
    }

    /** Called when the server sent its commands. */
    public static void onServerCommands(ClientPacketListener connection)
    {
        registerCommands();
        copyTo(VersionCompat.getSuggestionRoot(connection));
    }

    public static void reregisterWatsonCommand(ClientPacketListener connection, ConfigString prefix)
    {
        if (connection != null)
        {
            CommandRemoval.removeCommand(VersionCompat.getSuggestionRoot(connection), prefix.getLastStringValue());
            onServerCommands(connection);
        }
        else
        {
            registerCommands();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void copyTo(CommandNode<?> root)
    {
        for (CommandNode<CommandSourceStack> node : commandDispatcher.getRoot().getChildren())
        {
            // Replace instead of merge: the server may use the same name, "w" is an alias of "msg" for example.
            CommandRemoval.removeCommand(root, node.getName());
            ((CommandNode) root).addChild(node);
        }
    }
}
