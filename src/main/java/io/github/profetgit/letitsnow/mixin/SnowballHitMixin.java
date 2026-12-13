package io.github.profetgit.letitsnow.mixin;

//? if >=26.1 {
import io.github.profetgit.letitsnow.snow.Splats;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableBallProjectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Event 3 is the game telling a client that a thrown ball broke. */
@Mixin(ThrowableBallProjectile.class)
public class SnowballHitMixin {
    @Inject(method = "handleEntityEvent", at = @At("HEAD"))
    private void let_it_snow$splat(byte id, CallbackInfo ci) {
        if (id == 3 && (Object) this instanceof Snowball ball) Splats.hit(ball);
    }
}
//?} else {
/*import io.github.profetgit.letitsnow.snow.Splats;
import net.minecraft.world.entity.projectile.Snowball;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Event 3 is the game telling a client that a thrown ball broke.
@Mixin(Snowball.class)
public class SnowballHitMixin {
    @Inject(method = "handleEntityEvent", at = @At("HEAD"))
    private void let_it_snow$splat(byte id, CallbackInfo ci) {
        if (id == 3) Splats.hit((Snowball) (Object) this);
    }
}
*///?}
