package com.minesweeper.logicsolver.overlay;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Locates the fixed artwork in the event screen. All coordinates are frame pixels. */
public final class BoardVision {
    public interface Frame {
        int width(); int height(); int rgb(int x, int y);
    }
    public static final class Row {
        public final float x, y, pitch;
        public final int[] cells;
        Row(float x, float y, float pitch, int[] cells) {
            this.x = x; this.y = y; this.pitch = pitch; this.cells = cells;
        }
    }
    public static final class Observation {
        public final List<Row> rows;
        /** -1 when neither board edge is visible. */
        public final int firstRow;
        public Observation(List<Row> rows, int firstRow) { this.rows = rows; this.firstRow = firstRow; }
    }
    private static final int SIDE = 24, PIXELS = SIDE * SIDE;
    private final List<Integer> labels = new ArrayList<>();
    private final List<int[]> templates = new ArrayList<>();
    private final List<Integer> templateCounts = new ArrayList<>();

    public BoardVision(InputStream stream) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.US_ASCII))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split(":", 2);
                if (parts.length != 2 || parts[1].length() != PIXELS) throw new IOException("Invalid digit template");
                int label = Integer.parseInt(parts[0]);
                if (label < 1 || label > 8) throw new IOException("Invalid digit label");
                int[] mask = new int[SIDE]; int count=0;
                for (int i=0;i<PIXELS;i++) if (parts[1].charAt(i)=='1') { mask[i/SIDE]|=1<<(i%SIDE); count++; }
                labels.add(label); templates.add(mask); templateCounts.add(count);
            }
        }
    }
    private static int red(int p) { return (p >> 16) & 255; }
    private static int green(int p) { return (p >> 8) & 255; }
    private static int blue(int p) { return p & 255; }
    private static boolean dark(int p) {
        int r = red(p), g = green(p), b = blue(p);
        return r >= 10 && r <= 30 && g >= 4 && g <= 20 && b <= 14 && r-g >= 4 && g-b >= 2;
    }
    private static boolean gold(int p) {
        int r = red(p), g = green(p), b = blue(p);
        return r > 120 && g > 72 && r * 100 > g * 105 && g * 100 > b * 135;
    }
    private static boolean flagRed(int p) {
        int r = red(p), g = green(p), b = blue(p);
        return r > 110 && r * 10 > g * 17 && g < 95 && b < 90;
    }
    private static int distance(int a, int b) {
        return Math.abs(red(a)-red(b)) + Math.abs(green(a)-green(b)) + Math.abs(blue(a)-blue(b));
    }
    private static int at(Frame f, float x, float y) {
        return f.rgb(Math.max(0, Math.min(f.width()-1, Math.round(x))),
                     Math.max(0, Math.min(f.height()-1, Math.round(y))));
    }
    /** Cheap check used to discard cached rows when leaving the event screen. */
    public boolean scenePresent(Frame f) {
        if (f.width() < f.height()*1.42f || f.height()<300) return false;
        float s=f.height()/1260f, cx=f.width()/2f-12*s;
        int left=0, right=0, probes=0;
        for (int y=185;y<=920;y+=49) {
            if (dark(at(f,cx-800*s,y*s))) left++;
            if (dark(at(f,cx+800*s,y*s))) right++;
            probes++;
        }
        // The movable sidebar can cover one margin in captured frames.
        return left>=probes*.75f || right>=probes*.75f || left+right>=probes*1.5f;
    }
    /** Returns null when the event frame or grid cannot be located reliably. */
    public Observation inspect(Frame f) {
        if (f.width() < f.height() * 1.42f || f.height() < 300) return null;
        float scale = f.height() / 1260f;
        float cx = f.width()/2f - 12*scale;
        int xMin = Math.max(0, (int)(cx-840*scale)), xMax = Math.min(f.width()-1, (int)(cx+840*scale));
        int yMin = (int)(158*scale), yMax = Math.min(f.height()-1, (int)(952*scale));
        int stride = Math.max(1, Math.round(4*scale));
        int[] xs = new int[(xMax-xMin)/stride+1], ys = new int[(yMax-yMin)/stride+1];
        for (int yi=0, y=yMin; y<=yMax; yi++, y+=stride)
            for (int xi=0, x=xMin; x<=xMax; xi++, x+=stride)
                if (dark(f.rgb(x,y))) { xs[xi]++; ys[yi]++; }
        int l=0, r=xs.length-1, t=0, b=ys.length-1;
        while (l<r && xs[l]<3) l++; while (r>l && xs[r]<3) r--;
        while (t<b && ys[t]<8) t++; while (b>t && ys[b]<8) b--;
        float left=xMin+l*stride, right=xMin+r*stride, top=yMin+t*stride, bottom=yMin+b*stride;
        float w=right-left, h=bottom-top;
        if (w < 1500*scale || w > 1670*scale || h < 710*scale || h > 800*scale || w/h < 1.98f || w/h > 2.28f) return null;
        float pitch = w / 11.1f, delta = Math.max(1, 2*scale), step = Math.max(1, 2*scale);
        float bestX=0, bestXS=-1;
        for (float x=left+4*scale; x<=right-9*pitch-4*scale; x+=step) {
            float score=verticalScore(f,x,pitch,top,bottom,scale,delta);
            if (score>bestXS) { bestXS=score; bestX=x; }
        }
        if (bestXS < 9000) return null;
        float bestY=0, bestYS=-1;
        for (float y=top+2*scale; y<top+pitch; y+=step) {
            float score=0;
            for (float edge=y; edge<=bottom-2*scale; edge+=pitch)
                for (float x=bestX+5*scale; x<bestX+9*pitch-5*scale; x+=12*scale)
                    score += distance(at(f,x,edge-delta),at(f,x,edge+delta));
            if (score>bestYS) { bestYS=score; bestY=y; }
        }
        if (bestYS < 7000) return null;
        // The border score repeats every cell. Require all nine columns to contain
        // actual tile artwork so a one-column shift cannot include the dark margin.
        bestXS=-1;
        for (float x=left+4*scale; x<=right-9*pitch-4*scale; x+=step) {
            if (!gridSupported(f,x,bestY,pitch,bottom,scale)) continue;
            float score=verticalScore(f,x,pitch,top,bottom,scale,delta);
            if (score>bestXS) { bestXS=score; bestX=x; }
        }
        if (bestXS < 9000) return null;
        List<Row> rows=new ArrayList<>();
        float first=bestY;
        for (float y=bestY; y+pitch<=bottom-2*scale; y+=pitch) {
            int[] cells=new int[9]; int recognized=0;
            for (int c=0; c<9; c++) {
                cells[c]=classify(f,bestX+c*pitch,y,pitch);
                if (cells[c]!=SafetySolver.UNSEEN) recognized++;
            }
            // A row with very little game artwork is probably outside the board.
            if (recognized<5) return null;
            rows.add(new Row(bestX,y,pitch,cells));
        }
        if (rows.size()<2 || rows.size()>6) return null;
        float last=rows.get(rows.size()-1).y+pitch;
        boolean topEdge=first-top>0.45f*pitch && background(f,bestX,(top+first)/2,pitch);
        boolean bottomEdge=bottom-last>0.42f*pitch && background(f,bestX,(bottom+last)/2,pitch);
        if (topEdge && bottomEdge) return null;
        return new Observation(rows,topEdge ? 0 : bottomEdge ? 9-rows.size() : -1);
    }
    private static float verticalScore(Frame f,float x,float pitch,float top,float bottom,float scale,float delta) {
        float score=0;
        for (int c=0;c<=9;c++) {
            float edge=x+c*pitch;
            for (float y=top+8*scale;y<bottom-8*scale;y+=12*scale)
                score+=distance(at(f,edge-delta,y),at(f,edge+delta,y));
        }
        return score;
    }
    private static boolean gridSupported(Frame f,float x,float y,float pitch,float bottom,float scale) {
        int rows=0;
        for (float edge=y;edge+pitch<=bottom-2*scale;edge+=pitch) rows++;
        if (rows<2 || rows>6) return false;
        int required=Math.max(2,(rows*3+4)/5);
        for (int c=0;c<9;c++) {
            int tiles=0;
            for (int r=0;r<rows;r++) {
                int corners=0;
                for (int vy=0;vy<2;vy++) for (int vx=0;vx<2;vx++) {
                    float dx=.20f+.60f*vx, dy=.20f+.60f*vy;
                    int p=at(f,x+(c+dx)*pitch,y+(r+dy)*pitch);
                    // Captured hints can tint a tile. Accept that color for locating
                    // the grid only, while still excluding it from cell classification.
                    if (Math.min(distance(p,0x473423),distance(p,0x331e0b))<=32
                            || distance(p,0x3d3d15)<=14) corners++;
                }
                // Both sides of a tile must be supported by the artwork.
                if (corners>=3) tiles++;
            }
            if (tiles<required) return false;
        }
        return true;
    }
    private static boolean background(Frame f,float x,float y,float pitch) {
        int count=0;
        for (int c=0;c<9;c++) if (dark(at(f,x+(c+.5f)*pitch,y))) count++;
        return count>=7;
    }
    private int classify(Frame f,float x,float y,float size) {
        int[] mask=new int[SIDE]; int goldCount=0, redCount=0, nonBackground=0;
        for (int v=0;v<SIDE;v++) for (int u=0;u<SIDE;u++) {
            int p=at(f,x+size*(.15f+.70f*(u+.5f)/SIDE),y+size*(.15f+.70f*(v+.5f)/SIDE));
            boolean g=gold(p); if (g) mask[v]|=1<<u;
            if (g) goldCount++; if (flagRed(p)) redCount++;
            if (distance(p,0x473423)>45) nonBackground++;
        }
        if (redCount>35) return SafetySolver.FLAG;
        int bg=at(f,x+.18f*size,y+.18f*size);
        int open=distance(bg,0x473423), closed=distance(bg,0x331e0b);
        // The surrounding dark panel and translucent hints must never become tiles.
        if (Math.min(open,closed)>32 || Math.abs(open-closed)<12 ||
                (green(bg)>=red(bg)-3 && green(bg)>blue(bg)+10)) return SafetySolver.UNSEEN;
        if (closed<open) return goldCount<12 ? SafetySolver.HIDDEN : SafetySolver.UNSEEN;
        if (goldCount<12) return nonBackground<25 ? 0 : SafetySolver.OPEN_UNKNOWN;
        float[] scores=new float[9];
        for (int k=0;k<templates.size();k++) {
            int[] template=templates.get(k); int bestOverlap=0;
            // Small alignment shifts compensate for subpixel scrolling and scaling.
            for (int dy=-1;dy<=1;dy++) for (int dx=-1;dx<=1;dx++) {
                int both=0;
                for (int v=0;v<SIDE;v++) {
                    int tv=v+dy; if (tv<0 || tv>=SIDE) continue;
                    int line=template[tv]; line=dx<0?line>>>1:dx>0?line<<1:line;
                    both+=Integer.bitCount(mask[v]&line);
                }
                bestOverlap=Math.max(bestOverlap,both);
            }
            float score=2f*bestOverlap/(templateCounts.get(k)+goldCount);
            int label=labels.get(k); if (score>scores[label]) scores[label]=score;
        }
        int label=0; float best=0, second=0;
        for (int d=1;d<=8;d++) if (scores[d]>best) { second=best; best=scores[d]; label=d; }
        else if (scores[d]>second) second=scores[d];
        return best>=.85f && best-second>=.12f ? label : SafetySolver.OPEN_UNKNOWN;
    }
}
