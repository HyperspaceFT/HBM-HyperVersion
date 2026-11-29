package com.hbm.acceptance.mixin;

import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The GLFW char callback's body, so scripted typing takes the same path (and fires the same events) as real typing. */
@Mixin(KeyboardHandler.class)
public interface KeyboardHandlerInvoker {
    @Invoker("charTyped")
    void hbmaccept$charTyped(long window, int codePoint, int modifiers);
}
