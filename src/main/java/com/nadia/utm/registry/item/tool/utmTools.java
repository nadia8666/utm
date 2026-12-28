package com.nadia.utm.registry.item.tool;

import com.nadia.utm.behavior.parkour.gear.GearTypes;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.item.*;
import com.nadia.utm.item.spear.TNTThrowingSpearItem;
import com.nadia.utm.item.spear.ThrowingSpearItem;
import com.nadia.utm.registry.data.utmDataComponents;
import com.nadia.utm.registry.item.utmItemContainer;
import com.nadia.utm.registry.item.utmRarities;
import com.nadia.utm.registry.tags.utmTags;
import com.nadia.utm.registry.utmRegistry;
import com.nadia.utm.tool.CopperSword;
import com.nadia.utm.tool.Paxel;
import com.nadia.utm.tool.ShartSword;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.theillusivec4.curios.api.CurioAttributeModifiers;
import top.theillusivec4.curios.common.inventory.CurioSlot;

import java.util.function.Supplier;

import static com.nadia.utm.registry.item.utmArmorMaterials.*;

@ForceLoad(deps = {utmRegistry.class, utmTags.class})
public class utmTools {
    public static final DeferredRegister.Items TOOLS = utmRegistry.ITEMS;

    public static <I extends Item> utmItemContainer<I> register(String name, Supplier<I> func) {
        DeferredItem<I> item = TOOLS.register(name, func);
        return new utmItemContainer<>(name, item);
    }

    public static utmItemContainer<Item> register(String name, Item.Properties properties) {
        DeferredItem<Item> item = TOOLS.registerItem(name, Item::new, properties);
        return new utmItemContainer<>(name, item);
    }

    public static utmItemContainer<Item> register(String name) {
        DeferredItem<Item> item = TOOLS.registerItem(name, Item::new, new Item.Properties());
        return new utmItemContainer<>(name, item);
    }




    //tiers

    public static final Tier TIER_COPPER = utmToolBuilder.buildTier(
            BlockTags.INCORRECT_FOR_IRON_TOOL, 0, 7f, 2, 67,
            () -> Ingredient.of(Tags.Items.INGOTS_COPPER));



    //copper

    public static final utmItemContainer<CopperSword> COPPER_SWORD = register("copper_sword", () -> new CopperSword(TIER_COPPER,
            new Item.Properties().attributes(
                    SwordItem.createAttributes(TIER_COPPER, 5, -2.4f)
            ))
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS).handheld();

    public static final utmItemContainer<ShovelItem> COPPER_SHOVEL = register("copper_shovel", () -> new ShovelItem(TIER_COPPER,
            new Item.Properties().attributes(
                    ShovelItem.createAttributes(TIER_COPPER, 1.5f, -3)
            ))
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SHOVELS).handheld();

    public static final utmItemContainer<AxeItem> COPPER_AXE = register("copper_axe", () -> new AxeItem(TIER_COPPER,
            new Item.Properties().attributes(
                    AxeItem.createAttributes(TIER_COPPER, 6.111f, -3.98f)
            ))
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.AXES).handheld();

    public static final utmItemContainer<PickaxeItem> COPPER_PICKAXE = register("copper_pickaxe", () -> new PickaxeItem(TIER_COPPER,
            new Item.Properties().attributes(
                    PickaxeItem.createAttributes(TIER_COPPER, 1, -1)
            ))
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.PICKAXES).handheld();

    public static final utmItemContainer<HoeItem> COPPER_HOE = register("copper_hoe", () -> new HoeItem(TIER_COPPER,
            new Item.Properties().attributes(
                    HoeItem.createAttributes(TIER_COPPER, 0, -1)
            ))
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.HOES).handheld();

  //  public static final utmItemContainer<FiddleheadItem> FIDDLEHEAD = register("fiddlehead", () -> new FiddleheadItem(new Item.Properties().durability(1000).rarity(Rarity.RARE).stacksTo(1))); //used to be 72000
  public static final utmItemContainer<FiddleheadItem> FIDDLEHEAD = register("fiddlehead", () -> {
              Tier tier = utmToolBuilder.buildTier(
                      BlockTags.INCORRECT_FOR_WOODEN_TOOL, 16800, 2f, 0f, 0, () -> Ingredient.EMPTY
              );
              return new FiddleheadItem(tier, new Item.Properties().attributes(
                      CaneItem.createAttributes(tier, 7.5f, -3f,4f)).rarity(Rarity.RARE).stacksTo(1));
          }
  );


    public static final utmItemContainer<NetherytraItem> NETHERYTRA = register("netherytra", () -> new NetherytraItem(new Item.Properties().durability(850).fireResistant().rarity(Rarity.RARE)))
            .tags(Tags.Items.ENCHANTABLES, ItemTags.EQUIPPABLE_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.CHEST_ARMOR_ENCHANTABLE).generated();

    public static final utmItemContainer<SwordItem> OBSIDIAN_SWORD = register("obsidian_sword", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 4200, 1f, 0f, 5, () -> Ingredient.of(Tags.Items.OBSIDIANS)
                );
                return new SwordItem(tier, new Item.Properties().attributes(
                        SwordItem.createAttributes(tier, 12, -3.75f)).rarity(Rarity.UNCOMMON));
            }
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS).handheld();

    private static final Tier TIER_ENCHANTED_SWORD = utmToolBuilder.buildTier(
            BlockTags.INCORRECT_FOR_WOODEN_TOOL, 8200, 1f, 0f, 25, () -> Ingredient.EMPTY
    );

    public static final utmItemContainer<SwordItem> ENCHANTED_SWORD_RED = register("enchanted_sword_red", () -> new SwordItem(TIER_ENCHANTED_SWORD,
            new Item.Properties().attributes(
                    SwordItem.createAttributes(TIER_ENCHANTED_SWORD, 5, -2.4f)
            ))
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS).handheld();

    public static final utmItemContainer<SwordItem> ENCHANTED_SWORD_GREEN = register("enchanted_sword_green", () -> new SwordItem(TIER_ENCHANTED_SWORD,
            new Item.Properties().attributes(
                    SwordItem.createAttributes(TIER_ENCHANTED_SWORD, 5, -2.4f)
            ))
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS).handheld();

    public static final utmItemContainer<SwordItem> ENCHANTED_SWORD_BLUE = register("enchanted_sword_blue", () -> new SwordItem(TIER_ENCHANTED_SWORD,
            new Item.Properties().attributes(
                    SwordItem.createAttributes(TIER_ENCHANTED_SWORD, 5, -2.4f)
            ))
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS).handheld();

    public static final utmItemContainer<SwordItem> CYCLESWORD = register("cyclesword", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 350, 1f, 0f, 15, () -> Ingredient.of(Tags.Items.INGOTS_IRON)
                );
                return new SwordItem(tier, new Item.Properties().attributes(
                        SwordItem.createAttributes(tier, 4, -1.125f)));
            }
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS).handheld();

    public static final utmItemContainer<SwordItem> CYCLESWORD_DULL = register("cyclesword_dull", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 400, 1f, 0f, 15, () -> Ingredient.of(Tags.Items.INGOTS_IRON)
                );
                return new SwordItem(tier, new Item.Properties().attributes(
                        SwordItem.createAttributes(tier, 2.32f, -1f)));
            }
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS).handheld();


    //fusions

    public static final utmItemContainer<ShartSword> SHART = register("shart", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 350, 1f, 0f, 15, () -> Ingredient.of(Tags.Items.INGOTS_IRON)
                );
                return new ShartSword(tier, new Item.Properties().attributes(
                        SwordItem.createAttributes(tier, 5, -2.4f)).rarity(Rarity.UNCOMMON)); //todo: give you a blocking animation
            }
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS, Tags.Items.TOOLS_SHIELD).handheld();
    public static final utmItemContainer<SwordItem> SWORD_OF_KIRK = register("sword_of_kirk", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 384, 1f, 0f, 15, () -> Ingredient.of(Tags.Items.INGOTS_IRON)
                );
                return new SwordItem(tier, new Item.Properties().attributes(
                        SwordItem.createAttributes(tier, 5, -2.4f)).rarity(Rarity.UNCOMMON));
            }
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS, utmTags.ITEM.ADD_POWER, utmTags.ITEM.ADD_FLAME).handheld();

    /// arid
    //todo: you should make all of these fire res
            //debatable.
    // stop talking to you're seves

    public static final utmItemContainer<SwordItem> ARID_SWORD = register("arid_sword", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 5000, 8f, 0f, 15, () -> Ingredient.EMPTY
                ); // this doesnt swing forsome reason
                return new SwordItem(tier, new Item.Properties().attributes(
                        SwordItem.createAttributes(tier, 4f, 0.44f)).rarity(Rarity.RARE));
            } //todoNE: fix these
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.FIRE_ASPECT_ENCHANTABLE, ItemTags.SWORDS).handheld();

    public static final utmItemContainer<PickaxeItem> ARID_PICKAXE = register("arid_pickaxe", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_STONE_TOOL, 6500, 9.75f, 0f, 15, () -> Ingredient.EMPTY
                );
                return new PickaxeItem(tier, new Item.Properties().attributes(
                        PickaxeItem.createAttributes(tier, 8, -3f)).rarity(Rarity.RARE));
            }
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.FIRE_ASPECT_ENCHANTABLE, ItemTags.MINING_ENCHANTABLE, ItemTags.PICKAXES).handheld();
    public static final utmItemContainer<AxeItem> ARID_AXE = register("arid_axe", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_STONE_TOOL, 2500, 9.5f, 0f, 15, () -> Ingredient.EMPTY
                );
                return new AxeItem(tier, new Item.Properties().attributes(
                        AxeItem.createAttributes(tier, 17, -3.4f)).rarity(Rarity.RARE)); //maybe make you Not damages 17
            }
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.FIRE_ASPECT_ENCHANTABLE, ItemTags.MINING_ENCHANTABLE, ItemTags.AXES).handheld();
    public static final utmItemContainer<ShovelItem> ARID_SHOVEL = register("arid_shovel", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_STONE_TOOL, 6500, 10f, 0f, 15, () -> Ingredient.EMPTY
                );
                return new ShovelItem(tier, new Item.Properties().attributes(
                        ShovelItem.createAttributes(tier, 4, -2.4f)).rarity(Rarity.RARE));
            }
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.FIRE_ASPECT_ENCHANTABLE, ItemTags.MINING_ENCHANTABLE, ItemTags.SHOVELS).handheld();
    public static final utmItemContainer<ShovelItem> ARID_HOE = register("arid_hoe", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_STONE_TOOL, 50000, 1f, 0f, 15, () -> Ingredient.EMPTY
                );
                return new ShovelItem(tier, new Item.Properties().attributes(
                        ShovelItem.createAttributes(tier, 4, -2.4f)).rarity(Rarity.RARE));
            } //tills btw
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.FIRE_ASPECT_ENCHANTABLE, ItemTags.MINING_ENCHANTABLE, ItemTags.MINING_LOOT_ENCHANTABLE, ItemTags.HOES).handheld();
    public static final utmItemContainer<AridTridentItem> ARID_TRIDENT = register("arid_trident", () -> {
        return new AridTridentItem(new Item.Properties().rarity(utmRarities.MYSTIC.getValue()).stacksTo(1).durability(1024).component(utmDataComponents.THROWING_SPEAR_MODEL, "arid_trident")); //condense pls
            }
    ).tags(Tags.Items.ENCHANTABLES, utmTags.ITEM.ADD_PIERCING, utmTags.ITEM.ADD_LOOTING); // looting not confirmed to work but who cares
    public static final utmItemContainer<Paxel> ARID_PAXEL = register("arid_paxel", () -> { // no texture yet. Theres no crying until the end
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_IRON_TOOL, 10000, 11.2f, 0f, 45, () -> Ingredient.EMPTY
                );
                return new Paxel(tier, new Item.Properties().attributes(
                        Paxel.createAttributes(tier, 10, -3f)).rarity(utmRarities.MYSTIC.getValue()));
            } //todoNE: investigate why you and arid pickaxe have no visible mining speed buff over netherite pickaxe
            //answer its just because its a really small increase but itt is REal
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.FIRE_ASPECT_ENCHANTABLE, ItemTags.MINING_ENCHANTABLE, ItemTags.PICKAXES).handheld();
    public static final utmItemContainer<AridSlingshotItem> ARID_SLINGSHOT = register("arid_slingshot", () -> {
                return new AridSlingshotItem(new Item.Properties().rarity(Rarity.RARE).stacksTo(1).durability(5000));
            } //figure out why Shooting upwards is baad
    ).tags(Tags.Items.ENCHANTABLES, utmTags.ITEM.ADD_MULTISHOT, utmTags.ITEM.ADD_POWER, utmTags.ITEM.ADD_FLAME).handheld_swap();

    public static final utmItemContainer<BatItem> ARID_BAT = register("arid_bat", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 2048, 2f, 0f, 15, () -> Ingredient.EMPTY
                );
                return new BatItem(tier, new Item.Properties().attributes(
                        BatItem.createAttributes(tier, 7f, -2.9f,10f)).rarity(Rarity.RARE).stacksTo(1));
            } //todoNE: fix these
    ).tags(ItemTags.SWORD_ENCHANTABLE, utmTags.ITEM.ADD_LOOTING).handheld();
    public static final utmItemContainer<EggItem> ARID_EGG = register("arid_egg", () -> new EggItem(new Item.Properties().rarity(Rarity.RARE))).generated();

    /// Sr

    public static final utmItemContainer<SwordItem> SWORD2 = register("sword2", () -> {
        Tier tier = utmToolBuilder.buildTier(BlockTags.INCORRECT_FOR_WOODEN_TOOL, 1000, 1f, 0f, 0, () -> Ingredient.EMPTY);
        return new SwordItem(tier, new Item.Properties().rarity(Rarity.UNCOMMON).durability(1000).attributes(SwordItem.createAttributes(tier, 4, -3.5f)));
    }).handheld(); // these dont have enchantments because they're SR.. stuff
    // 3->5

    public static final utmItemContainer<SwordItem> GLOOMSWORD8 = register("gloomsword8", () -> {
        Tier tier = utmToolBuilder.buildTier(BlockTags.INCORRECT_FOR_WOODEN_TOOL, 10000, 1f, 0f, 0, () -> Ingredient.EMPTY);
        return new SwordItem(tier, new Item.Properties().rarity(utmRarities.MYSTIC.getValue()).attributes(SwordItem.createAttributes(tier, 4, -3.6f)));
    }).handheld(); ///too: change you to like glome sword 2 or somethign because 8 is too much You are not a GS! alternatively give it a new sprite
    /// and make it a gs Completed
    // it damages itself on whiffs so eventually fix that but for now Just give it some duarbilits

    public static final utmItemContainer<SwordItem> SABEL3 = register("sabel3", () -> {
        Tier tier = utmToolBuilder.buildTier(BlockTags.INCORRECT_FOR_WOODEN_TOOL, 1500, 1f, 0f, 0, () -> Ingredient.EMPTY);
        return new SwordItem(tier, new Item.Properties().rarity(Rarity.RARE).attributes(SwordItem.createAttributes(tier, 5, -2.8f)));
    });//todoNE: fix your sutpid Delay on your second attakc adn also your model
    //todo: make it not whiff the first attack every time

    public static final utmItemContainer<CaneItem> GLOVE = register("glove", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 1024, 2f, 0f, 15, () -> Ingredient.of(Items.LEATHER)
                );
                return new CaneItem(tier, new Item.Properties().attributes(
                        CaneItem.createAttributes(tier, 0f, 4f,0f)).rarity(Rarity.COMMON).stacksTo(1));
            } //todoNE: fix these
    ).tags(ItemTags.DURABILITY_ENCHANTABLE).handheld();
    //todo: make it have less knockback
    /// spears

    public static final utmItemContainer<ThrowingSpearItem> WOODEN_THROWING_SPEAR = register("wooden_throwing_spear", () -> new ThrowingSpearItem(new Item.Properties()
            .durability(150)
            .component(utmDataComponents.THROWING_SPEAR_MODEL, "wooden_throwing_spear")
            .stacksTo(1), 3.5F, -3.2F)
    ).tags(ItemTags.VANISHING_ENCHANTABLE, utmTags.ITEM.ADD_SPEAR_RECOVERY, utmTags.ITEM.ADD_SPEAR_THROW, utmTags.ITEM.ADD_SHARPNESS);

    public static final utmItemContainer<ThrowingSpearItem> COPPER_THROWING_SPEAR = register("copper_throwing_spear", () -> new ThrowingSpearItem(new Item.Properties()
            .durability(350)
            .component(utmDataComponents.THROWING_SPEAR_MODEL, "copper_throwing_spear")
            .stacksTo(1), 5.5F, -2.9F)
    ).tags(ItemTags.VANISHING_ENCHANTABLE, utmTags.ITEM.ADD_SPEAR_RECOVERY, utmTags.ITEM.ADD_SPEAR_THROW, utmTags.ITEM.ADD_SHARPNESS);

    public static final utmItemContainer<ThrowingSpearItem> NETHERITE_THROWING_SPEAR = register("netherite_throwing_spear", () -> new ThrowingSpearItem(new Item.Properties()
            .durability(550)
            .component(utmDataComponents.THROWING_SPEAR_MODEL, "netherite_throwing_spear")
            .stacksTo(1), 6.5F, -2.6F)
    ).tags(ItemTags.VANISHING_ENCHANTABLE, utmTags.ITEM.ADD_UNBREAKING, utmTags.ITEM.ADD_SPEAR_RECOVERY, utmTags.ITEM.ADD_SPEAR_THROW, utmTags.ITEM.ADD_SHARPNESS);

    public static final utmItemContainer<TNTThrowingSpearItem> TNT_THROWING_SPEAR = register("tnt_throwing_spear", () -> new TNTThrowingSpearItem(new Item.Properties()
            .component(utmDataComponents.THROWING_SPEAR_MODEL, "tnt_throwing_spear")
            .stacksTo(16), 2.5F, -3.55F)
    ).tags(ItemTags.VANISHING_ENCHANTABLE, utmTags.ITEM.ADD_SPEAR_THROW, utmTags.ITEM.ADD_MENDING);




    public static final utmItemContainer<PickaxeItem> GREENLINE_DIAMOND_PICKAXE = register("greenline_diamond_pickaxe", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1561, 8f, 0f, 150, () -> Ingredient.of(Items.DIAMOND)
                ); // that block tag might be wrong hey
                return new PickaxeItem(tier, new Item.Properties().attributes(
                        PickaxeItem.createAttributes(tier, 4, -2.8f)).rarity(utmRarities.MYSTIC.getValue()));
            }
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.MINING_ENCHANTABLE, ItemTags.PICKAXES, ItemTags.DURABILITY_ENCHANTABLE).handheld();

    public static final utmItemContainer<BundleofHisItem> BUNDLE_OF_HIS = register("bundle_of_his", () -> {
                return new BundleofHisItem(new Item.Properties().rarity(Rarity.UNCOMMON).stacksTo(1));
            } //figure out why Shooting upwards is baad
    ).generated();



    public static final utmItemContainer<StoneSlingshotItem> quint_sling = register("quint_sling", () -> {
                return new StoneSlingshotItem(new Item.Properties().stacksTo(1).durability(5));
            } //figure out why Shooting upwards is baad
    ).handheld_swap();
    public static final utmItemContainer<StoneSlingshotItem> dec_sling = register("dec_sling", () -> {
                return new StoneSlingshotItem(new Item.Properties().stacksTo(1).durability(10));
            } //figure out why Shooting upwards is baad
    ).handheld_swap();
    public static final utmItemContainer<StoneSlingshotItem> vigint_sling = register("vigint_sling", () -> {
                return new StoneSlingshotItem(new Item.Properties().stacksTo(1).durability(20));
            } //figure out why Shooting upwards is baad
    ).handheld_swap();
    public static final utmItemContainer<StoneSlingshotItem> quadraginti_sling = register("quadraginti_sling", () -> {
                return new StoneSlingshotItem(new Item.Properties().stacksTo(1).durability(40));
            } //figure out why Shooting upwards is baad
    ).handheld_swap();
    public static final utmItemContainer<StoneSlingshotItem> octoginti_sling = register("octoginti_sling", () -> {
                return new StoneSlingshotItem(new Item.Properties().stacksTo(1).durability(80));
            } //figure out why Shooting upwards is baad
    ).handheld_swap().tags(utmTags.ITEM.ADD_POWER);

    public static final utmItemContainer<StoneSlingshotItem> SLINGSHOT = register("slingshot", () -> {
                return new StoneSlingshotItem(new Item.Properties().stacksTo(1).durability(256));
            } //figure out why Shooting upwards is baad
    ).tags(Tags.Items.ENCHANTABLES, utmTags.ITEM.ADD_MULTISHOT, utmTags.ITEM.ADD_POWER, ItemTags.DURABILITY_ENCHANTABLE, utmTags.ITEM.ADD_FLAME).handheld_swap();

    public static final utmItemContainer<AntiSlingshotItem> ANTI_SLINGSHOT = register("anti_slingshot", () -> {
                return new AntiSlingshotItem(new Item.Properties().rarity(utmRarities.MYSTIC.getValue()).stacksTo(1).durability(512));
            } //figure out why Shooting upwards is baad
    ).tags(Tags.Items.ENCHANTABLES, utmTags.ITEM.ADD_MULTISHOT, utmTags.ITEM.ADD_POWER, ItemTags.DURABILITY_ENCHANTABLE, utmTags.ITEM.ADD_FLAME).handheld_swap();



    public static final utmItemContainer<SwordItem> BLACK_KNIFE = register("black_knife", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2031, 5f, 0f, 15, () -> Ingredient.EMPTY
                );
                return new SwordItem(tier, new Item.Properties().attributes(
                        SwordItem.createAttributes(tier, 7f, -2.4f)).rarity(utmRarities.MYSTIC.getValue()));
            }
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.FIRE_ASPECT_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS);

    public static final utmItemContainer<SwordItem> STONE_PIKER = register("stone_piker", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 90, 8f, 0f, 15, () -> Ingredient.of(Items.COBBLESTONE)
                );
                return new SwordItem(tier, new Item.Properties().attributes(
                        SwordItem.createAttributes(tier, 2.5f, -1.9f)).rarity(Rarity.COMMON));
            } //todoNE: fix these
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.FIRE_ASPECT_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS).handheld();

    public static final utmItemContainer<SwordItem> DIAMOND_PIKER = register("diamond_piker", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 900, 8f, 0f, 15, () -> Ingredient.of(Items.DIAMOND)
                );
                return new SwordItem(tier, new Item.Properties().attributes(
                        SwordItem.createAttributes(tier, 5f, -1.6f)).rarity(Rarity.COMMON));
            } //todoNE: fix these
    ).tags(Tags.Items.ENCHANTABLES, ItemTags.SWORD_ENCHANTABLE, ItemTags.WEAPON_ENCHANTABLE, ItemTags.FIRE_ASPECT_ENCHANTABLE, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORDS).handheld();



    public static final utmItemContainer<CaneItem> WOODEN_CANE = register("wooden_cane", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 25, 2f, 0f, 15, () -> Ingredient.of(Items.STICK)
                );
                return new CaneItem(tier, new Item.Properties().attributes(
                        CaneItem.createAttributes(tier, 4.5f, -3f,1f)).rarity(Rarity.COMMON).stacksTo(1));
            } //todoNE: fix these
    ).tags(ItemTags.FIRE_ASPECT_ENCHANTABLE, utmTags.ITEM.ADD_LOOTING, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORD_ENCHANTABLE).handheld();
    public static final utmItemContainer<CaneItem> STURDY_WOODEN_CANE = register("sturdy_wooden_cane", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 200, 2f, 0f, 90, () -> Ingredient.of(Items.STICK)
                );
                return new CaneItem(tier, new Item.Properties().attributes(
                        CaneItem.createAttributes(tier, 5f, -2.7f,2.0f)).rarity(Rarity.UNCOMMON).stacksTo(1));
            } //todoNE: fix these
    ).tags(ItemTags.FIRE_ASPECT_ENCHANTABLE, utmTags.ITEM.ADD_LOOTING, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORD_ENCHANTABLE).handheld();
    public static final utmItemContainer<CaneItem> COPPER_CANE = register("copper_cane", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 75, 2f, 0f, 5, () -> Ingredient.of(Items.COPPER_BLOCK)
                );
                return new CaneItem(tier, new Item.Properties().attributes(
                        CaneItem.createAttributes(tier, 5.5f, -2.85f,1.5f)).rarity(Rarity.COMMON).stacksTo(1));
            } //todoNE: fix these
    ).tags(ItemTags.FIRE_ASPECT_ENCHANTABLE, utmTags.ITEM.ADD_LOOTING, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORD_ENCHANTABLE).handheld();
    public static final utmItemContainer<ScytheItem> BRASS_SCYTHE = register("brass_scythe", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 250, 4f, 0f, 25, () -> Ingredient.of(Items.GRINDSTONE)
                );
                return new ScytheItem(tier, new Item.Properties().attributes(
                        ScytheItem.createAttributes(tier, 9f, -3.7f,1.75f)).rarity(Rarity.COMMON).stacksTo(1));
            } //was 3.6 attack speed
    ).tags(ItemTags.FIRE_ASPECT_ENCHANTABLE, utmTags.ITEM.ADD_LOOTING, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORD_ENCHANTABLE).handheld();
    public static final utmItemContainer<ScytheItem> MINI_SCYTHE = register("mini_scythe", () -> { //it shrunk in the wash
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 300, 4f, 0f, 25, () -> Ingredient.of(Items.GRINDSTONE)
                );
                return new ScytheItem(tier, new Item.Properties().attributes(
                        ScytheItem.createAttributes(tier, 4f, -2.4f,0.25f)).rarity(Rarity.UNCOMMON).stacksTo(1));
            }
    ).tags(ItemTags.FIRE_ASPECT_ENCHANTABLE, utmTags.ITEM.ADD_LOOTING, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORD_ENCHANTABLE).handheld();
    public static final utmItemContainer<ScytheItem> ANTI_SCYTHE = register("anti_scythe", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 600, 4f, 0f, 25, () -> Ingredient.EMPTY
                );
                return new ScytheItem(tier, new Item.Properties().attributes(
                        ScytheItem.createAttributes(tier, 24f, -3.8f,2.5f)).rarity(utmRarities.MYSTIC.getValue()).stacksTo(1));
            }
    ).tags(ItemTags.FIRE_ASPECT_ENCHANTABLE, utmTags.ITEM.ADD_LOOTING, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORD_ENCHANTABLE).handheld();
    public static final utmItemContainer<BatItem> GOLD_BAT = register("gold_bat", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 64, 2f, 0f, 25, () -> Ingredient.of(Items.GOLD_INGOT)
                );
                return new BatItem(tier, new Item.Properties().attributes(
                        BatItem.createAttributes(tier, 3f, -2.9f,1.5f)).rarity(Rarity.COMMON).stacksTo(1));
            } //todoNE: fix these
    ).tags( utmTags.ITEM.ADD_LOOTING, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORD_ENCHANTABLE).handheld();
    public static final utmItemContainer<BatItem> NETHERITE_BAT = register("netherite_bat", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 2048, 2f, 0f, 25, () -> Ingredient.of(Items.NETHERITE_INGOT)
                );
                return new BatItem(tier, new Item.Properties().attributes(
                        BatItem.createAttributes(tier, 5f, -2.9f,3f)).rarity(Rarity.COMMON).stacksTo(1));
            } //todoNE: fix these
    ).tags( utmTags.ITEM.ADD_LOOTING, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.SWORD_ENCHANTABLE).handheld();

    public static final utmItemContainer<CaneItem> FLINT_KNIFE = register("flint_knife", () -> {
                Tier tier = utmToolBuilder.buildTier(
                        BlockTags.INCORRECT_FOR_WOODEN_TOOL, 3, 2f, 0f, 5, () -> Ingredient.of(Items.COPPER_BLOCK)
                );
                return new CaneItem(tier, new Item.Properties().attributes(
                        CaneItem.createAttributes(tier, 9f, -1f,-2f)).rarity(Rarity.COMMON).stacksTo(1));
            } //todoNE: fix these
    ).tags(ItemTags.FIRE_ASPECT_ENCHANTABLE, utmTags.ITEM.ADD_LOOTING, ItemTags.SWORD_ENCHANTABLE).handheld();

    //armor
    public static final utmItemContainer<ShieldItem> GLASS_SHIELD = register("glass_shield", () -> {
                return new ShieldItem(new Item.Properties().stacksTo(1).durability(169));
            }
    ).tags(Tags.Items.ENCHANTABLES,ItemTags.DURABILITY_ENCHANTABLE);
    public static final utmItemContainer<ShieldItem> GLASS_SHIELD_PRIVACY = register("glass_shield_privacy", () -> {
                return new ShieldItem(new Item.Properties().stacksTo(1).durability(169));
            }
    ).tags(Tags.Items.ENCHANTABLES,ItemTags.DURABILITY_ENCHANTABLE);
    public static final utmItemContainer<BulwarkItem> BULWARK = register("bulwark", () -> {
                return new BulwarkItem(new Item.Properties().stacksTo(1).durability(2500));
            }
    ).tags(Tags.Items.ENCHANTABLES,ItemTags.DURABILITY_ENCHANTABLE);

    public static final utmItemContainer<RemnantShieldItem> REMNANT_SHIELD = register("remnant_shield", () -> {
                return new RemnantShieldItem(new Item.Properties().stacksTo(1).durability(600).attributes(
                        ItemAttributeModifiers.builder().add(
                                Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(ResourceLocation.withDefaultNamespace("shield.remr"),
                                4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.ANY).build()));
            }
    ).tags(Tags.Items.ENCHANTABLES,ItemTags.DURABILITY_ENCHANTABLE);
    //ArmorItem.Type.HELMET.getDurability(factor)
    public static final utmItemContainer<ArmorItem> MEGA_HELMET = register("mega_helmet", () -> new ArmorItem(MEGA_ARMOR_MATERIAL, ArmorItem.Type.HELMET,
            new Item.Properties().durability(10).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.HEAD_ARMOR, ItemTags.HEAD_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();
    public static final utmItemContainer<ArmorItem> MEGA_CHESTPLATE = register("mega_chestplate", () -> new ArmorItem(MEGA_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE,
            new Item.Properties().durability(10).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.CHEST_ARMOR, ItemTags.CHEST_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();
    public static final utmItemContainer<ArmorItem> MEGA_LEGGINGS = register("mega_leggings", () -> new ArmorItem(MEGA_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS,
            new Item.Properties().durability(10).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.LEG_ARMOR, ItemTags.LEG_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();
    public static final utmItemContainer<ArmorItem> MEGA_BOOTS = register("mega_boots", () -> new ArmorItem(MEGA_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
            new Item.Properties().durability(10).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.FOOT_ARMOR, ItemTags.FOOT_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();

        public static final utmItemContainer<ArmorItem> ULTRA_HELMET = register("ultra_helmet", () -> new ArmorItem(ULTRA_ARMOR_MATERIAL, ArmorItem.Type.HELMET,
            new Item.Properties().durability(11).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.HEAD_ARMOR, ItemTags.HEAD_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();
    public static final utmItemContainer<ArmorItem> ULTRA_CHESTPLATE = register("ultra_chestplate", () -> new ArmorItem(ULTRA_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE,
            new Item.Properties().durability(11).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.CHEST_ARMOR, ItemTags.CHEST_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();
    public static final utmItemContainer<ArmorItem> ULTRA_LEGGINGS = register("ultra_leggings", () -> new ArmorItem(ULTRA_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS,
            new Item.Properties().durability(11).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.LEG_ARMOR, ItemTags.LEG_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();
    public static final utmItemContainer<ArmorItem> ULTRA_BOOTS = register("ultra_boots", () -> new ArmorItem(ULTRA_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
            new Item.Properties().durability(11).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.FOOT_ARMOR, ItemTags.FOOT_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();

    //todo: bulwark conversion (helmet to chestplate, etc)
    public static final utmItemContainer<ArmorItem> OMEGA_HELMET = register("omega_helmet", () -> new ArmorItem(OMEGA_ARMOR_MATERIAL, ArmorItem.Type.HELMET,
            new Item.Properties().attributes(ItemAttributeModifiers.builder().add(
                            Attributes.ATTACK_DAMAGE, new AttributeModifier(ResourceLocation.withDefaultNamespace("armor.oh"),
                            0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.HEAD).build()
            ).durability(12).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.HEAD_ARMOR, ItemTags.HEAD_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();
    public static final utmItemContainer<ArmorItem> OMEGA_CHESTPLATE = register("omega_chestplate", () -> new ArmorItem(OMEGA_ARMOR_MATERIAL, ArmorItem.Type.CHESTPLATE,
            new Item.Properties().attributes(ItemAttributeModifiers.builder().add(
                            Attributes.ATTACK_DAMAGE, new AttributeModifier(ResourceLocation.withDefaultNamespace("armor.oc"),
                            0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.CHEST).build()
            ).durability(12).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.CHEST_ARMOR, ItemTags.CHEST_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();
    public static final utmItemContainer<ArmorItem> OMEGA_LEGGINGS = register("omega_leggings", () -> new ArmorItem(OMEGA_ARMOR_MATERIAL, ArmorItem.Type.LEGGINGS,
            new Item.Properties().attributes(ItemAttributeModifiers.builder().add(
                            Attributes.ATTACK_DAMAGE, new AttributeModifier(ResourceLocation.withDefaultNamespace("armor.ol"),
                            0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.LEGS).build()
            ).durability(12).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.LEG_ARMOR, ItemTags.LEG_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();
    public static final utmItemContainer<ArmorItem> OMEGA_BOOTS = register("omega_boots", () -> new ArmorItem(OMEGA_ARMOR_MATERIAL, ArmorItem.Type.BOOTS,
            new Item.Properties().attributes(ItemAttributeModifiers.builder().add(
                            Attributes.ATTACK_DAMAGE, new AttributeModifier(ResourceLocation.withDefaultNamespace("armor.ob"),
                            0.10, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.FEET).build()
            ).durability(12).rarity(utmRarities.MYSTIC.getValue()))).tags(Tags.Items.ENCHANTABLES, ItemTags.DURABILITY_ENCHANTABLE, ItemTags.ARMOR_ENCHANTABLE, ItemTags.FOOT_ARMOR, ItemTags.FOOT_ARMOR_ENCHANTABLE, ItemTags.TRIMMABLE_ARMOR).trimmable();

}