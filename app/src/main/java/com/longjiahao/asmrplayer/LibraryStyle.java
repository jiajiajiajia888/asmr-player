package com.longjiahao.asmrplayer;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** Shared native card and control styles for all media lists. */
public final class LibraryStyle {
 public static final int ACCENT=GlassStyle.ACCENT,MUTED=GlassStyle.MUTED;
 private LibraryStyle(){}
 public static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
 public static GradientDrawable shape(Context c,int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;}
 public static void card(View view, boolean active) {
  view.setActivated(active);
  view.setBackground(GlassStyle.control(view.getContext(), active ? GlassStyle.Material.SELECTED : GlassStyle.Material.PANEL, 18));
  view.setClipToOutline(true);
 }
 public static Button more(Context c,String title){CenteredIconButton b=new CenteredIconButton(c);b.setIcon("more",MUTED,dp(c,20));b.setText("");b.setPadding(0,0,0,0);b.setMinimumWidth(0);b.setMinimumHeight(0);b.setElevation(0);b.setStateListAnimator(null);b.setBackground(GlassStyle.control(c,GlassStyle.Material.QUIET,12));b.setContentDescription(title+"操作");return b;}
 public static TextView text(Context c,String value,int size,boolean bold){TextView t=new TextView(c);t.setText(value);t.setTextSize(size);t.setTextColor(bold?GlassStyle.TEXT:MUTED);t.setIncludeFontPadding(false);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
 public static ImageView badge(Context c,String glyph,int color){ImageView image=new ImageView(c);image.setImageDrawable(new UiIcon(glyph,color));image.setPadding(dp(c,12),dp(c,12),dp(c,12),dp(c,12));image.setBackground(GlassStyle.material(c,GlassStyle.Material.PANEL,14));return image;}
 public static View empty(Context context, String icon, String title, String detail) {
  LinearLayout group = new LinearLayout(context);
  group.setOrientation(LinearLayout.VERTICAL);
  group.setGravity(Gravity.CENTER);
  group.setPadding(dp(context, 20), dp(context, 24), dp(context, 20), dp(context, 24));
  group.setBackground(GlassStyle.material(context, GlassStyle.Material.PANEL, 20));
  group.addView(badge(context, icon, ACCENT), new LinearLayout.LayoutParams(dp(context, 52), dp(context, 52)));
  TextView heading = text(context, title, 17, true);
  heading.setGravity(Gravity.CENTER);
  heading.setPadding(0, dp(context, 12), 0, dp(context, 8));
  group.addView(heading);
  TextView description = text(context, detail, 14, false);
  description.setGravity(Gravity.CENTER);
  group.addView(description);
  return group;
 }
 public static void sectionHeading(TextView text) {
  text.setLetterSpacing(-.015f);
  if (android.os.Build.VERSION.SDK_INT >= 28) text.setAccessibilityHeading(true);
 }
 public static void addCard(LinearLayout parent,View card){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(parent.getContext(),10);parent.addView(card,p);}
 public static String type(MediaRef item){return item.online()?(item.platform().equals("bili")?"B站 · 在线":"抖音 · 不再支持"):item.video()?"视频 · 源文件":"音乐 · 源文件";}
}
