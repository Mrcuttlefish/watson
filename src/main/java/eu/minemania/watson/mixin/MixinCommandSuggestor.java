package eu.minemania.watson.mixin;

import com.mojang.brigadier.StringReader;
import eu.minemania.watson.chat.command.ClientCommandManager;
import eu.minemania.watson.interfaces.ITextFieldWidget;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Allows client side commands to be longer than the chat limit */
@Mixin(CommandSuggestions.class)
public abstract class MixinCommandSuggestor
{
    @Shadow
    @Final
    private EditBox input;

    @Unique
    private int watson_oldMaxLength;
    @Unique
    private boolean watson_wasClientCommand = false;

    @Inject(method = "updateCommandInfo", at = @At("RETURN"))
    private void watson_onUpdate(CallbackInfo ci)
    {
        String text = this.input.getValue();
        boolean isClientCommand = false;
        if (text.length() > 1 && text.charAt(0) == '/')
        {
            isClientCommand = ClientCommandManager.isClientSideCommand(new StringReader(text.substring(1)).readUnquotedString());
        }

        if (isClientCommand && !this.watson_wasClientCommand)
        {
            this.watson_wasClientCommand = true;
            this.watson_oldMaxLength = ((ITextFieldWidget) this.input).clientcommands_getMaxLength();
            this.input.setMaxLength(Math.max(this.watson_oldMaxLength, 32500));
        }
        else if (!isClientCommand && this.watson_wasClientCommand)
        {
            this.watson_wasClientCommand = false;
            this.input.setMaxLength(this.watson_oldMaxLength);
        }
    }
}
