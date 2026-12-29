package com.bodycam.mod.client;

public class ClientMissionState {
    private static boolean active = false;
    private static String title = "";
    private static String objective = "";
    private static int stage = 0;
    private static int maxStages = 3;
    private static int enemiesRemaining = 0;

    public static void update(boolean isActive, String missionTitle, String obj, int curStage, int totalStages, int remaining) {
        active = isActive;
        title = missionTitle;
        objective = obj;
        stage = curStage;
        maxStages = totalStages;
        enemiesRemaining = remaining;
    }

    public static boolean isActive() { return active; }
    public static String getTitle() { return title; }
    public static String getObjective() { return objective; }
    public static int getStage() { return stage; }
    public static int getMaxStages() { return maxStages; }
    public static int getEnemiesRemaining() { return enemiesRemaining; }
}
