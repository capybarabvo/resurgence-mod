package net.minecraft.client.gui.screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import java.util.*;
public abstract class Screen {
  public static long inits=0;
  protected int width, height; protected Font font = new Font();
  private final List<Renderable> rs = new ArrayList<>();
  protected Screen(Component c){}
  protected void init(){}
  public void setSize(int w,int h){width=w;height=h;rebuildWidgets();}
  protected void rebuildWidgets(){rs.clear(); inits++; init();}
  protected <T> T addRenderableOnly(T r){rs.add((Renderable) r);return r;}
  protected <T> T addRenderableWidget(T r){rs.add((Renderable) r);return r;}
  protected <T> T addWidget(T r){return r;}
  protected void setFocused(Object o){}
  public void render(GuiGraphics g,int mx,int my,float pt){for(Renderable r:rs)r.render(g,mx,my,pt);}
  public boolean mouseScrolled(double a,double b,double c,double d){return false;}
  public boolean keyPressed(KeyEvent e){return false;}
  public void onClose(){}
  public boolean isPauseScreen(){return false;}
}
