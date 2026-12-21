package com.longjiahao.asmrplayer;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.util.concurrent.*;

/** Sharing, link records, and explicit destination downloads are independent. */
public final class OnlinePanel {
 private static final int PLAY=0,DOWNLOAD=1,SAVE=2;
 public interface Host {void play(OnlineResolver.Result source,String link,String title,long position);Button heart(OnlineLibrary.Entry entry);void addTo(OnlineLibrary.Entry entry);void information(OnlineLibrary.Entry entry);void next(OnlineLibrary.Entry entry);void download(OnlineLibrary.Entry entry);}
 private final Activity activity;private final Host host;private final OnlineLibrary library;private final Handler main=new Handler(Looper.getMainLooper());private final ExecutorService network=Executors.newFixedThreadPool(2);
 private AlertDialog resolvingDialog;private Future<?> resolvingTask;private LinearLayout rows;private int generation;private boolean destroyed;
 public OnlinePanel(Activity activity,Host host){this.activity=activity;this.host=host;library=new OnlineLibrary(activity);}
 public View createView(){ScrollView scroll=new ScrollView(activity);rows=column();rows.setPadding(dp(3),dp(4),dp(3),dp(20));scroll.addView(rows);render();return scroll;}
 private void render(){if(rows==null)return;rows.removeAllViews();LinearLayout heading=new LinearLayout(activity);heading.setGravity(Gravity.CENTER_VERTICAL);Downloads dl=((MainActivity)activity).downloads;heading.addView(text(dl!=null&&dl.tab==1?"未下载":"全部",16,true),new LinearLayout.LayoutParams(0,-2,1));rows.addView(heading);
  Button backup=button("备份与恢复");
  backup.setOnClickListener(v->new AlertDialog.Builder(activity).setTitle("在线列表")
    .setItems(new String[]{"导出 B 站链接与名称","合并备份，保留已有名称"},(d,i)->pickBackup(i==0))
    .setNegativeButton("取消",null).show());
  heading.addView(backup);
  Covers.toggle(activity,heading,"online",this::render);int number=0;for(OnlineLibrary.Entry entry:library.list()){
   if(dl==null||dl.tab==1&&!dl.missing(entry))continue;
   MediaRef movie=dl.file(entry,true),audio=dl.file(entry,false);
   LinearLayout row=new LinearLayout(activity);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(16),dp(4),dp(16));LibraryStyle.card(row,false);ImageView platform=new ImageView(activity);UiIcon icon=new UiIcon(entry.platform(),GlassStyle.TEXT);platform.setImageDrawable(icon);platform.setContentDescription(entry.platform().equals("bili")?"B站":"抖音");row.addView(platform,new LinearLayout.LayoutParams(dp(38),dp(38)));TextView title=text(entry.title()+(entry.platform().equals("bili")?"":" · 不再支持"),16,true);title.setMaxLines(2);title.setPadding(dp(12),0,dp(4),0);row.addView(title,new LinearLayout.LayoutParams(0,-2,1));row.addView(host.heart(entry),new LinearLayout.LayoutParams(dp(48),dp(48)));Button more=LibraryStyle.more(activity,entry.title());more.setContentDescription(entry.title()+"操作");row.addView(more,new LinearLayout.LayoutParams(dp(48),dp(48)));row.setOnClickListener(v->{if(movie!=null||audio!=null)dl.play(movie!=null?movie:audio);else if(dl.a.mix.s!=null&&dl.a.mix.s.dual)dl.a.startQueue(java.util.Collections.singletonList(MediaRef.online(entry)),0);else {dl.a.remember(MediaRef.online(entry));start(entry,PLAY,false,true,0);}});more.setOnClickListener(v->{if(!entry.platform().equals("bili")){legacyMenu(entry);return;}new AlertDialog.Builder(activity).setTitle(entry.title()).setItems(new String[]{"在线播放","下载","重命名","在原平台打开","移出在线列表","加入清单","信息","下一首播放","在播放器 A 播放","在播放器 B 播放"},(d,which)->{if(which>=8){((MainActivity)activity).assignMix(movie!=null?movie:audio!=null?audio:MediaRef.online(entry),which==9);return;}if(which==0)start(entry,PLAY,false,true,0);else if(which==1)start(entry,DOWNLOAD,false,true,0);else if(which==2)rename(entry);else if(which==3)openOriginal(entry.url());else if(which==4){library.remove(entry.url());render();}else if(which==5)host.addTo(entry);else if(which==6)host.information(entry);else host.next(entry);}).setNegativeButton("返回",null).show();});
   if(entry.platform().equals("bili")){
    LinearLayout actions=new LinearLayout(activity);row.removeView(more);
    View heart=row.getChildAt(2);row.removeView(heart);
    for(View action:new View[]{dl.arrow(entry,false),dl.arrow(entry,true),heart,more})actions.addView(action,new LinearLayout.LayoutParams(0,dp(44),1));
    if(Covers.grid(activity,"online"))row.addView(actions,new LinearLayout.LayoutParams(-1,dp(44)));
    else{LinearLayout labels=column();row.removeView(title);labels.addView(title,new LinearLayout.LayoutParams(-1,-2));labels.addView(actions);row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));}
   }
   Covers.add(activity,rows,row,platform,movie==null?MediaRef.online(entry):movie,"online",number++);}
  if(dl!=null&&dl.tab==0)for(MediaRef item:dl.extra){
   LinearLayout row=new LinearLayout(activity);row.setGravity(Gravity.CENTER_VERTICAL);LibraryStyle.card(row,false);
   ImageView art=LibraryStyle.badge(activity,item.video()?"video":"music",GlassStyle.ACCENT);row.addView(art);
   TextView title=text(item.title(),14,true);title.setMaxLines(2);row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
   Button more=LibraryStyle.more(activity,item.title());more.setOnClickListener(v->dl.actions(java.util.Collections.singletonList(item)));row.addView(more,new LinearLayout.LayoutParams(dp(44),dp(44)));
   row.setOnClickListener(v->dl.play(item));Covers.add(activity,rows,row,art,item,"online",number++);
  }
  if(number==0&&dl!=null)rows.addView(LibraryStyle.empty(activity,"online",dl.tab==1?"没有未下载的链接":"还没有保存链接","点上方的添加链接导入 B 站视频。"));
 }
 public java.util.List<MediaRef> references(){java.util.List<MediaRef> result=new java.util.ArrayList<>();for(OnlineLibrary.Entry e:library.list())if(e.platform().equals("bili"))result.add(MediaRef.online(e));return result;}
 public void refreshLibrary(){render();}
 public void acceptIntent(Intent intent){if(Intent.ACTION_SEND.equals(intent.getAction())){String value=intent.getStringExtra(Intent.EXTRA_TEXT);if(value!=null)showShare(value);intent.setAction(null);}}
 static final int EXPORT=1931, IMPORT=1932;
 private void pickBackup(boolean writing){
  if(writing && references().isEmpty()){message("没有可备份的 B 站链接");return;}
  Intent pick=new Intent(writing?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
    .addCategory(Intent.CATEGORY_OPENABLE).setType(writing?"text/plain":"*/*");
  if(writing)pick.putExtra(Intent.EXTRA_TITLE,"ASMR播放器-在线列表.txt");
  try{activity.startActivityForResult(pick,writing?EXPORT:IMPORT);}
  catch(ActivityNotFoundException e){message("无法打开文件选择器");}
 }
 void backupResult(int request,int result,Intent data){
  if(result!=Activity.RESULT_OK || data==null || data.getData()==null)return;
  Uri uri=data.getData();
  if(!"content".equals(uri.getScheme())){message("请选择系统文件中的备份");return;}
  var snapshot=library.list();
  network.execute(()->{
   try{
    if(request==EXPORT){
     byte[] bytes=LinkBackup.encode(snapshot);
     try(OutputStream out=activity.getContentResolver().openOutputStream(uri,"wt")){out.write(bytes);}
     main.post(()->{if(!destroyed)message("在线列表已导出");});
    }else{
     java.util.List<OnlineLibrary.Entry> items;
     try(InputStream in=activity.getContentResolver().openInputStream(uri)){items=LinkBackup.decode(in);}
     main.post(()->{if(!destroyed){int count=library.merge(items);render();message("新增 "+count+" 条，跳过重复 "+(items.size()-count)+" 条");}});
    }
   }catch(Exception e){main.post(()->{if(!destroyed)message(request==EXPORT?"导出失败，请检查保存位置或列表大小":"读取失败，请选择完整的在线列表备份");});}
  });
 }
 private void quietStart(AlertDialog dialog,LinearLayout panel){
  panel.setFocusableInTouchMode(true);
  panel.requestFocus();
  Window window=dialog.getWindow();
  if(window!=null)window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
 }
 void paste(){
  LinearLayout panel=column();
  panel.setPadding(dp(22),dp(8),dp(22),dp(8));
  Button detect=button("识别剪贴板");
  panel.addView(detect,new LinearLayout.LayoutParams(-1,dp(48)));
  EditText input=new EditText(activity);
  input.setHint("粘贴链接或完整分享文字");
  panel.addView(input);
  AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("添加在线链接").setView(panel)
    .setPositiveButton("继续",null).setNegativeButton("取消",null).create();
  quietStart(dialog,panel);
  detect.setOnClickListener(v->{
   try{
    ClipboardManager manager=activity.getSystemService(ClipboardManager.class);
    ClipData clip=manager==null?null:manager.getPrimaryClip();
    if(clip==null || clip.getItemCount()==0){message("剪贴板为空或无法读取，请手动粘贴");return;}
    for(int i=0;i<clip.getItemCount();i++){
     ClipData.Item item=clip.getItemAt(i);
     CharSequence value=item.getText();
     if(value==null && item.getUri()!=null)value=item.getUri().toString();
     if(value==null)continue;
     String share=value.toString();
     try{OnlineLink.parse(share);}catch(IllegalArgumentException ignored){continue;}
     dialog.dismiss();
     showShare(share);
     return;
    }
    message("剪贴板中没有识别到 B 站链接");
   }catch(SecurityException denied){message("无法读取剪贴板，请手动粘贴");}
  });
  dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String share=input.getText().toString();
   try{OnlineLink.parse(share);}catch(IllegalArgumentException invalid){message(invalid.getMessage());return;}
   dialog.dismiss();
   showShare(share);
  }));
  dialog.show();
  detect.postDelayed(()->{if(dialog.isShowing()&&input.length()==0&&!input.hasFocus())detect.performClick();},220);
 }
 public void showShare(String text){try{OnlineLink.Link link=OnlineLink.parse(text);String seed=text.replaceAll("https?://\\S+","").trim();if(seed.isBlank() || seed.length()>160)seed="B站视频";final String initial=seed;LinearLayout panel=column();panel.setPadding(dp(22),dp(8),dp(22),dp(8));EditText title=new EditText(activity);title.setText(initial);title.setHint("作品名称，可修改");panel.addView(title);CheckBox save=new CheckBox(activity);save.setChecked(true);save.setText("保存链接到在线列表");save.setTextColor(GlassStyle.TEXT);panel.addView(save);panel.addView(text("在线播放和下载会先检查平台是否提供可用地址。",13,false));AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("接收在线链接").setView(panel).setPositiveButton("在线播放",null).setNegativeButton("下载",null).setNeutralButton("仅保存链接",null).create();quietStart(dialog,panel);dialog.setOnShowListener(d->{for(int mode=0;mode<3;mode++){final int action=mode;int which=mode==0?AlertDialog.BUTTON_POSITIVE:mode==1?AlertDialog.BUTTON_NEGATIVE:AlertDialog.BUTTON_NEUTRAL;dialog.getButton(which).setOnClickListener(v->{String name=title.getText().toString().trim();if(name.isBlank()){title.setError("请输入名称");return;}dialog.dismiss();start(new OnlineLibrary.Entry(link.url(),name,link.platform()),action,save.isChecked() || action==SAVE,!name.equals(initial),0);});}});dialog.show();}catch(IllegalArgumentException error){message(error.getMessage());}}
 private void legacyMenu(OnlineLibrary.Entry entry){new AlertDialog.Builder(activity).setTitle("不再支持此平台链接").setItems(new String[]{"重命名","在原平台打开","移出在线列表","加入清单","信息"},(d,which)->{if(which==0)rename(entry);else if(which==1)openOriginal(entry.url());else if(which==2){library.remove(entry.url());render();}else if(which==3)host.addTo(entry);else host.information(entry);}).setNegativeButton("返回",null).show();}
 private void rename(OnlineLibrary.Entry entry){EditText title=new EditText(activity);title.setText(entry.title());AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("重命名链接").setView(title).setPositiveButton("保存",null).setNegativeButton("取消",null).create();dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String name=title.getText().toString().trim();if(name.isBlank()){title.setError("请输入名称");return;}library.save(new OnlineLibrary.Entry(entry.url(),name,entry.platform()));render();dialog.dismiss();}));dialog.show();}
 public void restore(String url,String title,long position){try{OnlineLink.Link link=OnlineLink.parse(url);start(new OnlineLibrary.Entry(link.url(),title,link.platform()),PLAY,false,true,position);}catch(IllegalArgumentException error){message(error.getMessage());}}
 private void start(OnlineLibrary.Entry entry,int action,boolean save,boolean keepTitle,long position){if(!entry.platform().equals("bili")){message("1.7已移除抖音链接功能，旧记录可查看或移除");return;}if(action==DOWNLOAD){if(save){library.save(entry);render();}host.download(entry);return;}if(save){library.save(entry);render();}cancelResolve();int token=++generation;AlertDialog wait=new AlertDialog.Builder(activity).setTitle(action==SAVE?"正在获取名称":"正在解析在线链接").setMessage("首次加载可能需要一些时间").setNegativeButton("取消",(d,w)->cancelResolve()).create();wait.setOnCancelListener(d->cancelResolve());resolvingDialog=wait;wait.show();resolvingTask=network.submit(()->{try{OnlineResolver.Result result=new OnlineResolver(activity).resolve(entry,action!=SAVE);main.post(()->{if(destroyed || token!=generation){if(!destroyed)wait.dismiss();return;}wait.dismiss();String name=keepTitle?entry.title():result.title();if(save){library.save(new OnlineLibrary.Entry(entry.url(),name,entry.platform()));render();}if(action==SAVE){message("链接已保存");return;}if(result.mediaUrl()==null){failure(entry,"当前未取得播放器可访问的完整MP4地址。链接可以保存，稍后重试或在原平台打开。");return;}if(action==PLAY)host.play(result,entry.url(),name,position);});}catch(Exception error){main.post(()->{if(destroyed || token!=generation){if(!destroyed)wait.dismiss();return;}wait.dismiss();failure(entry,"解析失败："+error.getMessage()+(save?"。链接记录已保留":""));});}});}
 public void cancelResolve(){generation++;if(resolvingTask!=null)resolvingTask.cancel(true);if(resolvingDialog!=null){resolvingDialog.dismiss();resolvingDialog=null;}}
 public void close(){cancelResolve();destroyed=true;network.shutdownNow();main.removeCallbacksAndMessages(null);}
 private void failure(OnlineLibrary.Entry entry,String text){new AlertDialog.Builder(activity).setTitle("暂时无法播放或下载").setMessage(text).setPositiveButton("在原平台打开",(d,w)->openOriginal(entry.url())).setNegativeButton("返回",null).show();}
 private void openOriginal(String url){try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(RuntimeException error){message("没有可以打开这个链接的应用");}}
 private void message(String text){Toast.makeText(activity,text,Toast.LENGTH_LONG).show();}
 private LinearLayout column(){LinearLayout l=new LinearLayout(activity);l.setOrientation(LinearLayout.VERTICAL);return l;}
 private TextView text(String value,int size,boolean bold){return LibraryStyle.text(activity,value,size,bold);}
 private Button button(String value){return GlassStyle.button(activity,value,14,GlassStyle.Material.PANEL);}
 private int dp(int value){return Math.round(value*activity.getResources().getDisplayMetrics().density);}
}
