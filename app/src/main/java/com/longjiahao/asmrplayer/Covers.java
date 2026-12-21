package com.longjiahao.asmrplayer;
import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import java.util.concurrent.*;
import java.io.*;
import java.util.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.common.*;
@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
final class Covers {
 static final ExecutorService pool=Executors.newFixedThreadPool(3);
 static final android.util.LruCache<String,Bitmap> cache=new android.util.LruCache<>(50);
 static final Map<String,String> times=new ConcurrentHashMap<>();
 static int dp(Context c,int x){return LibraryStyle.dp(c,x);}
 static String clock(long ms){long s=ms/1000;return s>=3600?String.format(Locale.CHINA,"%d:%02d:%02d",s/3600,s/60%60,s%60):String.format(Locale.CHINA,"%02d:%02d",s/60,s%60);}
 static ImageView thumb(Activity a,MediaRef m){
  ImageView image=LibraryStyle.badge(a,m.online()?"bili":m.video()?"video":"music",GlassStyle.ACCENT);
  bind(image,m,null);return image;
 }
 static Bitmap load(Context c,MediaRef m)throws Exception{
  String k=m.uri();Bitmap b=cache.get(k);if(b!=null)return b;
  String link=m.online()?k:c.getSharedPreferences("offline-v1",0).getString("cover:"+k,null);
  if(link!=null&&(!m.video()||m.online())){
   File file=new File(c.getCacheDir(),UUID.nameUUIDFromBytes(link.getBytes("UTF-8"))+".jpg");
   if(file.exists()){b=BitmapFactory.decodeFile(file.getPath());times.put(k,c.getSharedPreferences("covers",0).getString(link,""));}
   if(b==null){
    OnlineResolver r=new OnlineResolver();r.resolve(new OnlineLibrary.Entry(link,m.title(),"bili"),false);
    times.put(k,clock(r.duration*1000L));
    c.getSharedPreferences("covers",0).edit().putString(link,times.get(k)).apply();
    Uri pic=Uri.parse(r.picture.replace("http://","https://"));
    if(!"https".equals(pic.getScheme())||pic.getHost()==null||!pic.getHost().endsWith(".hdslb.com"))return null;
    var conn=OnlineResolver.connect(pic+"@480w_270h_1c.jpg","https://www.bilibili.com/");
    try(InputStream in=conn.getInputStream()){b=BitmapFactory.decodeStream(in);}finally{conn.disconnect();}
    if(b!=null)try(FileOutputStream out=new FileOutputStream(file)){b.compress(Bitmap.CompressFormat.JPEG,86,out);}
   }
  }else{
   var r=new android.media.MediaMetadataRetriever();
   try{r.setDataSource(c,Uri.parse(k));String len=r.extractMetadata(9);if(len!=null)times.put(k,clock(Long.parseLong(len)));
    if(m.video())b=Build.VERSION.SDK_INT>=27?r.getScaledFrameAtTime(1000000,android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,480,270):r.getFrameAtTime(1000000);
    else{byte[] art=r.getEmbeddedPicture();if(art!=null){BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=2;b=BitmapFactory.decodeByteArray(art,0,art.length,opts);}}
   }finally{r.release();}
  }
  if(b!=null&&b.getWidth()>600)b=Bitmap.createScaledBitmap(b,480,Math.max(1,480*b.getHeight()/b.getWidth()),true);if(b!=null)cache.put(k,b);return b;
 }
 static void bind(ImageView img,MediaRef m,TextView duration){
  img.setTag(m.uri());img.setClipToOutline(true);
  Runnable task=new Runnable(){
   public void run(){
    if(!m.uri().equals(img.getTag())||!img.isAttachedToWindow())return;
    if(!img.isShown()||!img.getGlobalVisibleRect(new Rect())){
      Runnable again=this;
      img.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
       public boolean onPreDraw(){
        if(!m.uri().equals(img.getTag())||!img.isAttachedToWindow()||img.isShown()&&img.getGlobalVisibleRect(new Rect())){
         if(img.getViewTreeObserver().isAlive())img.getViewTreeObserver().removeOnPreDrawListener(this);
         if(img.isAttachedToWindow())img.post(again);
        }
        return true;
       }
      });return;
    }
    pool.execute(()->{Bitmap b=null;try{b=load(img.getContext().getApplicationContext(),m);}catch(Exception ignored){}
     Bitmap result=b;img.post(()->{if(!m.uri().equals(img.getTag()))return;
      if(result!=null){img.setPadding(0,0,0,0);img.setScaleType(ImageView.ScaleType.CENTER_CROP);img.setImageBitmap(result);}
      if(duration!=null)duration.setText((m.online()?"B站  ":"")+times.getOrDefault(m.uri(),""));
     });
    });
   }
  };img.post(task);
 }
 static boolean grid(Context a,String key){return a.getSharedPreferences("layouts",0).getBoolean(key,true);}
 static void toggle(Activity a,LinearLayout heading,String key,Runnable refresh){
  boolean g=grid(a,key);Button b=GlassStyle.button(a,g?"列表":"网格",13,GlassStyle.Material.QUIET);
  b.setPadding(0,0,0,0);heading.addView(b,1,new LinearLayout.LayoutParams(dp(a,54),dp(a,48)));
  b.setOnClickListener(v->{a.getSharedPreferences("layouts",0).edit().putBoolean(key,!g).apply();refresh.run();});
 }
 static void add(Activity a,LinearLayout root,LinearLayout card,ImageView img,MediaRef m,String key,int index){
  boolean grid=grid(a,key);int cols=a.getResources().getConfiguration().smallestScreenWidthDp<600?2:Math.max(3,Math.min(5,a.getResources().getConfiguration().screenWidthDp/210));
  int w=dp(a,grid?Math.max(110,(Math.min(920,a.getResources().getConfiguration().screenWidthDp)-48)/cols):110);
  FrameLayout box=new FrameLayout(a);card.removeView(img);box.addView(img,new FrameLayout.LayoutParams(-1,-1));
  TextView time=LibraryStyle.text(a,"",11,false);time.setBackgroundColor(0x99000000);time.setPadding(6,2,6,2);
  box.addView(time,new FrameLayout.LayoutParams(-2,-2,Gravity.END|Gravity.BOTTOM));
  bind(img,m,time);
  if(grid){
   card.setOrientation(LinearLayout.VERTICAL);card.setGravity(Gravity.START);card.setPadding(8,8,8,2);
   View labels=card.getChildAt(0);card.removeView(labels);
   LinearLayout actions=new LinearLayout(a);actions.setGravity(Gravity.END);
   while(card.getChildCount()>0){View v=card.getChildAt(0);card.removeView(v);actions.addView(v);}
   card.addView(box,new LinearLayout.LayoutParams(-1,w*9/16));labels.setPadding(dp(a,6),dp(a,6),dp(a,6),0);
   if(labels instanceof LinearLayout l){l.getChildAt(1).setVisibility(View.GONE);labels=l.getChildAt(0);l.removeView(labels);}
   if(labels instanceof TextView t){t.setTextSize(14);t.setMaxLines(2);t.setMinLines(2);t.setEllipsize(android.text.TextUtils.TruncateAt.END);}
   card.addView(labels,new LinearLayout.LayoutParams(-1,-2));card.addView(actions,new LinearLayout.LayoutParams(-1,dp(a,44)));
   LinearLayout line;
   if(index%cols==0){line=new LinearLayout(a);line.setWeightSum(cols);root.addView(line,new LinearLayout.LayoutParams(-1,-2));}
   else line=(LinearLayout)root.getChildAt(root.getChildCount()-1);
   var lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(a,3),0,dp(a,3),dp(a,9));line.addView(card,lp);
  }else{card.addView(box,0,new LinearLayout.LayoutParams(w,w*9/16));LibraryStyle.addCard(root,card);}
  if(m.video())attach(a,card,box,m);else box.setOnClickListener(v->card.performClick());
 }
 static Runnable current;
 static void stop(){if(current!=null)current.run();}
 static void attach(Activity a,View card,FrameLayout box,MediaRef m){
  box.setOnClickListener(v->card.performClick());
  View.OnLongClickListener trigger=v->{preview(a,m,box,card);return true;};
  box.setOnLongClickListener(trigger);card.setOnLongClickListener(trigger);
 }
 static void preview(Activity a,MediaRef m,FrameLayout box,View card){
  stop();
  TextureView video=new TextureView(a);box.addView(video,new FrameLayout.LayoutParams(-1,-1));
  TextView status=LibraryStyle.text(a,"静音预览 · 加载中",11,false);status.setGravity(Gravity.CENTER);status.setBackgroundColor(0xaa101318);
  box.addView(status,new FrameLayout.LayoutParams(-1,dp(a,23),Gravity.BOTTOM));
  ExoPlayer p=new ExoPlayer.Builder(a).build();p.setVolume(0);p.setTrackSelectionParameters(p.getTrackSelectionParameters().buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO,true).build());
  p.setVideoTextureView(video);p.setRepeatMode(Player.REPEAT_MODE_ONE);
  class Active implements Runnable,View.OnAttachStateChangeListener,ViewTreeObserver.OnScrollChangedListener{
   public void run(){
    if(current!=this)return;
    current=null;box.removeOnAttachStateChangeListener(this);
    if(box.getViewTreeObserver().isAlive())box.getViewTreeObserver().removeOnScrollChangedListener(this);
    p.release();box.removeView(video);box.removeView(status);
   }
   public void onScrollChanged(){if(!box.isShown()||!box.getGlobalVisibleRect(new Rect()))run();}
   public void onViewAttachedToWindow(View v){}
   public void onViewDetachedFromWindow(View v){run();}
  }
  Active active=new Active();current=active;
  box.addOnAttachStateChangeListener(active);box.getViewTreeObserver().addOnScrollChangedListener(active);
  p.addListener(new Player.Listener(){
   public void onPlayerError(PlaybackException e){status.setText("预览加载失败");}
   public void onVideoSizeChanged(VideoSize v){
    if(v.width<=0||v.height<=0||box.getHeight()==0)return;
    float scale=(float)v.width*box.getHeight()/(v.height*box.getWidth());
    Matrix matrix=new Matrix();matrix.setScale(Math.max(1,scale),Math.max(1,1/scale),box.getWidth()/2f,box.getHeight()/2f);video.setTransform(matrix);
   }
   public void onIsPlayingChanged(boolean playing){if(playing)status.setText("静音预览 · 左右滑动调整进度");}
  });
  video.setOnTouchListener(new View.OnTouchListener(){
   float x,y;long start,target;boolean dragging;
   public boolean onTouch(View v,MotionEvent e){
    float dx=e.getX()-x;
    switch(e.getActionMasked()){
     case 0 -> {x=e.getX();y=e.getY();dragging=false;start=target=p.getCurrentPosition();}
     case 2 -> {
      if(Math.abs(dx)>dp(a,8)&&Math.abs(dx)>Math.abs(e.getY()-y)&&p.isCurrentMediaItemSeekable())dragging=true;
      if(dragging){v.getParent().requestDisallowInterceptTouchEvent(true);target=SwipeSeek.target(start,dx,v.getWidth(),p.getDuration());status.setText(clock(target)+" / "+clock(p.getDuration()));}
     }
     case 1 -> {
      if(dragging)p.seekTo(target);
      else if(Math.abs(dx)<dp(a,8)&&Math.abs(e.getY()-y)<dp(a,8)){active.run();card.performClick();}
     }
    }
    return true;
   }
  });
  if(!m.online()){p.setMediaItem(MediaItem.fromUri(m.uri()));p.prepare();p.play();return;}
  pool.execute(()->{try{
   var r=new OnlineResolver().resolve(new OnlineLibrary.Entry(m.uri(),m.title(),"bili"));
   if(r.mediaUrl()==null)throw new IOException();
   a.runOnUiThread(()->{if(current!=active)return;
    var http=new androidx.media3.datasource.DefaultHttpDataSource.Factory().setUserAgent(OnlineResolver.UA).setDefaultRequestProperties(Collections.singletonMap("Referer",r.referer()));
    p.setMediaSource(new androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(r.mediaUrl())));p.prepare();p.play();
   });
  }catch(Exception e){a.runOnUiThread(()->status.setText("无法预览该链接"));}});
 }
}
