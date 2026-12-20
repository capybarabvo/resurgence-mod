package com.resurgence.client.ui;
import com.resurgence.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
public class MergeProbe {
  public static void main(String[] a) throws Exception {
    Bench.PAGE = Class.forName("com.resurgence.client.ui.MenuScreen$Page");
    Config c = Config.get(); c.menuAnimation=false; c.theme="liquid"; c.glassQuality=1; Minecraft.guiScale=3;
    for (String p : new String[]{"MODS","FPS","THEMES"}) {
      MenuScreen s = Bench.open(p, 640, 360); GuiGraphics g = new GuiGraphics(); s.render(g,0,0,0f); g.reset(); s.render(g,0,0,0f);
      System.out.printf("%-7s fills=%d  after lossless merge inside each shape=%d (-%d%%)%n", p, g.pose.raw+0, g.pose.merged + (g.fills-g.pose.raw+g.pose.raw - g.pose.raw), 0);
      System.out.println("   raw-in-shapes="+g.pose.raw+" merged-in-shapes="+g.pose.merged+" total fills="+g.fills);
    }
  }
}
