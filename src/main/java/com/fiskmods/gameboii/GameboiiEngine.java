package com.fiskmods.gameboii;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Frame-buffered 2D cartridge engine for the Gameboii handheld console.
 */
public final class GameboiiEngine {
    private static final Map<String, Supplier<GameboiiCartridge>> CARTRIDGE_FACTORIES = new LinkedHashMap<>();

    static {
        registerCartridge("batfish", BatfishGame::new);
    }

    private final GameboiiFrameBuffer frameBuffer = new GameboiiFrameBuffer();
    @Nullable
    private GameboiiCartridge cartridge;
    private int highScore = 0;
    private int totalTicks = 0;
    private boolean paused = false;

    public static void registerCartridge(String id, Supplier<GameboiiCartridge> factory) {
        CARTRIDGE_FACTORIES.put(id, factory);
    }

    @Nullable
    public static GameboiiCartridge createCartridge(String id) {
        Supplier<GameboiiCartridge> supplier = CARTRIDGE_FACTORIES.get(id);
        return supplier != null ? supplier.get() : null;
    }

    public boolean loadCartridge(String cartridgeId) {
        GameboiiCartridge next = createCartridge(cartridgeId);
        if (next == null) {
            return false;
        }
        loadCartridge(next);
        return true;
    }

    public void loadCartridge(GameboiiCartridge cartridge) {
        this.cartridge = cartridge;
        this.paused = false;
        this.totalTicks = 0;
        cartridge.init(this);
        renderFrame();
    }

    public void tick(GameboiiInput input) {
        if (cartridge == null) {
            renderEmptyScreen();
            return;
        }
        if (input.selectPressed()) {
            paused = !paused;
        }
        if (!paused) {
            totalTicks++;
            cartridge.tick(input);
            if (cartridge.getScore() > highScore) {
                highScore = cartridge.getScore();
            }
        }
        renderFrame();
    }

    public void renderFrame() {
        if (cartridge == null) {
            renderEmptyScreen();
            return;
        }
        cartridge.render(frameBuffer);
        if (paused) {
            frameBuffer.fillRect(72, 66, 96, 26, 0xCC000000);
            frameBuffer.drawText("PAUSED", GameboiiFrameBuffer.WIDTH / 2, 75, 0xFFFFD700, true);
        }
    }

    private void renderEmptyScreen() {
        frameBuffer.clear(0xFF1A2218);
        frameBuffer.drawText("NO CARTRIDGE", GameboiiFrameBuffer.WIDTH / 2, 76, 0xFF8BAC0F, true);
    }

    public GameboiiFrameBuffer getFrameBuffer() {
        return frameBuffer;
    }

    @Nullable
    public GameboiiCartridge getCartridge() {
        return cartridge;
    }

    public int getHighScore() {
        return highScore;
    }

    public void setHighScore(int highScore) {
        this.highScore = Math.max(0, highScore);
    }

    public int getTotalTicks() {
        return totalTicks;
    }

    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }
}
