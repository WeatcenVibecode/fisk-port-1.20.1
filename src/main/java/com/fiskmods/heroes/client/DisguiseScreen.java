package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.network.DisguisePacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Original {@code GuiDisguise}: type the name of the player to look like. */
public class DisguiseScreen extends Screen {
    private EditBox name;

    private DisguiseScreen() {
        super(Component.translatable("gui.fiskheroes.disguise"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new DisguiseScreen());
    }

    @Override
    protected void init() {
        name = new EditBox(font, width / 2 - 100, height / 2 - 10, 200, 20, title);
        name.setMaxLength(16);
        name.setFilter(text -> text.matches("[A-Za-z0-9_]*"));
        addRenderableWidget(name);
        setInitialFocus(name);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> done())
                .bounds(width / 2 - 100, height / 2 + 20, 98, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
                .bounds(width / 2 + 2, height / 2 + 20, 98, 20).build());
    }

    private void done() {
        if (!name.getValue().isEmpty()) {
            ModNetwork.sendToServer(new DisguisePacket(name.getValue()));
        }
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 257 || key == 335) {
            done();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 30, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
