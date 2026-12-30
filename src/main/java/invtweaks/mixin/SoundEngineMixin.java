package invtweaks.mixin;

import invtweaks.events.ClientToolRefill;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
    @Inject(method = "play", at = @At("HEAD"))
    private void invtweaks$play(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        ClientToolRefill.onPlaySound(sound);
    }
}
