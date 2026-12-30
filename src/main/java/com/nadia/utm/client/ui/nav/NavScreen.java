package com.nadia.utm.client.ui.nav;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nadia.utm.block.nav.NavComputerBlockEntity;
import com.nadia.utm.networking.payloads.NavActionPayload;
import com.nadia.utm.registry.planets.Orbit;
import com.nadia.utm.registry.planets.utmPlanets;
import com.nadia.utm.utm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Vector3d;

import java.util.*;

// TODO: render ⚠ as images
public class NavScreen extends Screen {
    private static final String[] TABS = {"MAP", "SHIP INFO", "AUTOPILOT", "ROUTES", "HUD"};
    private static final int PANEL_COLOR = 0xF01A141A;
    private static final int LINE_COLOR = 0xFF8A8A8A;
    private static final int ORBIT_COLOR = 0x80808080;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int WARNING_COLOR = 0xFFFFD000;

    private final BlockPos pos;
    private int tab = 0;
    private utmPlanets.Planet selected;
    private double yaw = 0;
    private double tilt = 1.1;
    private double zoom = 0.004;
    private double panX = 0;
    private double panY = 0;

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new NavScreen(pos));
    }

    private NavScreen(BlockPos pos) {
        super(Component.translatable("block.utm.launch_contraption"));
        this.pos = pos;
    }

    private NavComputerBlockEntity computer() {
        return minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof NavComputerBlockEntity be ? be : null;
    }

    private List<utmPlanets.Planet> planets() {
        return utmPlanets.ALL_PLANETS.stream().sorted(Comparator.comparing(utmPlanets.Planet::identifier)).toList();
    }

    private float[] projectExact(Vector3d point) {
        double x = point.x * Math.cos(yaw) - point.z * Math.sin(yaw);
        double depth = point.x * Math.sin(yaw) + point.z * Math.cos(yaw);
        double y = depth * Math.cos(tilt) - point.y * Math.sin(tilt);
        return new float[]{(float) (90 + (width - 90) / 2.0 + panX + x * zoom), (float) (20 + (height - 20) / 2.0 + panY + y * zoom), (float) depth};
    }

    private int[] project(Vector3d point) {
        float[] at = projectExact(point);
        return new int[]{Math.round(at[0]), Math.round(at[1]), Math.round(at[2])};
    }

    private long time() {
        return Objects.requireNonNull(Objects.requireNonNull(minecraft).level).getDayTime();
    }

    private Vector3d position(utmPlanets.Planet planet) {
        return planet.orbit().getPosition(time(), 0);
    }

    private static int iconSize(utmPlanets.Planet planet) {
        return (int) (14 * Math.sqrt(planet.size() / utmPlanets.EARTH.size()));
    }

    private int[] popupPos() {
        int[] at = project(position(selected));
        int x = Math.clamp(at[0] + (int) (iconSize(selected) * 75 * zoom) / 2 + 6, 90, width - 92);
        int y = Math.clamp(at[1] - 40 / 2, 20, height - 40);
        return new int[]{x, y};
    }

    private void frame(GuiGraphics graphics, String name, int x, int y, int w, int h, int fallback) {
        graphics.blit(utm.key("textures/gui/nav/" + name + ".png"), x, y, 0, 0, w, h, w, h);
    }

    private void orbitLine(GuiGraphics graphics, Orbit orbit) { // TODO: this is gross
        if (orbit.pathPoint(time(), 0, 0) == null) return;

        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f matrix = graphics.pose().last().pose();
        float[] from = projectExact(orbit.pathPoint(time(), 0, 0));
        for (int step = 1; step <= 128; step++) {
            float[] to = projectExact(orbit.pathPoint(time(), 0, (double) step / 128));
            float length = (float) Math.hypot(to[0] - from[0], to[1] - from[1]);
            if (length > 0) {
                float nx = -(to[1] - from[1]) / length * 0.5f;
                float ny = (to[0] - from[0]) / length * 0.5f;
                buffer.addVertex(matrix, from[0] - nx, from[1] - ny, 0).setColor(ORBIT_COLOR);
                buffer.addVertex(matrix, from[0] + nx, from[1] + ny, 0).setColor(ORBIT_COLOR);
                buffer.addVertex(matrix, to[0] + nx, to[1] + ny, 0).setColor(ORBIT_COLOR);
                buffer.addVertex(matrix, to[0] - nx, to[1] - ny, 0).setColor(ORBIT_COLOR);
            }
            from = to;
        }
        graphics.flush();
    }

    private static ResourceLocation texture(utmPlanets.Planet planet) {
        return utm.key("textures/misc/" + planet.identifier() + ".png");
    }

    private boolean travelable(utmPlanets.Planet planet) {
        ClientPacketListener connection = Objects.requireNonNull(minecraft).getConnection();
        return planet.reachable() && connection != null && connection.levels().contains(planet.key());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        NavComputerBlockEntity computer = computer();
        if (computer == null) {
            onClose();
            return;
        }

        graphics.fill(0, 0, width, height, PANEL_COLOR);
        if (tab == 0) renderMap(graphics, computer);
        if (tab == 1) renderShipPanel(graphics, computer);
        if (tab > 1)
            graphics.drawCenteredString(font, Component.translatable("utm.nav.coming"), width / 2, height / 2, LINE_COLOR);

        graphics.fill(0, 0, width, 20, PANEL_COLOR | 0xFF000000);
        frame(graphics, "title", 0, 0, 90, 20, LINE_COLOR);
        graphics.drawString(font, title, 6, 6, TEXT_COLOR);
        for (int i = 0; i < TABS.length; i++) {
            int x = tabX(i);
            frame(graphics, i == tab ? "tab_selected" : "tab", x, 0, 64, 20, i == tab ? TEXT_COLOR : LINE_COLOR);
            boolean warned = i == 1 && computer.warnings() > 0;
            graphics.drawCenteredString(font, (warned ? "⚠ " : "") + TABS[i], x + 64 / 2, 6, warned ? WARNING_COLOR : TEXT_COLOR);
        }
    }

    private int tabX(int index) {
        return 90 + index * 64;
    }

    private void renderMap(GuiGraphics graphics, NavComputerBlockEntity computer) {
        planets().forEach(planet -> orbitLine(graphics, planet.orbit()));

        int row = 0;
        for (utmPlanets.Planet planet : planets().stream().sorted(Comparator.comparing((a) -> projectExact(position(a))[2])).toList()) {
            int[] at = project(position(planet));
            int size = (int) (iconSize(planet) * 75 * zoom);
            graphics.blit(texture(planet), at[0] - size / 2, at[1] - size / 2, 0, 0, size, size, size, size);
            if (planet.identifier().equals(computer.targetPlanet()))
                graphics.renderOutline(at[0] - size / 2 - 2, at[1] - size / 2 - 2, size + 4, size + 4, TEXT_COLOR);
        }

        for (utmPlanets.Planet planet : planets()) {
            int y = 20 + row++ * 20;
            frame(graphics, planet.is(selected) ? "row_selected" : "row", 0, y, 90, 20, planet.is(selected) ? TEXT_COLOR : LINE_COLOR);
            graphics.blit(texture(planet), 4, y + 3, 0, 0, 14, 14, 14, 14);
            graphics.drawString(font, planet.displayName().toUpperCase(Locale.ROOT), 24, y + 6, TEXT_COLOR);
        }

        if (computer.countdownSeconds() > 0)
            graphics.drawCenteredString(font, Component.translatable("utm.nav.countdown", computer.countdownSeconds()), (width + 90) / 2, 20 + 8, WARNING_COLOR);

        if (selected == null) return;

        int[] at = popupPos();
        graphics.fill(at[0], at[1], at[0] + 92, at[1] + 40, PANEL_COLOR);
        frame(graphics, "popup", at[0], at[1], 92, 40, LINE_COLOR);
        graphics.drawCenteredString(font, selected.displayName().toUpperCase(Locale.ROOT), at[0] + 92 / 2, at[1] + 5, TEXT_COLOR);
        if (computer.onShip() && travelable(selected)) {
            boolean targeted = selected.identifier().equals(computer.targetPlanet());
            frame(graphics, "button", at[0] + 6, at[1] + 16, 80, 20, TEXT_COLOR);
            graphics.drawCenteredString(font, Component.translatable(targeted ? "utm.nav.clear" : "utm.nav.set"), at[0] + 92 / 2, at[1] + 22, TEXT_COLOR);
        }
    }

    private void renderShipPanel(GuiGraphics graphics, NavComputerBlockEntity computer) {
        int y = 20 + 8;
        if (!computer.onShip())
            graphics.drawString(font, Component.translatable("utm.nav.not_on_ship"), 8, y, LINE_COLOR);
        for (Map.Entry<UUID, String> part : computer.knownParts().entrySet()) {
            boolean live = computer.isConnected(part.getKey());
            graphics.drawString(font, (live ? "" : "⚠ ") + part.getValue(), 8, y + 6, live ? TEXT_COLOR : WARNING_COLOR);
            graphics.drawString(font, Component.translatable(live ? "utm.nav.connected" : "utm.nav.disconnected"), 180, y + 6, live ? LINE_COLOR : WARNING_COLOR);
            if (!live) {
                frame(graphics, "forget", 280, y, 60, 20, TEXT_COLOR);
                graphics.drawCenteredString(font, Component.translatable("utm.nav.forget"), 310, y + 6, TEXT_COLOR);
            }
            y += 20 + 2;
        }

        graphics.drawString(font, Component.translatable("utm.nav.goggles"), 8, height - 40, LINE_COLOR);
        for (int i = 0; i < GOGGLE_LINES.length; i++) {
            boolean shown = computer.showsLine(GOGGLE_LINES[i]);
            frame(graphics, shown ? "toggle_selected" : "toggle", 8 + i * 74, height - 28, 70, 20, shown ? TEXT_COLOR : LINE_COLOR);
            graphics.drawCenteredString(font, Component.translatable("utm.nav.line." + GOGGLE_LINES[i]), 43 + i * 74, height - 22, shown ? TEXT_COLOR : LINE_COLOR);
        }
    }

    private static final String[] GOGGLE_LINES = {"target", "altitude", "countdown", "warnings"};

    private boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        NavComputerBlockEntity computer = computer();
        if (computer == null) return false;

        for (int i = 0; i < TABS.length; i++) {
            if (inside(mouseX, mouseY, tabX(i), 0, 64, 20)) {
                tab = i;
                return true;
            }
        }

        if (tab == 0) {
            if (selected != null) {
                int[] at = popupPos();
                if (computer.onShip() && travelable(selected) && inside(mouseX, mouseY, at[0] + 6, at[1] + 16, 80, 20)) {
                    boolean targeted = selected.identifier().equals(computer.targetPlanet());
                    PacketDistributor.sendToServer(new NavActionPayload(pos, false, targeted ? "" : selected.identifier()));
                    return true;
                }
                if (inside(mouseX, mouseY, at[0], at[1], 92, 40)) return true;
            }

            int row = 0;
            for (utmPlanets.Planet planet : planets()) {
                int[] at = project(position(planet));
                int size = (int) (iconSize(planet) * 75 * zoom);
                if (inside(mouseX, mouseY, 0, 20 + row++ * 20, 90, 20) || inside(mouseX, mouseY, at[0] - size / 2, at[1] - size / 2, size, size)) {
                    selected = selected == planet ? null : planet;
                    return true;
                }
            }
        }

        if (tab == 1) {
            for (int i = 0; i < GOGGLE_LINES.length; i++) {
                if (inside(mouseX, mouseY, 8 + i * 74, height - 28, 70, 20)) {
                    PacketDistributor.sendToServer(new NavActionPayload(pos, false, "line:" + GOGGLE_LINES[i]));
                    return true;
                }
            }

            int y = 20 + 8;
            for (UUID id : computer.knownParts().keySet()) {
                if (!computer.isConnected(id) && inside(mouseX, mouseY, 280, y, 60, 20)) {
                    PacketDistributor.sendToServer(new NavActionPayload(pos, true, id.toString()));
                    return true;
                }
                y += 20 + 2;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (tab != 0) return false;

        if (button == 1) {
            yaw -= dragX * 0.01;
            tilt = tilt - dragY * 0.01;
        } else {
            panX += dragX;
            panY += dragY;
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double next = Math.clamp(zoom * Math.pow(1.2, scrollY), 0.001, 0.05);
        double fromCenterX = mouseX - (90 + (width - 90) / 2.0);
        double fromCenterY = mouseY - (20 + (height - 20) / 2.0);
        panX = fromCenterX - (fromCenterX - panX) * next / zoom;
        panY = fromCenterY - (fromCenterY - panY) * next / zoom;
        zoom = next;
        return true;
    }
}