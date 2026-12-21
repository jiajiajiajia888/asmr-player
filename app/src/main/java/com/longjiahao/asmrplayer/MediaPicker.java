package com.longjiahao.asmrplayer;
import android.app.*;
import android.widget.*;
import android.view.*;
import java.util.*;

final class MediaPicker {
 final Mixer mix;
 final MainActivity a;
 final boolean bottom;
 final Dialog dlg;
 final LinearLayout list;
 final EditText query;
 final CollectionLibrary library;
 final List<MediaRef> items=new ArrayList<>();
 final List<String> recent=new ArrayList<>();
 final List<Button> buttons=new ArrayList<>();
 int tab;
 MediaPicker(Mixer m,boolean b){
  mix=m;a=m.a;bottom=b;dlg=new Dialog(a,R.style.GlassDialog);
  list=m.line(true);query=new EditText(a);library=new CollectionLibrary(a);
  Map<String,MediaRef> map=new LinkedHashMap<>();
  for(MediaRef ref:a.mixChoices())if(ref.playable())map.put(ref.uri(),ref);
  for(int i=0;i<20;i++){
   String key=m.pref.getString("recent"+i,"");
   if(map.containsKey(key)&&!recent.contains(key)){recent.add(key);items.add(map.remove(key));}
  }
  items.addAll(map.values());
 }
 int dp(int n){return mix.dp(n);}
 void show(){
  LinearLayout panel=mix.line(true);panel.setPadding(dp(14),dp(12),dp(14),0);
  LinearLayout head=mix.line(false);
  head.addView(LibraryStyle.text(a,bottom?"为 B 选择媒体":"为 A 选择媒体",20,true),mix.weight());
  head.addView(mix.button("取消",v->dlg.dismiss()),dp(58),-1);panel.addView(head,-1,dp(48));
  query.setHint("搜索标题或链接");query.setSingleLine();query.setTextSize(15);query.setTextColor(0xffffffff);query.setHintTextColor(0xffa7afba);
  query.setBackground(GlassStyle.control(a,GlassStyle.Material.SELECTED,16));query.setPadding(dp(14),0,dp(14),0);panel.addView(query,-1,dp(44));
  LinearLayout tabs=mix.line(false);
  for(String label:new String[]{"全部","最近","B站","视频","音乐","收藏"}){
   int pos=buttons.size();Button button=mix.button(label,v->{tab=pos;render();});buttons.add(button);tabs.addView(button,mix.weight());
  }
  panel.addView(tabs,-1,dp(46));
  ScrollView scroll=new ScrollView(a);scroll.addView(list);panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  query.addTextChangedListener(new android.text.TextWatcher(){
   public void afterTextChanged(android.text.Editable e){render();}
   public void beforeTextChanged(CharSequence s,int i,int j,int k){}
   public void onTextChanged(CharSequence s,int i,int j,int k){}
  });
  dlg.setContentView(panel);dlg.show();Window w=dlg.getWindow();GlassWindow.apply(w);
  w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  w.setGravity(Gravity.BOTTOM);
  var metrics=a.getResources().getDisplayMetrics();
  w.setLayout(Math.min(metrics.widthPixels,dp(940)),(int)(metrics.heightPixels*.88));
  list.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol)list.post(this::render);});
  render();
 }
 void render(){
  for(int i=0;i<buttons.size();i++){
   Button b=buttons.get(i);b.setTextColor(i==tab?GlassStyle.ACCENT:0xffb2bac5);
   b.setBackground(i==tab?GlassStyle.control(a,GlassStyle.Material.SELECTED,14):null);
  }
  ((ScrollView)list.getParent()).scrollTo(0,0);list.removeAllViews();
  int width=Math.max(dp(260),list.getWidth()),cols=Math.max(2,width/dp(195)),count=0;
  String term=query.getText().toString().trim().toLowerCase(Locale.ROOT);
  LinearLayout row=null;
  for(MediaRef m:items){
   boolean fav=library.favorite(m.uri());
   if(!switch(tab){case 1->recent.contains(m.uri());case 2->m.online();case 3->!m.online()&&m.video();case 4->!m.video();case 5->fav;default->true;})continue;
   if(!(m.title()+" "+m.uri()).toLowerCase(Locale.ROOT).contains(term))continue;
   if(count++%cols==0){row=mix.line(false);row.setGravity(Gravity.TOP);list.addView(row,-1,-2);}
   LinearLayout card=mix.line(true);LibraryStyle.card(card,false);card.setClipToOutline(true);
   FrameLayout frame=new FrameLayout(a);ImageView art=LibraryStyle.badge(a,m.online()?"bili":m.video()?"video":"music",GlassStyle.ACCENT);
   frame.addView(art,new FrameLayout.LayoutParams(-1,-1));
   TextView duration=LibraryStyle.text(a,"",11,true);duration.setBackgroundColor(0xaa0d1116);duration.setPadding(dp(4),0,dp(4),0);
   frame.addView(duration,new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.END));Covers.bind(art,m,duration);
   card.addView(frame,-1,width/cols*9/16);
   TextView title=LibraryStyle.text(a,m.title(),14,true);title.setLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setPadding(dp(8),dp(5),dp(6),0);card.addView(title);
   String status=(m.online()?"B站":m.video()?"视频":"音频")+(a.downloaded(m)?" · 已下载":"");
   if(m.uri().equals(mix.s.sourceUri))status+=" · A "+Covers.clock(mix.s.player.getCurrentPosition());
   if(mix.s.trackB!=null&&m.uri().equals(mix.s.trackB.uri()))status+=" · B "+Covers.clock(mix.s.second.getCurrentPosition());
   TextView info=LibraryStyle.text(a,(fav?"♥ ":"")+status,11,false);info.setPadding(dp(8),dp(4),dp(6),dp(8));card.addView(info);
   card.setOnClickListener(v->{dlg.dismiss();mix.assign(m,bottom);});
   var lp=new LinearLayout.LayoutParams(width/cols-dp(8),-2);lp.setMargins(dp(4),dp(6),dp(4),dp(6));row.addView(card,lp);
  }
  if(count==0){TextView empty=LibraryStyle.text(a,term.isEmpty()?"这里还没有媒体":"没有匹配的媒体",15,false);empty.setGravity(Gravity.CENTER);list.addView(empty,-1,dp(120));}
 }
}
