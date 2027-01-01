package com.bawnorton.neruina.gametest;

import com.bawnorton.neruina.Neruina;
import com.bawnorton.neruina.config.Config;
import com.bawnorton.neruina.handler.TickHandler;
import com.bawnorton.neruina.util.TickingEntry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

//? if >=1.21.11 {
import net.minecraft.server.permissions.LevelBasedPermissionSet;
//?}

final class NeruinaGameTests {
	static void entity(GameTestHelper helper) {
		TickHandler ticks = Neruina.getInstance().getTickHandler();
        ServerLevel level = helper.getLevel();
        ItemEntity entity = helper.spawnItem(Items.COMPASS, new BlockPos(1, 2, 1));
		level.guardEntityTick(NeruinaGameTests::failTick, entity);
		check(helper, ticks.isErrored(entity), "The failed entity was not suspended");
        UUID id = ticks.getTickingEntryId(entity).orElseThrow();
        TickingEntry entry = ticks.getTickingEntry(id);
		check(helper, entry != null && entry.getCause() == entity, "The failed entity was not tracked");

		level.guardEntityTick(e -> e.setNoGravity(true), entity);
		check(helper, !entity.isNoGravity(), "The suspended entity still ticked");

        MinecraftServer server = level.getServer();
        CommandSourceStack source = server.createCommandSourceStack().withLevel(level).withSuppressedOutput();
		String resume = "neruina resume entity " + entity.getUUID();
		//? if >=1.21.11 {
        CommandSourceStack moderator = source.withPermission(LevelBasedPermissionSet.MODERATOR);
        CommandSourceStack gamemaster = source.withPermission(LevelBasedPermissionSet.GAMEMASTER);
		//?} else {
        /*CommandSourceStack moderator = source.withPermission(1);
        CommandSourceStack gamemaster = source.withPermission(2);
		*///?}
		server.getCommands().performPrefixedCommand(moderator, resume);
		check(helper, ticks.isErrored(entity), "Level 1 could run an operator command");
		int originalLevel = Config.minPermissionLevelForCommands;
		try {
			Config.minPermissionLevelForCommands = 3;
			server.getCommands().performPrefixedCommand(gamemaster, resume);
			check(helper, ticks.isErrored(entity), "The command ignored a change to the permission level");
		} finally {
			Config.minPermissionLevelForCommands = originalLevel;
		}
		server.getCommands().performPrefixedCommand(gamemaster, resume);
		check(helper, !ticks.isErrored(entity) && ticks.getTickingEntry(id) == null, "Level 2 could not resume the entity");
		level.guardEntityTick(e -> e.setNoGravity(true), entity);
		check(helper, entity.isNoGravity(), "The resumed entity did not tick");
		helper.succeed();
	}

	static void blocks(GameTestHelper helper) {
		TickHandler ticks = Neruina.getInstance().getTickHandler();
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        CommandSourceStack source = server.createCommandSourceStack().withLevel(level).withSuppressedOutput();
        BlockPos relative = new BlockPos(1, 1, 1);
        BlockPos pos = helper.absolutePos(relative);
		String coords = Neruina.getInstance().getMessageHandler().posAsNums(pos);

		helper.setBlock(relative, Blocks.CAMPFIRE);
        BlockEntity campfire = level.getBlockEntity(pos);
        BlockEntityTicker<?> ticker = campfire.getBlockState().getTicker(level, campfire.getType());
		ticks.safelyTickBlockEntity(ticker, level, pos, campfire.getBlockState(), campfire, NeruinaGameTests::failTick);
		check(helper, ticks.isErrored(campfire), "The campfire was not suspended");
		server.getCommands().performPrefixedCommand(source, "neruina resume block_entity " + coords);
		check(helper, !ticks.isErrored(campfire), "The campfire did not resume");

		helper.setBlock(relative, Blocks.FARMLAND);
        BlockState state = level.getBlockState(pos);
		ticks.safelyTickBlockState(state, level, pos, level.getRandom(), NeruinaGameTests::failTick);
		check(helper, ticks.isErrored(state, pos), "The farmland was not suspended");
		server.getCommands().performPrefixedCommand(source, "neruina resume block_state " + coords);
		check(helper, !ticks.isErrored(state, pos), "The farmland did not resume");
		helper.succeed();
	}

	static void item(GameTestHelper helper) {
		TickHandler ticks = Neruina.getInstance().getTickHandler();
		//? if >1.20.1 {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		//?} else {
		/*Player player = helper.makeMockSurvivalPlayer();
		*///?}
        ItemStack stack = new ItemStack(Items.COMPASS);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		//? if forge {
		/*ticks.safelyTickItemStack(stack, helper.getLevel(), player, 0, 0, NeruinaGameTests::failTick);
		*///?} elif <=1.21.1 {
		/*ticks.safelyTickItemStack(stack, helper.getLevel(), player, 0, true, NeruinaGameTests::failTick);
		*///?} else {
		ticks.safelyTickItemStack(stack, helper.getLevel(), player, EquipmentSlot.MAINHAND, 0, NeruinaGameTests::failTick);
		//?}
		check(helper, ticks.isErrored(stack), "The compass was not suspended");
		check(helper, player.getMainHandItem() == stack, "The suspended compass was removed from the inventory");
		ticks.removeErrored(stack);
		check(helper, !ticks.isErrored(stack), "The compass did not resume");
		helper.succeed();
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		//? if >1.21.1 {
		helper.assertTrue(condition, Component.literal(message));
		//?} else {
		/*helper.assertTrue(condition, message);
		*///?}
	}

	private static Void failTick(Object... args) {
		throw new RuntimeException("Expected GameTest tick failure");
	}
}
