package com.longjiahao.asmrplayer;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.audio.AudioCapabilities;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.session.CommandButton;
import androidx.media3.session.DefaultMediaNotificationProvider;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;
import java.util.List;

@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
public final class PlaybackService extends MediaSessionService {
    private static final String REVISION_ID = "8b646ba6b455b524e63fef8e0a8f9242";
    public static final String LOCAL_BIND="com.longjiahao.asmrplayer.LOCAL_BIND";
    static final String OPEN_PLAYBACK = "com.longjiahao.asmrplayer.OPEN_PLAYBACK";
    private static final long NOTIFICATION_SEEK_MS = 10_000;
    public final class LocalBinder extends Binder {public PlaybackService service(){return PlaybackService.this;}}
    private final LocalBinder binder=new LocalBinder();
    public final SoundProcessor processor=new SoundProcessor();
    public ExoPlayer player,second;
    final SoundProcessor processorB=new SoundProcessor();
    MediaRef trackB;
    boolean dual,waitingB,waitingA,resumed;
    boolean wantB,wantA;
    String errorB="";
    int serial;
    long lastA,lastB;
    android.content.SharedPreferences state;
    final java.util.concurrent.ExecutorService network=java.util.concurrent.Executors.newSingleThreadExecutor();
    ExoPlayer leader;
    final Runnable checkpoint=new Runnable(){public void run(){saveState();handler.postDelayed(this,5000);}};
    String encode(java.util.List<MediaRef> rows){
        org.json.JSONArray all=new org.json.JSONArray();
        for(MediaRef m:rows)all.put(new org.json.JSONArray().put(m.uri()).put(m.title()).put(m.video()).put(m.platform()));
        return all.toString();
    }
    java.util.List<MediaRef> decode(String key){
        java.util.List<MediaRef> list=new java.util.ArrayList<>();
        try{
            org.json.JSONArray all=new org.json.JSONArray(state.getString(key,"[]"));
            for(int i=0;i<all.length();i++){
                org.json.JSONArray row=all.getJSONArray(i);
                MediaRef m=new MediaRef(row.getString(0),row.getString(1),row.getBoolean(2),row.getString(3));
                if(m.playable())list.add(m);
            }
        }catch(org.json.JSONException ignored){}
        return list;
    }
    void saveState(){
        var e=state.edit().putInt("loopA",queue.order.mode()).putBoolean("dual",dual).putInt("gainA",processor.percent).putInt("gainB",processorB.percent);
        e.putLong("remaining",timerRemaining());
        if(sourceUri!=null&&!queue.loading&&!waitingA&&queue.error.isEmpty()){
          e.putString("tracks",encode(queue.order.items())).putString("up",encode(queue.order.nextUp()));
          lastA=player.getCurrentPosition();e.putString("a",sourceUri).putString("an",sourceName).putLong("at",lastA);
        }
        if(trackB!=null){
          if(!waitingB&&errorB.isEmpty())lastB=second.getCurrentPosition();
          e.putString("b",trackB.uri()).putString("bn",trackB.title()).putLong("bt",lastB);
        }
        e.apply();
    }
    MediaRef saved(String key){
        String uri=state.getString(key,null);
        return uri==null?null:new MediaRef(uri,state.getString(key+"n","媒体"),true,uri.startsWith("https://")?"bili":"");
    }
    void restore(boolean allowA){
        if(resumed)return;resumed=true;
        long remaining=state.getLong("remaining",0);
        if(allowA&&remaining>0&&remaining<=86400000&&!timer.active())setTimer(remaining/60000d);
        MediaRef a=saved("a"),b=saved("b");
        if(allowA&&a!=null&&sourceUri==null){
          sourceUri=a.uri();sourceName=a.title();onlineUrl=a.online()?sourceUri:null;
          queue.attach(a,decode("tracks"));
          for(MediaRef m:decode("up"))queue.enqueue(m);
          lastA=state.getLong("at",0);
          if(a.online()){waitingA=true;wantA=false;loadLink(a,false,lastA,0);}
          else local(player,a,lastA,false);
        }
        if(b!=null&&dual)loadB(b,state.getLong("bt",0),false);
    }
    void local(ExoPlayer target,MediaRef m,long pos,boolean play){
        target.setWakeMode(C.WAKE_MODE_LOCAL);
        target.setMediaItem(new androidx.media3.common.MediaItem.Builder().setUri(m.uri()).setMediaMetadata(mediaTitle(m.title())).build(),pos);
        target.setPlayWhenReady(play);target.prepare();
    }
    void loadB(MediaRef m,long pos,boolean play){
        second.pause();second.clearMediaItems();trackB=m;lastB=pos;wantB=play;errorB="";waitingB=m.online();serial++;
        if(waitingB)loadLink(m,true,pos,serial);else local(second,m,pos,play);
    }
    void loadLink(MediaRef m,boolean b,long pos,int token){
        network.execute(()->{
          OnlineResolver.Result data=null;
          try{data=new OnlineResolver().resolve(new OnlineLibrary.Entry(m.uri(),m.title(),"bili"));}catch(Exception ignored){}
          var result=data;
          handler.post(()->{
            if(network.isShutdown()||(b?token!=serial:!waitingA||!m.uri().equals(sourceUri)))return;
            if(b)waitingB=false;else waitingA=false;
            if(result==null||result.mediaUrl()==null){if(b)errorB="链接加载失败，点播放重试";else queue.error="链接恢复失败，请重新选择";return;}
            stream(b?second:player,result,m.title(),pos,b?wantB:wantA);
          });
        });
    }
    boolean running(){return player.isPlaying()||second.isPlaying();}
    void both(boolean play){
       wantB=play;wantA=play;
       for(ExoPlayer ex:new ExoPlayer[]{player,second}){
         if(ex==second&&!dual)continue;
         if(!play)ex.pause();
         else if(ex.getMediaItemCount()>0){if(ex.getPlaybackState()==Player.STATE_ENDED)ex.seekTo(0);ex.play();}
       }
    }
    Player controls(ExoPlayer base){
       leader=base;
       return new androidx.media3.common.ForwardingPlayer(base){
         @Override public void play(){both(true);}
         @Override public void pause(){both(false);}
         @Override public void setPlayWhenReady(boolean ready){both(ready);}
       };
    }
    public QueuePlayer queue;
    public String sourceUri,sourceName;
    public String onlineUrl;
    public void playOnline(OnlineResolver.Result result,String link,String title,long position){
        waitingA=false;onlineUrl=link;sourceUri=link;sourceName=title;stream(player,result,title,position,true);
    }
    void stream(ExoPlayer player,OnlineResolver.Result result,String title,long position,boolean play){
        androidx.media3.datasource.DefaultHttpDataSource.Factory http=new androidx.media3.datasource.DefaultHttpDataSource.Factory().setUserAgent(OnlineResolver.UA).setDefaultRequestProperties(java.util.Collections.singletonMap("Referer",result.referer()));
        androidx.media3.datasource.DefaultDataSource.Factory data=new androidx.media3.datasource.DefaultDataSource.Factory(this,http);
        androidx.media3.common.MediaItem item=new androidx.media3.common.MediaItem.Builder().setUri(result.mediaUrl()).setMediaMetadata(mediaTitle(title)).build();
        player.setWakeMode(C.WAKE_MODE_NETWORK);player.setPlayWhenReady(play);player.setMediaSource(new androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(data).createMediaSource(item),Math.max(0,position));player.prepare();
    }
    private ExoPlayer build(SoundProcessor processor){
        DefaultRenderersFactory factory=new DefaultRenderersFactory(this){
            @Override protected AudioSink buildAudioSink(Context context,boolean floatOutput,boolean playbackParams){return new DefaultAudioSink.Builder(context).setAudioCapabilities(AudioCapabilities.DEFAULT_AUDIO_CAPABILITIES).setEnableFloatOutput(false).setAudioProcessors(new AudioProcessor[]{processor}).build();}
        };
        androidx.media3.exoplayer.DefaultLoadControl load=new androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMsForLocalPlayback(PlaybackTuning.MIN_MS,PlaybackTuning.MAX_MS,PlaybackTuning.START_MS,PlaybackTuning.REBUFFER_MS)
            .setBackBuffer(PlaybackTuning.BACK_MS,true).build();
        ExoPlayer player=new ExoPlayer.Builder(this,factory).setLoadControl(load)
                .setSeekBackIncrementMs(NOTIFICATION_SEEK_MS)
                .setSeekForwardIncrementMs(NOTIFICATION_SEEK_MS)
                .build();
        // Bounded tolerance avoids decoding an entire distant GOP for an exact seek.
        player.setSeekParameters(new androidx.media3.exoplayer.SeekParameters(PlaybackTuning.SEEK_TOLERANCE_US,PlaybackTuning.SEEK_TOLERANCE_US));
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),false);
        player.setHandleAudioBecomingNoisy(true);player.setWakeMode(C.WAKE_MODE_LOCAL);
        return player;
    }
    private MediaSession session;
    private long elapsed,started=-1;
    private boolean firstPlay=true;
    private long playedTime(){return elapsed+(started<0?0:SystemClock.elapsedRealtime()-started);}
    private final SleepDeadline timer=new SleepDeadline();
    public boolean timerFinished;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){
        if(timer.expired(playedTime())){timer.cancel();firstPlay=true;timerFinished=true;if(queue!=null)queue.cancelResolve();both(false);}
        if(timer.active()&&started>=0)handler.postDelayed(this,Math.min(1000,Math.max(1,timer.remaining(playedTime()))));
    }};
    @Override public void onCreate(){
        super.onCreate();
        DefaultMediaNotificationProvider notifications = new DefaultMediaNotificationProvider.Builder(this)
                .setChannelName(R.string.playback_notification_channel)
                .build();
        notifications.setSmallIcon(R.drawable.ic_playback_notification);
        setMediaNotificationProvider(notifications);
        state=getSharedPreferences("mix210",0);
        dual=state.getBoolean("dual",false);
        processor.percent=state.getInt("gainA",100);processorB.percent=state.getInt("gainB",100);
        player=build(processor);second=build(processorB);
        second.setRepeatMode(state.getBoolean("loopB",true)?Player.REPEAT_MODE_ONE:Player.REPEAT_MODE_OFF);
        queue=new QueuePlayer(this);queue.order.mode(state.getInt("loopA",PlaybackOrder.SINGLE_LOOP));
        player.addListener(new androidx.media3.common.Player.Listener(){@Override public void onPlayWhenReadyChanged(boolean ready,int reason){if(ready)checkTimer();}});
        Intent openPlayback = new Intent(this, MainActivity.class).setAction(OPEN_PLAYBACK)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent launch = PendingIntent.getActivity(this, 0, openPlayback,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        CommandButton back = new CommandButton.Builder(CommandButton.ICON_SKIP_BACK_10)
                .setDisplayName(getText(R.string.playback_seek_back))
                .setPlayerCommand(Player.COMMAND_SEEK_BACK)
                .setSlots(CommandButton.SLOT_BACK)
                .build();
        CommandButton forward = new CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_10)
                .setDisplayName(getText(R.string.playback_seek_forward))
                .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
                .setSlots(CommandButton.SLOT_FORWARD)
                .build();
        session = new MediaSession.Builder(this, controls(player))
                .setSessionActivity(launch)
                .setMediaButtonPreferences(List.of(back, forward))
                .build();
        addSession(session);
        handler.postDelayed(checkpoint,5000);
        Player.Listener monitor=new Player.Listener(){
          @Override public void onPlayWhenReadyChanged(boolean ready,int reason){
            if(!ready&&reason==Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)both(false);
          }
          @Override public void onIsPlayingChanged(boolean ignored){
           boolean playing=running();
           if(playing&&leader!=null&&!leader.isPlaying())session.setPlayer(controls(player.isPlaying()?player:second));
           if(playing==(started>=0))return;
           if(playing){
            if(started<0)started=SystemClock.elapsedRealtime();
            if(firstPlay && !timer.active() && getSharedPreferences("sleep",0).getBoolean("auto",true))setTimer(30);
            firstPlay=false;handler.removeCallbacks(tick);handler.post(tick);
            onUpdateNotification(session,true);
           }else{
            elapsed=playedTime();started=-1;checkTimer();
           }
          }
        };player.addListener(monitor);second.addListener(monitor);
    }
    MediaMetadata mediaTitle(String title) {
        return new MediaMetadata.Builder().setArtist("ASMR播放器")
                .setTitle(title == null || title.isBlank() ? getText(R.string.playback_untitled) : title)
                .build();
    }
    @Override public MediaSession onGetSession(MediaSession.ControllerInfo info){return session;}
    @Override public IBinder onBind(Intent intent){return intent!=null && LOCAL_BIND.equals(intent.getAction())?binder:super.onBind(intent);}
    public void setTimer(double minutes){timer.set(playedTime(),minutes);timerFinished=false;handler.removeCallbacks(tick);handler.post(tick);}
    public void cancelTimer(){firstPlay=false;timer.cancel();timerFinished=false;handler.removeCallbacks(tick);}
    public long timerRemaining(){return timer.remaining(playedTime());}
    public boolean timerActive(){return timer.active();}
    public void checkTimer(){if(timer.expired(playedTime()))tick.run();}
    @Override public void onDestroy(){if(resumed)saveState();network.shutdownNow();handler.removeCallbacksAndMessages(null);if(queue!=null)queue.close();if(session!=null){removeSession(session);session.release();}if(second!=null)second.release();if(player!=null)player.release();super.onDestroy();}
}
