package com.feima.movements.mixin.compat.tacz;

import com.feima.movements.client.KeyBindings;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents TaCZ's crawl action from sharing the same physical key as Feima's slide action.
 *
 * TaCZ 1.2.0 defaults Crawl to C; Feima's Movements also defaults Slide to C.
 * TaCZ crawl forces Pose.SWIMMING, which conflicts with Feima's custom slide root transform.
 * The normal key press is blocked when both key mappings point to the same key, and the
 * hold-to-crawl tick path is blocked while Feima's slide key is physically down.
 *
 * If users rebind either action so that the keys differ, TaCZ crawl works normally.
 */
@Pseudo
@Mixin(targets = "com.tacz.guns.client.input.CrawlKey", remap = false)
public abstract class TaCZCrawlSlideKeyConflictMixin {

    @Shadow @Final private static KeyMapping CRAWL_KEY;

    @Inject(
            method = "onCrawlPress",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void fmm$blockCrawlPressWhenKeyConflicts(
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (fmm$keysConflict()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
            method = "onCrawlInput",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private static void fmm$blockHoldCrawlWhileSlideKeyDown(
            boolean isPress,
            CallbackInfoReturnable<Boolean> cir
    ) {
        // HoldToCrawl periodically calls onCrawlInput(false), so blocking only
        // onCrawlPress is not sufficient. Also block the polling path while the
        // shared physical key is held for Feima's slide action.
        if (fmm$keysConflict() && KeyBindings.SLIDE.isDown()) {
            cir.setReturnValue(false);
        }
    }

    @Unique
    private static boolean fmm$keysConflict() {
        return KeyBindings.SLIDE.getKey().equals(CRAWL_KEY.getKey());
    }
}
