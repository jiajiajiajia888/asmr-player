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
    public ExoPlayer player;
    public QueuePlayer queue;
    public String sourceUri,sourceName;
    public String onlineUrl;
    public void playOnline(OnlineResolver.Result result,String link,String title,long position){
        androidx.media3.datasource.DefaultHttpDataSource.Factory http=new androidx.media3.datasource.DefaultHttpDataSource.Factory().setUserAgent(OnlineResolver.UA).setDefaultRequestProperties(java.util.Collections.singletonMap("Referer",result.referer()));
        androidx.media3.datasource.DefaultDataSource.Factory data=new androidx.media3.datasource.DefaultDataSource.Factory(this,http);
        androidx.media3.common.MediaItem item=new androidx.media3.common.MediaItem.Builder().setUri(result.mediaUrl()).setMediaMetadata(mediaTitle(title)).build();
        player.setWakeMode(C.WAKE_MODE_NETWORK);onlineUrl=link;sourceUri=link;sourceName=title;player.setMediaSource(new androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(data).createMediaSource(item),Math.max(0,position));player.prepare();player.play();
    }
    private MediaSession session;
    private long elapsed,started=-1;
    private boolean firstPlay=true;
    private long playedTime(){return elapsed+(started<0?0:SystemClock.elapsedRealtime()-started);}
    private final SleepDeadline timer=new SleepDeadline();
    public boolean timerFinished;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){
        if(timer.expired(playedTime())){timer.cancel();firstPlay=true;timerFinished=true;if(queue!=null)queue.cancelResolve();player.pause();}
        if(timer.active()&&started>=0)handler.postDelayed(this,Math.min(1000,Math.max(1,timer.remaining(playedTime()))));
    }};
    @Override public void onCreate(){
        super.onCreate();
        DefaultMediaNotificationProvider notifications = new DefaultMediaNotificationProvider.Builder(this)
                .setChannelName(R.string.playback_notification_channel)
                .build();
        notifications.setSmallIcon(R.drawable.ic_playback_notification);
        setMediaNotificationProvider(notifications);
        DefaultRenderersFactory factory=new DefaultRenderersFactory(this){
            @Override protected AudioSink buildAudioSink(Context context,boolean floatOutput,boolean playbackParams){return new DefaultAudioSink.Builder(context).setAudioCapabilities(AudioCapabilities.DEFAULT_AUDIO_CAPABILITIES).setEnableFloatOutput(false).setAudioProcessors(new AudioProcessor[]{processor}).build();}
        };
        androidx.media3.exoplayer.DefaultLoadControl load=new androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMsForLocalPlayback(PlaybackTuning.MIN_MS,PlaybackTuning.MAX_MS,PlaybackTuning.START_MS,PlaybackTuning.REBUFFER_MS)
            .setBackBuffer(PlaybackTuning.BACK_MS,true).build();
        player=new ExoPlayer.Builder(this,factory).setLoadControl(load)
                .setSeekBackIncrementMs(NOTIFICATION_SEEK_MS)
                .setSeekForwardIncrementMs(NOTIFICATION_SEEK_MS)
                .build();
        // Bounded tolerance avoids decoding an entire distant GOP for an exact seek.
        player.setSeekParameters(new androidx.media3.exoplayer.SeekParameters(PlaybackTuning.SEEK_TOLERANCE_US,PlaybackTuning.SEEK_TOLERANCE_US));
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),false);
        player.setHandleAudioBecomingNoisy(true);player.setWakeMode(C.WAKE_MODE_LOCAL);
        queue=new QueuePlayer(this);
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
        session = new MediaSession.Builder(this, player)
                .setSessionActivity(launch)
                .setMediaButtonPreferences(List.of(back, forward))
                .build();
        addSession(session);
        player.addListener(new androidx.media3.common.Player.Listener(){
          @Override public void onIsPlayingChanged(boolean playing){
           if(playing){
            if(started<0)started=SystemClock.elapsedRealtime();
            if(firstPlay && !timer.active() && getSharedPreferences("sleep",0).getBoolean("auto",true))setTimer(30);
            firstPlay=false;handler.removeCallbacks(tick);handler.post(tick);
            onUpdateNotification(session,true);
           }else{
            elapsed=playedTime();started=-1;checkTimer();
           }
          }
        });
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
    @Override public void onDestroy(){handler.removeCallbacksAndMessages(null);if(queue!=null)queue.close();if(session!=null){removeSession(session);session.release();}if(player!=null)player.release();super.onDestroy();}
}
