package noppes.npcs.rework.builder;

import java.io.IOException;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import static noppes.npcs.rework.builder.Catalogue.*;

/** Keep the filtered index between frames. Only visible rows and one miniature are drawn. */
final class BuilderScreen extends GuiScreen {
    private static final int PAPER=0xff16242d, PANEL=0xff203540, HOVER=0xff31505b;
    private static final int GOLD=0xffffd18a, WHITE=0xffeff6f2, MUTED=0xffaac2c8, SEA=0xff77e4c9;
    private final BuilderClient client;
    private int left, top, end, bottom, split, mid, rows, rowHeight, offset, index, dropdown;
    private int mx, my, dragX;
    private float angle = -32;
    private boolean spinning, scrolling, adapt;
    private GuiTextField search;
    private List<Entry> results;
    private Blueprint plan;

    BuilderScreen(BuilderClient client) {
        this.client = client;
        adapt = client.smart;
    }

    @Override public void initGui() {
        Keyboard.enableRepeatEvents(true);
        left = (width-Math.min(width-12,550))/2;
        top = (height-Math.min(height-12,350))/2;
        end = width-left;
        bottom = height-top;
        split = left+(end-left)*44/100;
        mid = (split+end-24)/2;
        rows = (bottom-top-84)/23;
        rowHeight = (bottom-top-84)/rows;
        search = new GuiTextField(0,fontRenderer,left+11,top+34,split-left-33,11);
        search.setEnableBackgroundDrawing(false);
        search.setMaxStringLength(64);
        search.setText(client.query);
        search.setFocused(true);
        refresh(client.choice);
    }

    @Override public void onGuiClosed() { Keyboard.enableRepeatEvents(false); }
    @Override public boolean doesGuiPauseGame() { return false; }
    @Override public void updateScreen() {
        search.updateCursorCounter();
        if (!BuilderWand.holding(mc.player)) { mc.displayGuiScreen(null); }
    }

    private void refresh(Entry keep) {
        results = Catalogue.filter(client.query,client.theme,client.group,client.starred ? client.favorites : null);
        offset = 0;
        select(Math.max(0,results.indexOf(keep)));
    }

    private void select(int n) {
        index = Math.min(results.size()-1,Math.max(0,n));
        if (index<0) { plan=null; return; }
        Entry e = results.get(index);
        plan = e==client.choice ? client.plan : new Blueprint(e);
        offset = Math.max(0,Math.min(index,Math.max(offset,index-rows+1)));
    }

    private void confirm() {
        if (index<0) { return; }
        client.select(results.get(index),plan,adapt);
        mc.displayGuiScreen(null);
    }

    private boolean inside(int x,int y,int w,int h) { return mx>=x && mx<x+w && my>=y && my<y+h; }

    private void text(String label,int x,int y,int color,int max) {
        fontRenderer.drawString(fontRenderer.trimStringToWidth(label,max),x,y,color);
    }

    private void button(String label,int x,int y,int w,int h,boolean active) {
        boolean hover = inside(x,y,w,h);
        drawRect(x,y,x+w,y+h,hover ? HOVER : active ? 0xff23645e : PANEL);
        String clipped = fontRenderer.trimStringToWidth(label,w-5);
        fontRenderer.drawString(clipped,x+(w-fontRenderer.getStringWidth(clipped))/2,y+(h-8)/2,
                active || hover ? SEA : WHITE);
    }

    @Override public void drawScreen(int mouseX,int mouseY,float partial) {
        mx=mouseX;
        my=mouseY;
        drawDefaultBackground();
        GlStateManager.disableDepth();
        drawRect(left-1,top-1,end+1,bottom+1,0xff55717a);
        drawRect(left,top,end,bottom,PAPER);
        drawRect(left,top,end,top+2,GOLD);
        text(BuilderWand.NAME,left+8,top+10,GOLD,148);
        text(results.size()+" / "+ALL.size(),end-88,top+10,MUTED,62);
        button("x",end-22,top+5,16,16,false);
        drawRect(left+6,top+27,split-5,top+47,0xff0c171f);
        if (search.getText().isEmpty()) { text("Išči ime, material ...",left+14,top+34,MUTED,split-left-36); }
        search.drawTextBox();
        if (!client.query.isEmpty()) { text("x",split-17,top+33,SEA,10); }
        button(client.theme<0 ? "Tema v" : THEMES[client.theme].name,split,top+27,mid-split-3,20,client.theme>=0);
        button(client.group<0 ? "Vrsta v" : GROUPS[client.group].label,mid,top+27,end-28-mid,20,client.group>=0);
        button("*",end-25,top+27,19,20,client.starred);
        int start=top+53, track=rows*rowHeight;
        for (int i=0; i<rows && i+offset<results.size(); i++) {
            int y=start+i*rowHeight;
            Entry e=results.get(i+offset);
            boolean selected=index==i+offset;
            drawRect(left+6,y,split-10,y+rowHeight-1,selected ? 0xff2a5156 :
                    inside(left+6,y,split-left-16,rowHeight) ? HOVER : PANEL);
            drawRect(left+6,y,left+9,y+rowHeight-1,e.theme.color | 0xff000000);
            text(e.kind.name,left+14,y+3,selected ? GOLD : WHITE,split-left-40);
            text(e.theme.name,left+14,y+13,e.theme.color,split-left-40);
            text(client.favorites.contains(e.id) ? "*" : "+",split-23,y+8,
                    client.favorites.contains(e.id) ? GOLD : MUTED,10);
        }
        if (results.size()>rows) {
            int thumb=Math.max(9,track*rows/results.size());
            int a=start+(track-thumb)*offset/(results.size()-rows);
            drawRect(split-8,start,split-5,start+track,PANEL);
            drawRect(split-8,a,split-5,a+thumb,SEA);
        }
        drawRect(split,start,end-6,bottom-31,0xff0e1c25);
        int center=(split+end-6)/2;
        if (index>=0) {
            Entry e=results.get(index);
            text(e.kind.name,split+7,start+6,WHITE,end-split-20);
            text(e.theme.name+" / "+e.theme.material,split+7,start+18,e.theme.color,end-split-20);
            String size = (plan.x1-plan.x0+1)+" x "+plan.height+" x "+(plan.z1-plan.z0+1)+"   /   "+plan.blocks.size()+" blokov";
            text(size,split+7,bottom-45,MUTED,end-split-18);
            client.model.miniature(plan,center,(start+30+bottom-49)/2,end-split-20,bottom-start-79,angle);
        } else {
            text("Ni zadetkov",split+10,start+12,GOLD,end-split-22);
            text("Počisti filtre ali iskanje.",split+10,start+26,MUTED,end-split-22);
        }
        button("Počisti filtre",left+6,bottom-25,split-left-11,19,false);
        int smartWidth=(end-split-9)*30/100;
        button("Za sužnje",split+smartWidth+3,bottom-25,smartWidth,19,client.slaves);
        button(adapt ? "[x] Smart" : "[ ] Smart",split,bottom-25,smartWidth,19,adapt);
        button("Predogled >",split+2*smartWidth+6,bottom-25,end-split-2*smartWidth-12,19,index>=0);

        if (dropdown!=0) { menu(false); }
        else if (inside(split,bottom-25,smartWidth,19)) {
            drawHoveringText("Izravnaj tla in dodaj temelje",mx,my);
        } else if (inside(split+smartWidth+3,bottom-25,smartWidth,19)) {
            drawHoveringText("Postavi samo načrt, ki ga zgradijo sužnji",mx,my);
        } else if (inside(end-25,top+27,19,20)) {
            drawHoveringText("Samo priljubljene",mx,my);
        } else if (inside(split-30,start,20,track)) {
            drawHoveringText("Dodaj ali odstrani iz priljubljenih",mx,my);
        }
        GlStateManager.enableDepth();
    }

    private void menu(boolean click) {
        boolean themes=dropdown==1;
        int n=(themes ? THEMES.length : GROUPS.length)+1;
        int itemHeight=Math.min(19,(bottom-top-56)/n);
        int x=themes ? split : mid-26;
        for (int i=0; i<n; i++) {
            int y=top+49+i*itemHeight;
            String name=themes ? i==0 ? "Vse teme" : THEMES[i-1].name : i==0 ? "Vse vrste" : GROUPS[i-1].label;
            if (!click) { button(name,x,y,93,itemHeight,(themes ? client.theme : client.group)==i-1); }
            else if (inside(x,y,93,itemHeight)) {
                if (themes) { client.theme=i-1; } else { client.group=i-1; }
                refresh(null);
            }
        }
        if (click) { dropdown=0; }
    }

    @Override protected void mouseClicked(int x,int y,int key) throws IOException {
        mx=x;
        my=y;
        if (dropdown!=0) { menu(true); return; }
        search.mouseClicked(x,y,key);
        int start=top+53;
        if (inside(end-22,top+5,16,16)) { mc.displayGuiScreen(null); }
        else if (inside(split-23,top+27,18,20)) { clearSearch(); }
        else if (inside(split,top+27,mid-split,20)) { dropdown=1; }
        else if (inside(mid,top+27,end-28-mid,20)) { dropdown=2; }
        else if (inside(end-25,top+27,19,20)) { client.starred=!client.starred; refresh(null); }
        else if (inside(left+6,start,split-left-16,rows*rowHeight)) {
            int i=offset+(y-start)/rowHeight;
            if (i>=results.size()) { return; }
            if (x>=split-30 || key==1) {
                int id=results.get(i).id;
                if (!client.favorites.add(id)) { client.favorites.remove(id); }
                if (client.starred) { refresh(null); }
            } else { select(i); }
        } else if (inside(split-10,start,10,rows*rowHeight)) {
            scrolling=true;
            scrollTo(y);
        } else if (inside(split,start,end-split-6,bottom-31-start)) {
            spinning=true;
            dragX=x;
        } else if (inside(left+6,bottom-25,split-left-11,19)) {
            client.group=client.theme=-1;
            client.starred=false;
            clearSearch();
        } else if (inside(split,bottom-25,end-split-6,19)) {
            int third=(end-split-9)*30/100;
            if (x<split+third) { adapt=!adapt; }
            else if (x<split+2*third+4) { client.slaves=!client.slaves; }
            else { confirm(); }
        }
    }

    private void clearSearch() {
        search.setText("");
        search.setFocused(true);
        client.query="";
        refresh(null);
    }

    private void scrollTo(int y) {
        offset=Math.max(0,Math.min(results.size()-rows,(y-top-53)*results.size()/(rows*rowHeight)-rows/2));
    }

    @Override protected void mouseClickMove(int x,int y,int key,long time) {
        if (spinning) { angle+=x-dragX; dragX=x; }
        if (scrolling) { scrollTo(y); }
    }
    @Override protected void mouseReleased(int x,int y,int key) { scrolling=spinning=false; }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel=Mouse.getEventDWheel();
        if (wheel!=0 && dropdown==0) {
            offset=Math.max(0,Math.min(results.size()-rows,offset-Integer.signum(wheel)*3));
        }
    }

    @Override protected void keyTyped(char c,int key) throws IOException {
        if (key==Keyboard.KEY_ESCAPE) {
            if (dropdown!=0) { dropdown=0; }
            else { mc.displayGuiScreen(null); }
        } else if (key==Keyboard.KEY_RETURN || key==Keyboard.KEY_NUMPADENTER) { confirm(); }
        else if (key==Keyboard.KEY_UP || key==Keyboard.KEY_DOWN) { select(index+(key==Keyboard.KEY_UP ? -1 : 1)); }
        else if (key==Keyboard.KEY_PRIOR || key==Keyboard.KEY_NEXT) { select(index+(key==Keyboard.KEY_PRIOR ? -rows : rows)); }
        else {
            dropdown=0;
            search.setFocused(true);
            if (search.textboxKeyTyped(c,key) && !client.query.equals(search.getText())) {
                client.query=search.getText();
                refresh(null);
            }
        }
    }
}
