package com.resurgence.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.cosmetics.Capes;
import com.resurgence.client.hud.ArmorHud;
import com.resurgence.client.hud.Hud;
import com.resurgence.client.hud.InfoHud;
import com.resurgence.client.cosmetics.Looks;
import com.resurgence.client.modules.HitboxStyle;
import com.resurgence.client.modules.Hitboxes;
import com.resurgence.client.modules.MotionBlur;
import com.resurgence.client.modules.Session;
import com.resurgence.client.modules.ShieldImage;
import com.resurgence.client.modules.ShieldStatus;
import com.resurgence.client.modules.Tweaks;
import com.resurgence.client.zoom.TransitionType;
import com.resurgence.client.zoom.ZoomOptions;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/** Settings stored in .minecraft/config/resurgence.json */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance = new Config();

    // Menu
    public String theme = "default";
    /** Smooth TrueType font in the client menu (false = Minecraft's pixel font). */
    public boolean smoothFont = true;
    /** Open animation of the menu (false = the menu simply appears; useful on slow PCs). */
    public boolean menuAnimation = true;
    /**
     * Cost of the glass themes: 0 = low (no shadow), 1 = balanced (default), 2 = high (color fringes
     * at the edges, about three times as many texture reads).
     */
    public int glassQuality = 1;
    /** How milky the glass is and how much its edges bend the picture behind it, in percent of the normal look. */
    public int glassFrost = 100;
    public int glassRefraction = 100;
    /** Which parts of the game are made of glass while a glass theme is on. */
    public boolean glassHotbar = true;
    public boolean glassContainers = true;
    public boolean glassButtons = true;
    public boolean glassTooltips = true;
    public boolean glassHuds = true;

    /** Colors kept with the + of the color picker, the newest first. */
    public List<Integer> savedColors = new ArrayList<>();
    /** How long the rainbow takes to go round. */
    public int rainbowSeconds = 4;

    /** Edit HUD: modules jump to the middle, the edges and each other; or to a grid. */
    public boolean hudSnap = true;
    public boolean hudGrid = false;
    /** GLFW code of the key that keeps the proportions while a corner is dragged. */
    public int hudKeepKey = org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT;
    /** Size in percent of the HUD modules without a setting of their own for it. Not in the map: 100. */
    public Map<String, Integer> hudScales = new TreeMap<>();
    /** Modules in a shape of your own: width, height, and the percent they are scaled by after that. */
    public Map<String, int[]> hudShapes = new TreeMap<>();

    // Visuals: the sky
    /** "" = the one of the game, the id of a SkyPreset, "packs" (those in use) or "pack:" and the id of a pack. */
    public String skyChoice = "";
    public int skyHue = 0;
    /** Color turns a minute, in hundredths. */
    public int skyCycle = 0;
    public int skySaturation = 100;
    public int skyBrightness = 100;
    public int skyOpacity = 100;
    public int skyDetail = 1;
    /** Of the animation, in percent; the spin is in degrees a minute. */
    public int skySpeed = 100;
    public int skySpin = 0;
    public int skyTurn = 0;
    public int skyTilt = 0;
    public boolean skyShooting = false;
    /** Index into Sky.WHEN. */
    public int skyWhen = 0;
    public boolean skyRain = true;
    public boolean skyFog = true;
    public boolean skySun = true;
    public boolean skyMoon = true;
    public boolean skyStars = true;
    public boolean skyOverworld = true;
    public boolean skyEnd = true;
    public boolean skyNether = false;

    // Cosmetics: what you wear, only on your own screen. The numbers of the swing are those of the void sword's avatar.
    /** Id of an entry of Cosmetics, "file:name.bbmodel" for a file of your own, or empty. */
    public String cosmeticBack = "";
    /** Index into Cosmetics.WHO. */
    public int cosmeticWho = 0;
    public int cosmeticSize = 100;
    /** Moved from its place, in pixels of the skin; the angle in degrees. */
    public int cosmeticSide = 0;
    public int cosmeticHeight = 0;
    public int cosmeticBehind = 0;
    public int cosmeticAngle = 0;
    public boolean cosmeticMirror = false;
    public boolean cosmeticGlint = false;
    public boolean cosmeticGlow = false;
    public boolean cosmeticHideHeld = true;
    public boolean cosmeticHideElytra = true;
    public boolean cosmeticSway = true;
    public int cosmeticForce = 220;
    public int cosmeticSpring = 20;
    public int cosmeticFriction = 60;
    public int cosmeticMaxOut = 35;
    public int cosmeticMaxIn = 8;
    public int cosmeticMaxSide = 15;

    // Capes: your own one
    public boolean capeEnabled = false;
    /** A path or a link; empty: only colors. */
    public String capeSource = "";
    /** 0 = you, 1 = every player. */
    public int capeWho = 0;
    public int capeLayout = 0;
    public int capePattern = 0;
    public int capeColor = 0xFF16161C;
    public int capeColor2 = 0xFF7A3CFF;
    public int capeFit = 0;
    public int capeAcross = 50;
    public int capeDown = 50;
    public boolean capeInside = false;
    public boolean capeGlint = false;
    public boolean capeGlow = false;
    // how they move
    public boolean capeWave = false;
    /** 0 = every player, 1 = you. */
    public int capeWaveWho = 0;
    public int capeMove = 0;
    public boolean capeBlocks = false;
    public int capeWind = 100;
    public int capeFlight = 100;
    public int capeWeight = 100;
    public int capeStiffness = 20;
    public boolean capeSideways = true;
    // from other services: which, in this order
    public List<String> capeServices = new ArrayList<>();
    /** 0 = every player, 1 = you. */
    public int capeServicesWho = 0;
    public String capeAddress = "";
    public boolean capeKeepOfficial = false;
    public boolean capeElytra = true;

    // Your own look, on your screen only
    public boolean selfName = false;
    public String selfNameText = "";
    public boolean selfNameColored = false;
    public int selfNameColor = 0;
    public boolean selfSkin = false;
    /** 0 = a picture, 1 = the skin of another player. */
    public int selfSkinFrom = 0;
    public String selfSkinSource = "";
    public String selfSkinPlayer = "";
    public int selfArms = 0;
    public boolean selfArmor = false;
    /** 0 = as it is, 1 = nothing, then the materials. */
    public int selfHelmet = 0;
    public int selfChestplate = 0;
    public int selfLeggings = 0;
    public int selfBoots = 0;
    public int selfTrimPattern = 0;
    public int selfTrimMaterial = 4;
    public int selfLeather = 0xFFA06540;
    public boolean selfArmorGlint = false;

    // Your world for others
    /** 0 = only this network, 1 = from everywhere. */
    public int hostReach = 0;
    public int hostMode = 0;
    public int hostCheats = 0;
    public boolean hostPvp = true;
    public int hostMost = 8;
    /** 0 = any free one. */
    public int hostPort = 0;
    public boolean hostListOnly = false;
    /** Replaced, never changed: the server reads it too. */
    public List<String> hostList = new ArrayList<>();

    // Streamer Mode
    public boolean streamerEnabled = false;
    /** On by itself while OBS or Streamlabs is running. */
    public boolean streamerAuto = false;
    public boolean streamerName = true;
    public String streamerAlias = "Player";
    public boolean streamerOthers = false;
    public boolean streamerServer = true;
    public boolean streamerCoords = true;
    public boolean streamerSkins = false;
    public boolean streamerChat = false;
    public boolean streamerToasts = true;

    // Tournament Mode
    public boolean tournamentEnabled = false;
    public boolean tournamentStreamer = true;
    public boolean tournamentToasts = true;
    /** Ids of TournamentMode.RULES that may stay on, and the ones that were on and come back afterwards. */
    public List<String> tournamentAllowed = new ArrayList<>();
    public List<String> tournamentPaused = new ArrayList<>();

    // Weather, time and light of your own screen
    /** Index into LocalWorld.TIMES and LocalWorld.WEATHERS; 0 = what the server says. */
    public int localTime = 0;
    public int localHour = 12;
    /** Minutes that a day of the moving time takes. */
    public int localDayMinutes = 20;
    public int localWeather = 0;
    public int localRain = 100;
    public boolean localLightning = true;
    public int localLightSky = 100;
    public int localLightBlock = 100;
    public int localLightMinimum = 0;
    /** -100 blue .. 100 orange. */
    public int localLightWarmth = 0;

    // Death animations
    /** Index into DeathEffects.EFFECTS, 0 = none. */
    public int deathEffect = 0;
    public int deathWho = 0;
    /** Index into DeathEffects.BODIES. */
    public int deathBody = 0;
    public int deathAmount = 100;
    public boolean deathSound = true;

    // Main screen
    /** The logo, splash texts and background of this client. Off: the main screen of the game, untouched. */
    public boolean titleResurgence = false;
    /** "waves", "minecraft" (the panorama of the game), the id of a SkyPreset, or "picture". */
    public String titleBackground = "waves";
    /** Of the waves, the sparks, half of the name and the button under the mouse. */
    public int titleColor = 0xFF6FB1FF;
    public boolean titleSparks = true;
    public boolean titlePlayer = true;
    /** File or link of the picture, GIF or video. */
    public String titlePicture = "";
    /** How much darker the background is, in percent. */
    public int titleDim = 0;


    // FPS module
    public boolean fpsEnabled = true;
    public int fpsX = 8;
    public int fpsY = 8;
    public boolean fpsBackground = true;
    public boolean fpsColorByValue = true;

    // CPS module
    public boolean cpsEnabled = true;
    public int cpsX = 8;
    public int cpsY = 30;
    public boolean cpsBackground = true;
    public boolean cpsShowRight = false;

    // Crosshair module (sizes are in real screen pixels, so it looks the same at every GUI scale)
    public boolean crosshairEnabled = true;
    /** Index into CrosshairShape.STYLES. */
    public int crosshairStyle = 0;
    /** All colors: see Colors. */
    public int crosshairColor = 0;
    public int crosshairOpacity = 100;
    /** Length of each arm (or radius of the circle / diamond / dot), in pixels. */
    public int crosshairSize = 8;
    public int crosshairThickness = 2;
    public int crosshairGap = 4;
    public boolean crosshairOutline = true;
    public boolean crosshairCenterDot = false;
    /** The code of the drawing for the style "Drawing", see CrosshairArt. */
    public String crosshairDrawing = com.resurgence.client.hud.CrosshairArt.READY_MADE[0].code();
    /** Real screen pixels for one pixel of the drawing. */
    public int crosshairPixel = 2;
    /** The drawings of the player. */
    public List<com.resurgence.client.hud.CrosshairArt.Preset> crosshairPresets = new ArrayList<>();
    /** Index into CrosshairMarks.KINDS: shown while a click would hit something. */
    public int crosshairReachMark = 0;
    /** Index into AttackReach.WHO. */
    public int crosshairReachWho = 0;
    /** Only when the weapon is charged. */
    public boolean crosshairReachCharged = false;
    /** Switch to crosshairEntityColor while a click would hit something. */
    public boolean crosshairDynamicColor = true;
    public int crosshairEntityColor = 2;
    /** Short flash of crosshairFlashColor every time you swing. */
    public boolean crosshairAttackFlash = true;
    public int crosshairFlashColor = 4;

    // Media player module (what is playing on your PC: Windows media session, Linux playerctl)
    public boolean mediaEnabled = false;
    public int mediaX = 8;
    public int mediaY = 52;
    public int mediaWidth = 160;
    public boolean mediaBackground = true;
    public boolean mediaProgress = true;

    // Inventory HUD (opacity and scale are percentages)
    public boolean invHudEnabled = false;
    public int invHudX = 8;
    public int invHudY = 96;
    public int invHudScale = 100;
    public boolean invHudBackground = true;
    public int invHudOpacity = 60;
    public boolean invHudMini = false;
    public boolean invHudVertical = false;
    public boolean invHudAnimated = true;
    public boolean invHudHideWhenEmpty = false;
    public boolean invHudShowWithDebug = false;

    // Potion HUD
    public boolean potionHudEnabled = false;
    public int potionHudX = 254;
    public int potionHudY = 8;
    public int potionHudScale = 100;
    public boolean potionHudBackground = true;
    public int potionHudOpacity = 60;
    public boolean potionHudMini = false;
    public boolean potionHudHorizontal = false;
    /** Extra space between effects, -5..5. */
    public int potionHudGap = 0;
    /** Time left that fills the whole bar in mini mode. */
    public int potionHudBarSeconds = 60;
    public boolean potionHudShowHidden = false;
    public boolean potionHudAllLevels = false;
    public boolean potionHudShowWithDebug = false;
    /** Registry names of effects that are never shown, like "minecraft:night_vision". */
    public List<String> potionHudHiddenEffects = new ArrayList<>();

    // Armor HUD
    public boolean armorHudEnabled = false;
    public int armorHudX = 184;
    public int armorHudY = 40;
    public int armorHudScale = 100;
    public boolean armorHudBackground = true;
    public int armorHudOpacity = 60;
    /** true = one box with every part, false = each part has its own position. */
    public boolean armorHudMoveAll = true;
    public int[] armorPartX = defaultPartX();
    public int[] armorPartY = defaultPartY();
    /** Index into ArmorHud.DURABILITY_TYPES. */
    public int armorHudDurability = 0;
    public boolean armorHudBars = true;
    /** Damageable items with more durability left than this percentage are hidden (100 = never). */
    public int armorHudHideAbove = 100;
    public boolean armorHudShowEmpty = false;
    public boolean armorHudItemCount = true;
    public boolean armorHudArrowsWithoutWeapon = false;
    public boolean armorHudShowWithDebug = false;
    public boolean armorHudHelmet = true;
    public boolean armorHudChestplate = true;
    public boolean armorHudLeggings = true;
    public boolean armorHudBoots = true;
    public boolean armorHudMainHand = true;
    public boolean armorHudOffHand = true;
    public boolean armorHudArrows = true;
    public boolean armorHudFreeSlots = true;

    private static int[] defaultPartX() {
        int[] x = new int[ArmorHud.PARTS];
        Arrays.fill(x, 184);
        return x;
    }

    private static int[] defaultPartY() {
        int[] y = new int[ArmorHud.PARTS];
        for (int i = 0; i < y.length; i++) {
            y[i] = 40 + i * 24;
        }
        return y;
    }

    /** Settings only: positions are reset from the Edit HUD screen. */
    public static void resetInventoryHud() {
        Config d = new Config();
        instance.invHudEnabled = d.invHudEnabled;
        instance.invHudScale = d.invHudScale;
        resetHudSize("inventory");
        instance.invHudBackground = d.invHudBackground;
        instance.invHudOpacity = d.invHudOpacity;
        instance.invHudMini = d.invHudMini;
        instance.invHudVertical = d.invHudVertical;
        instance.invHudAnimated = d.invHudAnimated;
        instance.invHudHideWhenEmpty = d.invHudHideWhenEmpty;
        instance.invHudShowWithDebug = d.invHudShowWithDebug;
        save();
    }

    public static void resetPotionHud() {
        Config d = new Config();
        instance.potionHudEnabled = d.potionHudEnabled;
        instance.potionHudScale = d.potionHudScale;
        resetHudSize("potions");
        instance.potionHudBackground = d.potionHudBackground;
        instance.potionHudOpacity = d.potionHudOpacity;
        instance.potionHudMini = d.potionHudMini;
        instance.potionHudHorizontal = d.potionHudHorizontal;
        instance.potionHudGap = d.potionHudGap;
        instance.potionHudBarSeconds = d.potionHudBarSeconds;
        instance.potionHudShowHidden = d.potionHudShowHidden;
        instance.potionHudAllLevels = d.potionHudAllLevels;
        instance.potionHudShowWithDebug = d.potionHudShowWithDebug;
        instance.potionHudHiddenEffects = d.potionHudHiddenEffects;
        save();
    }

    public static void resetArmorHud() {
        Config d = new Config();
        instance.armorHudEnabled = d.armorHudEnabled;
        instance.armorHudScale = d.armorHudScale;
        resetHudSize("armor");
        instance.armorHudBackground = d.armorHudBackground;
        instance.armorHudOpacity = d.armorHudOpacity;
        instance.armorHudMoveAll = d.armorHudMoveAll;
        instance.armorHudDurability = d.armorHudDurability;
        instance.armorHudBars = d.armorHudBars;
        instance.armorHudHideAbove = d.armorHudHideAbove;
        instance.armorHudShowEmpty = d.armorHudShowEmpty;
        instance.armorHudItemCount = d.armorHudItemCount;
        instance.armorHudArrowsWithoutWeapon = d.armorHudArrowsWithoutWeapon;
        instance.armorHudShowWithDebug = d.armorHudShowWithDebug;
        instance.armorHudHelmet = d.armorHudHelmet;
        instance.armorHudChestplate = d.armorHudChestplate;
        instance.armorHudLeggings = d.armorHudLeggings;
        instance.armorHudBoots = d.armorHudBoots;
        instance.armorHudMainHand = d.armorHudMainHand;
        instance.armorHudOffHand = d.armorHudOffHand;
        instance.armorHudArrows = d.armorHudArrows;
        instance.armorHudFreeSlots = d.armorHudFreeSlots;
        save();
    }

    // Zoom module
    public boolean zoomEnabled = false;
    public int zoomInitial = 4;
    public double zoomInTime = 1.0;
    public double zoomOutTime = 0.5;
    public TransitionType zoomInTransition = TransitionType.EASE_OUT_EXP;
    public TransitionType zoomOutTransition = TransitionType.EASE_OUT_EXP;
    public boolean zoomAffectHandFov = true;
    public boolean zoomRetainSteps = false;
    public boolean zoomScroll = true;
    public int zoomScrollSteps = 10;
    public int zoomPerStep = 150;
    public int zoomScrollSmoothness = 70;
    public ZoomOptions.KeyBehaviour zoomKeyBehaviour = ZoomOptions.KeyBehaviour.HOLD;
    public boolean zoomKeybindScrolling = false;
    public int zoomRelativeSensitivity = 100;
    public boolean zoomRelativeBobbing = true;
    public int zoomCinematic = 0;
    public ZoomOptions.SpyglassBehaviour zoomSpyglassBehaviour = ZoomOptions.SpyglassBehaviour.COMBINE;
    public ZoomOptions.OverlayVisibility zoomOverlayVisibility = ZoomOptions.OverlayVisibility.HOLDING;
    public ZoomOptions.SoundBehaviour zoomSoundBehaviour = ZoomOptions.SoundBehaviour.WITH_OVERLAY;
    public int zoomSecondaryAmount = 4;
    public double zoomSecondaryInTime = 10.0;
    public double zoomSecondaryOutTime = 1.0;
    public boolean zoomSecondaryHideHud = true;

    // Reach Display module
    public boolean reachEnabled = false;
    public int reachX = 8;
    public int reachY = 96;
    public boolean reachBackground = true;
    /** Digits after the point, 0..3. */
    public int reachDecimals = 2;
    /** Seconds after the last attack; 0 = always shown. */
    public int reachHideAfter = 0;

    // Scoreboard module (off = the vanilla sidebar)
    /** Any position past the window is moved back to its edge, so this one means "right edge". */
    public static final int FAR = 4000;
    public boolean scoreboardEnabled = false;
    public int scoreboardX = FAR;
    /** -1 = in the middle, like the vanilla sidebar. */
    public int scoreboardY = -1;
    public boolean scoreboardHide = false;
    public boolean scoreboardNumbers = false;
    public boolean scoreboardShadow = true;
    public int scoreboardScale = 100;
    public boolean scoreboardBackground = true;
    public int scoreboardOpacity = 50;

    // Motion Blur module
    public boolean motionBlurEnabled = false;
    /** Index into MotionBlur.ALGORITHMS. */
    public int motionBlurAlgorithm = 0;
    /** Percent; 100 = the blur a camera has at this frame rate. */
    public int motionBlurStrength = 100;
    public boolean motionBlurRefreshScaling = true;
    /** Index into MotionBlur.PROFILES. */
    public int motionBlurProfile = 0;

    // Modules of BactroMod, with its default values
    public boolean fullbrightEnabled = false;
    public int fullbrightLevel = 15;
    public boolean nightVisionEnabled = false;
    /** Fog module: true = this kind of fog is still drawn. */
    public boolean fogEnabled = false;
    public boolean fogAtmospheric = false;
    public boolean fogWater = false;
    public boolean fogLava = false;
    public boolean fogPowderSnow = false;
    public boolean fogBlindness = false;
    public boolean fogDarkness = false;
    public boolean lowFireEnabled = false;
    public int lowFireOffset = -30;
    public boolean lowShieldEnabled = false;
    public int lowShieldOffset = -20;
    public boolean itemScaleEnabled = false;
    /** Percent by item description id; an item that is not listed keeps its size. */
    public Map<String, Integer> itemScales = new TreeMap<>();
    public boolean overlaysEnabled = false;
    public boolean overlaysPumpkin = false;
    public boolean overlaysSpyglass = true;
    public boolean overlaysElderGuardian = true;
    public int overlaysTotemSize = 100;
    public boolean boatMapEnabled = false;
    public boolean riptideShieldEnabled = false;
    public boolean gamemodeSwitcherEnabled = false;
    public boolean windowBorderEnabled = false;

    public int itemScale(String id) {
        return itemScales.getOrDefault(id, 100);
    }

    public void setItemScale(String id, int percent) {
        if (percent == 100) {
            itemScales.remove(id);
        } else {
            itemScales.put(id, percent);
        }
    }

    // Totem Counter module
    public boolean totemEnabled = false;
    public int totemX = 132;
    public int totemY = 32;
    public boolean totemBackground = true;
    public boolean totemHideEmpty = false;

    // Combo Counter module
    public boolean comboEnabled = false;
    public int comboX = 8;
    public int comboY = 118;
    public boolean comboBackground = true;
    /** Seconds without a hit that end the combo; 0 = only being hit does. */
    public int comboReset = 3;
    public boolean comboHideEmpty = false;

    // Coordinates module
    public boolean coordsEnabled = false;
    public int coordsX = 62;
    public int coordsY = 52;
    public boolean coordsBackground = true;
    public boolean coordsOneLine = false;
    public boolean coordsDecimals = false;
    /** The matching place in the Nether, or in the Overworld while in the Nether. */
    public boolean coordsOther = false;
    public boolean coordsBiome = false;

    // Keystrokes module
    public boolean keysEnabled = false;
    public int keysX = FAR;
    public int keysY = FAR;
    public boolean keysMouse = true;
    public boolean keysCps = true;
    public boolean keysSpace = true;
    public int keysScale = 100;
    public int keysOpacity = 60;

    // Ping module
    public boolean pingEnabled = false;
    public int pingX = 62;
    public int pingY = 8;
    public boolean pingBackground = true;
    public boolean pingColor = true;

    // Direction module
    public boolean directionEnabled = false;
    /** -1 = in the middle. */
    public int directionX = -1;
    public int directionY = 4;
    public boolean directionBackground = true;
    /** Index into InfoHud.DIRECTION_STYLES. */
    public int directionStyle = 0;
    public boolean directionDegrees = false;

    // Speedometer module
    public boolean speedEnabled = false;
    public int speedX = 8;
    public int speedY = 140;
    public boolean speedBackground = true;
    /** Index into InfoHud.SPEED_UNITS. */
    public int speedUnit = 0;
    public boolean speedVertical = false;

    // Clock module
    public boolean clockEnabled = false;
    public int clockX = 62;
    public int clockY = 30;
    public boolean clockBackground = true;
    /** Index into InfoHud.CLOCK_SOURCES. */
    public int clockSource = 0;
    public boolean clock24h = true;
    public boolean clockSeconds = false;

    // Session Timer module
    public boolean sessionEnabled = false;
    public int sessionX = FAR;
    public int sessionY = 56;
    public boolean sessionBackground = true;
    /** Index into Session.SINCE. */
    public int sessionSince = 0;

    // Custom Hitboxes module
    public boolean hitboxEnabled = false;
    /** Index into Hitboxes.SHOW. */
    public int hitboxShow = 0;
    public boolean hitboxSelf = true;
    /** Players only while they fly with elytra. */
    public boolean hitboxGliding = false;
    /** Lines in the color of the scoreboard team. */
    public boolean hitboxTeams = false;
    /** One per entry of Hitboxes.KINDS. */
    public HitboxStyle[] hitboxStyles = Hitboxes.defaults();

    // Side Shield module
    public boolean sideShieldEnabled = false;
    public boolean sideShieldSmooth = true;
    /** Milliseconds from resting to blocking. */
    public int sideShieldTime = 120;

    // Shield Status module; for the colors see Colors
    public boolean shieldStatusEnabled = false;
    /** Index into ShieldStatus.PLAYERS. */
    public int shieldStatusPlayers = 0;
    public boolean shieldStatusFade = false;
    public boolean shieldStatusGray = false;
    public boolean shieldStatusReady = true;
    public int shieldStatusReadyColor = 1;
    public boolean shieldStatusDisabled = true;
    public int shieldStatusDisabledColor = 2;
    public boolean shieldStatusRaising = false;
    public int shieldStatusRaisingColor = 4;
    public boolean shieldStatusBlocking = false;
    public int shieldStatusBlockingColor = 3;

    // Shield Image module
    public boolean shieldImageEnabled = false;
    /** A path or a link. */
    public String shieldImageSource = "";
    /** Another picture while the shield is disabled. */
    public boolean shieldImageOther = false;
    public String shieldImageOtherSource = "";
    /** Index into ShieldImage.PLAYERS. */
    public int shieldImagePlayers = 0;
    /** Index into ShieldImage.FITS. */
    public int shieldImageFit = 0;
    /** Which part is shown when the picture is cut, in percent. */
    public int shieldImageAcross = 50;
    public int shieldImageDown = 50;
    public boolean shieldImageFull = false;
    public boolean shieldImageInside = true;
    public int shieldImageOpacity = 100;

    /** Styles tab: StyleCategory.id() -> Styles.Style.id(); what is not in here looks as always. */
    public Map<String, String> styles = new TreeMap<>();
    /** What was there before a code of Awerial's Pack Editor, or null. */
    public JsonObject stylesBefore;

    // Styles tab, sizes and animations
    /** Index into Tweaks.TOTEM_SIZES. */
    public int textureTotemSize = 0;
    /** Index into Tweaks.TOTEM_POPS. */
    public int textureTotemPop = 0;
    public boolean textureSmallGapples = false;
    public boolean textureSmallPearls = false;
    public boolean textureSmallShield = false;
    public boolean textureStillFire = false;
    public boolean textureStillPearls = false;
    public boolean textureNoGlint = false;
    public boolean textureNoExplosions = false;
    /** Pixels of the screen for one of the crosshair; 0 = like the rest of the HUD. */
    public int textureCrosshairSize = 0;
    /** A crosshair with a style is mixed with what is behind it, as the normal one is. */
    public boolean textureCrosshairInvert = false;

    // Auto GG module
    public boolean autoGgEnabled = false;
    public String autoGgMessage = "gg";
    public int autoGgDelay = 1;
    public String[] autoGgTriggers = {"winner", "game over", "victory", "you won", "has won the game", "1st killer"};

    // Dark Mode, in the sidebar of the menu
    public boolean darkModeEnabled = false;

    // Chat Timestamps module
    public boolean chatTimestampsEnabled = false;
    public boolean chatTimestamps24h = true;
    public boolean chatTimestampsSeconds = false;

    public static Config get() {
        return instance;
    }

    /** Default values for every setting whose name starts with the prefix, except the position on screen. */
    public static void resetModule(String prefix) {
        Config d = new Config();
        try {
            for (java.lang.reflect.Field f : Config.class.getFields()) {
                String n = f.getName();
                if (n.startsWith(prefix) && !n.endsWith("X") && !n.endsWith("Y")) {
                    f.set(instance, f.get(d));
                }
            }
        } catch (IllegalAccessException e) {
            throw new AssertionError(e); // they are all public
        }
        resetHudSize(prefix);
        save();
    }

    private static void resetHudSize(String prefix) {
        instance.hudScales.keySet().removeIf(k -> k.startsWith(prefix));
        instance.hudShapes.keySet().removeIf(k -> k.startsWith(prefix));
    }

    public static void resetFps() {
        instance.fpsEnabled = true;
        instance.fpsBackground = true;
        instance.fpsColorByValue = true;
        resetHudSize("fps");
        save();
    }

    public static void resetCps() {
        instance.cpsEnabled = true;
        instance.cpsBackground = true;
        instance.cpsShowRight = false;
        resetHudSize("cps");
        save();
    }

    public static void resetCrosshair() {
        Config d = new Config();
        instance.crosshairEnabled = d.crosshairEnabled;
        instance.crosshairStyle = d.crosshairStyle;
        instance.crosshairColor = d.crosshairColor;
        instance.crosshairOpacity = d.crosshairOpacity;
        instance.crosshairSize = d.crosshairSize;
        instance.crosshairThickness = d.crosshairThickness;
        instance.crosshairGap = d.crosshairGap;
        instance.crosshairOutline = d.crosshairOutline;
        instance.crosshairCenterDot = d.crosshairCenterDot;
        instance.crosshairDynamicColor = d.crosshairDynamicColor;
        instance.crosshairEntityColor = d.crosshairEntityColor;
        instance.crosshairAttackFlash = d.crosshairAttackFlash;
        instance.crosshairFlashColor = d.crosshairFlashColor;
        instance.crosshairPixel = d.crosshairPixel;
        instance.crosshairReachMark = d.crosshairReachMark;
        instance.crosshairReachWho = d.crosshairReachWho;
        instance.crosshairReachCharged = d.crosshairReachCharged;
        // the drawing and the saved ones stay: they are work, not settings
        save();
    }

    public static void resetMedia() {
        Config d = new Config();
        instance.mediaEnabled = d.mediaEnabled;
        instance.mediaWidth = d.mediaWidth;
        instance.mediaBackground = d.mediaBackground;
        instance.mediaProgress = d.mediaProgress;
        resetHudSize("media");
        save();
    }

    /** Moves every HUD module back to its default place (used by the Edit HUD screen). */
    public static void resetPositions() {
        instance.fpsX = 8;
        instance.fpsY = 8;
        instance.cpsX = 8;
        instance.cpsY = 30;
        instance.mediaX = 8;
        instance.mediaY = 52;
        Config d = new Config();
        instance.invHudX = d.invHudX;
        instance.invHudY = d.invHudY;
        instance.potionHudX = d.potionHudX;
        instance.potionHudY = d.potionHudY;
        instance.armorHudX = d.armorHudX;
        instance.armorHudY = d.armorHudY;
        instance.armorPartX = d.armorPartX;
        instance.armorPartY = d.armorPartY;
        instance.reachX = d.reachX;
        instance.reachY = d.reachY;
        instance.scoreboardX = d.scoreboardX;
        instance.scoreboardY = d.scoreboardY;
        instance.totemX = d.totemX;
        instance.totemY = d.totemY;
        instance.comboX = d.comboX;
        instance.comboY = d.comboY;
        instance.coordsX = d.coordsX;
        instance.coordsY = d.coordsY;
        instance.keysX = d.keysX;
        instance.keysY = d.keysY;
        instance.pingX = d.pingX;
        instance.pingY = d.pingY;
        instance.directionX = d.directionX;
        instance.directionY = d.directionY;
        instance.speedX = d.speedX;
        instance.speedY = d.speedY;
        instance.clockX = d.clockX;
        instance.clockY = d.clockY;
        instance.sessionX = d.sessionX;
        instance.sessionY = d.sessionY;
        save();
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("resurgence.json");
    }

    public static void load() {
        Path f = file();
        try {
            if (Files.exists(f)) {
                Config c = GSON.fromJson(Files.readString(f), Config.class);
                if (c != null) {
                    instance = c;
                }
            }
        } catch (Exception e) {
            ResurgenceClient.LOGGER.warn("Could not read resurgence.json, using defaults", e);
            keepBroken(f); // save() below writes the defaults over it
        }
        lastSaved = null;
        repair();
        save();
    }

    /** The settings whose names are wanted. */
    public static JsonObject part(Predicate<String> wanted) {
        JsonObject o = GSON.toJsonTree(instance).getAsJsonObject();
        o.keySet().removeIf(k -> !wanted.test(k));
        return o;
    }

    /** Takes over the wanted settings; those that are missing stay as they are. The object stays the same one. */
    public static void apply(JsonObject part, Predicate<String> wanted) {
        Config old = instance;
        try {
            JsonObject all = GSON.toJsonTree(old).getAsJsonObject();
            part.entrySet().stream().filter(e -> wanted.test(e.getKey())).forEach(e -> all.add(e.getKey(), e.getValue()));
            Config read = GSON.fromJson(all, Config.class);
            instance = read;
            repair();
            for (java.lang.reflect.Field f : Config.class.getFields()) {
                if (wanted.test(f.getName()) && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                    f.set(old, f.get(read));
                }
            }
        } catch (RuntimeException | IllegalAccessException e) {
            ResurgenceClient.LOGGER.warn("Could not read these settings", e);
        } finally {
            instance = old;
        }
    }

    /** Puts everything back into its range: the file may have been written by hand or by an older version. */
    private static void repair() {
        if (instance.theme == null) {
            instance.theme = "default";
        }
        instance.glassQuality = Math.max(0, Math.min(2, instance.glassQuality));
        if (instance.skyChoice == null) {
            instance.skyChoice = "";
        }
        instance.skyHue = range(instance.skyHue, 0, 350);
        instance.skyCycle = range(instance.skyCycle, 0, 600);
        instance.skySaturation = range(instance.skySaturation, 0, 200);
        instance.skyBrightness = range(instance.skyBrightness, 10, 200);
        instance.skyOpacity = range(instance.skyOpacity, 10, 100);
        instance.skyDetail = range(instance.skyDetail, 0, 2);
        instance.skySpeed = range(instance.skySpeed, 0, 500);
        instance.skySpin = range(instance.skySpin, 0, 720);
        instance.skyTurn = range(instance.skyTurn, 0, 350);
        instance.skyTilt = range(instance.skyTilt, 0, 180);
        instance.skyWhen = range(instance.skyWhen, 0, 2);
        if (instance.cosmeticBack == null) instance.cosmeticBack = "";
        instance.cosmeticWho = range(instance.cosmeticWho, 0, 1);
        instance.cosmeticSize = range(instance.cosmeticSize, 20, 300);
        instance.cosmeticSide = range(instance.cosmeticSide, -16, 16);
        instance.cosmeticHeight = range(instance.cosmeticHeight, -16, 16);
        instance.cosmeticBehind = range(instance.cosmeticBehind, -4, 16);
        instance.cosmeticAngle = range(instance.cosmeticAngle, -180, 180);
        instance.cosmeticForce = range(instance.cosmeticForce, 0, 600);
        instance.cosmeticSpring = range(instance.cosmeticSpring, 5, 80);
        instance.cosmeticFriction = range(instance.cosmeticFriction, 10, 95);
        instance.cosmeticMaxOut = range(instance.cosmeticMaxOut, 0, 90);
        instance.cosmeticMaxIn = range(instance.cosmeticMaxIn, 0, 30);
        instance.cosmeticMaxSide = range(instance.cosmeticMaxSide, 0, 60);
        if (instance.capeSource == null) instance.capeSource = "";
        if (instance.capeAddress == null) instance.capeAddress = "";
        instance.selfNameText = Looks.cleanName(instance.selfNameText);
        instance.selfNameColor = Colors.repaired(instance.selfNameColor);
        instance.selfSkinFrom = range(instance.selfSkinFrom, 0, 1);
        if (instance.selfSkinSource == null) instance.selfSkinSource = "";
        if (instance.selfSkinPlayer == null || !instance.selfSkinPlayer.matches("\\w{0,16}")) instance.selfSkinPlayer = "";
        instance.selfArms = range(instance.selfArms, 0, 2);
        instance.selfHelmet = range(instance.selfHelmet, 0, Looks.HELMETS.length - 1);
        instance.selfChestplate = range(instance.selfChestplate, 0, Looks.CHESTPLATES.length - 1);
        instance.selfLeggings = range(instance.selfLeggings, 0, Looks.OTHERS.length - 1);
        instance.selfBoots = range(instance.selfBoots, 0, Looks.OTHERS.length - 1);
        instance.selfTrimPattern = range(instance.selfTrimPattern, 0, Looks.PATTERNS.length - 1);
        instance.selfTrimMaterial = range(instance.selfTrimMaterial, 0, Looks.MATERIALS.length - 1);
        instance.selfLeather = Colors.repaired(instance.selfLeather);
        instance.hostReach = range(instance.hostReach, 0, 1);
        instance.hostMode = range(instance.hostMode, 0, 4);
        instance.hostCheats = range(instance.hostCheats, 0, 2);
        instance.hostMost = range(instance.hostMost, 2, 30);
        instance.hostPort = instance.hostPort < 1024 ? 0 : range(instance.hostPort, 1024, 65535);
        if (instance.hostList == null) instance.hostList = new ArrayList<>();
        instance.hostList.removeIf(n -> n == null || !n.matches("\\w{1,16}"));
        if (instance.capeServices == null) instance.capeServices = new ArrayList<>();
        instance.capeServices = new ArrayList<>(new java.util.LinkedHashSet<>(instance.capeServices));
        instance.capeServices.remove(null);
        instance.capeWho = range(instance.capeWho, 0, 1);
        instance.capeLayout = range(instance.capeLayout, 0, Capes.LAYOUTS.length - 1);
        instance.capePattern = range(instance.capePattern, 0, Capes.PATTERNS.length - 1);
        instance.capeColor = Colors.repaired(instance.capeColor);
        instance.capeColor2 = Colors.repaired(instance.capeColor2);
        instance.capeFit = range(instance.capeFit, 0, ShieldImage.FITS.length - 1);
        instance.capeAcross = range(instance.capeAcross, 0, 100);
        instance.capeDown = range(instance.capeDown, 0, 100);
        instance.capeWaveWho = range(instance.capeWaveWho, 0, 1);
        instance.capeMove = range(instance.capeMove, 0, Capes.MOVEMENTS.length - 1);
        instance.capeWind = range(instance.capeWind, 0, 300);
        instance.capeFlight = range(instance.capeFlight, 0, 200);
        instance.capeWeight = range(instance.capeWeight, 30, 300);
        instance.capeStiffness = range(instance.capeStiffness, 0, 100);
        instance.capeServicesWho = range(instance.capeServicesWho, 0, 1);
        instance.streamerAlias = com.resurgence.client.modules.StreamerMode.cleanAlias(instance.streamerAlias);
        if (instance.tournamentAllowed == null) instance.tournamentAllowed = new ArrayList<>();
        if (instance.tournamentPaused == null) instance.tournamentPaused = new ArrayList<>();
        instance.localTime = range(instance.localTime, 0, com.resurgence.client.world.LocalWorld.TIMES.length - 1);
        instance.localHour = range(instance.localHour, 0, 23);
        instance.localDayMinutes = range(instance.localDayMinutes, 1, 120);
        instance.localWeather = range(instance.localWeather, 0, com.resurgence.client.world.LocalWorld.WEATHERS.length - 1);
        instance.localRain = range(instance.localRain, 10, 100);
        instance.localLightSky = range(instance.localLightSky, 0, 200);
        instance.localLightBlock = range(instance.localLightBlock, 0, 200);
        instance.localLightMinimum = range(instance.localLightMinimum, 0, 100);
        instance.localLightWarmth = range(instance.localLightWarmth, -100, 100);
        instance.deathEffect = range(instance.deathEffect, 0, com.resurgence.client.world.DeathEffects.EFFECTS.length - 1);
        instance.deathWho = range(instance.deathWho, 0, com.resurgence.client.world.DeathEffects.WHO.length - 1);
        instance.deathBody = range(instance.deathBody, 0, com.resurgence.client.world.DeathEffects.BODIES.length - 1);
        instance.deathAmount = range(instance.deathAmount, 25, 300);
        if (instance.titleBackground == null || instance.titleBackground.equals("panorama")) instance.titleBackground = "waves"; // the standard before there were waves
        if (instance.titlePicture == null) instance.titlePicture = "";
        instance.titleDim = range(instance.titleDim, 0, 90);
        instance.glassFrost = range(instance.glassFrost, 0, 200);
        instance.glassRefraction = range(instance.glassRefraction, 0, 200);
        instance.fpsX = clamp(instance.fpsX);
        instance.fpsY = clamp(instance.fpsY);
        instance.cpsX = clamp(instance.cpsX);
        instance.cpsY = clamp(instance.cpsY);
        instance.mediaX = clamp(instance.mediaX);
        instance.mediaY = clamp(instance.mediaY);
        instance.mediaWidth = range(instance.mediaWidth, 120, 260);
        instance.crosshairStyle = range(instance.crosshairStyle, 0, com.resurgence.client.hud.CrosshairShape.STYLES.length - 1);
        if (instance.savedColors == null) instance.savedColors = new ArrayList<>();
        instance.savedColors.removeIf(java.util.Objects::isNull);
        instance.savedColors.replaceAll(v -> v | 0xFF000000);
        while (instance.savedColors.size() > com.resurgence.client.ui.ColorScreen.MOST_SAVED) instance.savedColors.removeLast();
        instance.rainbowSeconds = range(instance.rainbowSeconds, 1, 20);
        if (instance.hudKeepKey < 32 || instance.hudKeepKey > org.lwjgl.glfw.GLFW.GLFW_KEY_LAST) instance.hudKeepKey = new Config().hudKeepKey;
        instance.crosshairColor = Colors.repaired(instance.crosshairColor);
        instance.crosshairEntityColor = Colors.repaired(instance.crosshairEntityColor);
        instance.crosshairFlashColor = Colors.repaired(instance.crosshairFlashColor);
        instance.crosshairOpacity = range(instance.crosshairOpacity, 10, 100);
        instance.crosshairSize = range(instance.crosshairSize, 1, 40);
        instance.crosshairThickness = range(instance.crosshairThickness, 1, 8);
        instance.crosshairGap = range(instance.crosshairGap, 0, 30);
        instance.crosshairPixel = range(instance.crosshairPixel, 1, 8);
        instance.crosshairReachMark = range(instance.crosshairReachMark, 0, com.resurgence.client.hud.CrosshairMarks.KINDS.length - 1);
        instance.crosshairReachWho = range(instance.crosshairReachWho, 0, com.resurgence.client.hud.AttackReach.WHO.length - 1);
        if (instance.crosshairDrawing == null) instance.crosshairDrawing = new Config().crosshairDrawing;
        if (instance.crosshairPresets == null) instance.crosshairPresets = new ArrayList<>();
        instance.crosshairPresets.removeIf(p -> p == null || p.name() == null || p.code() == null);
        instance.invHudX = clamp(instance.invHudX);
        instance.invHudY = clamp(instance.invHudY);
        instance.invHudScale = range(instance.invHudScale, Hud.MIN_SCALE, Hud.MAX_SCALE);
        instance.invHudOpacity = range(instance.invHudOpacity, 0, 100);
        instance.potionHudX = clamp(instance.potionHudX);
        instance.potionHudY = clamp(instance.potionHudY);
        instance.potionHudScale = range(instance.potionHudScale, Hud.MIN_SCALE, Hud.MAX_SCALE);
        instance.potionHudOpacity = range(instance.potionHudOpacity, 0, 100);
        instance.potionHudGap = range(instance.potionHudGap, -5, 5);
        instance.potionHudBarSeconds = range(instance.potionHudBarSeconds, 10, 600);
        if (instance.potionHudHiddenEffects == null) {
            instance.potionHudHiddenEffects = new ArrayList<>();
        }
        instance.armorHudX = clamp(instance.armorHudX);
        instance.armorHudY = clamp(instance.armorHudY);
        instance.armorHudScale = range(instance.armorHudScale, Hud.MIN_SCALE, Hud.MAX_SCALE);
        instance.armorHudOpacity = range(instance.armorHudOpacity, 0, 100);
        instance.armorHudDurability = range(instance.armorHudDurability, 0, ArmorHud.DURABILITY_TYPES.length - 1);
        instance.armorHudHideAbove = range(instance.armorHudHideAbove, 0, 100);
        if (instance.armorPartX == null || instance.armorPartX.length != ArmorHud.PARTS) {
            instance.armorPartX = defaultPartX();
        }
        if (instance.armorPartY == null || instance.armorPartY.length != ArmorHud.PARTS) {
            instance.armorPartY = defaultPartY();
        }
        instance.zoomInitial = range(instance.zoomInitial, 1, 20);
        instance.zoomSecondaryAmount = range(instance.zoomSecondaryAmount, 1, 20);
        instance.zoomScrollSteps = range(instance.zoomScrollSteps, 1, 30);
        instance.zoomPerStep = range(instance.zoomPerStep, 10, 500);
        instance.zoomScrollSmoothness = range(instance.zoomScrollSmoothness, 0, 100);
        instance.zoomRelativeSensitivity = range(instance.zoomRelativeSensitivity, 0, 150);
        instance.zoomCinematic = range(instance.zoomCinematic, 0, 200);
        instance.zoomInTime = seconds(instance.zoomInTime);
        instance.zoomOutTime = seconds(instance.zoomOutTime);
        instance.zoomSecondaryInTime = seconds(instance.zoomSecondaryInTime);
        instance.zoomSecondaryOutTime = seconds(instance.zoomSecondaryOutTime);
        instance.reachX = clamp(instance.reachX);
        instance.reachY = clamp(instance.reachY);
        instance.reachDecimals = range(instance.reachDecimals, 0, 3);
        instance.reachHideAfter = range(instance.reachHideAfter, 0, 60);
        instance.scoreboardX = clamp(instance.scoreboardX);
        instance.scoreboardY = clamp(instance.scoreboardY);
        instance.scoreboardScale = range(instance.scoreboardScale, Hud.MIN_SCALE, Hud.MAX_SCALE);
        instance.scoreboardOpacity = range(instance.scoreboardOpacity, 0, 100);
        instance.motionBlurAlgorithm = range(instance.motionBlurAlgorithm, 0, MotionBlur.ALGORITHMS.length - 1);
        instance.motionBlurStrength = range(instance.motionBlurStrength, 0, 200);
        instance.motionBlurProfile = range(instance.motionBlurProfile, 0, MotionBlur.PROFILES.length - 1);
        instance.fullbrightLevel = range(instance.fullbrightLevel, 1, 15);
        instance.lowFireOffset = range(instance.lowFireOffset, -100, 100);
        instance.lowShieldOffset = range(instance.lowShieldOffset, -100, 100);
        instance.overlaysTotemSize = range(instance.overlaysTotemSize, 1, 100);
        if (instance.styles == null) {
            instance.styles = new TreeMap<>();
        }
        instance.styles.values().removeIf(v -> v == null || v.isEmpty());
        instance.textureTotemSize = range(instance.textureTotemSize, 0, Tweaks.TOTEM_SIZES.length - 1);
        instance.textureTotemPop = range(instance.textureTotemPop, 0, Tweaks.TOTEM_POPS.length - 1);
        instance.textureCrosshairSize = range(instance.textureCrosshairSize, 0, 4);
        if (instance.hudScales == null) {
            instance.hudScales = new TreeMap<>();
        }
        if (instance.hudShapes == null) {
            instance.hudShapes = new TreeMap<>();
        }
        instance.hudShapes.values().removeIf(v -> v == null || v.length != 3);
        instance.hudShapes.replaceAll((id, v) -> new int[]{range(v[0], 8, FAR), range(v[1], 8, FAR), range(v[2], Hud.MIN_SCALE, Hud.MAX_SCALE)});
        instance.hudScales.values().removeIf(v -> v == null);
        instance.hudScales.replaceAll((id, v) -> range(v, Hud.MIN_SCALE, Hud.MAX_SCALE));
        if (instance.itemScales == null) {
            instance.itemScales = new TreeMap<>();
        }
        instance.itemScales.values().removeIf(v -> v == null);
        instance.itemScales.replaceAll((id, v) -> range(v, 1, 100));
        instance.totemX = clamp(instance.totemX);
        instance.totemY = clamp(instance.totemY);
        instance.comboX = clamp(instance.comboX);
        instance.comboY = clamp(instance.comboY);
        instance.coordsX = clamp(instance.coordsX);
        instance.coordsY = clamp(instance.coordsY);
        instance.keysX = clamp(instance.keysX);
        instance.keysY = clamp(instance.keysY);
        instance.pingX = clamp(instance.pingX);
        instance.pingY = clamp(instance.pingY);
        instance.directionX = clamp(instance.directionX);
        instance.directionY = clamp(instance.directionY);
        instance.speedX = clamp(instance.speedX);
        instance.speedY = clamp(instance.speedY);
        instance.clockX = clamp(instance.clockX);
        instance.clockY = clamp(instance.clockY);
        instance.sessionX = clamp(instance.sessionX);
        instance.sessionY = clamp(instance.sessionY);
        instance.comboReset = range(instance.comboReset, 0, 30);
        instance.keysScale = range(instance.keysScale, Hud.MIN_SCALE, Hud.MAX_SCALE);
        instance.keysOpacity = range(instance.keysOpacity, 0, 100);
        instance.directionStyle = range(instance.directionStyle, 0, InfoHud.DIRECTION_STYLES.length - 1);
        instance.speedUnit = range(instance.speedUnit, 0, InfoHud.SPEED_UNITS.length - 1);
        instance.clockSource = range(instance.clockSource, 0, InfoHud.CLOCK_SOURCES.length - 1);
        instance.sessionSince = range(instance.sessionSince, 0, Session.SINCE.length - 1);
        instance.hitboxShow = range(instance.hitboxShow, 0, Hitboxes.SHOW.length - 1);
        instance.hitboxStyles = Hitboxes.repaired(instance.hitboxStyles);
        instance.sideShieldTime = range(instance.sideShieldTime, 40, 500);
        instance.shieldStatusPlayers = range(instance.shieldStatusPlayers, 0, ShieldStatus.PLAYERS.length - 1);
        instance.shieldStatusReadyColor = Colors.repaired(instance.shieldStatusReadyColor);
        instance.shieldStatusDisabledColor = Colors.repaired(instance.shieldStatusDisabledColor);
        instance.shieldStatusRaisingColor = Colors.repaired(instance.shieldStatusRaisingColor);
        instance.shieldStatusBlockingColor = Colors.repaired(instance.shieldStatusBlockingColor);
        if (instance.shieldImageSource == null) instance.shieldImageSource = "";
        if (instance.shieldImageOtherSource == null) instance.shieldImageOtherSource = "";
        instance.shieldImagePlayers = range(instance.shieldImagePlayers, 0, ShieldImage.PLAYERS.length - 1);
        instance.shieldImageFit = range(instance.shieldImageFit, 0, ShieldImage.FITS.length - 1);
        instance.shieldImageAcross = range(instance.shieldImageAcross, 0, 100);
        instance.shieldImageDown = range(instance.shieldImageDown, 0, 100);
        instance.shieldImageOpacity = range(instance.shieldImageOpacity, 10, 100);
        instance.autoGgDelay = range(instance.autoGgDelay, 0, 60);
        // Gson leaves null behind for a name it does not know.
        Config d = new Config();
        if (instance.zoomInTransition == null) instance.zoomInTransition = d.zoomInTransition;
        if (instance.zoomOutTransition == null) instance.zoomOutTransition = d.zoomOutTransition;
        if (instance.zoomKeyBehaviour == null) instance.zoomKeyBehaviour = d.zoomKeyBehaviour;
        if (instance.zoomSpyglassBehaviour == null) instance.zoomSpyglassBehaviour = d.zoomSpyglassBehaviour;
        if (instance.zoomOverlayVisibility == null) instance.zoomOverlayVisibility = d.zoomOverlayVisibility;
        if (instance.zoomSoundBehaviour == null) instance.zoomSoundBehaviour = d.zoomSoundBehaviour;
    }

    private static int range(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double seconds(double v) {
        return Double.isNaN(v) ? 0.0 : Math.max(0.0, Math.min(60.0, v));
    }

    /** A position on the screen: -1 = in the middle, just below FAR = measured from the right or bottom edge. */
    private static int clamp(int v) {
        return range(v, -1, FAR);
    }

    /** Keeps a copy of a file that could not be read, so one typo does not cost every setting. */
    private static void keepBroken(Path f) {
        try {
            Files.copy(f, f.resolveSibling("resurgence.json.broken"), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            ResurgenceClient.LOGGER.warn("Could not keep a copy of the unreadable resurgence.json", e);
        }
    }

    /** What is in the file now, so that saving without a change costs no disk access. */
    private static String lastSaved;

    public static void save() {
        try {
            String json = GSON.toJson(instance);
            if (json.equals(lastSaved)) {
                return;
            }
            // Written aside and moved: a crash half way never leaves a truncated file.
            Path f = file();
            Path part = f.resolveSibling("resurgence.json.tmp");
            Files.writeString(part, json);
            Files.move(part, f, StandardCopyOption.REPLACE_EXISTING);
            lastSaved = json;
        } catch (Exception e) {
            ResurgenceClient.LOGGER.warn("Could not write resurgence.json", e);
        }
    }
}
