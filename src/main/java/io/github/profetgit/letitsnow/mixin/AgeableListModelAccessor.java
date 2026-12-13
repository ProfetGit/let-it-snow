package io.github.profetgit.letitsnow.mixin;

//? if <26.1 {
/*import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// The parts of players, cows and sheep, which have no root to walk.
@Mixin(AgeableListModel.class)
public interface AgeableListModelAccessor {
    @Invoker("headParts")
    Iterable<ModelPart> let_it_snow$head();

    @Invoker("bodyParts")
    Iterable<ModelPart> let_it_snow$body();
}
*///?} else {
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Minecraft.class)
public abstract class AgeableListModelAccessor {}
//?}
