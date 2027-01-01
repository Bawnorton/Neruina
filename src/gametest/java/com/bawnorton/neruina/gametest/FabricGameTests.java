package com.bawnorton.neruina.gametest;

//? if fabric {
import net.minecraft.gametest.framework.GameTestHelper;
//? if >=1.21.5 {
import net.fabricmc.fabric.api.gametest.v1.GameTest;
//?} else {
/*import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
*///?}

public final class FabricGameTests {
	//~ if <1.21.5 '@GameTest' -> '@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)' as _
	@GameTest
	public void entity(GameTestHelper helper) {
		NeruinaGameTests.entity(helper);
	}

	@GameTest
	public void blocks(GameTestHelper helper) {
		NeruinaGameTests.blocks(helper);
	}

	@GameTest
	public void item(GameTestHelper helper) {
		NeruinaGameTests.item(helper);
	}
}
//?}
