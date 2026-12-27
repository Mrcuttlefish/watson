package eu.minemania.watson.mixin;

import com.mojang.brigadier.StringReader;
import eu.minemania.watson.chat.command.ClientCommandManager;
import eu.minemania.watson.chat.command.Command;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class MixinClientPlayNetworkHandler
{
    @Inject(method = "<init>", at = @At("RETURN"))
    private void watson_onInit(CallbackInfo ci)
    {
        // The commands have to work on servers that never send a command list too
        Command.onServerCommands((ClientPacketListener) (Object) this);
    }

    @ModifyVariable(method = "sendCommand", at = @At("HEAD"), argsOnly = true)
    private String watson_extendPrismCommand(String message)
    {
        if ((message.startsWith("pr l") || message.startsWith("pr i")) && !message.contains("-extended"))
        {
            return message + " -extended";
        }
        return message;
    }

    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void watson_runClientCommand(String message, CallbackInfo ci)
    {
        StringReader reader = new StringReader(message);
        String commandName = reader.canRead() ? reader.readUnquotedString() : "";
        reader.setCursor(0);
        if (ClientCommandManager.isClientSideCommand(commandName))
        {
            ClientCommandManager.executeCommand(reader, message);
            ci.cancel();
        }
    }
}
