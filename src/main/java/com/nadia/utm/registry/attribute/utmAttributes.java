package com.nadia.utm.registry.attribute;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class utmAttributes {
    public static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, "utm");

    public static final DeferredHolder<Attribute, Attribute> CHARACTER_HEIGHT = ATTRIBUTES.register(
            "character_height",
            () -> new RangedAttribute("attribute.name.utm.character_height", 1, 0.01, 16).setSyncable(true)
    );
    public static final DeferredHolder<Attribute, Attribute> MAX_HEALTH_SCALE = ATTRIBUTES.register(
            "max_health_scale",
            () -> new RangedAttribute("attribute.name.utm.max_health_scale", 1, 0.01, 16).setSyncable(true)
    );

    public static void modifyAttributes(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, CHARACTER_HEIGHT);
        event.add(EntityType.PLAYER, MAX_HEALTH_SCALE);
    }

    private utmAttributes() {
    }
}
