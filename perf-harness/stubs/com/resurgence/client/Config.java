package com.resurgence.client;
import com.resurgence.client.zoom.TransitionType;
import com.resurgence.client.zoom.ZoomOptions;
public final class Config {
  private static Config instance = new Config();
  public String theme = "default"; public boolean smoothFont = true; public boolean menuAnimation = true; public int glassQuality = 1;
  public boolean fpsEnabled = true, fpsBackground = true, fpsColorByValue = true, cpsEnabled = true, cpsBackground = true, cpsShowRight = false;
  public int fpsX=8,fpsY=8,cpsX=8,cpsY=30;
  public boolean keystrokesEnabled, keystrokesBackground = true, keystrokesShowMouse = true;
  public boolean pingEnabled, pingBackground = true, pingColorByValue = true;
  public boolean coordsEnabled, coordsBackground = true, coordsDecimals;
  public boolean armorEnabled, armorBackground = true, armorShowDurability = true;
  public boolean effectsEnabled, effectsBackground = true;
  public boolean directionEnabled, directionBackground = true, directionShowDegrees = true;
  public boolean speedEnabled, speedBackground = true;
  public boolean timerEnabled, timerBackground = true;
  public boolean crosshairEnabled, crosshairDot, crosshairOutline = true;
  public int crosshairSize = 5, crosshairGap = 3, crosshairThickness = 1;
  public boolean fullbrightEnabled, fullbrightHideDarkness; public int fullbrightGamma = 1500, fullbrightFog = 0;
  public boolean zoomEnabled = true, zoomAffectHandFov = true, zoomRetainSteps, zoomScroll = true, zoomKeybindScrolling, zoomRelativeBobbing = true, zoomSecondaryHideHud = true;
  public int zoomInitial = 4, zoomScrollSteps = 10, zoomPerStep = 150, zoomScrollSmoothness = 70, zoomRelativeSensitivity = 100, zoomCinematic, zoomSecondaryAmount = 4;
  public double zoomInTime = 1.0, zoomOutTime = 0.5, zoomSecondaryInTime = 10.0, zoomSecondaryOutTime = 1.0;
  public TransitionType zoomInTransition = TransitionType.EASE_OUT_EXP, zoomOutTransition = TransitionType.EASE_OUT_EXP;
  public ZoomOptions.KeyBehaviour zoomKeyBehaviour = ZoomOptions.KeyBehaviour.HOLD;
  public ZoomOptions.SpyglassBehaviour zoomSpyglassBehaviour = ZoomOptions.SpyglassBehaviour.COMBINE;
  public ZoomOptions.OverlayVisibility zoomOverlayVisibility = ZoomOptions.OverlayVisibility.HOLDING;
  public ZoomOptions.SoundBehaviour zoomSoundBehaviour = ZoomOptions.SoundBehaviour.WITH_OVERLAY;
  public boolean autoGgEnabled; public int autoGgDelay = 1;
  public boolean chatTimestampsEnabled, chatTimestamps24h = true, chatTimestampsSeconds;
  public static Config get(){return instance;} public static void save(){}
  public static void resetFps(){} public static void resetCps(){} public static void resetPositions(){} public static void reset(String id){} public static void applyZoomPreset(String p){}
}
