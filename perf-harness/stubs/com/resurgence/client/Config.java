package com.resurgence.client;
public final class Config {
  private static Config instance = new Config();
  public String theme = "default"; public boolean smoothFont = true; public boolean menuAnimation = true; public int glassQuality = 1;
  public boolean fpsEnabled = true, fpsBackground = true, fpsColorByValue = true, cpsEnabled = true, cpsBackground = true, cpsShowRight = false;
  public int fpsX=8,fpsY=8,cpsX=8,cpsY=30;
  public static Config get(){return instance;} public static void save(){}
  public static void resetFps(){} public static void resetCps(){} public static void resetPositions(){}
}
