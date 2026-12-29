package com.nadia.utm.client.ui.abandon;

import com.nadia.utm.client.ui.launch.LaunchButton;
import com.nadia.utm.networking.payloads.AbandonConfirmPayload;
import com.nadia.utm.utm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

public class AbandonScreen extends Screen {
    private static final ResourceLocation GUI_TEXTURE = utm.key("textures/gui/launch_contraption.png");
    private static final int WIDTH = 256;
    private static final int HEIGHT = 128;
    private static final int COLOR = 0xFFff5e5e;

    public static void open() {
        Minecraft.getInstance().setScreen(new AbandonScreen());
    }

    public AbandonScreen() {
        super(Component.translatable("utm.gui.abandon_head"));
    }

    @Override
    protected void init() {
        addRenderableWidget(new LaunchButton((width) / 2 - 17, (height - HEIGHT) / 2 + 45, 34, 34, Component.empty(), pressed -> {
            PacketDistributor.sendToServer(new AbandonConfirmPayload());
            onClose();
        }));
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        int y = (height - HEIGHT) / 2 + HEIGHT - 40;
        for (FormattedCharSequence line : font.split(Component.translatable("utm.gui.abandon_warning"), 256 - 40)) {
            graphics.drawString(font, line, (width - WIDTH) / 2 + 20, y, 0xFF9999);
            y += font.lineHeight + 4;
        }
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);

        int x = (width - WIDTH) / 2;
        int y = (height - 128) / 2;
        graphics.blit(GUI_TEXTURE, x, y, 0, 0, 256, 128);
        graphics.drawCenteredString(font, title, width / 2, y + 17, 0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("utm.gui.abandon_desc"), width / 2, y + 28, COLOR);
    }
}