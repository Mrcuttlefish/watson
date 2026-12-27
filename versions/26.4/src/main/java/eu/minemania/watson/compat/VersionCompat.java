package eu.minemania.watson.compat;

import java.util.Optional;
import java.util.function.BiConsumer;
import com.mojang.brigadier.tree.CommandNode;
import eu.minemania.watson.mixin.MixinCommandBox;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Unit;

public class VersionCompat
{
    /** The commands that are used for the suggestions in the chat screen */
    public static CommandNode<?> getSuggestionRoot(ClientPacketListener connection)
    {
        return ((MixinCommandBox) connection.commandSuggestions()).watson_getDispatcher().getRoot();
    }

    /** Calls the consumer for each part of the text that has its own style */
    public static void visit(Component text, BiConsumer<Style, String> consumer)
    {
        text.visit((style, content) -> {
            consumer.accept(style, content);
            return Optional.empty();
        }, Unit.INSTANCE, Style.EMPTY);
    }
}
