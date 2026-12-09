package pl.autofarm.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MultiPlayerGameMode.class)
public interface MultiPlayerGameModeAccessor {
    @Accessor("destroyDelay")
    void autofarm$setDestroyDelay(int delay);

    @Accessor("destroyProgress")
    float autofarm$getDestroyProgress();

    @Accessor("destroyBlockPos")
    BlockPos autofarm$getDestroyBlockPos();
}
