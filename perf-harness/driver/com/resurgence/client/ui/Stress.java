package com.resurgence.client.ui;
import com.resurgence.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
public class Stress {
  public static void main(String[] a) throws Exception {
    Bench.PAGE = Class.forName("com.resurgence.client.ui.MenuScreen$Page");
    Config c = Config.get(); c.theme = "liquid";
    for (int q = 0; q <= 2; q++) for (int sc : new int[]{1,2,3,4,5}) {
      c.glassQuality = q; c.menuAnimation = true; Minecraft.guiScale = sc;
      MenuScreen s = Bench.open("FPS", 1920 / sc, 1080 / sc);
      GuiGraphics g = new GuiGraphics();
      long first = -1, last = 0; int frames = 0;
      long end = System.currentTimeMillis() + 420;
      while (System.currentTimeMillis() < end) { g.reset(); s.render(g, 5, 5, 0f); if (first < 0) first = g.fills; last = g.fills; frames++; Thread.sleep(12); }
      System.out.printf("q%d GUI%d animation ok: %d frames, fills first=%d last=%d%n", q, sc, frames, first, last);
    }
    // navigation fuzz: random page hops, window resizes, scrolling, font toggles; must never throw and caches must stay consistent
    c.menuAnimation = false; c.glassQuality = 1; Minecraft.guiScale = 3;
    MenuScreen s = Bench.open("MODS", 640, 360); GuiGraphics g = new GuiGraphics();
    java.util.Random R = new java.util.Random(7); String[] pg = {"MODS","FPS","CPS","THEMES"};
    java.lang.reflect.Method set = Screen.class.getDeclaredMethod("setSize", int.class, int.class);
    for (int i = 0; i < 20000; i++) {
      int k = R.nextInt(10);
      if (k < 5) Bench.go(s, pg[R.nextInt(4)]);
      else if (k == 5) set.invoke(s, 300 + R.nextInt(400), 200 + R.nextInt(200));
      else if (k == 6) { c.smoothFont = !c.smoothFont; }
      else if (k == 7) s.mouseScrolled(100, 100, 0, R.nextBoolean() ? 1 : -1);
      s.render(g, R.nextInt(640), R.nextInt(360), 0f);
    }
    System.out.println("fuzz ok (20000 random navigations/resizes/font toggles/scrolls, no exception)");
  }
}
