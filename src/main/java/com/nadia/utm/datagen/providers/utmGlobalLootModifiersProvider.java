package com.nadia.utm.datagen.providers;

import com.nadia.utm.registry.item.utmItems;
import com.nadia.utm.registry.loot.AddItemModifier;
import com.nadia.utm.registry.loot.ReplaceItemModifier;
import net.minecraft.advancements.critereon.EntityFlagsPredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.NbtPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemEntityPropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.neoforged.neoforge.common.data.GlobalLootModifierProvider;
import net.neoforged.neoforge.common.loot.LootTableIdCondition;

import java.util.concurrent.CompletableFuture;

public class utmGlobalLootModifiersProvider extends GlobalLootModifierProvider {
    public utmGlobalLootModifiersProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, "utm");
    }
    final float ote = 1/128f;
    @Override
    protected void start() {
        add("elytra_trim_spades_zombie", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/zombie")).build(),
                        LootItemRandomChanceCondition.randomChance(.005f).build()
                },
                utmItems.ELYTRA_TRIM_SPADES.ITEM().get()
        ));

        add("elytra_trim_roadrunner_village", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("chests/village/village_plains_house")).build(),
                        LootItemRandomChanceCondition.randomChance(.75f).build()
                },
                utmItems.ELYTRA_TRIM_ROADRUNNER.ITEM().get()
        ));

        add("elytra_trim_ecologist_trail_ruins", new ReplaceItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("archaeology/trail_ruins_common")).build(),
                        LootItemRandomChanceCondition.randomChance(.05f).build()
                },
                utmItems.ELYTRA_TRIM_ECOLOGIST.ITEM().get()
        ));

        add("elytra_trim_heartstwings_end_city", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("chests/end_city_treasure")).build(),
                        LootItemRandomChanceCondition.randomChance(.20f).build()
                },
                utmItems.ELYTRA_TRIM_HEARTSTWINGS.ITEM().get()
        ));

        add("elytra_trim_lesser_fortress", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("chests/nether_bridge")).build(),
                        LootItemRandomChanceCondition.randomChance(.30f).build()
                },
                utmItems.ELYTRA_TRIM_LESSER.ITEM().get()
        ));

        add("elytra_trim_outward_dungeon", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("chests/simple_dungeon")).build(),
                        LootItemRandomChanceCondition.randomChance(.20f).build()
                },
                utmItems.ELYTRA_TRIM_OUTWARD.ITEM().get()
        ));

        add("elytra_trim_vein_mansion", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("chests/woodland_mansion")).build(),
                        LootItemRandomChanceCondition.randomChance(.50f).build()
                },
                utmItems.ELYTRA_TRIM_VEIN.ITEM().get()
        ));

        // this is completley untested i just fumbled my way trhough it
        add("music_disc_tears_ghast", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/ghast")).build(),
                        LootItemEntityPropertyCondition.hasProperties(
                                LootContext.EntityTarget.DIRECT_ATTACKER,
                                EntityPredicate.Builder.entity().of(EntityType.FIREBALL)
                        ).build()
                },
                utmItems.MUSIC_DISC_TEARS.ITEM().get()
        ));

        add("music_disc_lava_chicken_zombie", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/zombie")).build(),
                        LootItemRandomChanceCondition.randomChance(0.25f).build(),
                        LootItemEntityPropertyCondition.hasProperties(
                                LootContext.EntityTarget.THIS,
                                EntityPredicate.Builder.entity()
                                        .flags(EntityFlagsPredicate.Builder.flags()
                                                .setIsBaby(true))
                        ).build()
                },
                utmItems.MUSIC_DISC_LAVA_CHICKEN.ITEM().get()
        ));

        add("music_disc_undertale_creeper", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/creeper")).build(),
                        LootItemEntityPropertyCondition.hasProperties(
                                LootContext.EntityTarget.THIS,
                                EntityPredicate.Builder.entity()
                                        .nbt(new NbtPredicate(new CompoundTag() {{
                                            putBoolean("powered", true);
                                        }}))
                        ).build(),
                        LootItemEntityPropertyCondition.hasProperties(
                                LootContext.EntityTarget.DIRECT_ATTACKER,
                                EntityPredicate.Builder.entity().of(EntityType.SPECTRAL_ARROW)
                        ).build()
                },
                utmItems.MUSIC_DISC_UNDERTALE.ITEM().get()
        ));

        add("music_disc_woods_warden", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/warden")).build(),
                },
                utmItems.MUSIC_DISC_WOODS.ITEM().get()
        ));


        add("silver_watch_zombie", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/zombie")).build(),
                        LootItemRandomChanceCondition.randomChance(ote*2).build()
                },
                utmItems.SILVER_WATCH.ITEM().get()
        ));
        add("wishbone_skeleton", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/skeleton")).build(),
                        LootItemRandomChanceCondition.randomChance(ote*2).build()
                },
                utmItems.WISHBONE.ITEM().get()
        ));
        add("miracle_web_spider", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/spider")).build(),
                        LootItemRandomChanceCondition.randomChance(ote*2).build()
                },
                utmItems.MIRACLE_WEB.ITEM().get()
        ));
        add("creeper_soul_creeper", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/creeper")).build(),
                        LootItemRandomChanceCondition.randomChance(ote*2).build()
                },
                utmItems.CREEPER_SOUL.ITEM().get()
        ));

        add("remember_me_wither", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/wither")).build(),
                        LootItemRandomChanceCondition.randomChance(ote*4).build()
                },
                utmItems.REMEMBER_ME.ITEM().get()
        ));
        add("quadent_drowned", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/drowned")).build(),
                        LootItemRandomChanceCondition.randomChance(ote).build()
                },
                utmItems.QUADENT.ITEM().get()
        ));
        add("cursed_experience_enderman", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/enderman")).build(),
                        LootItemRandomChanceCondition.randomChance(ote).build()
                },
                utmItems.CURSED_EXPERIENCE.ITEM().get()
        ));
        add("golden_tooth_brute", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/piglin_brute")).build(), //todo
                        LootItemRandomChanceCondition.randomChance(ote*2).build()
                },
                utmItems.GOLDEN_TOOTH.ITEM().get()
        ));
        add("forbidden_apple_husk", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/husk")).build(),
                        LootItemRandomChanceCondition.randomChance(ote).build()
                },
                utmItems.FORBIDDEN_APPLE.ITEM().get()
        ));
        add("mighty_mass_silverfish", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/silverfish")).build(),
                        LootItemRandomChanceCondition.randomChance(ote*2).build()
                },
                utmItems.MIGHTY_MASS.ITEM().get()
        ));
        add("bezoar_cave_spider", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/cave_spider")).build(),
                        LootItemRandomChanceCondition.randomChance(ote).build()
                },
                utmItems.BEZOAR.ITEM().get()
        ));
        add("ender_dragon_scale_ender_dragon", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/ender_dragon")).build(),
                        LootItemRandomChanceCondition.randomChance(ote*64).build()
                },
                utmItems.ENDER_DRAGON_SCALE.ITEM().get()
        ));
        add("aero_shades_breeze", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/breeze")).build(),
                        LootItemRandomChanceCondition.randomChance(ote).build()
                },
                utmItems.AERO_SHADES.ITEM().get()
        ));
        add("pr_drop_ghast", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/ghast")).build(),
                        LootItemRandomChanceCondition.randomChance(ote).build()
                },
                utmItems.PR_DROP.ITEM().get()
        ));
        add("vitamins_elder_guardian", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/elder_guardian")).build(),
                        LootItemRandomChanceCondition.randomChance(ote*16).build()
                },
                utmItems.VITAMINS.ITEM().get()
        ));
        add("flying_squirrel_phantom", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/phantom")).build(),
                        LootItemRandomChanceCondition.randomChance(ote*4).build()
                },
                utmItems.FLYING_SQUIRREL.ITEM().get()
        ));
        add("shulker_heart_shulker", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/shulker")).build(),
                        LootItemRandomChanceCondition.randomChance(ote).build()
                },
                utmItems.SHULKER_HEART .ITEM().get()
        ));
        add("overclock_ring_stray", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/stray")).build(),
                        LootItemRandomChanceCondition.randomChance(ote).build()
                },
                utmItems.OVERCLOCKING_RING.ITEM().get()
        ));
        add("ravager_nose_ravager", new AddItemModifier(
                new LootItemCondition[]{
                        LootTableIdCondition.builder(ResourceLocation.withDefaultNamespace("entities/ravager")).build(),
                        LootItemRandomChanceCondition.randomChance(ote*8).build()
                },
                utmItems.RAVAGER_NOSE.ITEM().get()
        ));
    }
}