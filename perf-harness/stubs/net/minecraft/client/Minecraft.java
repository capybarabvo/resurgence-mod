package net.minecraft.client;
import net.minecraft.client.gui.screens.Screen;
public class Minecraft { static final Minecraft I=new Minecraft(); public static double guiScale=2;
  public static Minecraft getInstance(){return I;}
  public Window getWindow(){return new Window();}
  public void setScreen(Screen s){}
  public static class Window { public double getGuiScale(){return guiScale;} } }
