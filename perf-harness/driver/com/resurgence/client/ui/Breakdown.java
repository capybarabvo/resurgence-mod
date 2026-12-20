package com.resurgence.client.ui;
import com.resurgence.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
public class Breakdown {
  public static void main(String[] a) throws Exception {
    Bench.PAGE = Class.forName("com.resurgence.client.ui.MenuScreen$Page");
    Config c = Config.get(); c.menuAnimation=false; c.theme="liquid"; c.glassQuality=Integer.parseInt(a[0]);
    Minecraft.guiScale = 3;
    for (String p : new String[]{"MODS", "FPS", "CPS", "THEMES"}) {
      MenuScreen s = Bench.open(p, 640, 360);
      GuiGraphics g = new GuiGraphics(); s.render(g,0,0,0f); g.reset();
      GuiGraphics.tags.clear(); GuiGraphics.tag = true; s.render(g,0,0,0f); GuiGraphics.tag=false;
      System.out.println("== "+p+"  total fills="+g.fills);
      GuiGraphics.tags.entrySet().stream().sorted((x,y)->Long.compare(y.getValue(),x.getValue())).limit(14)
        .forEach(e->System.out.printf("   %6d  %s%n", e.getValue(), e.getKey()));
    }
  }
}
