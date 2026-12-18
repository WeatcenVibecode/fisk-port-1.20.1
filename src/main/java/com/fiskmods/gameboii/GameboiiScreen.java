package com.fiskmods.gameboii;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/**
 * Interactive Gameboii handheld console GUI screen rendering the {@link GameboiiEngine} framebuffer.
 */
@OnlyIn(Dist.CLIENT)
public class GameboiiScreen extends Screen {
    private static final int SHELL_WIDTH = 280;
    private static final int SHELL_HEIGHT = 248;

    private final ItemStack consoleStack;
    private final GameboiiEngine engine = new GameboiiEngine();
    private final Map<String, ResourceLocation> textureCache = new HashMap<>();

    private boolean upHeld;
    private boolean downHeld;
    private boolean leftHeld;
    private boolean rightHeld;
    private boolean jumpQueued;
    private boolean startQueued;
    private boolean selectQueued;

    public GameboiiScreen(ItemStack consoleStack, String cartridgeId) {
        super(Component.translatable("item.gameboii.name"));
        this.consoleStack = consoleStack;
        this.engine.setHighScore(GameboiiItem.getHighScore(consoleStack));
        this.engine.loadCartridge(cartridgeId);
    }

    @Override
    protected void init() {
        int left = (this.width - SHELL_WIDTH) / 2;
        int top = (this.height - SHELL_HEIGHT) / 2;
        int ctrlY = top + 188;

        addRenderableWidget(Button.builder(Component.literal("<"), b -> leftHeld = true)
                .bounds(left + 16, ctrlY + 12, 20, 18).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> rightHeld = true)
                .bounds(left + 54, ctrlY + 12, 20, 18).build());
        addRenderableWidget(Button.builder(Component.literal("PAUSE"), b -> selectQueued = true)
                .bounds(left + 98, ctrlY + 28, 44, 16).build());
        addRenderableWidget(Button.builder(Component.literal("START"), b -> startQueued = true)
                .bounds(left + 148, ctrlY + 28, 44, 16).build());
        addRenderableWidget(Button.builder(Component.literal("JUMP (A)"), b -> jumpQueued = true)
                .bounds(left + SHELL_WIDTH - 76, ctrlY + 10, 60, 22).build());
    }

    @Override
    public void tick() {
        GameboiiInput input = new GameboiiInput(
                upHeld, downHeld, leftHeld, rightHeld,
                jumpQueued, false, startQueued, selectQueued
        );
        jumpQueued = false;
        startQueued = false;
        selectQueued = false;

        engine.tick(input);
        GameboiiItem.setHighScore(consoleStack, engine.getHighScore());
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(guiGraphics);

        int left = (this.width - SHELL_WIDTH) / 2;
        int top = (this.height - SHELL_HEIGHT) / 2;

        // Handheld console shell
        guiGraphics.fill(left, top, left + SHELL_WIDTH, top + SHELL_HEIGHT, 0xFF3E356B);
        guiGraphics.fill(left + 4, top + 4, left + SHELL_WIDTH - 4, top + SHELL_HEIGHT - 4, 0xFF53478C);

        // Screen bezel
        int screenX = left + (SHELL_WIDTH - GameboiiFrameBuffer.WIDTH) / 2;
        int screenY = top + 14;
        guiGraphics.fill(screenX - 4, screenY - 4,
                screenX + GameboiiFrameBuffer.WIDTH + 4, screenY + GameboiiFrameBuffer.HEIGHT + 4, 0xFF1A1A22);

        // Render framebuffer commands clipped to screen viewport
        guiGraphics.enableScissor(screenX, screenY,
                screenX + GameboiiFrameBuffer.WIDTH, screenY + GameboiiFrameBuffer.HEIGHT);

        GameboiiFrameBuffer fb = engine.getFrameBuffer();
        guiGraphics.fill(screenX, screenY,
                screenX + GameboiiFrameBuffer.WIDTH, screenY + GameboiiFrameBuffer.HEIGHT, 0xFF1F2B4D);

        RenderSystem.enableBlend();
        for (GameboiiFrameBuffer.SpriteDraw s : fb.getSprites()) {
            ResourceLocation tex = textureCache.computeIfAbsent(s.texturePath(), ResourceLocation::tryParse);
            if (tex != null) {
                guiGraphics.blit(tex, screenX + s.dx(), screenY + s.dy(), s.dw(), s.dh(),
                        (float) s.u(), (float) s.v(), s.uw(), s.vh(), s.texWidth(), s.texHeight());
            }
        }
        RenderSystem.disableBlend();

        for (GameboiiFrameBuffer.RectDraw r : fb.getRects()) {
            guiGraphics.fill(screenX + r.x(), screenY + r.y(),
                    screenX + r.x() + r.w(), screenY + r.y() + r.h(), r.argb());
        }

        for (GameboiiFrameBuffer.TextDraw t : fb.getTexts()) {
            if (t.centered()) {
                guiGraphics.drawCenteredString(font, t.text(), screenX + t.x(), screenY + t.y(), t.argb());
            } else {
                guiGraphics.drawString(font, t.text(), screenX + t.x(), screenY + t.y(), t.argb(), true);
            }
        }

        guiGraphics.disableScissor();

        guiGraphics.drawCenteredString(font, "GAMEBOII", left + SHELL_WIDTH / 2, top + 178, 0xFFCBC4E8);

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_SPACE || keyCode == GLFW.GLFW_KEY_W || keyCode == GLFW.GLFW_KEY_UP) {
            upHeld = true;
            jumpQueued = true;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_S || keyCode == GLFW.GLFW_KEY_DOWN) {
            downHeld = true;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_A || keyCode == GLFW.GLFW_KEY_LEFT) {
            leftHeld = true;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_D || keyCode == GLFW.GLFW_KEY_RIGHT) {
            rightHeld = true;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_R) {
            startQueued = true;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_P) {
            selectQueued = true;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_W || keyCode == GLFW.GLFW_KEY_UP) upHeld = false;
        if (keyCode == GLFW.GLFW_KEY_S || keyCode == GLFW.GLFW_KEY_DOWN) downHeld = false;
        if (keyCode == GLFW.GLFW_KEY_A || keyCode == GLFW.GLFW_KEY_LEFT) leftHeld = false;
        if (keyCode == GLFW.GLFW_KEY_D || keyCode == GLFW.GLFW_KEY_RIGHT) rightHeld = false;
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
