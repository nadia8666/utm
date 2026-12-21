package com.nadia.utm.client.renderer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;

public final class NestedRender {
    private static final List<MethodHandle> VISTA_CHECKS = vistaChecks();

    private NestedRender() {
    }

    public static boolean available() {
        return !VISTA_CHECKS.isEmpty();
    }

    public static boolean isMain(Camera camera) {
        return camera == Minecraft.getInstance().gameRenderer.getMainCamera() && !active();
    }

    public static boolean active() {
        for (MethodHandle check : VISTA_CHECKS) {
            try {
                if ((boolean) check.invoke()) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private static List<MethodHandle> vistaChecks() {
        List<MethodHandle> checks = new ArrayList<>();
        try {
            Class<?> renderer = Class.forName("net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer");
            MethodType signature = MethodType.methodType(boolean.class);
            for (String name : new String[]{"isRenderingLiveFeed", "isRenderingCameraFeed", "isRenderingMirrorReflection"})
                checks.add(MethodHandles.publicLookup().findStatic(renderer, name, signature));
        } catch (ReflectiveOperationException ignored) {
        }
        return checks;
    }
}
