package dev.aleksey.hordes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import java.util.Queue;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Stops the game from hanging forever on "Saving world". A chunk that is still being made can't be unloaded, so its
 * unload goes back into the queue. While the server stops, vanilla works on that queue until it is empty, and never
 * gets to the main-thread work that would finish the chunk. So each call only handles what was waiting when it began.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapMixin {
    @WrapOperation(method = "processUnloads", at = @At(value = "INVOKE", target = "Ljava/util/Queue;poll()Ljava/lang/Object;"))
    private Object ah$onlyWaiting(Queue<?> queue, Operation<Object> poll, @Share("left") LocalIntRef left) {
        if (left.get() == 0) left.set(queue.size() + 1); // 0 means this is the first look; from then on it counts down to 1
        if (left.get() == 1) return null;
        left.set(left.get() - 1);
        return poll.call(queue);
    }
}
