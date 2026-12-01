package fr.hadhud.mixin;

import fr.hadhud.HadHudMod;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Capte l'actionbar (texte au-dessus de la barre d'objets), quel que soit le paquet utilisé par le serveur. */
@Mixin(InGameHud.class)
public class InGameHudMixin {
	@Inject(method = "setOverlayMessage", at = @At("HEAD"), require = 0)
	private void hadhud$overlay(Text message, boolean tinted, CallbackInfo ci) {
		HadHudMod.onOverlay(message);
	}
}
