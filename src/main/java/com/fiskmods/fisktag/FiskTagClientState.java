package com.fiskmods.fisktag;

/**
 * Client-side snapshot of the active FiskTag match for {@link FiskTagHudOverlay}.
 */
public final class FiskTagClientState {
    private static volatile boolean active = false;
    private static volatile String modeId = "deathmatch";
    private static volatile FiskTagTeam team = FiskTagTeam.NONE;
    private static volatile int redScore = 0;
    private static volatile int blueScore = 0;
    private static volatile int remainingTicks = 0;
    private static volatile int kills = 0;
    private static volatile int deaths = 0;
    private static volatile int points = 0;
    private static volatile boolean alive = true;
    private static volatile String feedMessage = "";

    private FiskTagClientState() {}

    public static void update(
            boolean isActive,
            String mode,
            FiskTagTeam playerTeam,
            int red,
            int blue,
            int ticksLeft,
            int playerKills,
            int playerDeaths,
            int playerPoints,
            boolean isAlive,
            String feed
    ) {
        active = isActive;
        modeId = mode == null ? "deathmatch" : mode;
        team = playerTeam == null ? FiskTagTeam.NONE : playerTeam;
        redScore = red;
        blueScore = blue;
        remainingTicks = ticksLeft;
        kills = playerKills;
        deaths = playerDeaths;
        points = playerPoints;
        alive = isAlive;
        feedMessage = feed == null ? "" : feed;
    }

    public static boolean isActive() { return active; }
    public static String getModeId() { return modeId; }
    public static FiskTagTeam getTeam() { return team; }
    public static int getRedScore() { return redScore; }
    public static int getBlueScore() { return blueScore; }
    public static int getRemainingTicks() { return remainingTicks; }
    public static int getKills() { return kills; }
    public static int getDeaths() { return deaths; }
    public static int getPoints() { return points; }
    public static boolean isAlive() { return alive; }
    public static String getFeedMessage() { return feedMessage; }
}
