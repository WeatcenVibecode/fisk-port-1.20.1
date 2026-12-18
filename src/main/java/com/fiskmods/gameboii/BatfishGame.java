package com.fiskmods.gameboii;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Playable Batfish 2D endless runner/flapper mini-game using the extracted {@code assets/batfish/textures/**} sprites.
 */
public final class BatfishGame implements GameboiiCartridge {
    public enum State {
        TITLE,
        PLAYING,
        GAME_OVER
    }

    public enum ObstacleKind {
        STONE("batfish:textures/stone.png", 16, 16, 16, 16, false),
        WARNING_TAPE("batfish:textures/warning_tape.png", 26, 16, 26, 16, false),
        SUPPORT_BEAM("batfish:textures/support_beam.png", 10, 16, 10, 16, true),
        OLD_SPICE("batfish:textures/old_spice.png", 18, 28, 18, 28, false);

        final String texture;
        final int width;
        final int height;
        final int texW;
        final int texH;
        final boolean aerial;

        ObstacleKind(String texture, int width, int height, int texW, int texH, boolean aerial) {
            this.texture = texture;
            this.width = width;
            this.height = height;
            this.texW = texW;
            this.texH = texH;
            this.aerial = aerial;
        }
    }

    public enum PowerupKind {
        SHIELD(0, "SHIELD"),
        DOUBLE_SCORE(1, "2X SCORE"),
        MAGNET(2, "MAGNET");

        final int spriteIndex;
        final String label;

        PowerupKind(int spriteIndex, String label) {
            this.spriteIndex = spriteIndex;
            this.label = label;
        }
    }

    public static final class Obstacle {
        public float x;
        public final float y;
        public final int width;
        public final int height;
        public final ObstacleKind kind;
        public boolean scored;

        public Obstacle(float x, float y, ObstacleKind kind) {
            this.x = x;
            this.y = y;
            this.width = kind.width;
            this.height = kind.height;
            this.kind = kind;
        }
    }

    public static final class Coin {
        public float x;
        public float y;
        public boolean collected;

        public Coin(float x, float y) {
            this.x = x;
            this.y = y;
        }
    }

    public static final class Powerup {
        public float x;
        public float y;
        public final PowerupKind kind;
        public boolean collected;

        public Powerup(float x, float y, PowerupKind kind) {
            this.x = x;
            this.y = y;
            this.kind = kind;
        }
    }

    public static final int GROUND_Y = 142;
    public static final int PLAYER_SIZE = 20;
    private static final float GRAVITY = 0.42f;
    private static final float JUMP_IMPULSE = -5.4f;
    private static final List<String> SKINS = List.of(
            "batfish", "fisk", "spodermen", "arnold", "vader",
            "hawk", "obama", "putin", "marc", "karlsson"
    );

    private final Random random;
    private final List<Obstacle> obstacles = new ArrayList<>();
    private final List<Coin> coins = new ArrayList<>();
    private final List<Powerup> powerups = new ArrayList<>();

    private GameboiiEngine engine;
    private State state = State.TITLE;
    private int skinIndex = 0;

    private float playerX = 36.0f;
    private float playerY = GROUND_Y - PLAYER_SIZE;
    private float playerVy = 0.0f;
    private float scrollSpeed = 2.4f;
    private int score = 0;
    private int coinsCollected = 0;
    private int ticks = 0;
    private int spawnCooldown = 40;
    private int invulnTicks = 0;
    private boolean shieldActive = false;
    private int doubleScoreTicks = 0;
    private int magnetTicks = 0;
    private boolean prevLeft = false;
    private boolean prevRight = false;

    public BatfishGame() {
        this(42L);
    }

    public BatfishGame(long seed) {
        this.random = new Random(seed);
    }

    @Override
    public String getId() {
        return "batfish";
    }

    @Override
    public String getTitleKey() {
        return "gameboii.cartridge.batfish";
    }

    @Override
    public void init(GameboiiEngine engine) {
        this.engine = engine;
        this.state = State.TITLE;
        resetGameplayFields();
    }

    @Override
    public void reset() {
        resetGameplayFields();
        this.state = State.PLAYING;
    }

    public void startPlaying() {
        reset();
    }

    private void resetGameplayFields() {
        obstacles.clear();
        coins.clear();
        powerups.clear();
        playerX = 36.0f;
        playerY = GROUND_Y - PLAYER_SIZE;
        playerVy = 0.0f;
        scrollSpeed = 2.4f;
        score = 0;
        coinsCollected = 0;
        ticks = 0;
        spawnCooldown = 35;
        invulnTicks = 0;
        shieldActive = false;
        doubleScoreTicks = 0;
        magnetTicks = 0;
    }

    @Override
    public void tick(GameboiiInput input) {
        ticks++;

        if (state == State.TITLE) {
            if (input.left() && !prevLeft) {
                skinIndex = Math.floorMod(skinIndex - 1, SKINS.size());
            }
            if (input.right() && !prevRight) {
                skinIndex = Math.floorMod(skinIndex + 1, SKINS.size());
            }
            prevLeft = input.left();
            prevRight = input.right();

            if (input.startPressed() || input.jumpPressed()) {
                startPlaying();
            }
            return;
        }

        if (state == State.GAME_OVER) {
            if (input.startPressed() || input.jumpPressed()) {
                startPlaying();
            }
            return;
        }

        // Playing state
        if (input.left()) {
            playerX = Math.max(12.0f, playerX - 1.5f);
        }
        if (input.right()) {
            playerX = Math.min(96.0f, playerX + 1.5f);
        }

        if (input.jumpPressed()) {
            playerVy = JUMP_IMPULSE;
        }

        playerVy = Math.min(7.5f, playerVy + GRAVITY);
        playerY += playerVy;

        if (playerY < 4.0f) {
            playerY = 4.0f;
            if (playerVy < 0.0f) playerVy = 0.0f;
        }
        if (playerY >= GROUND_Y - PLAYER_SIZE) {
            playerY = GROUND_Y - PLAYER_SIZE;
            playerVy = 0.0f;
        }

        // Gradually increase difficulty
        scrollSpeed = Math.min(5.2f, 2.4f + (score / 400.0f));
        if (ticks % 10 == 0) {
            score += (doubleScoreTicks > 0 ? 2 : 1);
        }
        if (invulnTicks > 0) invulnTicks--;
        if (doubleScoreTicks > 0) doubleScoreTicks--;
        if (magnetTicks > 0) magnetTicks--;

        // Spawn obstacles & pickups
        spawnCooldown--;
        if (spawnCooldown <= 0) {
            spawnNextWave();
            spawnCooldown = Math.max(32, 68 - (int) (scrollSpeed * 6));
        }

        // Player forgiving hitbox
        float px = playerX + 3;
        float py = playerY + 2;
        float pw = PLAYER_SIZE - 6;
        float ph = PLAYER_SIZE - 4;

        // Update obstacles
        Iterator<Obstacle> obsIt = obstacles.iterator();
        while (obsIt.hasNext()) {
            Obstacle o = obsIt.next();
            o.x -= scrollSpeed;

            if (!o.scored && o.x + o.width < playerX) {
                o.scored = true;
                score += (doubleScoreTicks > 0 ? 20 : 10);
            }

            if (aabbOverlap(px, py, pw, ph, o.x + 1, o.y + 1, o.width - 2, o.height - 2)) {
                if (invulnTicks <= 0) {
                    if (shieldActive) {
                        shieldActive = false;
                        invulnTicks = 30;
                        obsIt.remove();
                        continue;
                    } else {
                        state = State.GAME_OVER;
                        return;
                    }
                }
            }

            if (o.x + o.width < -16) {
                obsIt.remove();
            }
        }

        // Update coins
        Iterator<Coin> coinIt = coins.iterator();
        while (coinIt.hasNext()) {
            Coin c = coinIt.next();
            c.x -= scrollSpeed;
            if (magnetTicks > 0) {
                float dx = (playerX + 6) - c.x;
                float dy = (playerY + 6) - c.y;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                if (dist > 1.0f && dist < 72.0f) {
                    c.x += (dx / dist) * 2.8f;
                    c.y += (dy / dist) * 2.8f;
                }
            }
            if (!c.collected && aabbOverlap(px, py, pw, ph, c.x, c.y, 8, 8)) {
                c.collected = true;
                coinsCollected++;
                score += (doubleScoreTicks > 0 ? 50 : 25);
                coinIt.remove();
                continue;
            }
            if (c.x < -12) {
                coinIt.remove();
            }
        }

        // Update powerups
        Iterator<Powerup> powIt = powerups.iterator();
        while (powIt.hasNext()) {
            Powerup p = powIt.next();
            p.x -= scrollSpeed;
            if (!p.collected && aabbOverlap(px, py, pw, ph, p.x, p.y, 8, 8)) {
                p.collected = true;
                applyPowerup(p.kind);
                powIt.remove();
                continue;
            }
            if (p.x < -12) {
                powIt.remove();
            }
        }
    }

    private void applyPowerup(PowerupKind kind) {
        switch (kind) {
            case SHIELD -> shieldActive = true;
            case DOUBLE_SCORE -> doubleScoreTicks = 200;
            case MAGNET -> magnetTicks = 200;
        }
    }

    private void spawnNextWave() {
        ObstacleKind[] kinds = ObstacleKind.values();
        ObstacleKind kind = kinds[random.nextInt(kinds.length)];
        float y = kind.aerial
                ? 42 + random.nextInt(54)
                : GROUND_Y - kind.height;
        obstacles.add(new Obstacle(GameboiiFrameBuffer.WIDTH + 12, y, kind));

        // Spawn a coin arc or pickup
        if (random.nextFloat() < 0.75f) {
            float coinY = kind.aerial ? GROUND_Y - 22 : Math.max(24, y - 28);
            coins.add(new Coin(GameboiiFrameBuffer.WIDTH + 18, coinY));
        }
        if (random.nextFloat() < 0.18f) {
            PowerupKind[] pKinds = PowerupKind.values();
            powerups.add(new Powerup(GameboiiFrameBuffer.WIDTH + 48, 36 + random.nextInt(70),
                    pKinds[random.nextInt(pKinds.length)]));
        }
    }

    private static boolean aabbOverlap(float ax, float ay, float aw, float ah,
                                       float bx, float by, float bw, float bh) {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by;
    }

    @Override
    public void render(GameboiiFrameBuffer fb) {
        fb.clear(0xFF1F2B4D);
        // Sky background sprite
        fb.drawSprite("batfish:textures/sky_gradient.png",
                0, 0, GameboiiFrameBuffer.WIDTH, GROUND_Y,
                0, 0, 64, 1, 64, 1);

        // Scrolling floor tiles (26x18)
        int floorOffset = (int) ((ticks * scrollSpeed) % 26);
        for (int fx = -floorOffset; fx < GameboiiFrameBuffer.WIDTH + 26; fx += 26) {
            fb.drawSprite("batfish:textures/floor.png",
                    fx, GROUND_Y, 26, 18,
                    0, 0, 26, 18, 26, 18);
        }

        // Obstacles
        for (Obstacle o : obstacles) {
            fb.drawSprite(o.kind.texture,
                    Math.round(o.x), Math.round(o.y), o.width, o.height,
                    0, 0, o.kind.texW, o.kind.texH, o.kind.texW, o.kind.texH);
        }

        // Animated coins (8x32 -> 4 frames of 8x8)
        int coinFrame = (ticks / 4) % 4;
        for (Coin c : coins) {
            fb.drawSprite("batfish:textures/coin.png",
                    Math.round(c.x), Math.round(c.y), 8, 8,
                    0, coinFrame * 8, 8, 8, 8, 32);
        }

        // Powerups (8x48 -> 6 frames of 8x8)
        for (Powerup p : powerups) {
            fb.drawSprite("batfish:textures/powerups.png",
                    Math.round(p.x), Math.round(p.y), 8, 8,
                    0, p.kind.spriteIndex * 8, 8, 8, 8, 48);
        }

        // Player sprite (80x20 -> 4 frames of 20x20)
        int playerFrame = (ticks / 3) % 4;
        String skinTex = "batfish:textures/player/" + getCurrentSkin() + ".png";
        if (invulnTicks == 0 || (invulnTicks / 2) % 2 == 0) {
            fb.drawSprite(skinTex,
                    Math.round(playerX), Math.round(playerY), PLAYER_SIZE, PLAYER_SIZE,
                    playerFrame * 20, 0, 20, 20, 80, 20);
        }
        if (shieldActive) {
            fb.fillRect(Math.round(playerX) - 1, Math.round(playerY) - 1, PLAYER_SIZE + 2, 2, 0xAA55FFFF);
        }

        // HUD
        int hi = engine != null ? Math.max(engine.getHighScore(), score) : score;
        fb.drawText("SCORE: " + score, 6, 6, 0xFFFFFFFF, false);
        fb.drawText("HI: " + hi, GameboiiFrameBuffer.WIDTH - 60, 6, 0xFFFFD700, false);

        if (state == State.TITLE) {
            fb.fillRect(28, 22, 184, 96, 0xB8000000);
            fb.drawSprite("batfish:textures/logo.png", 66, 26, 109, 36, 0, 0, 109, 60, 109, 420);
            fb.drawText("CHARACTER: " + getCurrentSkin().toUpperCase(), GameboiiFrameBuffer.WIDTH / 2, 72, 0xFF55FFFF, true);
            fb.drawText("< LEFT/RIGHT >  SPACE TO START", GameboiiFrameBuffer.WIDTH / 2, 92, 0xFFFFFFFF, true);
        } else if (state == State.GAME_OVER) {
            fb.fillRect(36, 40, 168, 72, 0xCC000000);
            fb.drawSprite("batfish:textures/game_over.png", 63, 46, 113, 20, 0, 0, 113, 20, 113, 20);
            fb.drawText("FINAL SCORE: " + score + "  COINS: " + coinsCollected, GameboiiFrameBuffer.WIDTH / 2, 74, 0xFFFFD700, true);
            fb.drawText("PRESS SPACE OR ENTER TO RESTART", GameboiiFrameBuffer.WIDTH / 2, 92, 0xFFFFFFFF, true);
        }
    }

    public String getCurrentSkin() {
        return SKINS.get(skinIndex);
    }

    public State getState() { return state; }
    public float getPlayerX() { return playerX; }
    public float getPlayerY() { return playerY; }
    public float getPlayerVy() { return playerVy; }
    public int getCoinsCollected() { return coinsCollected; }
    public boolean isShieldActive() { return shieldActive; }
    public int getDoubleScoreTicks() { return doubleScoreTicks; }
    public int getMagnetTicks() { return magnetTicks; }
    public List<Obstacle> getObstacles() { return obstacles; }
    public List<Coin> getCoins() { return coins; }
    public List<Powerup> getPowerups() { return powerups; }

    public void spawnObstacleForTest(float x, float y, ObstacleKind kind) {
        obstacles.add(new Obstacle(x, y, kind));
    }

    public void spawnCoinForTest(float x, float y) {
        coins.add(new Coin(x, y));
    }

    public void spawnPowerupForTest(float x, float y, PowerupKind kind) {
        powerups.add(new Powerup(x, y, kind));
    }

    @Override
    public int getScore() {
        return score;
    }

    @Override
    public boolean isGameOver() {
        return state == State.GAME_OVER;
    }
}
