package net.minecraft.network.chat;
public final class Style {
  public static final Style EMPTY = new Style(null,false);
  final FontDescription font; final boolean bold;
  Style(FontDescription f, boolean b){font=f;bold=b;}
  public Style withFont(FontDescription f){return new Style(f,bold);}
  public Style withBold(boolean b){return new Style(font,b);}
  public boolean isBold(){return bold;}
}
