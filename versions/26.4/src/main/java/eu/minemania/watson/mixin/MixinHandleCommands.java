package eu.minemania.watson.mixin;

import eu.minemania.watson.chat.command.Command;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class MixinHandleCommands
{
    @Inject(method = "handleCommands", at = @At("TAIL"))
    private void watson_onHandleCommands(CallbackInfo ci)
    {
        // Commands that arrive before the world is joined are handled when the ClientPacketListener is created
        if ((Object) this instanceof ClientPacketListener connection)
        {
            Command.onServerCommands(connection);
        }
    }
}
