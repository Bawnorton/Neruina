package com.bawnorton.neruina.mixin;

import com.bawnorton.neruina.command.NeruinaCommandHandler;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
public abstract class CommandManagerMixin {
	//? if <26.4 {
	/*@Shadow
	@Final
	private CommandDispatcher<CommandSourceStack> dispatcher;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void addCommands(CallbackInfo ci) {
	*///? } else {
	@Inject(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V", shift = At.Shift.AFTER))
	private void addCommands(CallbackInfo ci, @Local(name = "dispatcher") CommandDispatcher<CommandSourceStack> dispatcher) {
	//? }
		NeruinaCommandHandler.register(dispatcher);
	}
}
