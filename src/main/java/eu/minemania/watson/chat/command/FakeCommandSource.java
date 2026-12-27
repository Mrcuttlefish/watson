package eu.minemania.watson.chat.command;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.network.chat.Component;
import eu.minemania.watson.compat.ClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSource;

public class FakeCommandSource extends ClientCommandSource
{
    private static final List<String> colors = Arrays.asList("black", "darkblue", "darkgreen", "darkaqua", "darkred", "darkpurple", "gold", "grey", "gray", "darkgrey", "darkgray", "blue", "green", "aqua", "red", "lightpurple", "yellow", "white");
    private static final List<String> styles = Arrays.asList("+", "/", "_", "-", "?");

    /** Shows the output of the commands in chat */
    private static final CommandSource CHAT = new CommandSource()
    {
        @Override
        public void sendSystemMessage(Component message)
        {
            Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(message);
        }

        @Override
        public boolean acceptsSuccess()
        {
            return true;
        }

        @Override
        public boolean acceptsFailure()
        {
            return true;
        }

        @Override
        public boolean shouldInformAdmins()
        {
            return false;
        }
    };

    public FakeCommandSource(LocalPlayer player)
    {
        super(CHAT, player);
    }

    public static CompletableFuture<Suggestions> suggest(Collection<String> values, SuggestionsBuilder builder)
    {
        String remaining = builder.getRemainingLowerCase();
        for (String value : values)
        {
            if (value.startsWith(remaining))
            {
                builder.suggest(value);
            }
        }
        return builder.buildFuture();
    }

    public static Collection<String> getColor()
    {
        return colors;
    }

    public static Collection<String> getStyle()
    {
        return styles;
    }
}