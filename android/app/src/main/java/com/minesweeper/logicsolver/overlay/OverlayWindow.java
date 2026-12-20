package com.minesweeper.logicsolver.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.hardware.input.InputManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.minesweeper.logicsolver.R;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A non-touchable drawing window and a movable sidebar. */
@android.annotation.TargetApi(26)
final class OverlayWindow {
    static final int HINT_COLOR=0xff38bdf8, HINT_FILL_ALPHA=56;
    static final class Mark {
        final float x,y,size;
        Mark(float x,float y,float size) { this.x=x; this.y=y; this.size=size; }
    }
    interface Controls { void analyze(); void reset(); void stop(); }
    private final Context context;
    private final WindowManager manager;
    private final DrawView drawing;
    private final LinearLayout panel;
    private final TextView label, stop;
    private final WindowManager.LayoutParams panelParams;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable cancelClose=this::disarmClose;
    private boolean drawingAdded, panelAdded, closeArmed;
    private long armedAt;
    private int displayWidth, displayHeight;
    private final float windowAlpha;
    private volatile List<Mark> marks=Collections.emptyList();

    @SuppressWarnings("deprecation")
    OverlayWindow(Context context, Controls controls) {
        this.context=context; manager=(WindowManager)context.getSystemService(Context.WINDOW_SERVICE);
        float max=.8f;
        if (Build.VERSION.SDK_INT>=31) {
            InputManager input=(InputManager)context.getSystemService(Context.INPUT_SERVICE);
            if (input!=null) max=input.getMaximumObscuringOpacityForTouch();
        }
        windowAlpha=Math.min(.65f,max*.85f);
        if (windowAlpha<.1f) throw new IllegalStateException("系统不允许透明触摸窗口");
        drawing=new DrawView(context);
        WindowManager.LayoutParams paintParams=new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE |
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        paintParams.gravity=Gravity.TOP|Gravity.START; paintParams.alpha=windowAlpha;
        if (Build.VERSION.SDK_INT>=30)
            paintParams.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        manager.addView(drawing,paintParams); drawingAdded=true;

        panel=new LinearLayout(context); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(shape(0xf2193040,0xff426b84,12));
        panel.setPadding(dp(5),dp(5),dp(5),dp(5));
        panelParams=new WindowManager.LayoutParams(dp(96),WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        panelParams.gravity=Gravity.TOP|Gravity.LEFT;
        positionSidebar();

        TextView grip=button("拖动",0xff25485e); icon(grip,R.drawable.ic_overlay_move);
        grip.setContentDescription("拖动悬浮面板"); panel.addView(grip,full(dp(40)));
        grip.setOnTouchListener(new View.OnTouchListener() {
            float downX,downY; int x,y;
            public boolean onTouch(View v,MotionEvent e) {
                if (e.getActionMasked()==MotionEvent.ACTION_DOWN) {
                    disarmClose(); downX=e.getRawX(); downY=e.getRawY(); x=panelParams.x; y=panelParams.y; return true;
                }
                if (e.getActionMasked()==MotionEvent.ACTION_MOVE) {
                    DisplayMetrics d=new DisplayMetrics(); manager.getDefaultDisplay().getRealMetrics(d);
                    panelParams.x=clamp(x+Math.round(e.getRawX()-downX),0,d.widthPixels-panel.getWidth());
                    panelParams.y=clamp(y+Math.round(e.getRawY()-downY),0,d.heightPixels-panel.getHeight());
                    try { manager.updateViewLayout(panel,panelParams); } catch (RuntimeException ignored) { }
                }
                if (e.getActionMasked()==MotionEvent.ACTION_UP && Math.abs(e.getRawX()-downX)+Math.abs(e.getRawY()-downY)<dp(8))
                    v.performClick();
                return true;
            }
        });
        grip.setOnClickListener(v -> Toast.makeText(context,"按住此处拖动面板",Toast.LENGTH_SHORT).show());
        label=new TextView(context); label.setTextColor(0xffc4eaff); label.setTextSize(12);
        label.setGravity(Gravity.CENTER); label.setMaxLines(3); label.setEllipsize(TextUtils.TruncateAt.END);
        label.setPadding(dp(2),dp(4),dp(2),dp(4)); panel.addView(label,full(dp(48)));
        TextView analyze=button("推理",0xff087bb8); analyze.setContentDescription("推理安全格");
        analyze.setOnClickListener(v -> { disarmClose(); controls.analyze(); }); panel.addView(analyze,full(dp(46)));
        TextView reset=button("重置",0xff30546a); reset.setContentDescription("清除本局记录");
        reset.setOnClickListener(v -> { disarmClose(); controls.reset(); }); panel.addView(reset,full(dp(46)));
        // Keep the destructive control separated from the frequently used buttons.
        View gap=new View(context); panel.addView(gap,full(dp(15)));
        stop=button("关闭",0xffa43131); icon(stop,R.drawable.ic_overlay_power);
        stop.setContentDescription("关闭悬浮助手"); panel.addView(stop,full(dp(46)));
        stop.setOnClickListener(v -> {
            long now=SystemClock.elapsedRealtime();
            if (closeArmed && now-armedAt>=600) { disarmClose(); controls.stop(); return; }
            if (closeArmed) return;
            closeArmed=true; armedAt=now; stop.setCompoundDrawablesWithIntrinsicBounds(0,0,0,0);
            stop.setText("确认关闭"); stop.setContentDescription("再次点击确认关闭助手");
            stop.announceForAccessibility("再次点击确认关闭助手");
            main.postDelayed(cancelClose,4000);
        });
        try { manager.addView(panel,panelParams); panelAdded=true; }
        catch (RuntimeException e) { close(); throw e; }
    }
    /** Redock when the device rotates after screen capture has started. */
    @SuppressWarnings("deprecation")
    private void positionSidebar() {
        DisplayMetrics m=new DisplayMetrics(); manager.getDefaultDisplay().getRealMetrics(m);
        displayWidth=m.widthPixels; displayHeight=m.heightPixels;
        int margin=dp(4), width=dp(96), x=margin;
        if (displayWidth>=displayHeight*1.42f) {
            float scale=displayHeight/1260f, cx=displayWidth/2f-12*scale;
            int boardLeft=Math.round(cx-680*scale), left=boardLeft-2*margin;
            width=Math.max(dp(56),Math.min(dp(108),left));
        }
        panelParams.width=width;
        panelParams.x=clamp(x,0,displayWidth-width);
        panelParams.y=clamp(displayHeight/2-dp(130),0,displayHeight-dp(260));
    }
    @SuppressWarnings("deprecation")
    void onDisplayChanged() {
        DisplayMetrics m=new DisplayMetrics(); manager.getDefaultDisplay().getRealMetrics(m);
        if (m.widthPixels==displayWidth && m.heightPixels==displayHeight) return;
        disarmClose(); positionSidebar();
        if (panelAdded) try { manager.updateViewLayout(panel,panelParams); } catch (RuntimeException ignored) { }
    }
    private static int clamp(int value,int low,int high) { return Math.max(low,Math.min(Math.max(low,high),value)); }
    private int dp(int n) { return Math.round(n*context.getResources().getDisplayMetrics().density); }
    private LinearLayout.LayoutParams full(int height) { return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,height); }
    private GradientDrawable shape(int color,int border,int radius) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); d.setStroke(dp(1),border); return d;
    }
    private TextView button(String text,int color) {
        TextView v=new TextView(context); v.setText(text); v.setTextColor(Color.WHITE); v.setTextSize(14);
        v.setGravity(Gravity.CENTER); v.setPadding(dp(2),0,dp(2),0);
        v.setBackground(shape(color,0xff426b84,8)); return v;
    }
    private void icon(TextView v,int resource) {
        v.setCompoundDrawablesWithIntrinsicBounds(resource,0,0,0); v.setCompoundDrawablePadding(dp(2));
    }
    private void disarmClose() {
        main.removeCallbacks(cancelClose); closeArmed=false;
        if (stop!=null) { stop.setText("关闭"); icon(stop,R.drawable.ic_overlay_power); stop.setContentDescription("关闭悬浮助手"); }
    }
    void status(String text) {
        if (!text.contentEquals(label.getText())) { label.setText(text); label.setContentDescription(text); }
    }
    void show(List<Mark> next) {
        marks=Collections.unmodifiableList(new ArrayList<>(next)); drawing.invalidate();
    }
    List<Mark> marks() { return marks; }
    float alpha() { return windowAlpha; }
    void close() {
        main.removeCallbacks(cancelClose); marks=Collections.emptyList();
        if (panelAdded) { try { manager.removeView(panel); } catch (RuntimeException ignored) {} panelAdded=false; }
        if (drawingAdded) { try { manager.removeView(drawing); } catch (RuntimeException ignored) {} drawingAdded=false; }
    }
    private final class DrawView extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect=new RectF();
        private final int[] location=new int[2];
        DrawView(Context c) { super(c); setWillNotDraw(false); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas); getLocationOnScreen(location); canvas.save();
            canvas.translate(-location[0],-location[1]);
            for (Mark mark:marks) {
                float inset=mark.size*.08f;
                rect.set(mark.x+inset,mark.y+inset,mark.x+mark.size-inset,mark.y+mark.size-inset);
                paint.setStyle(Paint.Style.FILL); paint.setColor((HINT_FILL_ALPHA<<24)|(HINT_COLOR&0xffffff)); canvas.drawRoundRect(rect,dp(4),dp(4),paint);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(mark.size*.025f); paint.setColor(HINT_COLOR);
                canvas.drawRoundRect(rect,dp(4),dp(4),paint);
            }
            canvas.restore();
        }
    }
}
