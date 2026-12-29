package com.nadia.utm.registry.block;

import com.nadia.utm.block.GrateBlock;
import com.nadia.utm.block.HeavyMetalAnvilBlock;
import com.nadia.utm.block.InterdictorBlock;
import com.nadia.utm.block.LaunchContraptionBlock;
import com.nadia.utm.block.displaylink.utmDisplaySources;
import com.nadia.utm.block.misc.BluckyBlock;
import com.nadia.utm.block.misc.aerowall.AerowallBlock;
import com.nadia.utm.block.misc.citywalls.CitywallsBlock;
import com.nadia.utm.block.misc.gimbal.GimbalBlock;
import com.nadia.utm.block.misc.gimbal.GimbalPlateBlock;
import com.nadia.utm.block.misc.glint_table.GlintTableBlock;
import com.nadia.utm.block.misc.large_basin.LargeBasinBlock;
import com.nadia.utm.block.misc.loader.BlockChunkLoaderBlock;
import com.nadia.utm.block.misc.loader.PlayerChunkLoaderBlock;
import com.nadia.utm.block.misc.oxygen_collector.OxygenCollectorBlock;
import com.nadia.utm.block.misc.oxygen_furnace.OxygenFurnaceBlock;
import com.nadia.utm.block.misc.regen_disc.RegenDiscBlock;
import com.nadia.utm.block.misc.sealer.biome.BiomeSealerBlock;
import com.nadia.utm.block.misc.sealer.porta.PortasealerBlock;
import com.nadia.utm.block.propulsion.ion.IonJetBlock;
import com.nadia.utm.block.propulsion.liquid.LiquidFuelThrusterBlock;
import com.nadia.utm.block.propulsion.solid.SolidThrusterBlock;
import com.nadia.utm.registry.fluid.utmFluids;
import com.nadia.utm.registry.item.utmItems;
import com.nadia.utm.registry.item.utmRarities;
import com.nadia.utm.registry.tags.utmTags;
import com.nadia.utm.registry.utmRegistry;
import com.nadia.utm.utm;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.processing.basin.BasinMovementBehaviour;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import static com.nadia.utm.client.ponder.utmPonderPlugin.A23;
import static com.nadia.utm.client.ponder.utmPonderPlugin.OXYGEN;
import static com.simibubi.create.infrastructure.ponder.AllCreatePonderTags.CONTRAPTION_ACTOR;

public class utmBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("utm");

    public static <B extends Block> DeferredBlock<B> register(String name, Function<BlockBehaviour.Properties, ? extends B> func, BlockBehaviour.Properties props) {
        return BLOCKS.registerBlock(name, func, props);
    }

    public static <B extends Block> utmBlockContainer<B, BlockItem> dualRegister(String name, Function<BlockBehaviour.Properties, ? extends B> func, BlockBehaviour.Properties props) {
        List<Consumer<? super B>> blockCallbacks = new ArrayList<>();
        List<BiConsumer<? super B, BlockItem>> pairCallbacks = new ArrayList<>();

        pairCallbacks.add((b, item) -> {
            if (utm.isClient()) {
                TooltipModifier modifier = new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE).andThen(TooltipModifier.mapNull(KineticStats.create(item)));
                TooltipModifier.REGISTRY.register(item, modifier);
            }
        });

        Function<BlockBehaviour.Properties, B> wrappedFunc = p -> {
            B b = func.apply(p);
            blockCallbacks.forEach(c -> c.accept(b));
            return b;
        };

        DeferredBlock<B> blockTarget = register(name, wrappedFunc, props);

        DeferredItem<BlockItem> itemTarget = utmRegistry.ITEMS.registerItem(name, p -> {
            // TODO: lold ont do this slop - nadia
            if (name.equals("blucky_block"))
                p.rarity(utmRarities.BLUE.getValue());

            BlockItem i = new BlockItem(blockTarget.get(), p);
            pairCallbacks.forEach(c -> c.accept(blockTarget.get(), i));
            return i;
        });

        return new utmBlockContainer<>(name, blockTarget, itemTarget, blockCallbacks);
    }

    public static final utmBlockContainer<HeavyMetalAnvilBlock, BlockItem> HEAVY_METAL_ANVIL = dualRegister("heavy_metal_anvil", HeavyMetalAnvilBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(7.0f)
            .explosionResistance(2500f).sound(SoundType.ANVIL)).dropSelf().inheritModel().minePick().mineTier(3).tags(BlockTags.ANVIL, ItemTags.ANVIL);

    public static final utmBlockContainer<GlintTableBlock, BlockItem> GLINT_TABLE = dualRegister("glint_table", GlintTableBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(3.0f)
            .explosionResistance(25f).sound(SoundType.WOOD)).dropSelf().inheritModel().mineAxe();

    public static final utmBlockContainer<LaunchContraptionBlock, BlockItem> LAUNCH_CONTRAPTION = dualRegister("launch_contraption", LaunchContraptionBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(3.0f)
            .sound(SoundType.METAL)
            .noOcclusion()
            .isViewBlocking((state, level, pos) -> false)
            .isSuffocating((state, level, pos) -> false))
            .dropSelf().inheritModel().ponder(A23, CONTRAPTION_ACTOR).minePick();

    public static final utmBlockContainer<OxygenCollectorBlock, BlockItem> OXYGEN_COLLECTOR = dualRegister("oxygen_collector", OxygenCollectorBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(3.0f)
            .sound(SoundType.METAL)
            .noOcclusion()
            .isViewBlocking((state, level, pos) -> false)
            .isSuffocating((state, level, pos) -> false))
            .stress(8).dropSelf().ponder(A23, OXYGEN).minePick().tags(utmTags.BLOCK.BYPASS_RPM);

    public static final utmBlockContainer<OxygenFurnaceBlock, BlockItem> OXYGEN_FURNACE = dualRegister("oxygen_furnace", OxygenFurnaceBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(5.0f)
            .explosionResistance(50f).sound(SoundType.METAL)
            .noOcclusion())
            .dropSelf().inheritModel().ponder(A23, OXYGEN).minePick();

    public static final utmBlockContainer<PortasealerBlock, BlockItem> PORTASEALER = dualRegister("portasealer", PortasealerBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(2.0f)
            .explosionResistance(50f).sound(SoundType.METAL)
            .noOcclusion().isSuffocating((s, l, p) -> false)
            .isViewBlocking((s, l, p) -> false))
            .dropSelf().inheritModel().ponder(A23, OXYGEN).minePick();

    public static final utmBlockContainer<BiomeSealerBlock, BlockItem> BIOME_SEALER = dualRegister("biome_sealer", BiomeSealerBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(5.0f)
            .explosionResistance(50f).sound(SoundType.METAL))
            .dropSelf().inheritModel().ponder(A23, OXYGEN).minePick().stress(2).displaySource(utmDisplaySources.SEALER::get, false);

    public static final utmBlockContainer<BlockChunkLoaderBlock, BlockItem> CHUNK_LOADER = dualRegister("chunk_loader", BlockChunkLoaderBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(5.0f)
            .explosionResistance(25f).sound(SoundType.WOOD)
            .noOcclusion()).dropSelf().inheritModel().mineAxe().mineTier(1);

    public static final utmBlockContainer<PlayerChunkLoaderBlock, BlockItem> PLAYER_CHUNK_LOADER = dualRegister("player_chunk_loader", PlayerChunkLoaderBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(5.0f)
            .explosionResistance(25f).sound(SoundType.WOOD)
            .noOcclusion()).dropSelf().inheritModel().mineAxe().mineTier(1);

    public static final utmBlockContainer<GrateBlock, BlockItem> GRATE = dualRegister("grate", GrateBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(1.0f)
            .sound(SoundType.CHAIN)
            .noOcclusion()
            .isViewBlocking((state, level, pos) -> false)
            .isSuffocating((state, level, pos) -> false)).dropSelf().inheritModel().minePick();

    public static final utmBlockContainer<AerowallBlock, BlockItem> AERO_WALL = dualRegister("aerowall", AerowallBlock::new, BlockBehaviour.Properties.of()
            .instabreak()
            .sound(SoundType.SLIME_BLOCK)
            .noOcclusion()
            .noCollission()
            .isViewBlocking((state, level, pos) -> false)
            .isSuffocating((state, level, pos) -> false)).dropSelf().tags(utmTags.BLOCK.SEAL_NOPROP).tooltip("item.utm.aerowall.tooltip");

    public static final utmBlockContainer<LargeBasinBlock, BlockItem> LARGE_BASIN = dualRegister("large_basin", LargeBasinBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(10f)
            .sound(SoundType.METAL)
            .noOcclusion()
            .isViewBlocking((state, level, pos) -> false)
            .isSuffocating((state, level, pos) -> false))
            .dropSelf().tags(utmTags.BLOCK.SEAL_NOPROP)
            .minePick().mineTier(3)
            .onRegister(MovementBehaviour.movementBehaviour(new BasinMovementBehaviour()));


    public static final utmBlockContainer<RegenDiscBlock, BlockItem> REGEN_DISC = dualRegister("regen_disc", RegenDiscBlock::new, BlockBehaviour.Properties.of()
            .instabreak()
            .sound(SoundType.METAL)
            ).inheritModel().cube().dropSelf().tags(utmTags.BLOCK.BYPASS_RPM).stress(32, true);

    public static final utmBlockContainer<CitywallsBlock, BlockItem> CITYWALLS_METAL = dualRegister("citywalls_metal", CitywallsBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(1.0f)
            .sound(SoundType.ANCIENT_DEBRIS)
            .noOcclusion()
            .isViewBlocking((state, level, pos) -> false)
            .isSuffocating((state, level, pos) -> false)).dropSelf(),
            OUTPOSTWALLS_METAL = dualRegister("outpostwalls_metal", CitywallsBlock::new, BlockBehaviour.Properties.of()
                    .destroyTime(1.0f)
                    .sound(SoundType.ANCIENT_DEBRIS)
                    .noOcclusion()
                    .isViewBlocking((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)).dropSelf(),
            OUTPOSTWALLS_SHRINE = dualRegister("outpostwalls_shrine", CitywallsBlock::new, BlockBehaviour.Properties.of()
                    .destroyTime(1.0f)
                    .sound(SoundType.ANCIENT_DEBRIS)
                    .noOcclusion()
                    .isViewBlocking((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)).dropSelf(),
            CITYWALLS_SHRINE = dualRegister("citywalls_shrine", CitywallsBlock::new, BlockBehaviour.Properties.of()
                    .destroyTime(1.0f)
                    .sound(SoundType.ANCIENT_DEBRIS)
                    .noOcclusion()
                    .isViewBlocking((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)).dropSelf();
    public static final utmBlockContainer<InterdictorBlock, BlockItem> INTERDICTOR = dualRegister("interdictor", InterdictorBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(10.0f)
            .sound(SoundType.NETHERITE_BLOCK)
            .noOcclusion()
            .isViewBlocking((state, level, pos) -> false)
            .isSuffocating((state, level, pos) -> false)).dropSelf().inheritModel();
    public static final utmBlockContainer<Block, BlockItem> FLINT_BLOCK = dualRegister("flint_block", Block::new, BlockBehaviour.Properties.of()
            .destroyTime(10.0f)
            .sound(SoundType.GRAVEL)).dropSelf().inheritModel().mineShovel();
    public static final utmBlockContainer<Block, BlockItem> FLINT_BLOCK_BLOCK = dualRegister("flint_block_block", Block::new, BlockBehaviour.Properties.of()
            .destroyTime(100.0f)
            .sound(SoundType.GRAVEL)).dropSelf().inheritModel().mineShovel();
    public static final utmBlockContainer<Block, BlockItem> CHARCOAL_BLOCK = dualRegister("charcoal_block", Block::new, BlockBehaviour.Properties.of()
            .destroyTime(2.0f)
            .sound(SoundType.STONE)).dropSelf().cube().inheritModel().mineShovel();

    public static final utmBlockContainer<Block, BlockItem> PURE_CRYSTAL = dualRegister("pure_crystal", Block::new, BlockBehaviour.Properties.of() // i dont rememebr what this is for.
            .destroyTime(5.0f)
            .explosionResistance(31)
            .sound(SoundType.AMETHYST)).cube().dropSelf().inheritModel().minePick();

    public static final DeferredBlock<LiquidBlock> LIQUID_OXYGEN_BLOCK = BLOCKS.register("liquid_oxygen",
            () -> new LiquidBlock(utmFluids.LIQUID_OXYGEN.get(),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable()));

    public static final DeferredBlock<LiquidBlock> MOLTEN_STEEL_BLOCK = BLOCKS.register("molten_steel",
            () -> new LiquidBlock(utmFluids.MOLTEN_STEEL.get(),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.LAVA).noLootTable()));

    public static final DeferredBlock<LiquidBlock> ANTIWATER_BLOCK = BLOCKS.register("antiwater",
            () -> new LiquidBlock(utmFluids.ANTIWATER.get(),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable()));

    public static final DeferredBlock<LiquidBlock> MUNDANEWATER_BLOCK = BLOCKS.register("mundane",
            () -> new LiquidBlock(utmFluids.MUNDANEWATER.get(),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.LAVA).noLootTable()));

    public static final utmBlockContainer<Block, BlockItem> ALUMINUM_ORE = dualRegister("aluminum_ore", Block::new, BlockBehaviour.Properties.of()
            .destroyTime(3)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE)).dropOre(utmItems.RAW_ALUMINUM).cube().inheritModel().minePick().mineTier(2);

    public static final utmBlockContainer<Block, BlockItem> MAGNESIUM_ORE = dualRegister("magnesium_ore", Block::new, BlockBehaviour.Properties.of()
            .destroyTime(3)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE)).dropOre(utmItems.RAW_MAGNESIUM).cube().inheritModel().minePick().mineTier(2);


    public static final utmBlockContainer<Block, BlockItem> THANOS_BLOCKS = dualRegister("thanos_blocks", Block::new, BlockBehaviour.Properties.of()
            .destroyTime(1)
            //make it lightweight. like aero style. but its super durabile
            .noLootTable()
            .sound(SoundType.SLIME_BLOCK)).cube().inheritModel().minePick().mineHoe();
    public static final utmBlockContainer<Block, BlockItem> THANOS_BLOCKS_EVILES = dualRegister("thanos_blocks_eviles", Block::new, BlockBehaviour.Properties.of()
            .destroyTime(20)
            //make it heavy. like not aero style. but its super fragiel
            .noLootTable()
            .sound(SoundType.SLIME_BLOCK)).cube().inheritModel().minePick().mineHoe();
    public static final utmBlockContainer<Block, BlockItem> ARID_BLOCK = dualRegister("arid_block", Block::new, BlockBehaviour.Properties.of()
            .destroyTime(6)
            .sound(SoundType.HEAVY_CORE)).cube().inheritModel().dropSelf().minePick();

    // propulsion
    public static final utmBlockContainer<IonJetBlock, BlockItem> ION_JET = dualRegister("ion_jet", IonJetBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(3)
            .noOcclusion()
            .sound(SoundType.METAL)).dropSelf().inheritModel().minePick().mineTier(2).stress(8).tags(utmTags.BLOCK.BYPASS_RPM);

    public static final utmBlockContainer<LiquidFuelThrusterBlock, BlockItem> LIQUID_THRUSTER = dualRegister("liquid_thruster", LiquidFuelThrusterBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(3)
            .noOcclusion()
            .sound(SoundType.METAL)).dropSelf().inheritModel().minePick().mineTier(2);

    public static final utmBlockContainer<SolidThrusterBlock, BlockItem> SOLID_THRUSTER = dualRegister("solid_thruster", SolidThrusterBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(3)
            .noOcclusion()
            .sound(SoundType.METAL)).dropSelf().inheritModel().minePick().mineTier(2);

    public static final utmBlockContainer<GimbalBlock, BlockItem> GIMBAL = dualRegister("gimbal", GimbalBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(3)
            .noOcclusion()
            .sound(SoundType.METAL)).dropSelf().inheritModel().minePick().mineTier(2);

    public static final utmBlockContainer<GimbalPlateBlock, BlockItem> GIMBAL_PLATE = dualRegister("gimbal_plate", GimbalPlateBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(3)
            .noOcclusion()
            .sound(SoundType.METAL)).dropSelf().inheritModel().minePick().mineTier(2).hideFromTab();

    public static final utmBlockContainer<BluckyBlock, BlockItem> BLUCKY_BLOCK = dualRegister("blucky_block", BluckyBlock::new, BlockBehaviour.Properties.of()
            .destroyTime(2)
            .sound(SoundType.COPPER))
            .cube().inheritModel().minePick().mineTier(1).dropNull();

    public static final utmBlockContainer<TorchBlock, BlockItem> STURDY_TORCH = dualRegister("sturdy_torch", (props) -> new TorchBlock(ParticleTypes.SMALL_FLAME,props), BlockBehaviour.Properties.of()
            .destroyTime(1)).inheritModel().tags(utmTags.BLOCK.SWING_POINT).dropSelf();

}
