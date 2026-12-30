package com.bawnorton.neruina.data;

import net.minecraft.DetectedVersion;
import net.minecraft.data.PackOutput;
import net.minecraft.data.metadata.PackMetadataGenerator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.util.InclusiveRange;

//? if fabric {
import dev.kikugie.fletching_table.fabric.Entrypoint;
import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

@Entrypoint("fabric-datagen")
public final class NeruinaDataGen implements DataGeneratorEntrypoint {
	@Override
	public void onInitializeDataGenerator(FabricDataGenerator generator) {
		FabricDataGenerator.Pack.Factory<PackMetadataGenerator> provider = NeruinaDataGen::packMetadata;
		generator.createPack().addProvider(provider);
	}
//?} else {
/*import com.bawnorton.neruina.Neruina;
//? if neoforge {
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;
//?} else {
/^import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
^///?}

@EventBusSubscriber(modid = Neruina.MOD_ID)
public final class NeruinaDataGen {
	@SubscribeEvent
	//? if >=1.21.5 {
	public static void gatherServerData(GatherDataEvent.Server event) {
	//?} else {
	/^public static void gatherData(GatherDataEvent event) {
	^///?}
		//? if >=26.4 {
		event.addProvider(NeruinaDataGen::packMetadata);
		//?} else {
		/^var generator = event.getGenerator();
		generator.addProvider(true, packMetadata(generator.getPackOutput()));
		^///?}
	}
*///?}

	private static PackMetadataGenerator packMetadata(PackOutput output) {
		Component description = Component.literal("${mod_description}");
		//? if >=1.21.6 {
		var version = DetectedVersion.BUILT_IN.packVersion(PackType.SERVER_DATA);
		//?} else {
		/*int version = DetectedVersion.BUILT_IN.getPackVersion(PackType.SERVER_DATA);
		*///?}
		//? if >=1.21.10 {
		return new PackMetadataGenerator(output).add(
				PackMetadataSection.SERVER_TYPE,
				new PackMetadataSection(description, InclusiveRange.create(version, version).getOrThrow())
		);
		//?} elif >1.20.1 {
		/*return new PackMetadataGenerator(output).add(PackMetadataSection.TYPE,
				new PackMetadataSection(description, version, java.util.Optional.empty()));
		*///?} else {
		/*return new PackMetadataGenerator(output).add(PackMetadataSection.TYPE,
				new PackMetadataSection(description, version));
		*///?}
	}
}
