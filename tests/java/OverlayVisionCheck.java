import com.minesweeper.logicsolver.overlay.BoardVision;
import com.minesweeper.logicsolver.overlay.BoardTracker;
import com.minesweeper.logicsolver.overlay.MineCounter;
import com.minesweeper.logicsolver.overlay.HintMemory;
import com.minesweeper.logicsolver.overlay.SafetySolver;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/** Desktop smoke test. Pass digits.txt followed by screenshot paths. */
public class OverlayVisionCheck {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    private static int clue(int mines, int cell) {
        int n=0;
        for (int j=0;j<9;j++) if (j!=cell && Math.abs(j/3-cell/3)<=1 && Math.abs(j%3-cell%3)<=1 && (mines&(1<<j))!=0) n++;
        return n;
    }
    private static int bigIndex(int cell) { return (cell/3+3)*9+cell%3+3; }
    private static void bruteForce() {
        java.util.Random random=new java.util.Random(721);
        for (int trial=0;trial<500;trial++) {
            int actual=random.nextInt(512), total=random.nextBoolean()?Integer.bitCount(actual):-1;
            int[] board=new int[81]; Arrays.fill(board,SafetySolver.OPEN_UNKNOWN);
            for (int c=0;c<9;c++) {
                int i=bigIndex(c);
                if ((actual&(1<<c))!=0 || random.nextBoolean()) board[i]=random.nextBoolean()?SafetySolver.HIDDEN:SafetySolver.FLAG;
                else board[i]=clue(actual,c);
            }
            SafetySolver.Result result=SafetySolver.solve(board,total); check(result.complete,"search completed");
            int possible=0, union=0;
            for (int m=0;m<512;m++) {
                if (total>=0 && Integer.bitCount(m)!=total) continue;
                boolean valid=true;
                for (int c=0;c<9;c++) {
                    int v=board[bigIndex(c)];
                    if (v>=0 && (((m&(1<<c))!=0) || clue(m,c)!=v)) { valid=false; break; }
                }
                if (valid) { possible++; union|=m; }
            }
            check(possible>0,"reference solution exists");
            for (int c=0;c<9;c++) if (board[bigIndex(c)]==SafetySolver.HIDDEN)
                check(result.safe[bigIndex(c)]==((union&(1<<c))==0),"brute force mismatch "+trial+"/"+c);
            int count=Integer.bitCount(actual), low=random.nextInt(count+1), high=count+random.nextInt(10-count);
            result=SafetySolver.solveRange(board,low,high); check(result.complete,"range search completed");
            union=0;
            for (int m=0;m<512;m++) {
                if (Integer.bitCount(m)<low || Integer.bitCount(m)>high) continue;
                boolean valid=true;
                for (int c=0;c<9;c++) {
                    int v=board[bigIndex(c)];
                    if (v>=0 && (((m&(1<<c))!=0) || clue(m,c)!=v)) { valid=false; break; }
                }
                if (valid) union|=m;
            }
            for (int c=0;c<9;c++) if (board[bigIndex(c)]==SafetySolver.HIDDEN)
                check(result.safe[bigIndex(c)]==((union&(1<<c))==0),"range mismatch "+trial+"/"+c);
        }
    }
    private static final Map<String,String[]> EXPECTED=new HashMap<>();
    static {
        EXPECTED.put("Screenshot_20261220_163311.jpg",new String[]{"01.......","022......","01.....2.","0111....."});
        EXPECTED.put("Screenshot_20261220_163320.jpg",new String[]{"01.....2.","0111.....","0001.....","0001....."});
        EXPECTED.put("Screenshot_20261220_163324.jpg",new String[]{"0001.....","0001221..","1100001..",".100001.."});
        EXPECTED.put("Screenshot_20261201_224029.jpg",new String[]{"112111F21","001F234..","0012..F..","0001.322."});
    }
    private static String encode(int[] cells) {
        StringBuilder s=new StringBuilder();
        for (int c:cells) s.append(c==SafetySolver.HIDDEN?'.':c==SafetySolver.FLAG?'F':c==SafetySolver.OPEN_UNKNOWN?'?':c>=0?(char)('0'+c):'_');
        return s.toString();
    }
    public static void main(String[] args) throws Exception {
        bruteForce();
        int[] board = new int[81]; Arrays.fill(board, SafetySolver.HIDDEN);
        board[0] = 0;
        SafetySolver.Result r = SafetySolver.solve(board, -1);
        check(r.complete && r.safe[1] && r.safe[9] && r.safe[10] && !r.safe[2], "local zero");
        board[0] = 4;
        check(!SafetySolver.solve(board, -1).complete, "contradiction");
        Arrays.fill(board, SafetySolver.HIDDEN); board[0] = SafetySolver.FLAG; board[1] = 1;
        r = SafetySolver.solve(board, -1);
        check(r.complete && !r.safe[0], "flag must not be promoted to a confirmed mine");
        Arrays.fill(board, SafetySolver.UNSEEN); board[0] = SafetySolver.OPEN_UNKNOWN; board[1] = SafetySolver.HIDDEN;
        r = SafetySolver.solve(board, 0);
        check(r.complete && r.safe[1], "unread open clue is safe");
        if (args.length < 2) { System.out.println("Solver checks passed (including 500 brute-force cases)."); return; }
        BoardVision vision = new BoardVision(new FileInputStream(args[0]));
        MineCounter counter=new MineCounter(new FileInputStream(new File(new File(args[0]).getParentFile(),"counter.txt")));
        BoardTracker tracker=new BoardTracker();
        for (int i = 1; i < args.length; i++) {
            BufferedImage img = ImageIO.read(new File(args[i]));
            BoardVision.Frame frame = new BoardVision.Frame() {
                public int width() { return img.getWidth(); }
                public int height() { return img.getHeight(); }
                public int rgb(int x, int y) { return img.getRGB(x,y); }
            };
            String name=new File(args[i]).getName();
            int expectedCounter=name.equals("Screenshot_20261220_194621.jpg") || name.equals("Screenshot_20261201_224029.jpg")
                    ? 4 : name.equals("Screenshot_20261220_184400.jpg") ? 1 : 10;
            check(counter.read(frame)==expectedCounter,"counter: "+name+" got "+counter.read(frame));
            // These older captures are used only to verify the counter artwork.
            if (name.equals("Screenshot_20261220_184400.jpg") || name.equals("Screenshot_20261220_192157.jpg")
                    || name.equals("Screenshot_20261220_193959.jpg")) {
                System.out.println(name+" counter="+expectedCounter); continue;
            }
            check(vision.scenePresent(frame),"scene not detected: "+args[i]);
            BoardVision.Observation obs = vision.inspect(frame);
            check(obs != null, "grid not found: " + args[i]);
            if (name.equals("Screenshot_20261220_194458.jpg")) {
                BoardVision.Frame sidebar=new BoardVision.Frame() {
                    public int width() { return frame.width(); }
                    public int height() { return frame.height(); }
                    public int rgb(int x,int y) {
                        return x>=2068 && x<=2370 && y>=260 && y<=1010 ? 0xff1a3027 : frame.rgb(x,y);
                    }
                };
                check(vision.scenePresent(sidebar),"sidebar must not hide the scene");
                check(vision.inspect(sidebar)!=null,"sidebar must not hide the grid");
            }
            HintMemory partial=new HintMemory(); partial.accept(new BoardVision.Observation(
                    obs.rows,-1),counter.read(frame));
            SafetySolver.Result partialResult=partial.infer(-1);
            check(partialResult.complete,"partial inference: "+name+" "+partialResult.status);
            int partialSafe=0; for (boolean b:partial.visible(new BoardVision.Observation(obs.rows,-1))) if (b) partialSafe++;
            System.out.println("  unanchored safe="+partialSafe);
            if (name.equals("Screenshot_20261220_194458.jpg")) {
                boolean[] hints=partial.visible(new BoardVision.Observation(obs.rows,-1));
                for (int c:new int[]{0,3,5,6,8}) check(hints[9+c],"middle-view safe column "+(c+1));
                check(!hints[3*9+4],"middle-view mine must not be green");
            }
            if (name.equals("Screenshot_20261220_194621.jpg")) {
                BoardVision.Row row=obs.rows.get(0);
                check(Math.abs(row.x-805)<6 && Math.abs(row.pitch-147)<3,
                        "event grid position: x="+row.x+" pitch="+row.pitch+" y="+row.y);
                check(Math.abs(row.y-267)<6,"event grid row position: "+row.y);
                check(row.cells[1]==SafetySolver.HIDDEN && row.cells[2]==2
                        && row.cells[3]==1 && row.cells[4]==1,
                        "event first row: "+encode(row.cells));
                check(obs.rows.get(1).cells[1]==SafetySolver.HIDDEN
                        && obs.rows.get(2).cells[1]==SafetySolver.HIDDEN,
                        "event hidden column");
            }
            String[] expected=EXPECTED.get(name);
            if (expected!=null) {
                check(obs.rows.size()==expected.length,"row count: "+name);
                for (int row=0;row<expected.length;row++) check(encode(obs.rows.get(row).cells).equals(expected[row]),"recognition: "+name+" row "+row+" "+encode(obs.rows.get(row).cells));
            }
            int first=tracker.update(obs);
            System.out.println(name+" edge="+obs.firstRow+" tracked="+first);
            if (name.equals("Screenshot_20261220_163311.jpg")) check(first==0,"top anchor");
            if (name.equals("Screenshot_20261220_163320.jpg")) check(tracker.canStartAt(2),"overlap placement");
            if (name.equals("Screenshot_20261220_163324.jpg")) check(first==5,"bottom anchor");
            for (int n=0;n<5;n++) vision.inspect(frame);
            long[] times=new long[20];
            for (int n=0;n<times.length;n++) { long t=System.nanoTime(); vision.inspect(frame); times[n]=System.nanoTime()-t; }
            Arrays.sort(times);
            System.out.printf("  desktop vision p50=%.1f ms p95=%.1f ms%n",times[10]/1e6,times[18]/1e6);
            int[] snapshot=tracker.snapshot();
            long[] solveTimes=new long[20]; SafetySolver.Result solved=null;
            for (int n=0;n<solveTimes.length;n++) { long t=System.nanoTime(); solved=SafetySolver.solve(snapshot,-1); solveTimes[n]=System.nanoTime()-t; }
            Arrays.sort(solveTimes);
            int safe=0; for (boolean value:solved.safe) if (value) safe++;
            System.out.printf("  desktop solve p50=%.1f ms p95=%.1f ms complete=%s safe=%d%n",
                    solveTimes[10]/1e6,solveTimes[18]/1e6,solved.complete,safe);
        }
        System.out.println("Overlay checks passed (including 500 brute-force cases).");
    }
}
