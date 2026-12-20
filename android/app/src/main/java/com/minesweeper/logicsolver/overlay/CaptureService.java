package com.minesweeper.logicsolver.overlay;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.WindowManager;
import android.widget.Toast;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Captures the authorized display and draws hints. No input injection is performed. */
public final class CaptureService extends Service implements OverlayWindow.Controls, DisplayManager.DisplayListener {
    static final String START="start", STOP="stop", RESULT_CODE="result", DATA="data", TOTAL="total", MANUAL="manual";
    static final int DEFAULT_TOTAL=10;
    private static final String CHANNEL="mine_overlay";
    private final Handler main=new Handler(Looper.getMainLooper());
    private HandlerThread thread;
    private Handler worker;
    private volatile OverlayWindow overlay;
    private DisplayManager displays;
    private MediaProjection projection;
    private VirtualDisplay virtualDisplay;
    private ImageReader reader;
    private Image latest;
    private BoardVision vision;
    private MineCounter counter;
    private final HintMemory hints=new HintMemory();
    private volatile boolean destroyed;
    private boolean started, manual, waitingForScene;
    private int total=DEFAULT_TOTAL, captureWidth, captureHeight, density, rotation;
    private BoardVision.Observation candidate;
    private int candidateRemaining=-1;
    private volatile int revision;
    private long lastFrame, lastBoardSeen;

    @Override public void onCreate() {
        super.onCreate(); thread=new HandlerThread("mine-vision"); thread.start(); worker=new Handler(thread.getLooper());
        displays=(DisplayManager)getSystemService(DISPLAY_SERVICE);
    }
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public int onStartCommand(Intent intent,int flags,int id) {
        if (intent == null || STOP.equals(intent.getAction())) { stopSelf(); return START_NOT_STICKY; }
        if (!START.equals(intent.getAction()) || started) return START_NOT_STICKY;
        if (Build.VERSION.SDK_INT < 26 || !Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        Intent data=intent.getParcelableExtra(DATA);
        if (data == null) { stopSelf(); return START_NOT_STICKY; }
        total=intent.getIntExtra(TOTAL,DEFAULT_TOTAL);
        manual=intent.getBooleanExtra(MANUAL,false);
        try {
            startForeground(83,notification()); started=true;
            vision=new BoardVision(getAssets().open("minehelper/digits.txt"));
            counter=new MineCounter(getAssets().open("minehelper/counter.txt"));
            overlay=new OverlayWindow(this,this);
            overlay.status(manual?"等待推理":"等待棋盘");
            displays.registerDisplayListener(this,main);
            DisplayMetrics metrics=metrics(); int rot=rotation();
            int result=intent.getIntExtra(RESULT_CODE,0);
            worker.post(() -> open(result,data,metrics.widthPixels,metrics.heightPixels,metrics.densityDpi,rot));
        } catch (Exception e) { fail("无法启动悬浮提示"); }
        return START_NOT_STICKY;
    }
    @android.annotation.TargetApi(26) private Notification notification() {
        NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"实时屏幕推理",NotificationManager.IMPORTANCE_LOW));
        Intent stop=new Intent(this,CaptureService.class).setAction(STOP);
        PendingIntent action=PendingIntent.getService(this,0,stop,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("实时屏幕推理运行中").setContentText("可在侧边面板关闭助手")
                .setOngoing(true).addAction(new Notification.Action.Builder(null,"停止",action).build()).build();
    }
    @SuppressWarnings("deprecation") private DisplayMetrics metrics() {
        DisplayMetrics m=new DisplayMetrics();
        ((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(m); return m;
    }
    @SuppressWarnings("deprecation") private int rotation() {
        return ((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRotation();
    }
    private void open(int result,Intent data,int w,int h,int dpi,int rot) {
        if (destroyed) return;
        try {
            MediaProjectionManager pm=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
            projection=pm.getMediaProjection(result,data);
            if (projection == null) throw new IllegalStateException("No projection");
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { if (!destroyed) main.post(() -> stopSelf()); }
            },worker);
            captureWidth=w; captureHeight=h; density=dpi; rotation=rot;
            reader=newReader(w,h);
            virtualDisplay=projection.createVirtualDisplay("Mine hints",w,h,dpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,worker);
            if (virtualDisplay == null) throw new IllegalStateException("No display");
        } catch (Exception e) { main.post(() -> fail("屏幕捕获不可用")); }
    }
    private ImageReader newReader(int w,int h) {
        ImageReader r=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,3);
        r.setOnImageAvailableListener(this::onImage,worker); return r;
    }
    @Override public void onDisplayAdded(int id) {}
    @Override public void onDisplayRemoved(int id) {}
    @Override public void onDisplayChanged(int id) {
        if (id != Display.DEFAULT_DISPLAY || destroyed) return;
        if (overlay!=null) overlay.onDisplayChanged();
        DisplayMetrics m=metrics(); int rot=rotation();
        worker.post(() -> resize(m.widthPixels,m.heightPixels,m.densityDpi,rot));
    }
    private void resize(int w,int h,int dpi,int rot) {
        if (destroyed || virtualDisplay == null || (w==captureWidth && h==captureHeight && rot==rotation && dpi==density)) return;
        invalidateState(true);
        try {
            if (latest!=null) { latest.close(); latest=null; }
            ImageReader old=reader, next=newReader(w,h);
            virtualDisplay.resize(w,h,dpi); virtualDisplay.setSurface(next.getSurface());
            reader=next; captureWidth=w; captureHeight=h; density=dpi; rotation=rot;
            if (old != null) old.close();
        } catch (RuntimeException e) { main.post(() -> fail("屏幕尺寸变化，请重新启动提示")); }
    }
    private static final class Pixels implements BoardVision.Frame {
        final int width,height,rowStride,pixelStride,base;
        final ByteBuffer buffer;
        Pixels(Image image) {
            width=image.getWidth(); height=image.getHeight(); Image.Plane p=image.getPlanes()[0];
            rowStride=p.getRowStride(); pixelStride=p.getPixelStride(); buffer=p.getBuffer(); base=buffer.position();
        }
        public int width() { return width; }
        public int height() { return height; }
        public int rgb(int x,int y) {
            int at=base+y*rowStride+x*pixelStride;
            if (at < 0 || at+2 >= buffer.limit()) return 0;
            return ((buffer.get(at)&255)<<16)|((buffer.get(at+1)&255)<<8)|(buffer.get(at+2)&255);
        }
    }
    /** Compensates for our translucent fill when a device includes overlays in capture. */
    private static final class CleanPixels implements BoardVision.Frame {
        final Pixels source; final List<OverlayWindow.Mark> marks; final float alpha;
        CleanPixels(Pixels source,List<OverlayWindow.Mark> marks,float windowAlpha) {
            this.source=source; this.marks=marks; this.alpha=windowAlpha*OverlayWindow.HINT_FILL_ALPHA/255f;
        }
        public int width() { return source.width(); }
        public int height() { return source.height(); }
        private int undo(int value,int tint) { return Math.max(0,Math.min(255,Math.round((value-alpha*tint)/(1-alpha)))); }
        public int rgb(int x,int y) {
            int p=source.rgb(x,y);
            for (OverlayWindow.Mark m:marks) if (x>m.x+m.size*.13f && x<m.x+m.size*.87f &&
                    y>m.y+m.size*.13f && y<m.y+m.size*.87f) {
                int tint=OverlayWindow.HINT_COLOR;
                return (undo((p>>16)&255,(tint>>16)&255)<<16)|(undo((p>>8)&255,(tint>>8)&255)<<8)|undo(p&255,tint&255);
            }
            return p;
        }
    }
    private boolean overlayCaptured(Pixels p,List<OverlayWindow.Mark> marks) {
        if (marks.isEmpty()) return false;
        int hits=0, probes=0;
        for (OverlayWindow.Mark m:marks) {
            int x=Math.round(m.x+m.size*.5f), y=Math.round(m.y+m.size*.08f); boolean hit=false;
            for (int dy=-3;dy<=3;dy++) if (x>=0 && x<p.width && y+dy>=0 && y+dy<p.height) {
                int c=p.rgb(x,y+dy), r=(c>>16)&255, g=(c>>8)&255, b=c&255;
                if (b>130 && b>r+40 && g>r+25 && b>g+15) { hit=true; break; }
            }
            probes++; if (hit) hits++;
            if (probes>=5) break;
        }
        return hits*2>=probes && hits>0;
    }
    private void onImage(ImageReader source) {
        Image image=null;
        try {
            image=source.acquireLatestImage();
            if (image == null || source != reader || destroyed) return;
            if (latest!=null) latest.close();
            latest=image; image=null;
            long now=SystemClock.elapsedRealtime();
            if (now-lastFrame<220) return; lastFrame=now;
            Pixels pixels=new Pixels(latest);
            if (!vision.scenePresent(pixels)) {
                if (!waitingForScene) { waitingForScene=true; invalidateState(true); postStatus("等待棋盘"); }
                return;
            }
            waitingForScene=false;
            if (manual) {
                if (candidate != null || hints.hasBoard()) observe(inspect(latest),counter.read(pixels));
                return;
            }
            observe(inspect(latest),counter.read(pixels));
        } catch (RuntimeException e) { invalidateState(true); postStatus("识别失败"); }
        finally { if (image != null) image.close(); }
    }
    /** Update existing hints immediately, then commit the new view after it settles. */
    private void observe(BoardVision.Observation obs,int remaining) {
        if (obs==null) {
            if (candidate!=null) { candidate=null; revision++; postClear(); postStatus("定位中"); }
            if (lastBoardSeen>0 && SystemClock.elapsedRealtime()-lastBoardSeen>1500) {
                invalidateState(true); postStatus("等待棋盘");
            }
            return;
        }
        lastBoardSeen=SystemClock.elapsedRealtime();
        if (same(candidate,obs) && candidateRemaining==remaining) return;
        candidate=obs; candidateRemaining=remaining; int ticket=++revision;
        publish(ticket,obs,0,"定位中");
        worker.postDelayed(() -> confirm(ticket,obs,remaining,!manual,0),350);
    }
    private BoardVision.Observation inspect(Image image) {
        Pixels pixels=new Pixels(image); BoardVision.Frame frame=pixels;
        OverlayWindow current=overlay;
        if (current != null) {
            List<OverlayWindow.Mark> marks=current.marks();
            if (overlayCaptured(pixels,marks)) frame=new CleanPixels(pixels,marks,current.alpha());
        }
        return vision.inspect(frame);
    }
    @Override public void analyze() {
        if (destroyed) return;
        long requested=SystemClock.elapsedRealtimeNanos();
        worker.post(() -> {
            if (destroyed || latest==null) { postStatus("等待画面"); return; }
            try {
                BoardVision.Observation obs=inspect(latest);
                if (obs==null) { postClear(); postStatus("等待棋盘"); return; }
                int remaining=counter.read(new Pixels(latest));
                lastBoardSeen=SystemClock.elapsedRealtime();
                candidate=obs; candidateRemaining=remaining; int ticket=++revision;
                publish(ticket,obs,0,"定位中");
                confirm(ticket,obs,remaining,true,requested);
            } catch (RuntimeException e) { invalidateState(true); postStatus("识别失败"); }
        });
    }
    private static boolean same(BoardVision.Observation a,BoardVision.Observation b) {
        if (a == null || b == null || a.firstRow != b.firstRow || a.rows.size()!=b.rows.size()) return false;
        for (int r=0;r<a.rows.size();r++) {
            BoardVision.Row x=a.rows.get(r), y=b.rows.get(r);
            if (Math.abs(x.x-y.x)>x.pitch*.025f || Math.abs(x.y-y.y)>x.pitch*.025f ||
                    !Arrays.equals(x.cells,y.cells)) return false;
        }
        return true;
    }
    private void confirm(int ticket,BoardVision.Observation obs,int remaining,boolean solve,long requested) {
        if (destroyed || ticket != revision) return;
        hints.accept(obs,remaining);
        if (!hints.hasBoard()) { postClear(); postStatus("等待棋盘"); return; }
        SafetySolver.Result result=solve ? hints.infer(total) : null;
        // Search can take time. Discard results if a newer captured frame has changed.
        Image fresh=null;
        try {
            if (reader!=null) fresh=reader.acquireLatestImage();
            if (fresh!=null) {
                if (latest!=null) latest.close();
                latest=fresh; fresh=null;
            }
            if (latest!=null) {
                BoardVision.Observation checked=inspect(latest);
                int checkedRemaining=counter.read(new Pixels(latest));
                if (!same(obs,checked) || checkedRemaining!=remaining) {
                    candidate=null; revision++;
                    if (checked==null) { postClear(); postStatus("定位中"); }
                    else observe(checked,checkedRemaining);
                    return;
                }
            }
        } catch (RuntimeException e) { invalidateState(true); postStatus("识别失败"); return; }
        finally { if (fresh!=null) fresh.close(); }
        publish(ticket,obs,requested,result!=null && !result.complete ? result.status : solve?"暂无安全格":"等待识别");
    }
    private void publish(int ticket,BoardVision.Observation obs,long requested,String emptyMessage) {
        boolean[] visible=hints.visible(obs);
        List<OverlayWindow.Mark> marks=new ArrayList<>();
        for (int r=0;r<obs.rows.size();r++) {
            BoardVision.Row row=obs.rows.get(r);
            for (int c=0;c<9;c++) if (visible[r*9+c])
                marks.add(new OverlayWindow.Mark(row.x+c*row.pitch,row.y,row.pitch));
        }
        String message=marks.isEmpty()?emptyMessage:"安全 "+marks.size()+" 格";
        String totalText=hints.totalLabel(obs,total);
        main.post(() -> {
            if (!destroyed && ticket==revision && overlay!=null) {
                overlay.show(marks);
                String timing=requested>0 ? " · "+((SystemClock.elapsedRealtimeNanos()-requested)/1_000_000)+"ms" : "";
                overlay.status(message+timing+(totalText.isEmpty()?"":"\n"+totalText));
            }
        });
    }
    private void postClear() { main.post(() -> { if (overlay!=null) overlay.show(Collections.emptyList()); }); }
    private void postStatus(String s) { main.post(() -> { if (overlay!=null) overlay.status(s); }); }
    private void invalidateState(boolean reset) {
        candidate=null; lastBoardSeen=0; revision++; if (reset) hints.reset(); postClear();
    }
    @Override public void reset() {
        worker.post(() -> { invalidateState(true); postStatus("已重置"); });
    }
    @Override public void stop() { stopSelf(); }
    private void fail(String message) {
        if (destroyed) return;
        Toast.makeText(this,message,Toast.LENGTH_LONG).show(); stopSelf();
    }
    @Override public void onDestroy() {
        destroyed=true;
        try { displays.unregisterDisplayListener(this); } catch (RuntimeException ignored) {}
        if (overlay!=null) { overlay.close(); overlay=null; }
        if (worker!=null) worker.post(() -> {
            if (virtualDisplay!=null) { virtualDisplay.release(); virtualDisplay=null; }
            if (latest!=null) { latest.close(); latest=null; }
            if (reader!=null) { reader.close(); reader=null; }
            if (projection!=null) { projection.stop(); projection=null; }
            thread.quitSafely();
        });
        super.onDestroy();
    }
}
