package com.longjiahao.asmrplayer;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import static com.longjiahao.asmrplayer.OfflineService.*;

final class Downloads {
 static final int PICK=1950;
 final MainActivity a;
 final SharedPreferences pref;
 final LinearLayout root,rows;
 final Handler h=new Handler(Looper.getMainLooper());
 final ExecutorService io=Executors.newSingleThreadExecutor();
 boolean done,video,visible;
 int generation,seen;
 Job pending;
 final Set<String> selected=new HashSet<>();
 final List<MediaRef> files=new ArrayList<>();
 final Map<String,Long> sizes=new HashMap<>();
 final Button[] filters=new Button[4];
 final Button batch,folder;
 final OnlinePanel online;
 final View catalog,types,scroll;
 int tab;
 final List<MediaRef> extra=new ArrayList<>();
 final Map<String,MediaRef> local=new HashMap<>();
 Downloads(MainActivity a,OnlinePanel online){
  this.a=a;this.online=online;pref=prefs(a);load(a);
  root=column();root.setPadding(dp(12),dp(10),dp(12),0);
  LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);
  head.addView(label("bilibili",23),weight());
  folder=button("文件夹");head.addView(folder);folder.setOnClickListener(v->pick());
  Button add=button("添加链接");head.addView(add);add.setOnClickListener(v->online.paste());
  root.addView(head);
  String[] titles={"全部","未下载","正在下载","已下载"};
  LinearLayout bar=new LinearLayout(a);root.addView(bar);
  for(int i=0;i<4;i++){final int k=i;Button b=filters[i]=button(titles[i]);b.setTextSize(13);b.setPadding(0,0,0,0);bar.addView(b,weight());b.setOnClickListener(v->{tab=k;refresh();});}
  a.downloads=this;catalog=online.createView();root.addView(catalog,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout line=new LinearLayout(a);types=line;root.addView(line);
  for(int i=0;i<2;i++){boolean movie=i==1;Button b=button(movie?"↓ 视频":"↓♪ 音频");line.addView(b,weight());b.setOnClickListener(v->{video=movie;refresh();});}
  batch=button("管理");line.addView(batch,weight());batch.setOnClickListener(v->manage());
  ScrollView sc=new ScrollView(a);scroll=sc;rows=column();sc.addView(rows);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
 }
 void open(int page){tab=page;a.showPage(3);}
 MediaRef file(OnlineLibrary.Entry e,boolean movie){return local.get(movie+e.url());}
 boolean busy(OnlineLibrary.Entry e,boolean movie){for(Job j:jobs)if(j.video==movie&&j.link.equals(e.url()))return true;return false;}
 boolean missing(OnlineLibrary.Entry e){return file(e,true)==null&&file(e,false)==null&&!busy(e,true)&&!busy(e,false);}
 void play(MediaRef item){
  List<MediaRef> group=new ArrayList<>();
  for(MediaRef m:online.references()){
   MediaRef f=local.get(item.video()+m.uri());if(f!=null)group.add(f);
  }
  if(!group.contains(item))group.add(item);
  a.startQueue(group,group.indexOf(item));
 }
 void request(OnlineLibrary.Entry e,boolean movie){
  MediaRef f=file(e,movie);
  if(f!=null){play(f);return;}
  if(busy(e,movie)){video=movie;open(2);return;}
  pending=new Job(UUID.randomUUID().toString(),e.url(),e.title(),movie);
  if(pref.contains("tree"))enqueue();else pick();
 }
 Button arrow(OnlineLibrary.Entry e,boolean movie){
  Button b=button(movie?"↓":"↓♪");b.setTextSize(movie?21:16);b.setSingleLine(true);b.setMinimumWidth(0);b.setMinWidth(0);b.setPadding(0,0,0,0);
  boolean ready=file(e,movie)!=null,active=busy(e,movie);
  b.setBackground(GlassStyle.control(a,GlassStyle.Material.QUIET,10));
  b.setTextColor(ready?(movie?GlassStyle.ACCENT:0xffc69cff):active?0xff76baff:GlassStyle.MUTED);
  b.setContentDescription((ready?"播放本地":active?"查看下载任务":"下载")+(movie?"视频":"音频"));
  b.setOnClickListener(v->request(e,movie));return b;
 }
 LinearLayout.LayoutParams weight(){var lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.setMargins(dp(2),dp(3),dp(2),dp(3));return lp;}
 int dp(int x){return Math.round(a.getResources().getDisplayMetrics().density*x);}
 LinearLayout column(){var l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);return l;}
 TextView label(String t,int size){return LibraryStyle.text(a,t,size,size>=16);}
 Button button(String t){return GlassStyle.button(a,t,14,GlassStyle.Material.PANEL);}
 void toast(String t){Toast.makeText(a,t,Toast.LENGTH_LONG).show();}
 void choose(OnlineLibrary.Entry e){
  new AlertDialog.Builder(a).setTitle("下载到本机").setItems(new String[]{"仅下载音频 · M4A","下载视频 · MP4"},(d,i)->{
   request(e,i==1);
  }).setNegativeButton("取消",null).show();
 }
 void enqueue(){
  if(pending==null)return;
  if(Build.VERSION.SDK_INT>=33&&!pref.getBoolean("asked",false)&&a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
   pref.edit().putBoolean("asked",true).apply();
   a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},1951);
  }
  done=false;video=pending.video;add(a,pending);pending=null;open(2);
 }
 void pick(){
  if(!jobs.isEmpty()&&jobs.stream().anyMatch(j->RUN.equals(j.state)||COPY.equals(j.state)||WAIT.equals(j.state))){toast("请先暂停下载再更换文件夹");return;}
  new AlertDialog.Builder(a).setTitle("选择共享文件夹").setMessage("请在手机存储中新建或选择专用文件夹。卸载后文件仍保留，重装后重新选择同一目录即可识别 ASMR- 开头的下载文件。")
   .setPositiveButton("选择文件夹",(d,w)->a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),PICK))
   .setNegativeButton("取消",(d,w)->pending=null).setOnCancelListener(d->pending=null).show();
 }
 void picked(Intent data){
  if(data==null||data.getData()==null){pending=null;return;}
  try{
   Uri tree=data.getData();a.getContentResolver().takePersistableUriPermission(tree,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
   pref.edit().putString("tree",tree.toString()).apply();
   if(pending!=null)enqueue();else{open(3);}
  }catch(Exception e){toast("无法取得文件夹权限，请重新选择");}
 }
 void show(boolean active){visible=active;h.removeCallbacks(tick);if(active){refresh();h.postDelayed(tick,800);}}
 final Runnable tick=new Runnable(){public void run(){
  if(!visible)return;
  if(seen!=revision)refresh();
  else if(tab==2)for(int i=0;i<rows.getChildCount();i++){
   View v=rows.getChildAt(i);if(v.getTag() instanceof Job j)update((LinearLayout)v,j);
  }
  h.postDelayed(this,800);
 }};
 void close(){visible=false;generation++;h.removeCallbacksAndMessages(null);io.shutdownNow();}
 void refresh(){
  Covers.stop();done=tab==3;catalog.setVisibility(tab<2?View.VISIBLE:View.GONE);types.setVisibility(tab>=2?View.VISIBLE:View.GONE);scroll.setVisibility(types.getVisibility());for(int k=0;k<2;k++)((Button)((LinearLayout)types).getChildAt(k)).setTextColor((k==1)==video?GlassStyle.ACCENT:GlassStyle.MUTED);
  int token=++generation;seen=revision;rows.removeAllViews();selected.clear();files.clear();sizes.clear();
  for(int i=0;i<4;i++){
   boolean on=i==tab;
   filters[i].setBackground(GlassStyle.control(a,on?GlassStyle.Material.SELECTED:GlassStyle.Material.QUIET,14));
   filters[i].setTextColor(on?GlassStyle.ACCENT:GlassStyle.MUTED);
  }
  batch.setVisibility(View.GONE);
  if(tab==2){
   for(Job j:jobs)if(j.video==video){
    var row=card(j.file());row.setTag(j);row.addView(label("",13));
    row.addView(new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal));
    LinearLayout actions=new LinearLayout(a);
    Button pause=button("暂停"),cancel=button("取消");
    actions.addView(pause,weight());actions.addView(cancel,weight());row.addView(actions);
    pause.setOnClickListener(v->{if(COPY.equals(j.state))return;if(RUN.equals(j.state)||WAIT.equals(j.state))j.state=PAUSE;else runJob(a,j);update(row,j);});
    cancel.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("取消下载并清除未完成数据？").setMessage(j.file()).setPositiveButton("取消下载",(d,w)->{if(!COPY.equals(j.state)){j.state=PAUSE;remove(a,j);refresh();}}).setNegativeButton("返回",null).show());
    update(row,j);
   }
   if(rows.getChildCount()==0)rows.addView(label("暂无"+(video?"视频":"音频")+"下载任务",15));
   return;
  }
  if(!pref.contains("tree")){if(tab<2){online.refreshLibrary();return;}rows.addView(label("点右上角「文件夹」找回已下载文件",15));return;}
  Uri tree=Uri.parse(pref.getString("tree",""));
  boolean category=video;
  rows.addView(label("正在读取文件夹…",14));
  io.execute(()->{
   var found=new ArrayList<MediaRef>();var all=new ArrayList<MediaRef>();Map<String,Long> bytes=new HashMap<>();
   Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
   try(var c=a.getContentResolver().query(children,new String[]{"document_id","_display_name","_size"},null,null,null)){
    while(c.moveToNext()){
     String name=c.getString(1);if(name==null||!name.startsWith("ASMR-")||!(name.endsWith(".mp4")||name.endsWith(".m4a")))continue;
     String uri=DocumentsContract.buildDocumentUriUsingTree(tree,c.getString(0)).toString();
     if(uri.equals(OfflineService.writing)||pref.getBoolean("hide:"+uri,false))continue;
     MediaRef f=new MediaRef(uri,name.substring(5),name.endsWith(".mp4"),"");all.add(f);if(f.video()==category)found.add(f);bytes.put(uri,c.getLong(2));
    }
    h.post(()->{if(token!=generation)return;local.clear();extra.clear();
    var catalogItems=online.references();Set<String> urls=new HashSet<>();
    for(MediaRef m:catalogItems)urls.add(m.uri());
    for(MediaRef f:all){
     String link=pref.getString("cover:"+f.uri(),null);
     if(link==null){
      int count=0;
      for(MediaRef m:catalogItems)if(f.title().equals(OnlineLink.safeName(m.title())+(f.video()?".mp4":".m4a"))){link=m.uri();count++;}
      if(count!=1)link=null;
     }
     if(link!=null && urls.contains(link)&&!local.containsKey(f.video()+link))local.put(f.video()+link,f);
     else extra.add(f);
    }
    if(tab<2){online.refreshLibrary();return;}
    files.addAll(found);sizes.putAll(bytes);display();});
   }catch(Exception e){h.post(()->{if(token==generation){local.clear();extra.clear();if(tab<2){online.refreshLibrary();toast("请重新选择下载文件夹");return;}rows.removeAllViews();rows.addView(label("无法读取，请重新选择文件夹",15));}});}
  });
 }
 String size(long n){return String.format(Locale.CHINA,"%.1f MB",n/1048576d);}
 void update(LinearLayout row,Job j){
  int percent=j.total>0?(int)(100*j.size/j.total):0;
  ((TextView)row.getChildAt(1)).setText(j.state+" · "+size(j.size)+(j.total>0?" / "+size(j.total)+" · "+percent+"%":""));
  ((ProgressBar)row.getChildAt(2)).setProgress(percent);
  var actions=(LinearLayout)row.getChildAt(3);
  ((Button)actions.getChildAt(0)).setText(RUN.equals(j.state)||WAIT.equals(j.state)?"暂停":PAUSE.equals(j.state)?"继续":"重试");
  actions.setVisibility(COPY.equals(j.state)?View.GONE:View.VISIBLE);
 }
 LinearLayout card(String name){
  var row=column();row.setPadding(dp(14),dp(12),dp(14),dp(12));LibraryStyle.card(row,false);
  row.addView(label(name,16));LibraryStyle.addCard(rows,row);return row;
 }
 void display(){
  rows.removeAllViews();batch.setVisibility(View.VISIBLE);batch.setText("管理 · "+files.size()+" 项");
  if(files.isEmpty())rows.addView(label("暂无已下载的"+(video?"视频":"音频"),15));
  for(int i=0;i<files.size();i++){
   int index=i;MediaRef item=files.get(i);var row=card(item.title());FrameLayout box=new FrameLayout(a);box.addView(Covers.thumb(a,item),new FrameLayout.LayoutParams(-1,-1));row.addView(box,0,new LinearLayout.LayoutParams(-1,dp(142)));if(item.video())Covers.attach(a,row,box,item);
   var line=new LinearLayout(a);line.setGravity(Gravity.CENTER_VERTICAL);
   line.addView(label(size(sizes.get(item.uri())),13),weight());
   var more=LibraryStyle.more(a,item.title());line.addView(more,new LinearLayout.LayoutParams(dp(48),dp(48)));
   row.addView(line);row.setOnClickListener(v->a.startQueue(new ArrayList<>(files),index));
   more.setOnClickListener(v->actions(Collections.singletonList(item)));
  }
 }
 void manage(){
  String[] names=files.stream().map(MediaRef::title).toArray(String[]::new);
  selected.clear();
  new AlertDialog.Builder(a).setTitle("管理下载").setMultiChoiceItems(names,null,(d,i,on)->{if(on)selected.add(files.get(i).uri());else selected.remove(files.get(i).uri());})
   .setPositiveButton("管理所选",(d,w)->{List<MediaRef> list=new ArrayList<>();for(var f:files)if(selected.contains(f.uri()))list.add(f);if(!list.isEmpty())actions(list);})
   .setNeutralButton("恢复移出项",(d,w)->{var ed=pref.edit();for(String key:pref.getAll().keySet())if(key.startsWith("hide:"))ed.remove(key);ed.apply();refresh();}).setNegativeButton("取消",null).show();
 }
 void actions(List<MediaRef> items){
  new AlertDialog.Builder(a).setTitle("已选 "+items.size()+" 项").setItems(items.size()==1&&pref.contains("cover:"+items.get(0).uri())?new String[]{"仅移出下载列表","删除本地文件","在线播放视频"}:new String[]{"仅移出下载列表","删除本地文件"},(d,i)->{
   if(i==2){MediaRef f=items.get(0);online.restore(pref.getString("cover:"+f.uri(),""),f.title(),0);return;}
   if(i==0){var ed=pref.edit();for(var f:items)ed.putBoolean("hide:"+f.uri(),true);ed.apply();refresh();return;}
   StringBuilder paths=new StringBuilder("删除后无法恢复。\n");
   for(var f:items)paths.append(Uri.decode(f.uri())).append("\n");
   new AlertDialog.Builder(a).setTitle("确认删除本地文件？").setMessage(paths).setNegativeButton("取消",null).setPositiveButton("确认删除",(x,y)->io.execute(()->{
    int count=0;for(var f:items)try{if(DocumentsContract.deleteDocument(a.getContentResolver(),Uri.parse(f.uri())))count++;}catch(Exception ignored){}
    int n=count;h.post(()->{if(!a.isDestroyed()){toast("已删除 "+n+" / "+items.size()+" 项");refresh();}});
   })).show();
  }).show();
 }
}


