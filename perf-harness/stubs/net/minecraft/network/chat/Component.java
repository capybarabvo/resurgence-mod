package net.minecraft.network.chat;
import net.minecraft.ChatFormatting;
public final class Component {
  public static long allocs = 0;
  public final String text; private Style style;
  private Component(String t, Style s){text=t;style=s;allocs++;}
  public static Component literal(String s){return new Component(s,Style.EMPTY);}
  public static Component empty(){return new Component("",Style.EMPTY);}
  public Component copy(){return new Component(text,style);}
  public Component withStyle(Style s){this.style=s;return this;}
  public Component withStyle(ChatFormatting f){this.style=style.withBold(true);return this;}
  public Style getStyle(){return style;}
}
