package com.nadia.utm.registry.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.nadia.utm.event.ForceLoad;
import com.nadia.utm.event.utmEventHost;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

@ForceLoad(dist = Dist.CLIENT)
public class utmKeyMappings {
    public static List<KeyMapping> KEYMAPS = new ArrayList<>();

    public static KeyMapping map(String description, IKeyConflictContext keyConflictContext,
            InputConstants.Type inputType, int keyCode, String category) {
        KeyMapping key = new KeyMapping(description, keyConflictContext, inputType, keyCode, category);

        KEYMAPS.add(key);

        return key;
    }

    public static KeyMapping map(String description, int keyCode, String category) {
        KeyMapping key = new KeyMapping(description, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, keyCode,
                category);

        KEYMAPS.add(key);

        return key;
    }

    public static KeyMapping map(String description, InputConstants.Type type, int keyCode, String category) {
        KeyMapping key = new KeyMapping(description, KeyConflictContext.IN_GAME, type, keyCode,
                category);

        KEYMAPS.add(key);

        return key;
    }

    public static final KeyMapping ADVANCED_GOGGLES_PIN_KEY = map(
            "key.utm.pin_panel",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_SEMICOLON,
            "key.categories.utm");

    public static final KeyMapping DASH = map("key.utm.dash", InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_2,
            "key.categories.utm_parkour");

    public static final KeyMapping DOWNMOVE = map("key.utm.downmove", GLFW.GLFW_KEY_LEFT_SHIFT,
            "key.categories.utm_parkour");

    public static final KeyMapping GEAR = map("key.utm.gear", GLFW.GLFW_KEY_E,
            "key.categories.utm_parkour");

    public static final KeyMapping CROUCH = map("key.utm.crouch", GLFW.GLFW_KEY_LEFT_CONTROL,
            "key.categories.utm_parkour");

    public static final KeyMapping TOGGLE_LANTERN = map("key.utm.toggle_lantern", GLFW.GLFW_KEY_LEFT_BRACKET,
            "key.categories.utm_parkour");

    static {
        utmEventHost.register(RegisterKeyMappingsEvent.class, event -> KEYMAPS.forEach(event::register));
    }
}
