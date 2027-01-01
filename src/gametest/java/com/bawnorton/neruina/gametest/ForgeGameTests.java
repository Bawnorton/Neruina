package com.bawnorton.neruina.gametest;

//? if neoforge && >=1.21.5 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod("neruina_test")
public final class ForgeGameTests {
	public ForgeGameTests(IEventBus bus) {
		bus.addListener((RegisterEvent event) -> event.register(Registries.TEST_FUNCTION, tests -> {
			tests.register(Identifier.fromNamespaceAndPath("neruina_test", "entity"), NeruinaGameTests::entity);
			tests.register(Identifier.fromNamespaceAndPath("neruina_test", "blocks"), NeruinaGameTests::blocks);
			tests.register(Identifier.fromNamespaceAndPath("neruina_test", "item"), NeruinaGameTests::item);
		}));
	}
}
*///?} elif !fabric {
/*import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.JUnitLikeTestReporter;
import java.io.File;
import javax.xml.parsers.ParserConfigurationException;
//? if forge {
/^import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
^///?} else {
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
//?}

@Mod("neruina_test")
@GameTestHolder("neruina_test")
@PrefixGameTestTemplate(false)
public final class ForgeGameTests {
	public ForgeGameTests() throws ParserConfigurationException {
		GlobalTestReporter.replaceWith(new JUnitLikeTestReporter(new File("reports/gameTest.xml")));
	}

	@GameTest(template = "empty")
	public static void entity(GameTestHelper helper) {
		NeruinaGameTests.entity(helper);
	}

	@GameTest(template = "empty")
	public static void blocks(GameTestHelper helper) {
		NeruinaGameTests.blocks(helper);
	}

	@GameTest(template = "empty")
	public static void item(GameTestHelper helper) {
		NeruinaGameTests.item(helper);
	}
}
*///?}
