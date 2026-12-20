package com.minesweeper.logicsolver.overlay;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Tracks possible global placements of the visible rows. Ambiguous positions remain separate. */
public final class BoardTracker {
    private static final int MAX_STATES=48;
    static final class Placement {
        final int[] board=new int[81];
        final boolean[] proven=new boolean[81];
        final int first;
        boolean anchored, valid=true;
        int minTotal=0, maxTotal=81;
        Placement(int first) { this.first=first; Arrays.fill(board,SafetySolver.UNSEEN); }
        Placement(Placement source,int first) {
            this(first); System.arraycopy(source.board,0,board,0,81);
            System.arraycopy(source.proven,0,proven,0,81);
            minTotal=source.minTotal; maxTotal=source.maxTotal; valid=source.valid;
        }
    }
    private final List<Placement> states=new ArrayList<>();
    private int generation;
    public BoardTracker() { reset(); }
    public void reset() { states.clear(); generation++; }
    public int generation() { return generation; }
    List<Placement> placements() { return states; }
    public boolean canStartAt(int row) {
        for (Placement p:states) if (p.first==row) return true;
        return false;
    }
    private static boolean open(int v) { return v>=0 || v==SafetySolver.OPEN_UNKNOWN; }
    private static boolean conflict(int old,int now) {
        if (!open(old) || now==SafetySolver.UNSEEN) return false;
        return !open(now) || (old>=0 && now>=0 && old!=now);
    }
    private static int matches(Placement old,BoardVision.Observation obs,int first) {
        int matches=0;
        for (int r=0;r<obs.rows.size();r++) for (int c=0;c<9;c++) {
            int before=old.board[(first+r)*9+c], now=obs.rows.get(r).cells[c];
            if (conflict(before,now)) return -1;
            if (before>=0 && now==before) matches++;
        }
        return matches;
    }
    private static boolean merge(Placement p,BoardVision.Observation obs,int remaining) {
        p.anchored=obs.firstRow>=0;
        for (int r=0;r<obs.rows.size();r++) for (int c=0;c<9;c++) {
            int i=(p.first+r)*9+c, now=obs.rows.get(r).cells[c], old=p.board[i];
            if (now==SafetySolver.UNSEEN) {
                if (!open(old)) p.board[i]=SafetySolver.UNSEEN;
            } else if (!(now==SafetySolver.OPEN_UNKNOWN && old>=0)) p.board[i]=now;
            if (open(p.board[i]) || p.board[i]==SafetySolver.FLAG) p.proven[i]=false;
        }
        int flags=0, unknownFlags=0, variables=0;
        for (int i=0;i<81;i++) {
            int v=p.board[i], row=i/9-p.first;
            boolean variable=v==SafetySolver.FLAG || v==SafetySolver.HIDDEN || v==SafetySolver.UNSEEN;
            if (variable) variables++;
            if (row>=0 && row<obs.rows.size()) {
                int now=obs.rows.get(row).cells[i%9];
                if (now==SafetySolver.FLAG) flags++;
                else if (now==SafetySolver.UNSEEN && variable) unknownFlags++;
            } else if (variable) {
                // A flag can change between captured frames, even outside the view.
                unknownFlags++;
            }
        }
        if (remaining>=0) {
            // The displayed count decreases when flags are placed. Flags can be wrong.
            p.minTotal=Math.max(p.minTotal,remaining+flags);
            p.maxTotal=Math.min(p.maxTotal,remaining+flags+unknownFlags);
        }
        p.maxTotal=Math.min(p.maxTotal,variables);
        return p.minTotal<=p.maxTotal;
    }
    private static void add(List<Placement> next,Placement p) {
        for (Placement q:next) if (p.first==q.first && p.minTotal==q.minTotal && p.maxTotal==q.maxTotal
                && Arrays.equals(p.board,q.board)) {
            // Either history suffices to prove a cell for the same board and bounds.
            for (int i=0;i<81;i++) q.proven[i]|=p.proven[i];
            q.valid|=p.valid;
            return;
        }
        next.add(p);
    }
    private static List<Placement> seed(BoardVision.Observation obs,int remaining) {
        List<Placement> next=new ArrayList<>();
        int n=obs.rows.size(), lo=obs.firstRow<0?0:obs.firstRow, hi=obs.firstRow<0?9-n:obs.firstRow;
        for (int first=lo;first<=hi && first+n<=9;first++) {
            Placement p=new Placement(first); if (merge(p,obs,remaining)) add(next,p);
        }
        return next;
    }
    /** A conflicting view starts a fresh record. Unmatched views also discard old history. */
    public int update(BoardVision.Observation obs) { return update(obs,-1); }
    public int update(BoardVision.Observation obs,int remaining) {
        int n=obs.rows.size();
        if (n<1 || n>9 || obs.firstRow>9-n) return -1;
        List<Placement> next=new ArrayList<>();
        int lo=obs.firstRow<0?0:obs.firstRow, hi=obs.firstRow<0?9-n:obs.firstRow;
        for (Placement old:states) for (int first=lo;first<=hi;first++) {
            int matches=matches(old,obs,first);
            if (matches<0) continue;
            // A known edge establishes the row. Otherwise require matching clues to
            // retain history; an unmatched view is treated as a fresh possibility.
            Placement p=(old.anchored && obs.firstRow>=0) || matches>=2
                    ? new Placement(old,first) : new Placement(first);
            if (merge(p,obs,remaining)) add(next,p);
            if (next.size()>MAX_STATES) break;
        }
        if (next.isEmpty() || next.size()>MAX_STATES) {
            reset(); next=seed(obs,remaining);
            if (next.isEmpty() && remaining>=0) next=seed(obs,-1);
        }
        states.clear(); states.addAll(next);
        return uniqueFirst();
    }
    private int uniqueFirst() {
        if (states.isEmpty()) return -1;
        int first=states.get(0).first;
        for (Placement p:states) if (p.first!=first) return -1;
        return first;
    }
    public int[] snapshot() {
        return states.size()==1?states.get(0).board.clone():unknown();
    }
    private static int[] unknown() { int[] a=new int[81]; Arrays.fill(a,SafetySolver.UNSEEN); return a; }
}
