package com.longjiahao.asmrplayer;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public final class OfflineService extends Service {
 static final String RUN="正在下载", WAIT="排队中", PAUSE="已暂停", COPY="正在保存";
 static final class Job {
  final String id,link,title; final boolean video;
  volatile String state=WAIT; volatile long size,total;
  Job(String id,String link,String title,boolean video){this.id=id;this.link=link;this.title=title;this.video=video;}
  String file(){return OnlineLink.safeName(title)+(video?".mp4":".m4a");}
 }
 static final List<Job> jobs=new CopyOnWriteArrayList<>();
 static volatile int revision; static volatile String writing;
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("offline-v1",0);}
 static File part(Context c,Job j){return new File(c.getFilesDir(),"partial-"+j.id);}
 static synchronized void load(Context c){
  if(loaded)return;
  loaded=true;
  for(var e:prefs(c).getAll().entrySet())if(e.getKey().startsWith("job-")){
   String[] v=e.getValue().toString().split("\n",3);
   if(v.length!=3)continue;
   Job j=new Job(e.getKey().substring(4),v[1],v[2],v[0].equals("v"));
   j.state=PAUSE;j.size=part(c,j).length();jobs.add(j);
  }
 }
 static boolean loaded;
 static void add(Context c,Job j){
  load(c);jobs.add(j);
  prefs(c).edit().putString("job-"+j.id,(j.video?"v":"a")+"\n"+j.link+"\n"+j.title).apply();
  runJob(c,j);
 }
 static void runJob(Context c,Job j){
  j.state=WAIT;
  try{c.startForegroundService(new Intent(c,OfflineService.class));}
  catch(RuntimeException e){j.state="无法启动后台服务，请重试";}
 }
 static void remove(Context c,Job j){
  jobs.remove(j);prefs(c).edit().remove("job-"+j.id).remove(j.id).apply();
  part(c,j).delete();revision++;
 }
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 volatile boolean closed;
 int latest;
 public IBinder onBind(Intent i){return null;}
 Notification note(String text){
  return new Notification.Builder(this,"offline").setSmallIcon(R.drawable.ic_playback_notification)
    .setContentTitle("ASMR播放器 · 下载").setContentText(text).setOngoing(true)
    .setContentIntent(PendingIntent.getActivity(this,55,new Intent(this,MainActivity.class).setAction("offline"),PendingIntent.FLAG_IMMUTABLE)).build();
 }
 public int onStartCommand(Intent i,int flags,int id){
  latest=id;
  getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("offline","离线下载",NotificationManager.IMPORTANCE_LOW));
  startForeground(735,note("正在准备下载"));
  worker.execute(()->{
   for(Job j:jobs){
    if(closed || !WAIT.equals(j.state))continue;
    j.state=RUN;
    try{transfer(j);}
    catch(Exception e){if(jobs.contains(j)&&!PAUSE.equals(j.state))j.state="失败 · "+(e.getMessage()==null?"请重试":e.getMessage());}
    finally{if(!jobs.contains(j))part(this,j).delete();}
   }
   new Handler(getMainLooper()).post(()->{if(latest==id)stopSelf(id);});
  });
  return START_NOT_STICKY;
 }
 public void onDestroy(){closed=true;worker.shutdownNow();super.onDestroy();}
 public void onTimeout(int id,int type){closed=true;stopSelf();}
 void check(Job j)throws IOException{
  if(closed || !jobs.contains(j)||!RUN.equals(j.state))throw new IOException("下载中断");
 }
 void transfer(Job j)throws Exception{
  var entry=new OnlineLibrary.Entry(j.link,j.title,"bili");
  OnlineResolver resolver=new OnlineResolver();
  List<String> urls=new ArrayList<>();
  if(j.video){String u=resolver.resolve(entry).mediaUrl();if(u!=null)urls.add(u);}
  else urls=resolver.audio(entry);
  if(urls.isEmpty())throw new IOException(j.video?"没有独立 MP4 文件":"没有可下载的独立音轨");
  File file=part(this,j);
  String reason="无法读取媒体";
  boolean ok=false;
  for(String url:urls){
   check(j);
   while(true){
   check(j);
   HttpURLConnection c=OnlineResolver.connect(url,"https://www.bilibili.com/");
   try{
    long offset=file.length();
    String key=Uri.parse(url).getPath();
    if(!Objects.equals(key,prefs(this).getString(j.id,null)))offset=0;
    c.setRequestProperty("Range","bytes="+offset+"-"+(offset+4194303L));
    int status=c.getResponseCode();
    if(status==416){prefs(this).edit().remove(j.id).apply();throw new IOException("断点失效，点击重试");}
    if(status!=200 && status!=206){reason="服务器拒绝访问（"+status+"）";break;}
    if(status==200)offset=0;
    long length=c.getContentLengthLong();
    if(status==206){
     String range=c.getHeaderField("Content-Range");
     if(range==null||!range.startsWith("bytes "+offset+"-"))break;
     j.total=Long.parseLong(range.substring(range.lastIndexOf('/')+1));
    }else j.total=length;
    try(DataInputStream in=new DataInputStream(c.getInputStream())){
     byte[] head=new byte[12];
     if(offset==0){
      in.readFully(head);
      if(head[4]!='f'||head[5]!='t'||head[6]!='y'||head[7]!='p')break;
     }
     check(j);
     try(FileOutputStream out=new FileOutputStream(file,offset>0)){
      prefs(this).edit().putString(j.id,key).apply();
      j.size=offset;
      if(offset==0){out.write(head);j.size=12;}
      byte[] buf=new byte[131072];long last=0;
      for(int n;(n=in.read(buf))!=-1;){
       check(j);out.write(buf,0,n);j.size+=n;
       if(SystemClock.elapsedRealtime()-last>1200){
        last=SystemClock.elapsedRealtime();
        if(Build.VERSION.SDK_INT<33||checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)getSystemService(NotificationManager.class).notify(735,note(j.title+" · "+j.size/1048576+" MB"));
       }
      }
     }
    }
    if(status==206 && j.size>offset && j.size<j.total && j.size==offset+length)continue;
    if(j.size<=12 || j.total>0 && j.size!=j.total)throw new IOException("连接中断，请继续");
    ok=true;break;
   }catch(java.net.SocketTimeoutException timeout){
    reason="连接超时，请重试";
    break;
   }finally{c.disconnect();}
   }
   if(ok)break;
  }
  if(!ok)throw new IOException(reason);
  check(j);j.state=COPY;
  prefs(this).edit().remove(j.id).apply();
  Uri tree=Uri.parse(prefs(this).getString("tree",""));
  var cr=getContentResolver();
  Uri dest=DocumentsContract.createDocument(cr,DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree)),j.video?"video/mp4":"audio/mp4","ASMR-"+j.file());
  if(dest==null)throw new IOException("无法创建文件");
  writing=dest.toString();
  try(InputStream in=new FileInputStream(file);OutputStream out=cr.openOutputStream(dest,"w")){
   byte[] buf=new byte[131072];
   for(int n;(n=in.read(buf))!=-1;)out.write(buf,0,n);
  }catch(Exception e){DocumentsContract.deleteDocument(cr,dest);throw e;}finally{writing=null;}
  prefs(this).edit().putString("cover:"+dest,j.link).apply();remove(this,j);
 }
}

