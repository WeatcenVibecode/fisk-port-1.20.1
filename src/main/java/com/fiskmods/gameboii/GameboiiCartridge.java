package com.fiskmods.gameboii;

/**
 * Contract for playable 2D games running inside {@link GameboiiEngine}.
 */
public interface GameboiiCartridge {
    String getId();

    String getTitleKey();

    void init(GameboiiEngine engine);

    void tick(GameboiiInput input);

    void render(GameboiiFrameBuffer frameBuffer);

    int getScore();

    boolean isGameOver();

    void reset();
}
