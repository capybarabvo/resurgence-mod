package net.minecraft.client.gui.components;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;
public class EditBox implements Renderable { public static long created=0; public boolean visible=true; String v="";
  Consumer<String> resp;
  public EditBox(Font f,int x,int y,int w,int h,Component c){created++;}
  public void setBordered(boolean b){} public void setMaxLength(int n){} public void setHint(Component c){}
  public void setValue(String s){v=s; if(resp!=null)resp.accept(s);} public void setResponder(Consumer<String> r){resp=r;}
  public boolean isFocused(){return false;}
  public void render(GuiGraphics g,int mx,int my,float pt){} }
