package com.longjiahao.asmrplayer;
import android.app.*;
import android.view.*;
import android.widget.*;
import android.graphics.Matrix;
import android.os.*;
import android.content.*;
import androidx.media3.common.Player;
import androidx.media3.common.C;
import androidx.media3.exoplayer.ExoPlayer;
import java.util.*;
import java.util.function.*;

@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
final class Mixer {
 final MainActivity a;
 final LinearLayout root,body,bar;
 final Button both,timer;
 final Deck[] decks=new Deck[2];
 PlaybackService s;
 int focus=-1;
 final SharedPreferences pref;
 final String[] channels={"原声","左复制到右","右复制到左","居中","自动补全"};
 final String[] modes={"无环绕","左右环绕","耳机环绕","左右交替"};
 Mixer(MainActivity activity){
  a=activity;pref=a.getSharedPreferences("mix210",0);
  root=line(true);body=root;bar=line(false);
  for(int i=0;i<2;i++)decks[i]=new Deck(i);
  both=transport(v->{if(s!=null)s.both(!s.running());});
  var pill=new android.graphics.drawable.GradientDrawable();
  pill.setColor(0xff273035);pill.setCornerRadius(dp(18));
  both.setBackground(new android.graphics.drawable.InsetDrawable(pill,dp(6),dp(7),dp(6),dp(7)));
  timer=button("定时",v->a.chooseTimer());
  bar.setBackgroundColor(0xff12181d);
  bar.setPadding(dp(6),dp(3),dp(6),dp(3));
  bar.addView(decks[0].summary,weight());
  bar.addView(both,dp(60),dp(48));
  bar.addView(decks[1].summary,weight());
  root.addView(decks[0].card,new LinearLayout.LayoutParams(-1,0,1));
  root.addView(bar,-1,dp(52));
  root.addView(decks[1].card,new LinearLayout.LayoutParams(-1,0,1));

 }
  CenteredIconButton transport(View.OnClickListener action){
  CenteredIconButton b=new CenteredIconButton(a);b.setBackground(null);b.setPadding(0,0,0,0);
  b.setStateListAnimator(null);b.setElevation(0);b.setOnClickListener(action);return b;
 }
 void drawState(Button b,boolean running,boolean joint){
  String label=joint?(running?"全部暂停":"一起播放"):(running?"暂停":"播放");
  if(label.equals(b.getContentDescription()))return;
  b.setContentDescription(label);
  ((CenteredIconButton)b).setIcon(running?"pause":"play",joint?0xffb1bdbf:0xffe3e7ea,dp(joint?23:30));
 }
 int dp(int n){return LibraryStyle.dp(a,n);}
 LinearLayout line(boolean vertical){LinearLayout l=new LinearLayout(a);l.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 LinearLayout.LayoutParams weight(){return new LinearLayout.LayoutParams(0,-1,1);}
 Button button(String text,View.OnClickListener click){
  Button b=GlassStyle.button(a,text,13,GlassStyle.Material.QUIET);b.setPadding(0,0,0,0);b.setMinWidth(0);b.setMinimumWidth(0);b.setSingleLine();b.setOnClickListener(click);return b;
 }
 void connect(PlaybackService service){
  s=service;s.processorB.settings=readB();setDual(s.dual);
 }
 void setDual(boolean on){
  if(s==null)return;
  for(Overlay o:overlays)o.hide.run();focus=-1;s.dual=on;
  if(!on){s.wantB=false;s.second.pause();}
  else if(s.trackB==null&&s.saved("b")!=null)s.loadB(s.saved("b"),pref.getLong("bt",0),false);
  s.saveState();a.displayMix(on);layout();attach();
 }
 void layout(){
  for(Deck d:decks)d.card.setVisibility(focus==-1||focus==d.id?View.VISIBLE:View.GONE);
  bar.setVisibility(focus<0?View.VISIBLE:View.GONE);
  a.mixChrome(focus<0);
 }
 void attach(){
  if(s==null)return;
  if(s.dual){for(Deck d:decks)d.player().setVideoTextureView(d.screen);}
  else {detach();a.singleSurface();}
 }
 void detach(){if(s!=null)for(Deck d:decks)d.player().clearVideoTextureView(d.screen);}
 void assign(MediaRef m,boolean b){
  if(s==null||!m.playable())return;
  a.remember(m);setDual(true);
  if(b)s.loadB(m,0,true);else s.queue.start(Collections.singletonList(m),0);
  a.showPage(0);
 }
 void pick(boolean b){new MediaPicker(this,b).show();}
 void route(MediaRef m,Runnable top){
  Dialog dlg=new Dialog(a,R.style.GlassDialog);
  LinearLayout panel=line(true);panel.setPadding(dp(18),dp(18),dp(18),dp(20));
  panel.addView(LibraryStyle.text(a,"选择播放位置",20,true));
  TextView target=LibraryStyle.text(a,m.title(),14,false);target.setMaxLines(2);panel.addView(target);
  for(int i=0;i<2;i++){
   boolean b=i==1;
   String now=b?s.trackB==null?null:s.trackB.title():s.sourceName;
   Button row=button((b?"B   下方播放":"A   上方播放")+"\\n"+(now==null?"空闲":"当前   "+now),v->{dlg.dismiss();if(b)assign(m,true);else top.run();});
   row.setSingleLine(false);row.setMaxLines(2);row.setEllipsize(android.text.TextUtils.TruncateAt.END);
   row.setTextColor(b?0xffd2bcff:GlassStyle.ACCENT);row.setBackground(GlassStyle.control(a,GlassStyle.Material.SELECTED,16));
   var lp=new LinearLayout.LayoutParams(-1,dp(70));lp.topMargin=dp(12);panel.addView(row,lp);
  }
  panel.addView(button("取消",v->dlg.dismiss()),-1,dp(46));
  ScrollView scroll=new ScrollView(a);scroll.addView(panel);dlg.setContentView(scroll);dlg.show();
  Window w=dlg.getWindow();GlassWindow.apply(w);AdaptiveDialogLayout.apply(a,w,520);w.setGravity(Gravity.BOTTOM);
 }
 final java.util.List<Overlay> overlays=new ArrayList<>();
 class Overlay{
  final LinearLayout layer=line(true);
  final TextView time=LibraryStyle.text(a,"",11,false);
  final SeekBar seek=new SeekBar(a);
  final Button play,fit,title;
  final int id;
  boolean tracking;
  final Runnable hide=()->layer.setVisibility(View.GONE);
  void arm(){layer.removeCallbacks(hide);if(!tracking)layer.postDelayed(hide,4000);}
  void toggle(){if(layer.isShown())hide.run();else{layer.setVisibility(View.VISIBLE);update();arm();}}
  Overlay(FrameLayout frame,int index,boolean dual,Button full){
   id=index;overlays.add(this);
   layer.setBackgroundColor(0x88060a10);frame.addView(layer,new FrameLayout.LayoutParams(-1,-1));
   LinearLayout top=line(false);layer.addView(top,-1,dp(38));
   title=button("",v->{toggle();});title.setClickable(false);title.setFocusable(false);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
   top.addView(title,weight());
   if(dual)top.setPadding(dp(38),0,0,0);if(dual)top.addView(button("换媒体",v->pick(id==1)),dp(60),-1);
   fit=button("",v->{pref.edit().putBoolean("complete"+id,!pref.getBoolean("complete"+id,true)).apply();a.fitVideo();refresh();arm();});
   top.addView(fit,dp(56),-1);
   if(full!=null){((ViewGroup)full.getParent()).removeView(full);full.setVisibility(View.VISIBLE);top.addView(full,dp(48),-1);}
   LinearLayout tools=line(false);layer.addView(tools,new LinearLayout.LayoutParams(-1,0,1));
   Button center=null;
   for(int n:new int[]{-60,-10,0,10,60}){
    Button key=n==0?transport(v->{if(s!=null){decks[id].toggle();arm();update();}}):button((n>0?"+":"−")+(Math.abs(n)==10?"10秒":"1分"),v->{
     if(s==null)return;var p=decks[id].player();
     if(n==0)decks[id].toggle();else if(p.isCurrentMediaItemSeekable())p.seekTo(SeekMath.offset(p.getCurrentPosition(),n*1000L,p.getDuration()));arm();update();
    });
    key.setTextColor(0xffffffff);if(n==0){center=key;key.setTextSize(20);}
    tools.addView(key,new LinearLayout.LayoutParams(0,dp(42),1));
   }
   play=center;
   TextView help=LibraryStyle.text(a,"两侧 ↕ 音量     ↔ 进度     双击 播放 / 暂停",12,false);help.setGravity(Gravity.CENTER);
   layer.addView(help,-1,dp(20));
   LinearLayout bottom=line(false);bottom.setPadding(dp(6),0,dp(10),0);
   bottom.addView(seek,weight());bottom.addView(time);layer.addView(bottom,-1,dp(38));
   layer.addOnLayoutChangeListener((v,l,t,r,b,ll,tt,rr,bb)->{
    help.setVisibility(b-t<dp(140)?View.GONE:View.VISIBLE);
    tools.setVisibility(b-t<dp(108)?View.GONE:View.VISIBLE);
   });
   seek.setMax(10000);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    public void onStartTrackingTouch(SeekBar v){tracking=true;layer.removeCallbacks(hide);}
    public void onProgressChanged(SeekBar v,int n,boolean user){if(user&&s!=null)time.setText(Covers.clock(decks[id].player().getDuration()*n/10000));}
    public void onStopTrackingTouch(SeekBar v){tracking=false;arm();if(s!=null){var p=decks[id].player();if(p.isCurrentMediaItemSeekable()&&p.getDuration()>0)p.seekTo(p.getDuration()*v.getProgress()/10000);}}
   });
   hide.run();
  }
  void update(){
   if(s==null||layer.getVisibility()!=View.VISIBLE)return;
   var p=decks[id].player();String name=id==0?s.sourceName:s.trackB==null?null:s.trackB.title();
   title.setText(name==null?"选择媒体":name);fit.setText(pref.getBoolean("complete"+id,true)?"完整":"铺满");
   drawState(play,p.getPlayWhenReady()&&p.getPlaybackState()!=Player.STATE_ENDED,false);
   long len=p.getDuration(),pos=p.getCurrentPosition();seek.setEnabled(len>0&&p.isCurrentMediaItemSeekable());
   if(!tracking){seek.setProgress(len>0?(int)(pos*10000/len):0);time.setText(Covers.clock(pos)+" / "+Covers.clock(Math.max(0,len)));}
  }
 }
 void refresh(){
  if(s==null)return;
  for(Overlay o:overlays)o.update();a.singleGain.setText("音量 "+s.processor.percent+"%");
  if(!s.dual)return;
  drawState(both,s.running(),true);timer.setText(s.timerActive()?Covers.clock(s.timerRemaining()):"定时");
  for(Deck d:decks)d.refresh();
 }
 void gain(int id,int amount){
  if(s==null)return;
  SoundProcessor dsp=id==0?s.processor:s.processorB;dsp.percent=Math.max(0,Math.min(300,amount));
  pref.edit().putInt(id==0?"gainA":"gainB",dsp.percent).apply();refresh();
 }
 void gestures(View v,int id,TextView hud,Runnable tap){
  GestureDetector taps=new GestureDetector(a,new GestureDetector.SimpleOnGestureListener(){
   public boolean onDown(MotionEvent e){return true;}
   public boolean onSingleTapConfirmed(MotionEvent e){if(v.isShown()&&s!=null)tap.run();return true;}
   public boolean onDoubleTap(MotionEvent e){if(s!=null)decks[id].toggle();return true;}
  });
  v.setOnTouchListener(new View.OnTouchListener(){
   float x,y;int dir,base;long start,pos;
   public boolean onTouch(View view,MotionEvent e){
    if(s==null)return false;
    taps.onTouchEvent(e);Deck d=decks[id];ExoPlayer p=d.player();
    float dx=e.getX()-x,dy=y-e.getY();
    switch(e.getActionMasked()){
     case 0->{x=e.getX();y=e.getY();dir=0;start=pos=p.getCurrentPosition();base=d.dsp().percent;}
     case 2->{
      if(dir==0&&Math.max(Math.abs(dx),Math.abs(dy))>dp(9))dir=Math.abs(dx)>Math.abs(dy)?1:(x<view.getWidth()*.32||x>view.getWidth()*.68?2:3);
      if(dir==1&&p.isCurrentMediaItemSeekable()){
       pos=SwipeSeek.target(start,dx,view.getWidth(),p.getDuration());
       hud.setText(Covers.clock(pos)+" / "+Covers.clock(p.getDuration()));hud.setVisibility(View.VISIBLE);
      }else if(dir==2){
       gain(id,base+Math.round(150*dy/Math.max(1,view.getHeight())));
       hud.setText("音量  "+d.dsp().percent+"%");hud.setVisibility(View.VISIBLE);
      }
     }
     case 1->{hud.setVisibility(View.GONE);if(dir==1&&pos!=start)p.seekTo(pos);}
     case 3->hud.setVisibility(View.GONE);
    }return true;
   }
  });
 }
 int mode(SoundEngine.Settings f){return f.alternating()?3:f.surround()?2:f.moving()?1:0;}
 SoundEngine.Settings readB(){
  int m=pref.getInt("bm",0);
  return new SoundEngine.Settings(pref.getInt("bc",0),m==1,pref.getInt("btenth",22)/10d,pref.getInt("bw",300)/100d,m==2,-pref.getInt("bthreshold",30),pref.getInt("bd",0)/100d,m==3,pref.getInt("balt",20)/100d,pref.getInt("blag",0));
 }
 void bChange(String key,int value){pref.edit().putInt(key,value).apply();s.processorB.settings=readB();refresh();}
 void tune(int id,String key,int n){if(id==0)a.tuneTop(key,n);else bChange(key,n);refresh();}
 void saveDefault(int id){
  if(s==null)return;
  var f=decks[id].dsp().settings;
  String k="spatialDefault"+id+".";
  pref.edit().putInt(k+"bm",mode(f)).putInt(k+"btenth",(int)Math.round(f.seconds()*10))
   .putInt(k+"bw",(int)Math.round(f.width()*100)).putInt(k+"bd",(int)Math.round(f.distance()*100))
   .putInt(k+"balt",(int)Math.round(f.alternateSeconds()*100)).apply();
  Toast.makeText(a,(id==0?"A 和单播放":"B")+"的默认环绕已保存",Toast.LENGTH_SHORT).show();
 }
 boolean useDefault(int id){
  String k="spatialDefault"+id+".";
  if(s==null||!pref.contains(k+"bm"))return false;
  for(String key:new String[]{"btenth","bw","bd","balt","bm"})tune(id,key,pref.getInt(k+key,0));
  return true;
 }
 class Sheet{
  final int id;
  final Dialog dialog=new Dialog(a,R.style.GlassDialog);
  final LinearLayout container=line(true),content=line(true);
  final ScrollView scroll=new ScrollView(a);
  final int tint;
  boolean detail;
  Sheet(int index){
   id=index;tint=id==0?0xffafc8c4:0xffc0bbd3;
   container.setPadding(dp(16),dp(10),dp(16),0);
   LinearLayout head=line(false);
   head.addView(LibraryStyle.text(a,s.dual?(id==0?"A   上方音效":"B   下方音效"):"音量与音效",19,true),weight());
   Button done=button("完成",v->dialog.dismiss());done.setTextColor(tint);head.addView(done,dp(56),-1);
   container.addView(head,-1,dp(48));scroll.addView(content);container.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
   scroll.setVerticalScrollBarEnabled(false);content.setPadding(0,0,0,dp(20));
   render();dialog.setContentView(container);dialog.show();Window w=dialog.getWindow();GlassWindow.apply(w);AdaptiveDialogLayout.apply(a,w,536);w.setGravity(Gravity.BOTTOM);
  }
  LinearLayout group(){
   LinearLayout g=line(true);g.setPadding(dp(12),dp(6),dp(12),dp(6));
   var bg=new android.graphics.drawable.GradientDrawable();bg.setCornerRadius(dp(17));bg.setColor(0xff20262e);g.setBackground(bg);
   var lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);content.addView(g,lp);return g;
  }
  void row(LinearLayout g,String name,String value,Runnable action){
   LinearLayout l=line(false);l.addView(LibraryStyle.text(a,name,15,false),weight());
   TextView label=LibraryStyle.text(a,value+"   ›",14,false);label.setTextColor(tint);l.addView(label);
   l.setOnClickListener(v->action.run());g.addView(l,-1,dp(46));
  }
  String value(String unit,int n){
   return switch(unit){
    case "周期" -> String.format(Locale.CHINA,"%.1f 秒",n/10d);
    case "间隔" -> String.format(Locale.CHINA,"%.2f 秒",n/100d);
    case "延迟" -> n==0?"关闭":String.format(Locale.CHINA,"%s慢 %.2f 秒",n>0?"左耳":"右耳",Math.abs(n)/100d);
    default -> n+unit;
   };
  }
  SeekBar slider(LinearLayout g,String name,String unit,int lo,int hi,int initial,int step,IntConsumer change){
   LinearLayout header=line(false);header.addView(LibraryStyle.text(a,name,14,false),weight());
   TextView val=LibraryStyle.text(a,value(unit,initial),14,true);val.setTextColor(tint);header.addView(val);g.addView(header,-1,dp(30));
   SeekBar range=new SeekBar(a);range.setMax(hi-lo);range.setProgress(initial-lo);
   var color=android.content.res.ColorStateList.valueOf(tint);range.setThumbTintList(color);range.setProgressTintList(color);
   range.setContentDescription(name);
   range.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    public void onStartTrackingTouch(SeekBar b){}
    public void onStopTrackingTouch(SeekBar b){}
    public void onProgressChanged(SeekBar b,int n,boolean user){val.setText(value(unit,n+lo));change.accept(n+lo);}
   });
   LinearLayout line=line(false);
   line.addView(button("−",v->range.setProgress(range.getProgress()-step)),dp(42),-1);
   line.addView(range,weight());line.addView(button("＋",v->range.setProgress(range.getProgress()+step)),dp(42),-1);
   g.addView(line,-1,dp(42));return range;
  }
  void select(boolean channel,int selected){
   String[] options=channel?channels:modes;
   new AlertDialog.Builder(a).setTitle(channel?"声道处理":"环绕效果").setSingleChoiceItems(options,selected,(d,index)->{
    tune(id,channel?"bc":"bm",index);d.dismiss();render();
   }).setNegativeButton("取消",null).show();
  }
  void render(){
   int y=scroll.getScrollY();content.removeAllViews();Deck deck=decks[id];var f=deck.dsp().settings;
   var volume=group();SeekBar level=slider(volume,"播放音量","%",0,300,deck.dsp().percent,5,n->gain(id,n));
   var actions=line(false);
   for(int n:new int[]{0,100,150,200})actions.addView(button(n==0?"静音":n+"%",v->level.setProgress(n)),weight());
   volume.addView(actions,-1,dp(40));
   var sound=group();
   row(sound,"声道处理",channels[f.copyMode()],()->select(true,f.copyMode()));
   if(f.copyMode()==4)slider(sound,"补全阈值"," dB",0,70,(int)-f.autoThresholdDb(),1,n->tune(id,"bthreshold",n));
   row(sound,"环绕效果",modes[mode(f)],()->select(false,mode(f)));
   if(f.alternating())slider(sound,"交替间隔","间隔",5,200,(int)Math.round(f.alternateSeconds()*100),1,n->tune(id,"balt",n));
   if(f.moving()||f.surround()){
    slider(sound,"循环时间","周期",1,100,(int)Math.round(f.seconds()*10),1,n->tune(id,"btenth",n));
    slider(sound,"移动幅度","%",0,300,(int)Math.round(f.width()*100),1,n->tune(id,"bw",n));
    slider(sound,"空间距离","%",0,100,(int)Math.round(f.distance()*100),1,n->tune(id,"bd",n));
   }
   LinearLayout defaults=line(false);
   defaults.addView(button("设为默认",v->saveDefault(id)),weight());
   defaults.addView(button("恢复默认",v->{
    if(!useDefault(id)){
     tune(id,"btenth",22);tune(id,"bw",300);tune(id,"bd",0);tune(id,"balt",20);
    }
    render();
   }),weight());
   sound.addView(defaults,-1,dp(44));
   row(sound,"声道延迟",detail?"收起":value("延迟",f.delayMs()/10),()->{detail=!detail;render();if(detail)scroll.post(()->scroll.smoothScrollBy(0,dp(112)));});
   if(detail){
    sound.addView(LibraryStyle.text(a,"向左滑让右耳慢，向右滑让左耳慢",12,false));
    SeekBar delay=slider(sound,"延迟时间","延迟",-300,300,f.delayMs()/10,1,n->tune(id,"blag",n*10));
    sound.addView(button("关闭延迟",v->delay.setProgress(300)),-1,dp(42));
   }
   var playback=group();
   if(id==0){
    row(playback,"播放模式",PlaybackOrder.LABELS[s.queue.order.mode()],()->{dialog.dismiss();a.choosePlaybackMode();});
    if(s.dual)row(playback,"播放队列","查看",()->{dialog.dismiss();a.showQueue();});
   }else{
    boolean loop=s.second.getRepeatMode()==Player.REPEAT_MODE_ONE;
    row(playback,"单曲循环",loop?"开启":"关闭",()->{s.second.setRepeatMode(loop?Player.REPEAT_MODE_OFF:Player.REPEAT_MODE_ONE);pref.edit().putBoolean("loopB",!loop).apply();render();});
   }
   content.addView(button("恢复出厂参数",v->{
    tune(id,"btenth",22);tune(id,"bw",300);tune(id,"bd",0);tune(id,"bthreshold",30);tune(id,"balt",20);tune(id,"blag",0);render();
   }),-1,dp(48));scroll.post(()->scroll.scrollTo(0,y));
  }
 }
 void sheet(int id){if(s!=null)new Sheet(id);}
 class Deck{
  final int id;
  final LinearLayout card;
  final TextureView screen;
  final Button summary;
  final TextView hud,placeholder,tag;

  ExoPlayer player(){return id==0?s.player:s.second;}
  SoundProcessor dsp(){return id==0?s.processor:s.processorB;}
  Deck(int index){
   id=index;card=line(true);
   FrameLayout box=new FrameLayout(a);box.setBackgroundColor(0xff080c0e);screen=new TextureView(a);box.addView(screen);
   placeholder=LibraryStyle.text(a,"",16,true);placeholder.setGravity(Gravity.CENTER);box.addView(placeholder);
   hud=LibraryStyle.text(a,"",15,true);hud.setGravity(Gravity.CENTER);hud.setBackgroundColor(0xaa101318);hud.setVisibility(View.GONE);box.addView(hud,new FrameLayout.LayoutParams(-1,dp(44),Gravity.CENTER));
   card.addView(box,new LinearLayout.LayoutParams(-1,0,1));
   Overlay overlay=new Overlay(box,id,true,null);hud.bringToFront();
   gestures(box,id,hud,()->{if(id==0?s.sourceName==null:s.trackB==null)pick(id==1);else overlay.toggle();});
   summary=button("",v->sheet(id));summary.setSingleLine(false);summary.setMaxLines(2);summary.setTextSize(12);
   summary.setTextColor(id==0?0xffadc1be:0xffb9b6c8);summary.setBackground(null);
   tag=LibraryStyle.text(a,id==0?"A":"B",11,true);
   tag.setGravity(Gravity.CENTER);tag.setTextColor(id==0?0xffb7cbca:0xffc1bed0);
   var bg=new android.graphics.drawable.GradientDrawable();bg.setCornerRadius(dp(7));bg.setColor(id==0?0xcd1a2b2b:0xcd292735);tag.setBackground(bg);
   var badge=new FrameLayout.LayoutParams(dp(24),dp(18),Gravity.TOP|Gravity.START);
   tag.setVisibility(View.INVISIBLE);box.addView(tag,2,badge);
   screen.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
    if(s!=null&&s.dual)refresh();else tag.setVisibility(View.INVISIBLE);
   });
  }
  void toggle(){
   ExoPlayer p=player();
   if(id==0&&!s.queue.error.isEmpty()&&s.onlineUrl!=null){s.queue.start(Collections.singletonList(new MediaRef(s.onlineUrl,s.sourceName,true,"bili")),0);return;}
   if(id==1&&s.trackB!=null&&!s.errorB.isEmpty()){s.loadB(s.trackB,s.lastB,true);return;}
   if(id==1&&s.waitingB||id==0&&(s.waitingA||s.queue.loading))return;
   if(p.getMediaItemCount()==0){pick(id==1);return;}
   if(p.isPlaying()||p.getPlayWhenReady()&&p.getPlaybackState()==Player.STATE_BUFFERING)p.pause();
   else{if(p.getPlaybackState()==Player.STATE_IDLE)p.prepare();if(p.getPlaybackState()==Player.STATE_ENDED)p.seekTo(0);p.play();}
  }
  void refresh(){
   var p=player();var f=dsp().settings;String name=id==0?s.sourceName:s.trackB==null?null:s.trackB.title();
   long duration=p.getDuration();
   summary.setText((id==0?"A   ":"B   ")+modes[mode(f)]+"  ⌃\n"+channels[f.copyMode()]+" · "+dsp().percent+"%");
   var size=p.getVideoSize();boolean picture=size.width>0&&size.height>0&&p.getCurrentTracks().isTypeSelected(C.TRACK_TYPE_VIDEO);
   String err=id==0?s.queue.error:s.errorB;
   placeholder.setText(!err.isEmpty()?err:p.getPlayerError()!=null?"播放失败，点播放重试":name==null?"＋ 选择媒体":(id==0?s.queue.loading||s.waitingA:s.waitingB)?"正在解析…":picture?"":Covers.clock(p.getCurrentPosition())+"  /  "+Covers.clock(Math.max(0,duration)));
   screen.setAlpha(picture?1:0);
   if(picture&&screen.getHeight()>0&&screen.getWidth()>0){
    float ratio=size.width*size.pixelWidthHeightRatio*screen.getHeight()/((float)size.height*screen.getWidth());
    boolean fit=pref.getBoolean("complete"+id,true);Matrix m=new Matrix();m.setScale(fit?Math.min(1,ratio):Math.max(1,ratio),fit?Math.min(1,1/ratio):Math.max(1,1/ratio),screen.getWidth()/2f,screen.getHeight()/2f);screen.setTransform(m);
    int margin=dp(3);
    int y=VideoFit.badgeTop(screen.getWidth(),screen.getHeight(),ratio,fit,dp(24),dp(18),margin);
    if(y>=0){tag.setTranslationX(margin);tag.setTranslationY(y);}
    tag.setVisibility(y>=0?View.VISIBLE:View.INVISIBLE);
   }else tag.setVisibility(View.INVISIBLE);
  }
 }
}
