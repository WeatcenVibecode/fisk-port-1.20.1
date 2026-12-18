package com.fiskmods.heroes;

import com.fiskmods.bookapi.Book;
import com.fiskmods.bookapi.BookRegistry;
import com.fiskmods.fisktag.FiskTagArena;
import com.fiskmods.fisktag.FiskTagConfigRegistry;
import com.fiskmods.fisktag.FiskTagGameMode;
import com.fiskmods.fisktag.FiskTagMatch;
import com.fiskmods.fisktag.FiskTagPlayerStats;
import com.fiskmods.fisktag.FiskTagTeam;
import com.fiskmods.fisktag.FiskTagWeaponDef;
import com.fiskmods.gameboii.BatfishGame;
import com.fiskmods.gameboii.GameboiiEngine;
import com.fiskmods.gameboii.GameboiiFrameBuffer;
import com.fiskmods.gameboii.GameboiiInput;
import com.fiskmods.heroes.pack.HeroPackLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SideModulesTest {

    private static BookRegistry.LoadReport bookReport;
    private static FiskTagConfigRegistry.LoadReport fiskTagReport;

    @BeforeAll
    static void loadAllAssets() {
        HeroPackLoader.loadFromClasspath();
        bookReport = BookRegistry.loadFromClasspath();
        fiskTagReport = FiskTagConfigRegistry.loadFromClasspath();
    }

    @Test
    void allFifteenBookJsonsLoadWithZeroErrors() {
        assertTrue(bookReport.errors().isEmpty(),
                () -> "Expected 0 book errors, got:\n" + String.join("\n", bookReport.errors()));
        assertEquals(2, bookReport.books(), "Expected 2 root books (cactus_journal, metahuman_log)");
        assertEquals(13, bookReport.chapters(), "Expected 13 chapter JSON files");
        assertEquals(15, bookReport.totalFiles(), "Expected 15 total book JSON files loaded");

        Book cactus = BookRegistry.getBook("cactus_journal");
        assertNotNull(cactus);
        assertEquals(7, cactus.getChapters().size());
        Book.ResolvedBook resolvedCactus = cactus.resolve();
        assertTrue(resolvedCactus.pages().size() > 20);
        assertFalse(resolvedCactus.pages().get(0).links().isEmpty(), "Cactus Journal TOC should link all 7 entries");

        Book metahuman = BookRegistry.getBook("metahuman_log");
        assertNotNull(metahuman);
        Book.ResolvedBook resolvedMeta = metahuman.resolve();
        assertTrue(resolvedMeta.pages().stream().anyMatch(p -> "generated/registry_characters_all".equals(p.id())),
                "Metahuman Log should expand registered HeroPack characters");
        assertTrue(resolvedMeta.pages().stream().anyMatch(p -> "generated/registry_powers_all".equals(p.id())),
                "Metahuman Log should expand registered HeroPack powers");
        assertNotNull(BookRegistry.getChapter("metahuman_log/weaknesses.json"));
        assertNotNull(BookRegistry.getChapter("metahuman_log/abilities.json"));
        assertNotNull(BookRegistry.getChapter("metahuman_log/items.json"));
    }

    @Test
    void fiskTagConfigsAndAllElevenWeaponsLoadCleanly() {
        assertTrue(fiskTagReport.errors().isEmpty(),
                () -> "Expected 0 FiskTag load errors, got:\n" + String.join("\n", fiskTagReport.errors()));
        assertEquals(2, fiskTagReport.configs());
        assertEquals(11, fiskTagReport.weapons());

        FiskTagWeaponDef rifle = FiskTagConfigRegistry.getWeapon("rifle");
        assertNotNull(rifle);
        assertEquals(10, rifle.ammoCapacity());
        assertTrue(rifle.allowHeadshots());

        FiskTagWeaponDef tesla = FiskTagConfigRegistry.getWeapon("tesla_gun");
        assertNotNull(tesla);
        assertEquals("ARC", tesla.projectiles().get(0).impactType());
    }

    @Test
    void fiskTagArenaMatchTeamAndScoreLifecycleWorks() {
        FiskTagArena arena = new FiskTagArena();
        arena.setBounds(FiskTagArena.ArenaBounds.fromCorners(-20, 60, -20, 20, 80, 20));
        arena.setSingleSpawn(FiskTagTeam.RED, -10, 64, 0, 0);
        arena.setSingleSpawn(FiskTagTeam.BLUE, 10, 64, 0, 180);
        arena.addControlPoint("center", 0, 64, 0, 5.0);

        assertTrue(arena.isInsideBounds(0, 64, 0));
        assertFalse(arena.isInsideBounds(25, 64, 0));

        FiskTagMatch match = new FiskTagMatch(arena);
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        UUID p3 = UUID.randomUUID();

        // Auto-balance assigns RED, BLUE, RED
        assertEquals(FiskTagTeam.RED, match.joinPlayer(p1, "Alice", null).getTeam());
        assertEquals(FiskTagTeam.BLUE, match.joinPlayer(p2, "Bob", null).getTeam());
        assertEquals(FiskTagTeam.RED, match.joinPlayer(p3, "Charlie", null).getTeam());

        assertTrue(match.start(120, FiskTagGameMode.DEATHMATCH));
        assertEquals(FiskTagMatch.State.ACTIVE, match.getState());

        // Friendly fire rejected
        FiskTagMatch.HitResult ff = match.recordHit(p1, p3, false, 2.0f);
        assertFalse(ff.accepted());

        // Hit + elimination scoring
        FiskTagMatch.HitResult hit1 = match.recordHit(p1, p2, false, 2.0f);
        assertTrue(hit1.accepted());
        assertFalse(hit1.eliminated());

        FiskTagMatch.HitResult hit2 = match.recordHit(p1, p2, true, 3.0f);
        assertTrue(hit2.accepted());
        assertTrue(hit2.eliminated());
        assertTrue(hit2.headshot());
        assertEquals(1, match.getTeamScore(FiskTagTeam.RED));
        assertEquals(1, match.getPlayer(p1).getKills());
        assertEquals(1, match.getPlayer(p2).getDeaths());
        assertFalse(match.getPlayer(p2).isAlive());

        // Tick 60 times -> p2 respawns
        for (int i = 0; i < 60; i++) {
            match.tick();
        }
        assertTrue(match.getPlayer(p2).isAlive());

        FiskTagMatch.WinResult win = match.stop();
        assertEquals(FiskTagMatch.State.ENDED, match.getState());
        assertEquals(FiskTagTeam.RED, win.winningTeam());
        assertFalse(win.draw());
    }

    @Test
    void fiskTagControlPointAndEliminationModesWork() {
        FiskTagArena arena = new FiskTagArena();
        arena.addControlPoint("A", 0, 64, 0, 4.0);
        FiskTagMatch match = new FiskTagMatch(arena);

        UUID redPlayer = UUID.randomUUID();
        UUID bluePlayer = UUID.randomUUID();
        match.joinPlayer(redPlayer, "RedOne", FiskTagTeam.RED);
        match.joinPlayer(bluePlayer, "BlueOne", FiskTagTeam.BLUE);

        assertTrue(match.start(60, FiskTagGameMode.CONTROLLER));
        Map<UUID, double[]> contested = Map.of(
                redPlayer, new double[]{0, 64, 0},
                bluePlayer, new double[]{1, 64, 1}
        );
        for (int i = 0; i < 20; i++) {
            match.tick(contested);
        }
        assertEquals(FiskTagTeam.NONE, arena.getControlPoints().get("A").getOwner(),
                "Contested point must not be captured");

        Map<UUID, double[]> redOnly = Map.of(
                redPlayer, new double[]{0, 64, 0},
                bluePlayer, new double[]{30, 64, 30}
        );
        for (int i = 0; i < 200; i++) {
            match.tick(redOnly);
        }
        assertEquals(FiskTagTeam.RED, arena.getControlPoints().get("A").getOwner());
        assertTrue(match.getTeamScore(FiskTagTeam.RED) >= 25);

        // Test single-life elimination victory
        match.resetToIdle();
        assertTrue(match.start(60, FiskTagGameMode.ELIMINATION));
        FiskTagMatch.HitResult elim = match.recordHit(bluePlayer, redPlayer, true, 10.0f);
        assertTrue(elim.eliminated());
        assertEquals(FiskTagMatch.State.ENDED, match.getState());
        assertEquals(FiskTagTeam.BLUE, match.getLastResult().winningTeam());
    }

    @Test
    void gameboiiAndBatfishPhysicsScoringAndCollisionsWork() {
        GameboiiEngine engine = new GameboiiEngine();
        assertTrue(engine.loadCartridge("batfish"));
        assertInstanceOf(BatfishGame.class, engine.getCartridge());
        BatfishGame game = (BatfishGame) engine.getCartridge();

        // Title -> Playing
        assertEquals(BatfishGame.State.TITLE, game.getState());
        engine.tick(new GameboiiInput(false, false, false, true, false, false, false, false));
        assertEquals("fisk", game.getCurrentSkin());
        engine.tick(GameboiiInput.start());
        assertEquals(BatfishGame.State.PLAYING, game.getState());

        // Jump physics
        float groundPlayerY = BatfishGame.GROUND_Y - BatfishGame.PLAYER_SIZE;
        assertEquals(groundPlayerY, game.getPlayerY(), 0.01f);
        engine.tick(GameboiiInput.jump());
        assertTrue(game.getPlayerVy() < 0.0f, "Jump should apply upward velocity");
        assertTrue(game.getPlayerY() < groundPlayerY, "Player should rise after jump");

        for (int i = 0; i < 35; i++) {
            engine.tick(GameboiiInput.NONE);
        }
        assertEquals(groundPlayerY, game.getPlayerY(), 0.01f, "Gravity should return player to ground");

        // Coin & 2x powerup scoring
        game.getObstacles().clear();
        game.spawnPowerupForTest(game.getPlayerX() + 4, game.getPlayerY() + 4, BatfishGame.PowerupKind.DOUBLE_SCORE);
        engine.tick(GameboiiInput.NONE);
        assertTrue(game.getDoubleScoreTicks() > 0);

        int beforeCoin = game.getScore();
        game.spawnCoinForTest(game.getPlayerX() + 4, game.getPlayerY() + 4);
        engine.tick(GameboiiInput.NONE);
        assertEquals(1, game.getCoinsCollected());
        assertTrue(game.getScore() >= beforeCoin + 50, "2x powerup should award 50 points per coin");

        // Shield absorbs collision
        game.spawnPowerupForTest(game.getPlayerX() + 4, game.getPlayerY() + 4, BatfishGame.PowerupKind.SHIELD);
        engine.tick(GameboiiInput.NONE);
        assertTrue(game.isShieldActive());

        game.spawnObstacleForTest(game.getPlayerX() + 4, game.getPlayerY() + 4, BatfishGame.ObstacleKind.STONE);
        engine.tick(GameboiiInput.NONE);
        assertFalse(game.isShieldActive(), "Shield should break on obstacle impact");
        assertFalse(game.isGameOver(), "Shield should prevent immediate game over");

        // Wait out invulnerability then collide unshielded -> GAME_OVER
        for (int i = 0; i < 35; i++) {
            game.getObstacles().clear();
            engine.tick(GameboiiInput.NONE);
        }
        game.spawnObstacleForTest(game.getPlayerX() + 4, game.getPlayerY() + 4, BatfishGame.ObstacleKind.OLD_SPICE);
        engine.tick(GameboiiInput.NONE);
        assertTrue(game.isGameOver());
        int savedHigh = engine.getHighScore();
        assertTrue(savedHigh > 0);

        // Verify framebuffer contains Batfish textures & game over sprite
        GameboiiFrameBuffer fb = engine.getFrameBuffer();
        assertTrue(fb.getSprites().stream().anyMatch(s -> s.texturePath().equals("batfish:textures/game_over.png")));

        // Restart preserves high score on engine and resets run score
        engine.tick(GameboiiInput.start());
        assertEquals(BatfishGame.State.PLAYING, game.getState());
        assertFalse(game.isGameOver());
        assertEquals(0, game.getScore());
        assertEquals(savedHigh, engine.getHighScore());
    }
}
