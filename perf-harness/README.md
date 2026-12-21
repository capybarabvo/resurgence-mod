# Resurgence menu perf harness (headless, no Minecraft needed)

Runs the real Draw / Raster / MenuScreen code against tiny stubs of the Minecraft GUI API and counts what each
screen submits per frame (every GuiGraphics.fill is one retained render-state object in 1.21.x).
It cannot measure GPU time or real FPS - confirm in game afterwards.

JDK 21 required.

    S=/path/to/resurgence-mod/src/client/java/com/resurgence/client/ui
    Z=/path/to/resurgence-mod/src/client/java/com/resurgence/client/zoom   # only the files that do not use Minecraft
    javac -d out $(find stubs -name '*.java') driver/com/resurgence/client/ui/*.java \
        $S/Draw.java $S/Raster.java $S/MenuScreen.java $S/Theme.java $S/UiFont.java $S/SmallCaps.java \
        $Z/TransitionType.java $Z/ZoomOptions.java
    java -cp out com.resurgence.client.ui.Bench        # rectangles + CPU per frame, per page / GUI scale / quality
    java -cp out com.resurgence.client.ui.Breakdown 1  # which draw call produces the rectangles (arg = glass quality)
    java -cp out com.resurgence.client.ui.Dump frames  # software-rasterised frames (for pixel diffs between two versions)
    java -cp out com.resurgence.client.ui.Stress       # animation + 20000 random navigations/resizes

driver4/ = randomised differential test of the new shadow code against the old one
(baseline_ui_before_patch/Raster.java renamed to RasterOld).
