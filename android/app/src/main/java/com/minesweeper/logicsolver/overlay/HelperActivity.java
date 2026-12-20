package com.minesweeper.logicsolver.overlay;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Permission and session controls for live screen reasoning. */
public final class HelperActivity extends Activity {
    private static final int OVERLAY=40, CAPTURE=41;
    private static final int INK=0xff19384d, MUTED=0xff526d80, BLUE=0xff087bb8;
    private static final int PAGE=0xfff0f7fc, BORDER=0xffd6e6f1;
    private Button permission, start;
    private TextView permissionInfo, startInfo;

    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int color,int border,int radius) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if (border!=0) d.setStroke(dp(1),border);
        return d;
    }
    private GradientDrawable gradient(int a,int b,int radius) {
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});
        d.setCornerRadius(dp(radius)); return d;
    }
    private TextView text(String s,int size,int color,boolean bold) {
        TextView v=new TextView(this); v.setText(s); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return v;
    }
    private LinearLayout.LayoutParams full(int height,int top) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                height<0?height:dp(height)); p.topMargin=dp(top); return p;
    }
    private LinearLayout column() {
        LinearLayout v=new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); return v;
    }
    private Button button(String name) {
        Button b=new Button(this); b.setText(name); b.setTextSize(15); b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT,Typeface.BOLD); b.setStateListAnimator(null);
        b.setBackgroundTintList(null); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setPadding(dp(10),0,dp(10),0); return b;
    }
    private void styleButton(Button b,boolean enabled) {
        GradientDrawable d=enabled?gradient(BLUE,0xff159bd6,11):shape(0xffe5eff6,0xffd2e3ef,11);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),d,null));
        b.setTextColor(enabled?Color.WHITE:0xff506e82); b.setEnabled(enabled);
    }
    private LinearLayout card(int color,int border,int radius) {
        LinearLayout c=column(); c.setBackground(shape(color,border,radius));
        c.setPadding(dp(14),dp(13),dp(14),dp(14)); return c;
    }
    private TextView step(LinearLayout body,String number,String title,String info,Button action) {
        LinearLayout c=card(Color.WHITE,BORDER,17), row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge=text(number,15,0xff076795,true); badge.setGravity(Gravity.CENTER);
        badge.setBackground(shape(0xffdcefff,0,11)); row.addView(badge,dp(36),dp(36));
        LinearLayout words=column(); words.setPadding(dp(11),0,0,0);
        words.addView(text(title,16,INK,true)); TextView detail=text(info,12,MUTED,false);
        detail.setPadding(0,dp(3),0,0); words.addView(detail);
        row.addView(words,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1));
        c.addView(row); c.addView(action,full(42,12)); body.addView(c,full(-2,12)); return detail;
    }
    private void hero(LinearLayout root) {
        FrameLayout hero=new FrameLayout(this);
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff086da5,0xff087eb8,0xff209bd0});
        float r=dp(28); bg.setCornerRadii(new float[]{0,0,0,0,r,r,r,r}); hero.setBackground(bg);
        LinearLayout copy=column();
        TextView badge=text("●  屏幕辅助",11,0xffdcf5ff,true); badge.setGravity(Gravity.CENTER);
        badge.setBackground(shape(0x33ffffff,0x55ffffff,20)); badge.setPadding(dp(9),dp(4),dp(9),dp(4));
        copy.addView(badge,LinearLayout.LayoutParams.WRAP_CONTENT,LinearLayout.LayoutParams.WRAP_CONTENT);
        TextView title=text("实时屏幕推理",27,Color.WHITE,true); copy.addView(title,full(-2,12));
        TextView sub=text("识别棋盘线索，\n在游戏画面标出安全格。",13,0xffe0f4ff,false);
        sub.setLineSpacing(dp(2),1); copy.addView(sub,full(-2,5));
        int artSize=getResources().getDisplayMetrics().widthPixels < dp(360)?78:105;
        FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,Gravity.CENTER_VERTICAL);
        cp.leftMargin=dp(22); cp.rightMargin=dp(artSize+22); hero.addView(copy,cp);
        BoardArt art=new BoardArt(); art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams ap=new FrameLayout.LayoutParams(dp(artSize),dp(artSize),Gravity.END|Gravity.CENTER_VERTICAL);
        ap.rightMargin=dp(13); hero.addView(art,ap); root.addView(hero,full(194,0));
    }
    private final class BoardArt extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        BoardArt() { super(HelperActivity.this); }
        @Override protected void onDraw(Canvas c) {
            c.save(); c.scale(getWidth()/144f,getHeight()/144f); c.rotate(-9,72,72);
            p.setColor(0xff075582); c.drawRoundRect(3,3,141,141,18,18,p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(0xff8dd9fb);
            c.drawRoundRect(3,3,141,141,18,18,p); p.setStyle(Paint.Style.FILL);
            for (int i=0;i<81;i++) {
                int col=i%9, row=i/9; float x=11+col*13.65f,y=11+row*13.65f;
                boolean safe=col>=6 && row>=1 && row<=6, clue=col>=3 && col<=5 && row>=2 && row<=6;
                p.setColor(safe?0xff62c9fa:clue?0xff277ca9:0xff11658f);
                c.drawRoundRect(x,y,x+11.6f,y+11.6f,2,2,p);
                if (clue) {
                    p.setColor(0xffd9f4ff); p.setTextSize(8); p.setTypeface(Typeface.DEFAULT_BOLD);
                    p.setTextAlign(Paint.Align.CENTER); c.drawText((col==4 && row%2==0)?"2":"1",x+5.8f,y+8.8f,p);
                }
            }
            c.restore();
        }
    }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(BLUE); getWindow().setNavigationBarColor(PAGE);
        if (Build.VERSION.SDK_INT>=26) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(PAGE);
        if (Build.VERSION.SDK_INT>=35) scroll.setOnApplyWindowInsetsListener((v,insets) -> {
            android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom); return insets;
        });
        LinearLayout root=column(); scroll.addView(root); setContentView(scroll); hero(root);
        LinearLayout body=column(); body.setPadding(dp(22),dp(20),dp(22),dp(18)); root.addView(body,full(-2,0));
        TextView heading=text("启动前准备",19,INK,true); body.addView(heading);
        permission=button("授权悬浮窗"); permission.setOnClickListener(v -> authorize());
        permissionInfo=step(body,"01","授权悬浮窗","允许助手在游戏画面上显示提示。",permission);
        start=button("启动"); start.setOnClickListener(v -> begin());
        startInfo=step(body,"02","启动屏幕推理","授权完成后，启动屏幕捕获。",start);
        LinearLayout tip=card(0xffdff1ff,0xffc4e3f5,15);
        tip.addView(text("ⓘ  使用小提示",14,0xff145c85,true));
        TextView tipText=text("默认总雷数为 10。\n启动后返回游戏，翻开格子查看安全提示。",12,0xff365f78,false);
        tipText.setPadding(0,dp(4),0,0); tip.addView(tipText); body.addView(tip,full(-2,12));
        LinearLayout credit=card(0xffe5f2fb,0xffcbe1f0,12);
        credit.addView(text("梦饮酒制作，欢迎star⭐",13,0xff245a7b,true));
        TextView link=text("项目地址：\n"+OverlayPlugin.REPOSITORY,11,0xff086da5,false);
        link.setPaintFlags(link.getPaintFlags()|Paint.UNDERLINE_TEXT_FLAG);
        link.setPadding(0,dp(4),0,0); link.setOnClickListener(v -> OverlayPlugin.openRepository(this));
        link.setFocusable(true); credit.addView(link); body.addView(credit,full(-2,12));
        Button back=button("返回主页面"); back.setBackground(shape(PAGE,0xffbfd6e5,12));
        back.setTextColor(0xff365d77); back.setOnClickListener(v -> finish()); body.addView(back,full(43,12));
        refresh();
    }
    @Override protected void onResume() { super.onResume(); if (start!=null) refresh(); }
    private void refresh() {
        boolean supported=Build.VERSION.SDK_INT>=26, allowed=supported && Settings.canDrawOverlays(this);
        styleButton(permission,!allowed && supported); permission.setText(allowed?"已授权":"授权悬浮窗");
        styleButton(start,allowed);
        permissionInfo.setText(!supported?"需要 Android 8.0 或以上。":allowed?"悬浮窗权限已开启。":"允许助手在游戏画面上显示提示。");
        startInfo.setText(allowed?"启动后请选择共享整个屏幕。":"授权完成后，启动屏幕捕获。");
    }
    private void authorize() {
        if (Build.VERSION.SDK_INT<26 || Settings.canDrawOverlays(this)) return;
        try { startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:"+getPackageName())),OVERLAY); }
        catch (RuntimeException e) { Toast.makeText(this,"无法打开悬浮窗设置",Toast.LENGTH_LONG).show(); }
    }
    private void begin() {
        if (Build.VERSION.SDK_INT<26 || !Settings.canDrawOverlays(this)) { refresh(); return; }
        MediaProjectionManager manager=getSystemService(MediaProjectionManager.class);
        try { startActivityForResult(manager.createScreenCaptureIntent(),CAPTURE); }
        catch (RuntimeException e) { Toast.makeText(this,"无法启动屏幕捕获",Toast.LENGTH_LONG).show(); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request==OVERLAY) { refresh(); return; }
        if (request!=CAPTURE || result!=RESULT_OK || data==null) return;
        Intent service=new Intent(this,CaptureService.class).setAction(CaptureService.START)
                .putExtra(CaptureService.RESULT_CODE,result).putExtra(CaptureService.DATA,data)
                .putExtra(CaptureService.TOTAL,CaptureService.DEFAULT_TOTAL);
        try { if (Build.VERSION.SDK_INT>=26) startForegroundService(service); else startService(service); finish(); }
        catch (RuntimeException e) { Toast.makeText(this,"无法启动悬浮服务",Toast.LENGTH_LONG).show(); }
    }
}
