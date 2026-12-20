package com.nadia.utm.registry;

import com.nadia.utm.block.displaylink.utmDisplaySources;
import com.nadia.utm.item.spear.ThrowingSpearItem;
import com.nadia.utm.registry.attachment.utmAttachments;
import com.nadia.utm.registry.attribute.utmAttributes;
import com.nadia.utm.registry.block.utmBlockContainer;
import com.nadia.utm.registry.block.utmBlockEntities;
import com.nadia.utm.registry.block.utmBlocks;
import com.nadia.utm.registry.buffs.utmBuffs;
import com.nadia.utm.registry.codec.utmCodecs;
import com.nadia.utm.registry.data.utmDataComponents;
import com.nadia.utm.registry.entity.utmEntities;
import com.nadia.utm.registry.fluid.utmFluids;
import com.nadia.utm.registry.item.utmArmorMaterials;
import com.nadia.utm.registry.item.utmItems;
import com.nadia.utm.registry.loot.utmLoot;
import com.nadia.utm.registry.particle.utmParticleTypes;
import com.nadia.utm.registry.recipe.utmRecipes;
import com.nadia.utm.registry.sound.utmSounds;
import com.nadia.utm.registry.ui.utmMenus;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.HashSet;
import java.util.Set;

public class utmRegistry {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "utm");
    public static final DeferredRegister.DataComponents COMPONENTS = utmDataComponents.COMPONENTS;
    public static final DeferredRegister.Items ITEMS = utmItems.ITEMS;
    public static final DeferredRegister<?> ARMOR = utmArmorMaterials.ARMOR;
    public static final DeferredRegister.Blocks BLOCKS = utmBlocks.BLOCKS;
    public static final DeferredRegister<?> MENUS = utmMenus.MENUS;
    public static final DeferredRegister<?> BLOCK_ENTITIES = utmBlockEntities.BLOCK_ENTITIES;
    public static final DeferredRegister<?> SOUNDS = utmSounds.SOUNDS;
    public static final DeferredRegister<?> BUFFS = utmBuffs.BUFFS;
    public static final DeferredRegister<?> RECIPE_SERIALIZERS = utmRecipes.RECIPE_SERIALIZERS;
    public static final DeferredRegister<?> PARTICLE_TYPES = utmParticleTypes.PARTICLE_TYPES;
    public static final DeferredRegister<?> GLOBAL_LOOT_MODIFIER_SERIALIZERS = utmLoot.GLOBAL_LOOT_MODIFIER_SERIALIZERS;
    public static final DeferredRegister<?> ATTACHMENTS = utmAttachments.ATTACHMENTS;
    public static final DeferredRegister<?> ATTRIBUTES = utmAttributes.ATTRIBUTES;
    public static final DeferredRegister<?> FLUID_TYPES = utmFluids.FLUID_TYPES;
    public static final DeferredRegister<?> FLUIDS = utmFluids.FLUIDS;
    public static final DeferredRegister<?> DISPLAY_SOURCES = utmDisplaySources.DISPLAY_SOURCES;
    public static final DeferredRegister<?> ENTITY_TYPES = utmEntities.ENTITY_TYPES;
    public static final DeferredRegister<?> ENTITY_DATA_SERIALIZERS = utmCodecs.ENTITY_DATA_SERIALIZERS;

    public static final Set<?> HIDDEN_BLOCKS = new HashSet<>();
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS
            .register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.utm"))
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    .icon(utmItems.MUSIC_DISC_UNDERTALE.ITEM().get()::getDefaultInstance)
                    .displayItems((parameters, output) -> {
                        utmRegistry.BLOCKS.getEntries().forEach(entry -> {
                            if (entry.get() instanceof LiquidBlock || utmBlockContainer.fromBlock(entry.get()).getForDatagen().contains("hideFromCreative"))
                                return;

                            output.accept(entry.get());
                        });
                        utmRegistry.ITEMS.getEntries().forEach(entry -> utmBlockContainer.fromItem(entry.get()).ifPresentOrElse((c) -> {
                            if (!c.getForDatagen().contains("hideFromCreative")) output.accept(entry.get());
                        }, () -> output.accept(entry.get())));
                    }).build());

    public static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(utmBlocks.HEAVY_METAL_ANVIL.ITEM);
        }
    }

    public static void registerAll(IEventBus modEventBus) {
        ENTITY_DATA_SERIALIZERS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        ARMOR.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        DISPLAY_SOURCES.register(modEventBus);
        COMPONENTS.register(modEventBus);
        MENUS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        SOUNDS.register(modEventBus);
        BUFFS.register(modEventBus);
        TABS.register(modEventBus);
        RECIPE_SERIALIZERS.register(modEventBus);
        PARTICLE_TYPES.register(modEventBus);
        GLOBAL_LOOT_MODIFIER_SERIALIZERS.register(modEventBus);
        ATTACHMENTS.register(modEventBus);
        ATTRIBUTES.register(modEventBus);
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
    }

    public static void postRegister() {
        utmDisplaySources.registerSources();

        utmItems.ITEMS.getEntries().stream()
                .map(Holder::value).filter(item -> item instanceof ThrowingSpearItem)
                .forEach(DispenserBlock::registerProjectileBehavior);
    }
}
