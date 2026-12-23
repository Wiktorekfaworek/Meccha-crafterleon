package pl.meccha.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;

import pl.meccha.client.MecchaClient;
import pl.meccha.client.PaintStore;

/** Podmienia skore gracza na pomalowana. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin<T extends Avatar & ClientAvatarEntity> {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("RETURN"))
	private void meccha$extract(T entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
		state.setData(MecchaClient.PAINT, PaintStore.texture(entity.getUUID()));
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/resources/Identifier;", at = @At("HEAD"), cancellable = true)
	private void meccha$texture(AvatarRenderState state, CallbackInfoReturnable<Identifier> cir) {
		Identifier paint = state.getData(MecchaClient.PAINT);
		if (paint != null) cir.setReturnValue(paint);
	}
}
