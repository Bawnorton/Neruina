package com.bawnorton.neruina.version;

import com.bawnorton.neruina.config.Config;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.world.entity.player.Player;

import java.util.function.Predicate;

//? if >=26.4 {
import com.mojang.serialization.MapCodec;
import net.minecraft.commands.Commands;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionSet;
//?}
//? if >=1.21.11 {
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
//?}

public interface PermissionWrapper {
	static Predicate<CommandSourceStack> commandRequirement() {
		//? if >=26.4 {
		return Commands.hasPermission(new PermissionCheck() {
			@Override
			public boolean check(PermissionSet source) {
				return source.hasPermission(commandLevel(Config.minPermissionLevelForCommands));
			}

			@Override
			public MapCodec<? extends PermissionCheck> codec() {
				return MapCodec.unit(this);
			}
		});
		//?} else {
		/*return source -> hasPermission(source, Config.minPermissionLevelForCommands);
		*///?}
	}

	//? if >=1.21.11 {
	private static Permission commandLevel(int permission) {
		return new Permission.HasCommandLevel(PermissionLevel.byId(permission));
	}

	static boolean hasPermission(Player player, int permission) {
		return player.permissions().hasPermission(commandLevel(permission));
	}

	static boolean hasPermission(CommandSourceStack sourceStack, int permission) {
		return sourceStack.permissions().hasPermission(commandLevel(permission));
	}
	//?} else {
	/*static boolean hasPermission(Player player, int permission) {
		return player.hasPermissions(permission);
	}

	static boolean hasPermission(CommandSourceStack sourceStack, int permission) {
		return sourceStack.hasPermission(permission);
	}
	*///?}
}
