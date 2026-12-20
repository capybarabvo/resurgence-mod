package net.minecraft.client.gui;
import net.minecraft.network.chat.Component;
public class Font { public static long widthCalls=0; public int lineHeight=9;
  public int width(Component c){widthCalls++; return c.text.length()*5;}
  public int width(String s){widthCalls++; return s.length()*5;} }
