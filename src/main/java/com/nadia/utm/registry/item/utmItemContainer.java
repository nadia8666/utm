package com.nadia.utm.registry.item;

import com.nadia.utm.utm;
import com.simibubi.create.foundation.item.ItemDescription;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.ApiStatus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class utmItemContainer<I extends Item> {
    public static final List<utmItemContainer<?>> ALL_ITEMS = new ArrayList<>();
    public static final Map<utmItemContainer<?>, List<String>> DATAGEN_TARGETS = new HashMap<>();
    public final List<TagKey<Item>> DATAGEN_TAGS = new ArrayList<>();
    public final String NAME;
    public DeferredItem<I> ITEM = null;

    private final List<Consumer<I>> callbacks;

    public utmItemContainer(String name, DeferredItem<I> item) {
        NAME = name;
        ITEM = item;
        this.callbacks = new ArrayList<>();

        ALL_ITEMS.add(this);
    }

    public utmItemContainer(String name) {
        this(name, null);
    }

    @ApiStatus.Internal
    public void setItemInternal(DeferredItem<I> item) {
        ITEM = item;
    }

    public void fireCallbacks(I item) {
        utm.LOGGER.info("[UTM] ({}) firing callbacks for {} @{}!", NAME, item, callbacks.size());
        for (Consumer<I> callback : callbacks)
            callback.accept(item);
    }

    public void fireCallbacks() {
        for (Consumer<I> callback : callbacks)
            callback.accept(ITEM.get());
    }

    public String NAME() {
        return NAME;
    }

    public DeferredItem<I> ITEM() {
        return ITEM;
    }

    public I get() {
        return ITEM.get();
    }

    public boolean isIn(ItemStack stack) {
        return is(stack.getItem());
    }

    public boolean is(Item item) {
        return get().asItem() == item;
    }

    /**
     * automatically generate the item model (basicItem)
     *
     * @return item container
     * @datagen
     */
    public utmItemContainer<I> generated() {
        getForDatagen().add("generated");
        return this;
    }

    public utmItemContainer<I> trimmable() {
        getForDatagen().add("trimmable");
        return this;
    }

    /**
     * automatically generate the item model (handheldItem)
     *
     * @return item container
     * @datagen
     */
    public utmItemContainer<I> handheld() {
        getForDatagen().add("handheld");
        return this;
    }

    public utmItemContainer<I> handheld_swap() {
        getForDatagen().add("handheld_swap");
        return this;
    }

    /**
     * datagen to music disc shape
     *
     * @return item container
     * @datagen
     */
    public utmItemContainer<I> disc() {
        getForDatagen().add("disc");
        return this;
    }

    /**
     * add tags
     *
     * @param tags tags
     * @datagen
     */
    @SafeVarargs
    public final utmItemContainer<I> tags(TagKey<Item>... tags) {
        this.DATAGEN_TAGS.addAll(List.of(tags));
        return this;
    }

    public List<String> getForDatagen() {
        return DATAGEN_TARGETS.computeIfAbsent(this, k -> new ArrayList<>());
    }

    public utmItemContainer<I> tooltip(String key) {
        registerTooltip(this::get, key);
        return this;
    }

    public static void registerTooltip(Supplier<? extends Item> item, String key) {
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> {
            if (!event.getItemStack().is(item.get())) return;

            event.getToolTip().addAll(1, new ItemDescription.Builder(FontHelper.Palette.STANDARD_CREATE)
                    .addSummary(Component.translatable(key).getString())
                    .build()
                    .getCurrentLines());
        });
    }

    public utmItemContainer<I> onRegister(Consumer<I> callback) {
        this.callbacks.add(callback);
        return this;
    }
}
