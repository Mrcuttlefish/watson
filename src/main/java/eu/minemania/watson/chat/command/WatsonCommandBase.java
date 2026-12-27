package eu.minemania.watson.chat.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public class WatsonCommandBase
{
    // Not the ones from the game, because those only accept arguments that can be sent to the server since 26.4
    protected static LiteralArgumentBuilder<CommandSourceStack> literal(String name)
    {
        return LiteralArgumentBuilder.literal(name);
    }

    protected static <T> RequiredArgumentBuilder<CommandSourceStack, T> argument(String name, ArgumentType<T> type)
    {
        return RequiredArgumentBuilder.argument(name, type);
    }

    public static void localOutput(CommandSourceStack sender, String message)
    {
        sendColoredText(sender, ChatFormatting.AQUA, message);
    }

    public static void localOutputT(CommandSourceStack sender, String translationKey, Object... args)
    {
        sendColoredText(sender, ChatFormatting.AQUA, Component.translatable(translationKey, args));
    }

    public static void localError(CommandSourceStack sender, String message)
    {
        sendColoredText(sender, ChatFormatting.DARK_RED, message);
    }

    public static void localErrorT(CommandSourceStack sender, String translationKey, Object... args)
    {
        sendColoredText(sender, ChatFormatting.DARK_RED, Component.translatable(translationKey, args));
    }

    public static void sendColoredText(CommandSourceStack sender, ChatFormatting color, String message)
    {
        MutableComponent chat = Component.literal(message);
        chat.withStyle(color);
        sender.sendSystemMessage(chat);
    }

    public static void sendColoredText(CommandSourceStack sender, ChatFormatting color, MutableComponent component)
    {
        component.withStyle(color);
        sender.sendSystemMessage(component);
    }
}