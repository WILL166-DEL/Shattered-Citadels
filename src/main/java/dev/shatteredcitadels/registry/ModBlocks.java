package dev.shatteredcitadels.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import dev.shatteredcitadels.ShatteredCitadels;
import dev.shatteredcitadels.block.CitadelSealBlock;
import dev.shatteredcitadels.block.CitadelSealBlockEntity;
import dev.shatteredcitadels.item.CitadelCompassItem;
import dev.shatteredcitadels.item.CyberMapItem;
import dev.shatteredcitadels.item.MapBlueprintItem;
import dev.shatteredcitadels.item.WristbandItem;

public final class ModBlocks {
	private static final List<Item> ALL = new ArrayList<>();

	/** The warded blocks are the protected core of every arena. Players can mine them slowly; bosses cannot break them. */
	public static final Block WARDED_BRICKS = register("warded_bricks", Block::new, warded(0));
	public static final Block WARDED_PILLAR = register("warded_pillar", RotatedPillarBlock::new, warded(0));
	public static final Block WARDED_LAMP = register("warded_lamp", Block::new, warded(15));
	public static final Block CITADEL_SEAL = register("citadel_seal", CitadelSealBlock::new,
			BlockBehaviour.Properties.of().strength(-1, 3_600_000).sound(SoundType.LODESTONE).lightLevel(state -> 10).noLootTable());

	public static final BlockEntityType<CitadelSealBlockEntity> SEAL_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			ShatteredCitadels.id("citadel_seal"), FabricBlockEntityTypeBuilder.<CitadelSealBlockEntity>create(CitadelSealBlockEntity::new, CITADEL_SEAL).build());

	public static final Item COMPASS = item("citadel_compass", CitadelCompassItem::new, new Item.Properties().stacksTo(1));

	public static final Item CYBER_MAP = item("cyber_map", CyberMapItem::new, new Item.Properties().stacksTo(1));
	public static final Item MAP_BLUEPRINT = item("map_blueprint", MapBlueprintItem::new, new Item.Properties().stacksTo(16));
	public static final Item WRISTBAND = item("cyber_wristband", WristbandItem::new, new Item.Properties().stacksTo(1));

	private ModBlocks() {
	}

	private static BlockBehaviour.Properties warded(int light) {
		return BlockBehaviour.Properties.of().strength(30, 3_600_000).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE_TILES).lightLevel(state -> light);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ShatteredCitadels.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		item(name, p -> new BlockItem(block, p), new Item.Properties().useBlockDescriptionPrefix());
		return block;
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ShatteredCitadels.id(name));
		Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
		ALL.add(item);
		return item;
	}

	public static void init() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ShatteredCitadels.id("main"), FabricCreativeModeTab.builder()
				.icon(() -> new ItemStack(COMPASS))
				.title(Component.translatable("itemGroup.shatteredcitadels"))
				.displayItems((params, output) -> ALL.forEach(output::accept))
				.build());
	}
}
