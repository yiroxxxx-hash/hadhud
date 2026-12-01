package fr.hadhud.mixin;

import fr.hadhud.HadHudMod;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Capte tous les messages du chat, quel que soit le type de paquet. */
@Mixin(ChatHud.class)
public class ChatHudMixin {
	@Inject(method = "addMessage(Lnet/minecraft/text/Text;)V", at = @At("HEAD"), require = 0)
	private void hadhud$chat(Text message, CallbackInfo ci) {
		HadHudMod.onChat(message);
	}
}
