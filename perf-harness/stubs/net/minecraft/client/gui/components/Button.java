package net.minecraft.client.gui.components;
import net.minecraft.network.chat.Component;
public class Button { public static long created=0;
  public interface OnPress { void onPress(Button b); }
  public static Builder builder(Component c, OnPress p){return new Builder();}
  public static class Builder { public Builder bounds(int a,int b,int c,int d){return this;} public Button build(){created++;return new Button();} }
  public void setAlpha(float f){} }
