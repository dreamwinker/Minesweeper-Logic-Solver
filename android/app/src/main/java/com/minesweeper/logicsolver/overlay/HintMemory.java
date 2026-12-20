package com.minesweeper.logicsolver.overlay;

import java.util.Arrays;

/** Retains proofs only where every feasible placement agrees. */
public final class HintMemory {
    private final BoardTracker tracker=new BoardTracker();
    private BoardVision.Observation accepted;

    public void reset() { tracker.reset(); accepted=null; }
    public boolean hasBoard() { return accepted!=null && !tracker.placements().isEmpty(); }
    public boolean hasProofs() {
        for (BoardTracker.Placement p:tracker.placements()) if (p.valid)
            for (boolean safe:p.proven) if (safe) return true;
        return false;
    }
    public void clearProofs() {
        for (BoardTracker.Placement p:tracker.placements()) Arrays.fill(p.proven,false);
    }
    public int[] snapshot() { return tracker.snapshot(); }
    /** Returns the range covering the current view's possible placements. */
    public String totalLabel(BoardVision.Observation observation,int configured) {
        if (accepted!=observation) return "";
        int low=82, high=-1;
        for (BoardTracker.Placement p:tracker.placements()) if (p.valid) {
            int lo=configured<0?p.minTotal:Math.max(configured,p.minTotal);
            int hi=configured<0?p.maxTotal:Math.min(configured,p.maxTotal);
            if (lo<=hi) { low=Math.min(low,lo); high=Math.max(high,hi); }
        }
        if (high<0) return "";
        if (low==high) return "总雷 "+low;
        return low==0?"总雷待定":"总雷 "+low+"～"+high;
    }
    public int accept(BoardVision.Observation observation) { return accept(observation,-1); }
    public int accept(BoardVision.Observation observation,int remaining) {
        // A new round often replaces many revealed cells at once. A large scroll
        // can look similar, so discard history in either case.
        if (accepted!=null && sameGeometry(accepted,observation)) {
            int revealed=0, reversed=0;
            for (int r=0;r<observation.rows.size();r++) for (int c=0;c<9;c++) {
                int before=accepted.rows.get(r).cells[c], now=observation.rows.get(r).cells[c];
                if (before>=0 || before==SafetySolver.OPEN_UNKNOWN) {
                    revealed++;
                    if (now==SafetySolver.HIDDEN || now==SafetySolver.FLAG) reversed++;
                }
            }
            if (reversed>=2 && reversed*3>=revealed) reset();
        }
        int first=tracker.update(observation,remaining);
        accepted=tracker.placements().isEmpty()?null:observation;
        return first;
    }
    /** Solve each possible placement with its recorded total-mine interval. */
    public SafetySolver.Result infer(int total) {
        long deadline=System.nanoTime()+450_000_000L;
        boolean found=false;
        for (BoardTracker.Placement p:tracker.placements()) {
            if (!p.valid) continue;
            int lo=total<0?p.minTotal:Math.max(total,p.minTotal);
            int hi=total<0?p.maxTotal:Math.min(total,p.maxTotal);
            SafetySolver.Result result=SafetySolver.solveRange(p.board,lo,hi);
            if (result.searchLimited || System.nanoTime()>deadline) {
                clearProofs();
                return new SafetySolver.Result(new boolean[81],false,true,"搜索范围过大，暂不新增提示");
            }
            if (!result.complete) { p.valid=false; Arrays.fill(p.proven,false); continue; }
            found=true;
            for (int i=0;i<81;i++) p.proven[i]|=result.safe[i];
        }
        if (!found) {
            clearProofs();
            return new SafetySolver.Result(new boolean[81],false,"线索或总雷数矛盾，请重置");
        }
        return new SafetySolver.Result(new boolean[81],true,"推理完成");
    }
    /** For a uniquely placed board, retain the result of a direct solver call. */
    public void remember(SafetySolver.Result result) {
        if (!result.complete || tracker.placements().size()!=1) return;
        BoardTracker.Placement p=tracker.placements().get(0);
        for (int i=0;i<81;i++) p.proven[i]|=result.safe[i];
    }
    /** Project only confirmed hidden cells; scrolling hides hints until the view settles. */
    public boolean[] visible(BoardVision.Observation observation) {
        boolean[] visible=new boolean[observation.rows.size()*9];
        if (!hasBoard() || !sameGeometry(accepted,observation)) return visible;
        for (int r=0;r<observation.rows.size();r++) for (int c=0;c<9;c++) {
            int before=accepted.rows.get(r).cells[c], now=observation.rows.get(r).cells[c];
            if ((before>=0 && now!=before) || (before==SafetySolver.OPEN_UNKNOWN && now<0 && now!=SafetySolver.OPEN_UNKNOWN))
                return visible;
        }
        for (int r=0;r<observation.rows.size();r++) for (int c=0;c<9;c++) {
            if (observation.rows.get(r).cells[c]!=SafetySolver.HIDDEN) continue;
            boolean safe=true, any=false;
            for (BoardTracker.Placement p:tracker.placements()) if (p.valid) {
                any=true; if (!p.proven[(p.first+r)*9+c]) { safe=false; break; }
            }
            visible[r*9+c]=any && safe;
        }
        return visible;
    }
    private static boolean sameGeometry(BoardVision.Observation a,BoardVision.Observation b) {
        if (a.rows.size()!=b.rows.size()) return false;
        for (int r=0;r<a.rows.size();r++) {
            BoardVision.Row x=a.rows.get(r), y=b.rows.get(r); float tolerance=x.pitch*.025f;
            if (Math.abs(x.x-y.x)>tolerance || Math.abs(x.y-y.y)>tolerance || Math.abs(x.pitch-y.pitch)>tolerance) return false;
        }
        return true;
    }
}
