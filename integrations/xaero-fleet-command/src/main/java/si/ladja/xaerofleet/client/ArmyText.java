package si.ladja.xaerofleet.client;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Player-facing words and colours for armies (v0.1.14 map UI); no server identity is derived from them. */
public final class ArmyText {
    private ArmyText(){}

    /** Distinct heraldic colours, readable on both forest and water. */
    private static final int[] PALETTE={
        0xFFE5484D,0xFF3E8EF7,0xFFF5B83D,0xFF46C46B,0xFFB46CF0,0xFFFF8A3D,
        0xFF2EC4C4,0xFFF06AB6,0xFFD9D9D9,0xFF8FBF3F,0xFF9E7BFF,0xFFC9853F};

    /** The colour of an army: stable for its name; a split-off army ({@code name-2}) keeps its parent's colour. */
    public static int colour(String army){
        String base=army==null?"":army.toLowerCase(Locale.ROOT);
        Matcher m=Pattern.compile("^(.*)-\\d+$").matcher(base);
        if(m.matches() && !m.group(1).isEmpty())base=m.group(1);
        // An army named after a colour (Slovene or English) wears it: "modri" is blue, "rdeci" red.
        for(String[] w:COLOUR_WORDS)for(int i=1;i<w.length;i++)if(base.startsWith(w[i]))return PALETTE[Integer.parseInt(w[0])];
        int h=0;for(int i=0;i<base.length();i++)h=h*31+base.charAt(i);
        return PALETTE[Math.floorMod(h,PALETTE.length)];
    }

    private static final String[][] COLOUR_WORDS={
        {"0","rde","red","crven"},{"1","mod","blue","plav"},{"2","rumen","yellow","zlat","gold"},{"3","zelen","green"},
        {"4","vijol","purple","lila"},{"5","oran","orange"},{"6","turkiz","cyan","teal"},{"7","roza","pink"},
        {"8","bel","white","siv","grey","gray"}};

    /** Status lines of /rwarmy info and list: answers for the chat, not news for the map. */
    public static boolean quiet(String raw){
        String s=raw==null?"":raw.trim();
        if(s.startsWith("RWARMY "))s=s.substring(7).trim();
        return s.matches("(?i)^(info|member|list|army|tickets|freeforall-leg|march|squad)\\b.*");
    }

    /**
     * A second right click within 600 ms on (about) the same spot turns the march into a run. The spot may be
     * 8 screen pixels or 3 blocks off, whichever is larger; a run is never doubled again by a third click.
     */
    public static boolean secondClick(long gapMs,double blocksApart,double pixelsPerBlock,boolean alreadyRunning){
        return !alreadyRunning && gapMs>=0 && gapMs<600 && blocksApart<=Math.max(3,8/Math.max(0.05,pixelsPerBlock));
    }

    /** The formation an army marches in: free-for-all is a move mode on the wire, not a shape. */
    public static String formation(String mode,String shape){
        return "FREEFORALL".equalsIgnoreCase(mode)?"FREEFORALL":shape;
    }

    /** A darker shade of the same colour for outlines and card backgrounds. */
    public static int shade(int argb,float f){
        int r=(int)(((argb>>16)&0xFF)*f),g=(int)(((argb>>8)&0xFF)*f),b=(int)((argb&0xFF)*f);
        return (argb&0xFF000000)|(r<<16)|(g<<8)|b;
    }

    /** CNPC order state (ArmyOrder.State or NONE) in words. */
    public static String state(String s){
        switch(s==null?"":s.toUpperCase(Locale.ROOT)){
            case "WAITING": return "Forming up";
            case "JOINING": return "Regrouping";
            case "MOVING": return "Marching";
            case "ARRIVED": return "Arrived";
            case "BLOCKED": return "Blocked";
            case "CANCELLED": return "Halted";
            default: return "Holding";
        }
    }
    public static int stateColour(String s){
        switch(s==null?"":s.toUpperCase(Locale.ROOT)){
            case "WAITING": case "JOINING": case "MOVING": return 0xFFFFD54A;
            case "ARRIVED": return 0xFF7FE08A;
            case "BLOCKED": return 0xFFFF6B5E;
            default: return 0xFFAEB8C2;
        }
    }
    public static boolean active(String s){
        String u=s==null?"":s.toUpperCase(Locale.ROOT);
        return u.equals("WAITING") || u.equals("JOINING") || u.equals("MOVING");
    }
    /** No loaded members: a last known position, or the place where the last of them fell. */
    public static boolean absent(String k){return "last_known".equals(k) || "destroyed".equals(k);}
    public static String kind(String k){
        if("main".equals(k))return "Main body";
        if("last_known".equals(k))return "Last known position";
        if("destroyed".equals(k))return "Destroyed";
        if("straggler".equals(k))return "Stragglers";
        return "Detached group";
    }
    public static String shape(String s){
        switch(s==null?"":s.toUpperCase(Locale.ROOT)){
            case "LEGIJA": case "LEGION": return "Legion";
            case "KOLONA": case "COLUMN": return "Column";
            case "OBROC": case "OBRAMBA": case "RING": return "Ring";
            case "ROJ": case "SWARM": return "Swarm";
            case "FREEFORALL": return "Free for all";
            default: return s==null || s.isEmpty() || s.equalsIgnoreCase("none")?"-":s.substring(0,1).toUpperCase(Locale.ROOT)+s.substring(1).toLowerCase(Locale.ROOT);
        }
    }
    public static String stance(String s){
        if(s==null)return "";
        String u=s.toUpperCase(Locale.ROOT);
        return u.startsWith("ENGAGE")?"Engage":u.startsWith("PASSIVE")?"Passive":"";
    }

    private static final Pattern MOVE=Pattern.compile("(?i)^move (\\S+).*?target=(-?[0-9.]+),(-?[0-9.]+),(-?[0-9.]+).*");
    private static final Pattern NAMED=Pattern.compile("(?i)^(created|removed|stopped|stop|cancel(?:led)?|stance) (\\S+).*");

    /** A CNPC reply ({@code RWARMY move rdeci dim=0 target=...}) as one short sentence. */
    public static String reply(String raw){
        if(raw==null)return "";
        String s=raw.trim();
        if(s.startsWith("RWARMY "))s=s.substring(7).trim();
        Matcher split=Pattern.compile("(?i)^split (\\S+) -> (\\S+) members=(\\d+); (.*)").matcher(s);
        if(split.matches())return reply(split.group(4))+" ("+split.group(3)+" split from "+split.group(1)+")";
        Matcher m=MOVE.matcher(s);
        if(m.matches())return m.group(1)+": marching to "+Math.round(Double.parseDouble(m.group(2)))+", "+Math.round(Double.parseDouble(m.group(4)));
        m=NAMED.matcher(s);
        if(m.matches()){
            String verb=m.group(1).toLowerCase(Locale.ROOT);
            String what=verb.startsWith("creat")?"army created":verb.startsWith("remov")?"army removed":verb.equals("stance")?"stance changed":"halted";
            return m.group(2)+": "+what;
        }
        if(s.startsWith("assigned ")){
            Matcher a=Pattern.compile("assigned (\\S+) npcs=(\\d+).*").matcher(s);
            if(a.matches())return a.group(1)+": "+a.group(2)+" NPCs recruited";
        }
        // Unknown reply: drop key=value diagnostics, keep the words.
        s=s.replaceAll("\\s+\\w+=\\S+","").trim();
        return s.length()>90?s.substring(0,87)+"...":s;
    }

    /**
     * The top of a label row left..right that starts at top and is h high, moved up past every
     * placed label {left, top, right, bottom} it would overlap (at most 6 steps).
     */
    public static int freeRow(java.util.List<int[]> placed,int left,int top,int right,int h){
        int y=top;
        // QA bitka (8 armies close together): at most two rows up; a plate that still overlaps is left out
        // (NO_ROW) instead of piling up over the flags; the army's name stays in its tooltip and card.
        for(int step=0;step<=MAX_ROWS;step++){
            boolean hit=false;
            for(int[] p:placed)if(left<p[2] && right>p[0] && y-1<p[3] && y-1+h>p[1]){hit=true;y=p[1]-h;break;}
            if(!hit)return y;
        }
        return NO_ROW;
    }
    /** Rows a name plate may move up past its neighbours, and the answer when none is free. */
    public static final int MAX_ROWS=2,NO_ROW=Integer.MIN_VALUE;

    /**
     * Distance still to go and, once the army has covered some ground, the time to arrival at its
     * average pace so far: "84 m ~1:20". start is the distance when the order was given (<=0 unknown).
     */
    public static String eta(double start,double left,long elapsedMs){
        if(left<0)return "";
        String out=Math.round(left)+" m";
        double done=start-left;
        if(start>0 && elapsedMs>=5000 && done>2 && left>=2){
            long secs=Math.round(left/(done/(elapsedMs/1000.0)));
            if(secs<3600)out+=" ~"+secs/60+":"+(secs%60<10?"0":"")+secs%60;
        }
        return out;
    }
    /** Share of the march done, 0..1 (0 when the start distance is unknown). */
    public static double progress(double start,double left){
        if(start<=0)return 0;
        return Math.max(0,Math.min(1,1-left/start));
    }

    /** Left edge for a flag box [left,top,right,bottom] that overlaps no placed box: slides right past each one it hits. */
    public static int freeColumn(java.util.List<int[]> placed,int left,int top,int right,int bottom){
        int x=left,w=right-left;
        for(int step=0;step<8;step++){
            boolean hit=false;
            for(int[] p:placed)if(x<p[2] && x+w>p[0] && top<p[3] && bottom>p[1]){hit=true;x=p[2]+1;break;}
            if(!hit)return x;
        }
        return x;
    }
}
