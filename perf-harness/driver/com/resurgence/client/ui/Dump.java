package com.resurgence.client.ui;
import com.resurgence.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import java.io.*;
import java.nio.file.*;
/** Renders each screen (software canvas, physical pixels; text is not drawn) and writes raw frames + counts to a directory. */
public class Dump {
  public static void main(String[] a) throws Exception {
    Path dir = Paths.get(a[0]); Files.createDirectories(dir);
    Bench.PAGE = Class.forName("com.resurgence.client.ui.MenuScreen$Page");
    Config c = Config.get(); c.menuAnimation = false;
    String[] pages = {"MODS","FPS","CPS","THEMES"};
    int sc = 3, W = 1920, H = 1080;
    try (PrintWriter log = new PrintWriter(Files.newBufferedWriter(dir.resolve("counts.txt")))) {
      for (String th : new String[]{"liquid","default"}) for (int q : new int[]{0,1,2}) {
        if (th.equals("default") && q != 1) continue;
        c.theme = th; c.glassQuality = q; Minecraft.guiScale = sc;
        for (String p : pages) for (int hover = 0; hover < 2; hover++) {
          MenuScreen s = Bench.open(p, W / sc, H / sc);
          GuiGraphics g = new GuiGraphics();
          g.initCanvas(W, H, sc, 0x20252E);
          // hover: a point inside the first card / first toggle row (GUI px)
          int mx = hover == 0 ? 0 : (p.equals("THEMES") ? 200 : 230), my = hover == 0 ? 0 : (p.equals("MODS") ? 62 : p.equals("THEMES") ? 100 : 130);
          s.render(g, mx, my, 0f);
          String name = th + "_q" + q + "_" + p + "_h" + hover;
          try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(dir.resolve(name + ".raw"))))) {
            for (int v : g.canvas) o.writeInt(v);
          }
          log.println(name + " fills=" + g.fills);
        }
      }
    }
  }
}
