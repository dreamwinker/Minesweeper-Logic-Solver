package com.minesweeper.logicsolver.overlay;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Reads the orange remaining-mine counter. Unrecognized glyphs are ignored. */
public final class MineCounter {
    private static final class Glyph {
        int value, width, height;
        String mask;
    }
    private final List<Glyph> glyphs=new ArrayList<>();
    public MineCounter(InputStream stream) throws IOException {
        try (BufferedReader reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.US_ASCII))) {
            String line;
            while ((line=reader.readLine())!=null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts=line.split(":",4);
                if (parts.length!=4 || parts[3].length()!=384) throw new IOException("Invalid counter template");
                Glyph g=new Glyph(); g.value=Integer.parseInt(parts[0]); g.width=Integer.parseInt(parts[1]);
                g.height=Integer.parseInt(parts[2]); g.mask=parts[3]; glyphs.add(g);
            }
        }
    }
    private static boolean orange(int p) {
        int r=(p>>16)&255, g=(p>>8)&255, b=p&255;
        return r>125 && g>55 && g<160 && r>g*1.3f && g>b*1.35f;
    }
    private int identify(boolean[][] pixels,int left,int right) {
        int top=49, bottom=-1;
        for (int x=left;x<=right;x++) for (int y=0;y<49;y++) if (pixels[x][y]) {
            top=Math.min(top,y); bottom=Math.max(bottom,y);
        }
        int w=right-left+1, h=bottom-top+1;
        if (w<7 || w>34 || h<27 || h>44) return -1;
        float best=0, second=0; int value=-1;
        for (Glyph g:glyphs) {
            if (Math.abs(w-g.width)>4 || Math.abs(h-g.height)>5) continue;
            int both=0, count=0, template=0;
            for (int v=0;v<24;v++) for (int u=0;u<16;u++) {
                boolean a=pixels[left+(int)((u+.5f)*w/16)][top+(int)((v+.5f)*h/24)];
                boolean b=g.mask.charAt(v*16+u)=='1';
                if (a) count++; if (b) template++; if (a && b) both++;
            }
            float score=2f*both/(count+template);
            if (score>best) { second=best; best=score; value=g.value; }
            else if (score>second) second=score;
        }
        return best>=.92f && best-second>=.06f ? value : -1;
    }
    /** Returns -1 when the counter cannot be read confidently. */
    public int read(BoardVision.Frame f) {
        if (f.height()<300 || f.width()<f.height()*1.42f) return -1;
        float scale=f.height()/1260f, cx=f.width()/2f-12*scale;
        boolean[][] pixels=new boolean[64][49];
        for (int x=0;x<64;x++) for (int y=0;y<49;y++) {
            int sx=Math.round(cx+(x-950)*scale), sy=Math.round((y+432)*scale);
            if (sx>=0 && sx<f.width() && sy>=0 && sy<f.height()) pixels[x][y]=orange(f.rgb(sx,sy));
        }
        List<Integer> starts=new ArrayList<>(), ends=new ArrayList<>();
        for (int x=0;x<64;x++) {
            boolean hit=false; for (int y=0;y<49;y++) if (pixels[x][y]) { hit=true; break; }
            if (!hit) continue;
            if (ends.isEmpty() || x-ends.get(ends.size()-1)>2) { starts.add(x); ends.add(x); }
            else ends.set(ends.size()-1,x);
        }
        if (starts.size()<1 || starts.size()>2) return -1;
        int value=0;
        for (int i=0;i<starts.size();i++) {
            int digit=identify(pixels,starts.get(i),ends.get(i));
            if (digit<0) return -1;
            value=value*10+digit;
        }
        return value<=81 ? value : -1;
    }
}
