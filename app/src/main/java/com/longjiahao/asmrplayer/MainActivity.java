package com.longjiahao.asmrplayer;

import android.app.Activity;
import android.content.Intent;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.RadioGroup;
import android.widget.RadioButton;
import android.widget.Switch;
import android.view.WindowManager;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Tracks;
import androidx.media3.exoplayer.ExoPlayer;
import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
public class MainActivity extends Activity {
    private static final String BUILD_ID = "205493fd67d0dacff41e60c3a04e1a34";
    private static final int[] MODE_IDS={R.id.channel_original,R.id.channel_left,R.id.channel_right,R.id.channel_mono,R.id.channel_auto};
    private static final int PICK_FILE = 101;
    private static final int SAVE_FILE = 102;
    private static final int BG = GlassStyle.ON_ACCENT, ACCENT = GlassStyle.ACCENT;
    private ExoPlayer player;
    private TextView fileName, status, clock;
    private Button playButton,miniPlayButton,fullscreenButton;
    private LinearLayout playerPage, playerBody, playerHeading, mainColumn, navigation;
    private FrameLayout pageContent, previewArea, miniDock;
    private View audioPlaceholder;
    private TextView placeholderTitle;
    private ScrollView playerControls;
    private PlayerWindowLayout.Mode windowMode;
    private int previousLayoutWidth = -1;
    private android.app.Dialog effectsDialog;
    private SleepTimerSheet timerSheet;
    private android.widget.FrameLayout shell,videoBox,fullVideo;
    private GestureVideoLayout fullscreenLayer;
    private LinearLayout appFrame,miniPlayer,channelPanel,movingPanel;
    private TextView durationLabel,channelSummary,movingSummary,miniName,miniState,spatialPath,gestureHud;
    private float swipeStartX,swipeStartY;private long swipeStartPosition,swipeTarget;private boolean swiping;
    private final Runnable hideGestureHud=()->{if(gestureHud!=null)gestureHud.setVisibility(View.GONE);};
    private final Runnable hideInlineControls = () -> {
        if(this.inlineLayer!=null)this.inlineLayer.hide.run();
    };
    private boolean fullscreen,restoreFullscreen;
    private int previousOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
    private int activePage;
    private android.widget.FrameLayout fullChrome;
    private android.window.OnBackInvokedCallback fullBack;
    private final Runnable hideFullControls=()->{if(fullscreen && !swiping && player!=null && player.isPlaying())fullChrome.setVisibility(View.GONE);};
    private double videoRatio=16.0/9;
    private final ExecutorService mediaReader=Executors.newSingleThreadExecutor();
    private final ExecutorService fileLookup=Executors.newSingleThreadExecutor();
    private boolean detailsBusy;
    private final java.util.HashMap<String,String> durationCache=new java.util.HashMap<>();
    private final android.util.LruCache<String,android.graphics.Bitmap> thumbnailCache=new android.util.LruCache<>(8*1024*1024){@Override protected int sizeOf(String key,android.graphics.Bitmap value){return value.getAllocationByteCount();}};
    private final Runnable readVisibleDetails=this::loadVisibleDetails;
    private long queuedSeek=C.TIME_UNSET;
    private final Runnable commitSeek=()->{long target=queuedSeek;queuedSeek=C.TIME_UNSET;if(player!=null && target!=C.TIME_UNSET && player.isCurrentMediaItemSeekable())player.seekTo(target);};
    private SeekBar seekBar;
    private SurfaceView surface;
    private Uri selectedUri;
    private boolean dragging;
    private SoundProcessor soundProcessor=new SoundProcessor();
    private PlaybackService playbackService;
    private MediaLibrary library;
    private CollectionsPanel collectionsPanel;private Button queueButton,playModeButton,miniModeButton;private QueuePanel queuePanel;
    Downloads downloads;private OnlinePanel onlinePanel;private boolean onlinePlayback;
    private OnlineResolver.Result pendingOnline;private String pendingOnlineLink,pendingOnlineTitle,pendingRestoreOnline,pendingRestoreTitle;private long pendingOnlinePosition,pendingRestorePosition;
    private boolean bound,visible,pendingSource,pendingPlay;
    private long pendingPosition;
    private TextView timerStatus;
    private final View[] pages=new View[5];
    private final Button[] tabs=new Button[5];
    private final LinearLayout[] libraryRows=new LinearLayout[2];
    private final MediaExport exporter=new MediaExport();
    private final ExecutorService writer=Executors.newSingleThreadExecutor();
    private RadioGroup channelMode;
    private Switch moving,surround;
    private SeekBar delayTime;
    private Switch delayEnabled,delayRight;
    private TextView delayLabel;
    private void fine(SeekBar bar,String name){
        LinearLayout parent=(LinearLayout)bar.getParent();
        int idx=parent.indexOfChild(bar);parent.removeView(bar);
        LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(line,idx);
        for(int sign:new int[]{-1,1}){
            if(sign==1)line.addView(bar,new LinearLayout.LayoutParams(0,dp(48),1));
            Button b=button(sign<0?"−":"＋",false);b.setPadding(0,0,0,0);
            b.setContentDescription(name+(sign<0?"减小":"增大"));
            b.setOnClickListener(v->bar.setProgress(bar.getProgress()+sign));
            line.addView(b,new LinearLayout.LayoutParams(dp(48),dp(48)));
        }
    }
    private SeekBar cycle,width,autoThreshold,distance,alternateSpeed;
    private RadioGroup spatialMode;private TextView distanceLabel,alternateSpeedLabel;private LinearLayout spatialControls,alternateControls;
    private TextView autoThresholdLabel;
    private TextView effectLabel,exportStatus;
    private Button saveButton,cancelButton,retrySave;
    private File pendingExport;
    private String originalName="文件",exportName,exportMime;
    private boolean exporting,copying,destroyed,nameResolved;
    private final java.util.concurrent.ConcurrentHashMap<String,String> nameCache=new java.util.concurrent.ConcurrentHashMap<>();
    private final ArrayList<Button> seekButtons = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable update = new Runnable() {
        @Override public void run() { refresh(); if(exporting){int p=exporter.progress();exportStatus.setText(p>=0?"正在处理："+p+"%":"正在准备处理…");}handler.postDelayed(this, 250); }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED && !getSharedPreferences("offline-v1",0).getBoolean("asked",false)){
          getSharedPreferences("offline-v1",0).edit().putBoolean("asked",true).apply();
          requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},1951);
        }
        library=new MediaLibrary(this);
        collectionsPanel=new CollectionsPanel(this,new CollectionsPanel.Host(){public void changed(){if(libraryRows[0]!=null)renderLibrary(false);if(libraryRows[1]!=null)renderLibrary(true);if(onlinePanel!=null)onlinePanel.refreshLibrary();}public void play(java.util.List<MediaRef> items,int index){startQueue(items,index);}public void next(MediaRef item){enqueueNext(item);}});
        buildUi();
        bindPlayback();
        restoreFullscreen=state!=null && state.getBoolean("fullscreen",false);if(state!=null)previousOrientation=state.getInt("previousOrientation",android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        if(state != null && state.getString("uri") != null && !mix.pref.contains("a")) {
            String restore=state.getString("uri");if(restore.startsWith("https://")){pendingRestoreOnline=restore;pendingRestoreTitle=state.getString("onlineTitle","在线视频");pendingRestorePosition=state.getLong("position",0);}else openFile(Uri.parse(restore),state.getLong("position",0));
        }
        android.content.SharedPreferences prefs=getPreferences(MODE_PRIVATE);
        String pending=prefs.getString("pendingFile",null);
        if(pending!=null){File f=new File(getCacheDir(),"asmr-processing.mp4");if(f.isFile() && f.length()>0 && f.length()==prefs.getLong("pendingBytes",-1) && f.getAbsolutePath().equals(pending)){pendingExport=f;exportName=prefs.getString("pendingName","改-文件.m4a");exportMime=prefs.getString("pendingMime","audio/mp4");retrySave.setVisibility(View.VISIBLE);exportStatus.setText("有已处理结果，可点击“保存刚才的结果”继续保存。");}}
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (PlaybackService.OPEN_PLAYBACK.equals(intent.getAction())) showPage(0);
        else if("offline".equals(intent.getAction()))downloads.open(2);else onlinePanel.acceptIntent(intent);
    }
    private final Player.Listener playerListener=new Player.Listener() {
            @Override public void onPlaybackStateChanged(int playbackState) {
                status.setText(switch(playbackState) {
                    case Player.STATE_BUFFERING -> "正在读取文件…";
                    case Player.STATE_READY -> player.isPlaying() ? "正在播放" : "已准备，可以播放";
                    case Player.STATE_ENDED -> "播放结束";
                    case Player.STATE_IDLE -> selectedUri == null ? "请选择音频或视频文件" : "等待播放";
                    default -> "等待播放";
                });
                refresh();if(playbackState==Player.STATE_READY)scheduleDetails();
            }
            @Override public void onIsPlayingChanged(boolean playing) {
                if(player.getPlaybackState() == Player.STATE_READY) status.setText(playing ? "正在播放" : "已暂停");
                if(fullscreen){fullChrome.setVisibility(View.VISIBLE);armFullscreenControls();}refresh();
            }
            @Override public void onTracksChanged(Tracks tracks) {
                updateVideoVisibility();
            }
            @Override public void onVideoSizeChanged(androidx.media3.common.VideoSize size){if(size.height>0 && size.width>0){videoRatio=size.width*size.pixelWidthHeightRatio/(double)size.height;fitVideo();}}
            @Override public void onPlayerError(PlaybackException error) {
                status.setText("无法播放此文件：可能是编码不支持、文件损坏或读取权限失效。请尝试其他文件。");
                refresh();
            }
        };
    private final android.content.ServiceConnection connection=new android.content.ServiceConnection(){
        public void onServiceConnected(android.content.ComponentName name,android.os.IBinder binder){
            playbackService=((PlaybackService.LocalBinder)binder).service();player=playbackService.player;soundProcessor=playbackService.processor;
            updateEffects();player.addListener(playerListener);
            boolean freshSession=!playbackService.resumed;
            playbackService.restore(!pendingSource&&pendingOnline==null&&pendingRestoreOnline==null);
            mix.connect(playbackService);
            if(freshSession){mix.useDefault(0);mix.useDefault(1);}
            if(!PlaybackService.OPEN_PLAYBACK.equals(getIntent().getAction())&&!"offline".equals(getIntent().getAction())&&activePage==0&&pendingOnline==null&&!pendingSource)
              showPage(Math.max(0,Math.min(4,mix.pref.getInt("page",0))));
            if(pendingRestoreOnline!=null){if(playbackService.sourceUri==null)onlinePanel.restore(pendingRestoreOnline,pendingRestoreTitle,pendingRestorePosition);pendingRestoreOnline=null;}
            if(pendingOnline!=null){OnlineResolver.Result next=pendingOnline;pendingOnline=null;openOnline(next,pendingOnlineLink,pendingOnlineTitle,pendingOnlinePosition);}
            else if(pendingSource && playbackService.sourceUri==null)openFile(selectedUri,pendingPosition);
            else if(playbackService.sourceUri!=null){onlinePlayback=playbackService.onlineUrl!=null;selectedUri=Uri.parse(playbackService.sourceUri);originalName=playbackService.sourceName;nameResolved=!"正在读取文件名…".equals(originalName);fileName.setText(originalName);updateLibrarySelection();pendingSource=false;}
            if(pendingPlay){player.play();pendingPlay=false;}
            updateVideoVisibility();androidx.media3.common.VideoSize size=player.getVideoSize();if(size.height>0)videoRatio=size.width*size.pixelWidthHeightRatio/(double)size.height;fitVideo();
            playbackService.checkTimer();playerListener.onPlaybackStateChanged(player.getPlaybackState());refresh();
        }
        public void onServiceDisconnected(android.content.ComponentName name){player=null;playbackService=null;status.setText("播放服务已断开，请重新打开软件。");}
    };
    private void bindPlayback(){Intent intent=new Intent(this,PlaybackService.class).setAction(PlaybackService.LOCAL_BIND);bound=bindService(intent,connection,Context.BIND_AUTO_CREATE);}

    Mixer mix;
    Mixer.Overlay inlineLayer,largeLayer;
    View audioProgress,audioTools,chooseFile;
    void remember(MediaRef m){
        if(m==null)return;
        var edit=mix.pref.edit();
        if(!m.uri().equals(mix.pref.getString("recent0",""))){
            for(int i=19;i>0;i--)edit.putString("recent"+i,mix.pref.getString("recent"+(i-1),""));
            edit.putString("recent0",m.uri()).apply();
        }
    }
    boolean downloaded(MediaRef m){return downloads.local.containsKey("true"+m.uri())||downloads.local.containsKey("false"+m.uri())||downloads.local.containsValue(m)||downloads.extra.contains(m);}
    
    Button singleGain,mixButton;
    void singleSurface(){if(player!=null&&visible&&!fullscreen)player.setVideoSurfaceView(surface);}
    void mixChrome(boolean show){playerHeading.setVisibility(show?View.VISIBLE:View.GONE);navigation.setVisibility(show?View.VISIBLE:View.GONE);}
    void displayMix(boolean on){
        playerBody.setVisibility(on?View.GONE:View.VISIBLE);mix.root.setVisibility(on?View.VISIBLE:View.GONE);
        chooseFile.setVisibility(on?View.GONE:View.VISIBLE);mix.timer.setVisibility(on?View.VISIBLE:View.GONE);mixButton.setText(on?"单播放":"双播放");
    }
    void tuneTop(String key,int value){
        switch(key){
            case "bc" -> channelMode.check(MODE_IDS[value]);
            case "bm" -> spatialMode.check(new int[]{R.id.spatial_off,R.id.spatial_left,R.id.spatial_headphone,R.id.spatial_alternate}[value]);
            case "btenth" -> cycle.setProgress(value-1);
            case "bw" -> width.setProgress(value);
            case "bd" -> distance.setProgress(value);
            case "bthreshold" -> autoThreshold.setProgress(value);
            case "balt" -> alternateSpeed.setProgress(value-5);
            case "blag" -> {
                delayEnabled.setChecked(value!=0);
                if(value!=0){delayRight.setChecked(value<0);delayTime.setProgress(Math.abs(value)/10-1);}
            }
        }
        updateEffects();
    }
    void mixEffect(boolean spatial){showPanel(spatial?"环绕效果":"声道处理",spatial?movingPanel:channelPanel);}
    List<MediaRef> mixChoices(){
        List<MediaRef> list=new ArrayList<>(localQueue(true));list.addAll(onlinePanel.references());list.addAll(localQueue(false));
        for(MediaRef m:downloads.local.values())if(!list.contains(m))list.add(m);
        list.addAll(downloads.extra);
        for(var group:new CollectionLibrary(this).lists())for(MediaRef m:group.items())if(m.playable()&&!list.contains(m))list.add(m);
        return list;
    }
    void assignMix(MediaRef m,boolean b){mix.assign(m,b);}
    private void buildUi(){
        mix=new Mixer(this);
        shell=new android.widget.FrameLayout(this);shell.setBackground(GlassStyle.backdrop());
        appFrame=new LinearLayout(this);appFrame.setOrientation(LinearLayout.VERTICAL);shell.addView(appFrame,new FrameLayout.LayoutParams(-1,-1));
        mainColumn = new LinearLayout(this);
        mainColumn.setOrientation(LinearLayout.VERTICAL);
        appFrame.addView(mainColumn, new LinearLayout.LayoutParams(-1, 0, 1));
        pageContent = new FrameLayout(this);
        mainColumn.addView(pageContent, new LinearLayout.LayoutParams(-1, 0, 1));
        playerPage = new LinearLayout(this);
        playerPage.setOrientation(LinearLayout.VERTICAL);
        pages[0] = playerPage;
        pageContent.addView(playerPage, new FrameLayout.LayoutParams(-1, -1, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        playerHeading = new LinearLayout(this);
        playerHeading.setGravity(Gravity.CENTER_VERTICAL);
        playerHeading.setPadding(dp(18), dp(4), dp(18), dp(8));
        TextView playerTitle = text("ASMR播放器", 25, GlassStyle.TEXT, true);
        LibraryStyle.sectionHeading(playerTitle);
        playerHeading.addView(playerTitle, new LinearLayout.LayoutParams(0, -2, 1));
        Button choose = button("选文件", false);
        chooseFile=choose;choose.setTextSize(14);mix.timer.setVisibility(View.GONE);playerHeading.addView(mix.timer,new LinearLayout.LayoutParams(dp(74),dp(46)));
        playerTitle.setSingleLine();playerTitle.setTextSize(19);playerTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mixButton=mix.button("双播放",v->{if(playbackService!=null)mix.setDual(!playbackService.dual);});
        playerHeading.addView(mixButton,new LinearLayout.LayoutParams(dp(66),dp(46)));
        playerHeading.addView(choose, new LinearLayout.LayoutParams(dp(86), dp(48)));
        choose.setOnClickListener(v -> selectFile());
        playerPage.addView(playerHeading);
        playerBody = new LinearLayout(this);
        playerBody.setOrientation(LinearLayout.VERTICAL);
        mix.root.setVisibility(View.GONE);playerPage.addView(mix.root,new LinearLayout.LayoutParams(-1,0,1));playerPage.addView(playerBody, new LinearLayout.LayoutParams(-1, 0, 1));
        buildInlineVideo();
        playerControls = new ScrollView(this);
        playerControls.setFillViewport(true);
        playerControls.setClipToPadding(false);
        playerControls.setVerticalScrollBarEnabled(false);
        LinearLayout root = column(18);
        root.setPadding(dp(18), dp(14), dp(18), dp(20));
        playerControls.addView(root);
        playerBody.addView(playerControls, new LinearLayout.LayoutParams(-1, 0, 1));
        fileName=text("尚未选择文件",22,GlassStyle.TEXT,true);fileName.setMaxLines(2);fileName.setEllipsize(android.text.TextUtils.TruncateAt.END);root.addView(fileName);
        LibraryStyle.sectionHeading(fileName);
        gap(root,4);status=text("请选择音频或视频文件",14,LibraryStyle.MUTED,false);root.addView(status);gap(root,10);
        LinearLayout progress = new LinearLayout(this);
        progress.setGravity(Gravity.CENTER_VERTICAL);
        Typeface digits = Typeface.create("monospace", Typeface.NORMAL);
        clock = text("00:00", 12, GlassStyle.TEXT, false);
        durationLabel = text("00:00", 12, GlassStyle.MUTED, false);
        clock.setTypeface(digits);
        durationLabel.setTypeface(digits);
        progress.addView(clock);
        seekBar = new SeekBar(this);
        seekBar.setMax(10000);
        seekBar.setEnabled(false);
        seekBar.setContentDescription("播放进度");
        progress.addView(seekBar, new LinearLayout.LayoutParams(0, dp(48), 1));
        progress.addView(durationLabel);
        root.addView(progress);audioProgress=progress;
        wireSeek(seekBar);
        audioTools=transport();root.addView(audioTools);
        LinearLayout gains=mix.line(false);
        singleGain=mix.button("音量 100%",v->mix.sheet(0));
        gains.addView(mix.button("−",v->{if(player!=null)mix.gain(0,soundProcessor.percent-5);}),dp(44),-1);
        gains.addView(singleGain,mix.weight());
        gains.addView(mix.button("＋",v->{if(player!=null)mix.gain(0,soundProcessor.percent+5);}),dp(44),-1);
        gains.addView(mix.button("恢复",v->mix.gain(0,100)),dp(54),-1);
        root.addView(gains,-1,dp(46));
        gap(root, 10);
        addPlaybackActions(root);
        gap(root, 20);
        TextView settingsTitle = text("播放设置", 18, GlassStyle.TEXT, true);
        LibraryStyle.sectionHeading(settingsTitle);
        root.addView(settingsTitle);
        gap(root, 8);
        setupEffects();
        timerStatus=text("未开启",14,LibraryStyle.MUTED,false);root.addView(settingRow("clock","定时停止",timerStatus,this::chooseTimer));gap(root,8);
        channelSummary=text("保留原声道",13,GlassStyle.MUTED,false);root.addView(settingRow("channel","声道处理",channelSummary,()->showPanel("声道处理",channelPanel)));gap(root,8);
        movingSummary=text("未开启",13,GlassStyle.MUTED,false);root.addView(settingRow("orbit","环绕效果",movingSummary,()->showPanel("环绕效果",movingPanel)));updateEffects();gap(root,14);

        saveButton=button("处理并保存新文件",false);UiIcon saveIcon=icon("save",ACCENT,22);saveButton.setCompoundDrawables(saveIcon,null,null,null);saveButton.setCompoundDrawablePadding(dp(10));saveButton.setTextColor(ACCENT);saveButton.setEnabled(false);root.addView(saveButton);saveButton.setOnClickListener(v->startExport());
        retrySave=button("保存刚才的结果",false);retrySave.setVisibility(View.GONE);root.addView(retrySave);retrySave.setOnClickListener(v->chooseDestination());
        cancelButton=button("取消处理",false);cancelButton.setVisibility(View.GONE);root.addView(cancelButton);cancelButton.setOnClickListener(v->{exporter.cancel();exporting=false;finishExportUi();exportStatus.setText("处理已取消，原文件未修改。");});
        exportStatus=text("戴耳机试听后，再保存当前效果。",12,GlassStyle.MUTED,false);gap(root,8);root.addView(exportStatus);
        for(int i=0;i<2;i++){ScrollView list=new ScrollView(this);LinearLayout rows=column(20);list.addView(rows);libraryRows[i]=rows;pages[i+1]=list;attachPage(list);renderLibrary(i==1);list.setOnScrollChangeListener((v,x,y,oldX,oldY)->scheduleDetails());}
        onlinePanel=new OnlinePanel(this,new OnlinePanel.Host(){public void play(OnlineResolver.Result source,String link,String title,long position){openOnline(source,link,title,position);}public Button heart(OnlineLibrary.Entry entry){return collectionsPanel.heart(MediaRef.online(entry));}public void addTo(OnlineLibrary.Entry entry){collectionsPanel.addTo(MediaRef.online(entry));}public void information(OnlineLibrary.Entry entry){collectionsPanel.information(MediaRef.online(entry));}public void next(OnlineLibrary.Entry entry){enqueueNext(MediaRef.online(entry));}public void download(OnlineLibrary.Entry e){downloads.choose(e);}});downloads=new Downloads(this,onlinePanel);downloads.tab=mix.pref.getInt("biliTab",0);downloads.video=mix.pref.getBoolean("videos",false);pages[3]=downloads.root;attachPage(pages[3]);pages[4]=collectionsPanel.createView();attachPage(pages[4]);
        buildMiniPlayer();
        miniDock = new FrameLayout(this);
        miniDock.setPadding(dp(12), dp(4), dp(12), dp(4));
        miniDock.addView(miniPlayer, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_HORIZONTAL));
        mainColumn.addView(miniDock, new LinearLayout.LayoutParams(-1, -2));
        navigation = new LinearLayout(this);
        navigation.setPadding(dp(10), dp(5), dp(10), dp(5));
        navigation.setBackground(GlassStyle.material(this, GlassStyle.Material.PANEL, 22));
        LinearLayout.LayoutParams navigationSlot = new LinearLayout.LayoutParams(-1, -2);
        navigationSlot.setMargins(dp(12), dp(4), dp(12), dp(8));
        mainColumn.addView(navigation, navigationSlot);
        String[] names = {"播放", "音乐", "视频", "bilibili", "清单"};
        for (int i = 0; i < names.length; i++) {
            final int page = i;
            Button tab = button(names[i], false);
            tabs[i] = tab;
            tab.setTextSize(i==3?11:12);
            tab.setMinWidth(0);
            tab.setMinimumWidth(0);
            tab.setPadding(0, dp(5), 0, dp(5));
            tab.setCompoundDrawablePadding(dp(3));
            LinearLayout.LayoutParams slot = new LinearLayout.LayoutParams(0, dp(54), 1);
            slot.setMarginStart(dp(2));
            slot.setMarginEnd(dp(2));
            navigation.addView(tab, slot);
            tab.setOnClickListener(v -> showPage(page));
        }
        createFullscreen();showPage(0);
        appFrame.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                applyWindowLayout(r - l, b - t));
        shell.setOnApplyWindowInsetsListener((v,insets)->{int l,t,r,b;if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets safe=insets.getInsets(fullscreen?WindowInsets.Type.displayCutout():WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());l=safe.left;t=safe.top;r=safe.right;b=safe.bottom;}else{l=insets.getSystemWindowInsetLeft();t=fullscreen?0:insets.getSystemWindowInsetTop();r=insets.getSystemWindowInsetRight();b=fullscreen?0:insets.getSystemWindowInsetBottom();}v.setPadding(l,t,r,b);return insets;});setContentView(shell);onlinePanel.acceptIntent(getIntent());if("offline".equals(getIntent().getAction()))downloads.open(2);
    }

    private void buildMiniPlayer() {
        miniPlayer = new LinearLayout(this);
        miniPlayer.setOrientation(LinearLayout.HORIZONTAL);
        miniPlayer.setGravity(Gravity.CENTER_VERTICAL);
        miniPlayer.setPadding(dp(6), dp(4), dp(4), dp(4));
        miniPlayer.setBackground(GlassStyle.material(this, GlassStyle.Material.PANEL, 20));
        miniPlayer.setVisibility(View.GONE);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setGravity(Gravity.CENTER_VERTICAL);
        info.setMinimumHeight(dp(48));
        info.setPadding(dp(8), 0, dp(4), 0);
        info.setBackground(GlassStyle.control(this, GlassStyle.Material.QUIET, 14));
        miniName = text("", 14, GlassStyle.TEXT, true);
        miniState = text("", 12, GlassStyle.MUTED, false);
        for (TextView label : new TextView[]{miniName, miniState}) {
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            info.addView(label);
        }
        info.setOnClickListener(v -> showPage(0));
        miniPlayer.addView(info, new LinearLayout.LayoutParams(0, -2, 1));

        miniPlayButton = iconButton("play", true);
        miniPlayButton.setContentDescription("播放");
        miniPlayButton.setOnClickListener(v -> togglePlay());
        miniPlayer.addView(miniPlayButton, new LinearLayout.LayoutParams(dp(48), dp(48)));
        miniModeButton = miniAction("repeat", "切换播放模式", this::choosePlaybackMode);
        miniAction("queue", "播放列表", this::showQueue);
    }

    private Button miniAction(String glyph, String description, Runnable action) {
        Button button = iconButton(glyph, false);
        setIcon(button, glyph, GlassStyle.TEXT, 20);
        button.setBackground(GlassStyle.control(this, GlassStyle.Material.QUIET, 12));
        button.setContentDescription(description);
        button.setTooltipText(description);
        button.setOnClickListener(v -> action.run());
        miniPlayer.addView(button, new LinearLayout.LayoutParams(dp(48), dp(48)));
        return button;
    }

    private void attachPage(View page) {
        pageContent.addView(page, new FrameLayout.LayoutParams(-1, -1, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
    }

    private void applyWindowLayout(int widthPx, int heightPx) {
        if (widthPx <= 0 || heightPx <= 0) return;
        float density = getResources().getDisplayMetrics().density;
        int width = (int) (widthPx / density);
        int height = (int) (heightPx / density);
        var next = PlayerWindowLayout.mode(width, height);
        boolean modeChanged = windowMode != next;
        boolean widthChanged = width != previousLayoutWidth;
        windowMode = next;
        previousLayoutWidth = width;
        if (modeChanged) {
            boolean split = next == PlayerWindowLayout.Mode.SPLIT;
            ((LinearLayout) navigation.getParent()).removeView(navigation);
            appFrame.setOrientation(split ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            mainColumn.setLayoutParams(new LinearLayout.LayoutParams(split ? 0 : -1, split ? -1 : 0, 1));
            navigation.setOrientation(split ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            navigation.setPadding(dp(10), dp(split ? 20 : 5), dp(10), dp(5));
            if (split) {
                LinearLayout.LayoutParams railSlot = new LinearLayout.LayoutParams(dp(PlayerWindowLayout.RAIL_WIDTH), -1);
                railSlot.setMargins(dp(8), dp(12), 0, dp(12));
                appFrame.addView(navigation, 0, railSlot);
            } else {
                LinearLayout.LayoutParams bottomSlot = new LinearLayout.LayoutParams(-1, -2);
                bottomSlot.setMargins(dp(12), dp(4), dp(12), dp(8));
                mainColumn.addView(navigation, bottomSlot);
            }
            for (Button tab : tabs) {
                var slot = new LinearLayout.LayoutParams(split ? -1 : 0, dp(split ? 64 : 54), split ? 0 : 1);
                if (split) slot.bottomMargin = dp(8);
                else {
                    slot.setMarginStart(dp(2));
                    slot.setMarginEnd(dp(2));
                }
                tab.setLayoutParams(slot);
            }

            playerBody.setOrientation(split ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            int side = dp(split ? 24 : 0);
            playerBody.setPadding(side, 0, side, 0);
            int headingInset = dp(split ? 24 : 18);
            playerHeading.setPadding(headingInset, dp(split ? 12 : 4), headingInset, dp(split ? 12 : 8));
            previewArea.setLayoutParams(new LinearLayout.LayoutParams(split ? 0 : -1, split ? -1 : -2, split ? 1.25f : 0));
            playerControls.setLayoutParams(new LinearLayout.LayoutParams(split ? 0 : -1, split ? -1 : 0, 1));
            View panel = playerControls.getChildAt(0);
            panel.setPadding(dp(18), dp(14), dp(split ? 0 : 18), dp(20));
            var videoSlot = (FrameLayout.LayoutParams) videoBox.getLayoutParams();
            videoSlot.setMarginStart(0);
            videoSlot.setMarginEnd(0);
            videoSlot.topMargin = dp(split ? 14 : 0);
            videoBox.setLayoutParams(videoSlot);
            updatePreviewPresentation();

        }
        if (modeChanged || widthChanged) {
            int contentWidth = next == PlayerWindowLayout.Mode.SPLIT ? width - PlayerWindowLayout.RAIL_WIDTH - 8 : width;
            int listWidth = next == PlayerWindowLayout.Mode.COMPACT ? -1
                    : dp(Math.min(contentWidth, PlayerWindowLayout.LIST_MAX_WIDTH));
            setCenteredWidth(playerPage, next == PlayerWindowLayout.Mode.CENTERED
                    ? dp(Math.min(contentWidth, PlayerWindowLayout.PLAYER_MAX_WIDTH)) : -1);
            for (int i = 1; i < pages.length; i++) setCenteredWidth(pages[i], listWidth);
            int dockWidth = listWidth < 0 ? -1 : Math.min(listWidth, dp(contentWidth - 24));
            setCenteredWidth(miniPlayer, dockWidth);
        }
    }

    private void setCenteredWidth(View view, int width) {
        var slot = view.getLayoutParams();
        if (slot.width == width) return;
        slot.width = width;
        view.setLayoutParams(slot);
    }

    private void updatePreviewSize() {
        if (windowMode == null || previewArea.getWidth() <= 0) return;
        boolean split = windowMode == PlayerWindowLayout.Mode.SPLIT;
        float density = getResources().getDisplayMetrics().density;
        int width = Math.round(previewArea.getWidth() / density);
        int height = Math.round((split ? playerBody.getHeight() : playerPage.getHeight()) / density);
        int target = windowMode == PlayerWindowLayout.Mode.COMPACT
                ? Math.max(dp(80), Math.min(dp(260), Math.min((int) (previewArea.getWidth() * 9L / 16), (int) (playerPage.getHeight() * .42))))
                : dp(PlayerWindowLayout.previewHeight(windowMode, width, height));
        for (View view : new View[]{videoBox, audioPlaceholder}) {
            var slot = view.getLayoutParams();
            if (slot.height != target) {
                slot.height = target;
                view.setLayoutParams(slot);
            }
        }
    }

    private void inlineSwipe(View target){
        TextView hud=text("",15,GlassStyle.TEXT,true);hud.setGravity(Gravity.CENTER);hud.setBackgroundColor(0xcc101318);hud.setVisibility(View.GONE);
        previewArea.addView(hud,new FrameLayout.LayoutParams(-1,dp(52),Gravity.CENTER));
        mix.gestures(target,0,hud,target::performClick);
    }
    private android.widget.ImageView albumArt;
    private void updatePreviewPresentation() {
        boolean split = windowMode == PlayerWindowLayout.Mode.SPLIT;
        boolean videoVisible = videoBox.getVisibility() == View.VISIBLE;
        previewArea.setVisibility(split || selectedUri!=null || videoVisible ? View.VISIBLE : View.GONE);
        audioPlaceholder.setVisibility(!videoVisible ? View.VISIBLE : View.GONE);
        if(!videoVisible && selectedUri!=null && albumArt!=null && !selectedUri.toString().equals(albumArt.getTag())){
            albumArt.setImageDrawable(new UiIcon("music",ACCENT));
            String key=selectedUri.toString();Covers.bind(albumArt,new MediaRef(key,"",false,key.startsWith("https://")?"bili":""),null);
        }
        if (!videoVisible) placeholderTitle.setText(selectedUri == null ? "尚未选择文件" : "音频播放");
    }

    private void setPreviewVisible(boolean visible) {
        if(audioTools!=null){audioTools.setVisibility(visible?View.GONE:View.VISIBLE);audioProgress.setVisibility(visible?View.GONE:View.VISIBLE);}if (!visible) clearInlineControls();
        videoBox.setVisibility(visible ? View.VISIBLE : View.GONE);
        updatePreviewPresentation();
    }

    private void buildInlineVideo() {
        previewArea = new FrameLayout(this);
        previewArea.setVisibility(View.GONE);
        playerBody.addView(previewArea, new LinearLayout.LayoutParams(-1, -2));
        GestureVideoLayout preview = new GestureVideoLayout(this);
        preview.acceptTapsOnly();
        videoBox = preview;
        videoBox.setBackground(round(Color.BLACK, 14));
        videoBox.setClipToOutline(true);
        videoBox.setVisibility(View.GONE);
        videoBox.setContentDescription("视频画面，轻点显示全屏按钮");
        FrameLayout.LayoutParams slot = new FrameLayout.LayoutParams(-1, dp(190), Gravity.TOP);
        slot.setMarginStart(0);
        slot.setMarginEnd(0);
        previewArea.addView(videoBox, slot);

        surface = new SurfaceView(this);
        videoBox.addView(surface, new android.widget.FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        fullscreenButton = iconButton("full", false);
        fullscreenButton.setContentDescription("视频全屏");
        fullscreenButton.setVisibility(View.GONE);
        android.widget.FrameLayout.LayoutParams controls = new android.widget.FrameLayout.LayoutParams(dp(48), dp(48), Gravity.BOTTOM | Gravity.END);
        controls.setMargins(dp(8), dp(8), dp(8), dp(8));
        videoBox.addView(fullscreenButton, controls);
        fullscreenButton.setOnClickListener(v -> enterFullscreen());
        inlineLayer=mix.new Overlay(videoBox,0,false,fullscreenButton);
        videoBox.setOnClickListener(v->inlineLayer.toggle());
        videoBox.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> fitVideo());
        LinearLayout audio = new LinearLayout(this);
        audio.setOrientation(LinearLayout.VERTICAL);
        audio.setGravity(Gravity.CENTER);
        audio.setPadding(0,0,0,0);
        audio.setBackground(GlassStyle.material(this, GlassStyle.Material.PANEL, 24));
        audio.setVisibility(View.GONE);
        android.widget.ImageView artwork = albumArt = LibraryStyle.badge(this, "music", ACCENT);
        artwork.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        audio.addView(artwork, new LinearLayout.LayoutParams(dp(76), dp(76)));
        gap(audio, 16);
        placeholderTitle = text("尚未选择文件", 20, GlassStyle.TEXT, true);
        placeholderTitle.setGravity(Gravity.CENTER);
        placeholderTitle.setMaxLines(2);
        placeholderTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        audio.addView(placeholderTitle, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout.LayoutParams audioSlot = new FrameLayout.LayoutParams(-1, dp(260), Gravity.TOP);
        audioSlot.topMargin = dp(14);
        previewArea.addView(audio, audioSlot);
        audioPlaceholder = audio;
        inlineSwipe(videoBox);inlineSwipe(audio);
        previewArea.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> updatePreviewSize());
        playerPage.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> updatePreviewSize());
    }

    private void clearInlineControls() {
        handler.removeCallbacks(hideInlineControls);
        hideInlineControls.run();
    }

    private void addPlaybackActions(LinearLayout root) {
        LinearLayout actions = new LinearLayout(this);
        queueButton = button("播放列表", false);
        queueButton.setTextSize(13);
        queueButton.setContentDescription("展开播放列表");
        queueButton.setOnClickListener(v -> showQueue());
        LinearLayout.LayoutParams queueSlot = new LinearLayout.LayoutParams(0, dp(48), 1);
        queueSlot.setMarginEnd(dp(8));
        actions.addView(queueButton, queueSlot);
        playModeButton = button("顺序播放 ▾", false);
        playModeButton.setTextSize(13);
        playModeButton.setContentDescription("切换播放模式，当前顺序播放");
        playModeButton.setOnClickListener(v -> choosePlaybackMode());
        actions.addView(playModeButton, new LinearLayout.LayoutParams(0, dp(48), 1));
        root.addView(actions);
    }

    private LinearLayout column(int padding){LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(padding),dp(16),dp(padding),dp(18));return root;}
    private UiIcon icon(String kind,int color,int size){UiIcon icon=new UiIcon(kind,color);icon.setBounds(0,0,dp(size),dp(size));return icon;}
    private void setIcon(Button b,String kind,int color,int size){if(b instanceof CenteredIconButton centered)centered.setIcon(kind,color,dp(size));else b.setCompoundDrawables(icon(kind,color,size),null,null,null);b.setText("");b.setGravity(Gravity.CENTER);}
    private Button iconButton(String kind,boolean primary){Button b=new CenteredIconButton(this);b.setBackground(GlassStyle.control(this, primary ? GlassStyle.Material.PRIMARY : GlassStyle.Material.OVER_VIDEO, 14));b.setElevation(0);b.setStateListAnimator(null);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinimumHeight(0);b.setPadding(0,0,0,0);setIcon(b,kind,primary?BG:ACCENT,24);return b;}
    private LinearLayout transport(){
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(10), dp(6), dp(10), dp(6));
        panel.setBackground(GlassStyle.material(this, GlassStyle.Material.PANEL, 24));
        LinearLayout main = new LinearLayout(this);
        main.setGravity(Gravity.CENTER_VERTICAL);
        main.addView(skipButton(-60,false),new LinearLayout.LayoutParams(0,dp(48),1));main.addView(skipButton(-10, true), new LinearLayout.LayoutParams(0, dp(56), 1));
        playButton = iconButton("play", true);
        playButton.setBackground(GlassStyle.control(this, GlassStyle.Material.PRIMARY, 100));
        playButton.setContentDescription("播放");
        playButton.setEnabled(false);
        playButton.setOnClickListener(v -> togglePlay());
        main.addView(playButton, new LinearLayout.LayoutParams(dp(58), dp(58)));
        main.addView(skipButton(10, true), new LinearLayout.LayoutParams(0, dp(56), 1));
        main.addView(skipButton(60,false),new LinearLayout.LayoutParams(0,dp(48),1));panel.addView(main);
        return panel;
    }

    private Button skipButton(int seconds, boolean primary) {
        int magnitude = Math.abs(seconds);
        String duration = magnitude == 60 ? "1分钟" : magnitude + "秒";
        String label = (seconds < 0 ? "−" : "+") + duration;
        Button skip = button(label, false);
        skip.setTextSize(primary ? 13 : 12);
        skip.setTextColor(primary ? ACCENT : LibraryStyle.MUTED);
        skip.setPadding(0, 0, 0, 0);
        skip.setMinWidth(0);
        skip.setMinimumWidth(0);
        skip.setBackground(GlassStyle.control(this, GlassStyle.Material.QUIET, 12));
        skip.setContentDescription((seconds < 0 ? "快退" : "快进") + duration);
        skip.setEnabled(false);
        skip.setOnClickListener(v -> {
            if (player != null && player.isCurrentMediaItemSeekable()) {
                long position = queuedSeek != C.TIME_UNSET ? queuedSeek : player.getCurrentPosition();
                queueSeek(SeekMath.offset(position, seconds * 1000L, player.getDuration()));
            }
            refresh();
        });
        seekButtons.add(skip);
        return skip;
    }
    private void queueSeek(long target){queuedSeek=target;handler.removeCallbacks(commitSeek);handler.postDelayed(commitSeek,60);}
    private void updateNotificationName(){if(player==null || selectedUri==null)return;MediaItem item=player.getCurrentMediaItem();if(item!=null && item.localConfiguration!=null && selectedUri.equals(item.localConfiguration.uri) && !originalName.contentEquals(item.mediaMetadata.title==null?"":item.mediaMetadata.title))player.replaceMediaItem(player.getCurrentMediaItemIndex(),item.buildUpon().setMediaMetadata(item.mediaMetadata.buildUpon().setTitle(originalName).build()).build());}
    private void togglePlay(){armFullscreenControls();if(player==null || selectedUri==null)return;if(player.getPlayWhenReady())player.pause();else{if(player.getPlaybackState()==Player.STATE_ENDED)player.seekTo(0);player.play();}}
    private void wireSeek(SeekBar bar){bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){dragging=true;}public void onProgressChanged(SeekBar s,int progress,boolean user){if(user && player!=null)clock.setText(time(SeekMath.fromProgress(progress,player.getDuration())));}public void onStopTrackingTouch(SeekBar s){if(player!=null && player.isCurrentMediaItemSeekable())queueSeek(SeekMath.fromProgress(s.getProgress(),player.getDuration()));dragging=false;refresh();}});}
    private View settingRow(String glyph, String title, TextView summary, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setMinimumHeight(dp(66));
        row.setFocusable(true);
        LibraryStyle.card(row, false);
        View badge = LibraryStyle.badge(this, glyph, ACCENT);
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(badge, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(12), 0, dp(8), 0);
        labels.addView(text(title, 16, GlassStyle.TEXT, true));
        labels.addView(summary);
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        android.widget.ImageView arrow = new android.widget.ImageView(this);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        arrow.setImageDrawable(icon("chevron", LibraryStyle.MUTED, 20));
        row.addView(arrow, new LinearLayout.LayoutParams(dp(24), dp(24)));
        row.setOnClickListener(v -> action.run());
        return row;
    }
    private void setupEffects(){
        channelPanel=column(20);channelMode=new RadioGroup(this);String[] modes={"保留原声道","左复制到右","右复制到左","单声道转双声道／居中","自动声道补全"};for(int i=0;i<modes.length;i++){RadioButton r=new RadioButton(this);r.setId(MODE_IDS[i]);r.setText(modes[i]);r.setTextColor(GlassStyle.TEXT);r.setMinHeight(dp(52));channelMode.addView(r);}channelPanel.addView(channelMode);
        autoThresholdLabel=text("",14,ACCENT,false);channelPanel.addView(autoThresholdLabel);autoThreshold=new SeekBar(this);autoThreshold.setMax(70);autoThreshold.setProgress(30);channelPanel.addView(autoThreshold);channelPanel.addView(text("仅在自动声道补全模式生效。默认30分贝，可调0～70分贝。数值表示低于最大数字音量多少分贝；越小越容易触发，越大越接近无声才补全。不是耳机音量百分比。两边明显不均衡且较安静一边低于阈值时，才补全。",13,GlassStyle.MUTED,false));
        channelPanel.addView(text("保留原声道：保留文件原来的左右声音。\n\n左复制到右：两耳都播放左声道，适合只有左边有声。\n\n右复制到左：两耳都播放右声道，适合只有右边有声。\n\n单声道转双声道／居中：根据声道能量混合后送到两耳，并减轻反相抵消；居中会改变原立体声空间，不能保持所有原始细节。单声道文件本来就会自动复制到两耳。\n\n自动声道补全：跟随有声的一边补到较安静的一边；两边正常有声时保留原声道。检测使用原始声音，先补全，再应用左右移动或环绕。\n\n复制或居中本身不产生环绕感，在环绕效果入口选择左右环绕或耳机环绕。",14,GlassStyle.MUTED,false));
        movingPanel=column(20);moving=new Switch(this);moving.setText("左右循环移动");moving.setTextColor(GlassStyle.TEXT);moving.setMinHeight(dp(52));spatialMode=new RadioGroup(this);String[] spatialNames={"关闭环绕","左右环绕","耳机环绕","左右交替"};int[] spatialIds={R.id.spatial_off,R.id.spatial_left,R.id.spatial_headphone,R.id.spatial_alternate};for(int i=0;i<4;i++){RadioButton option=new RadioButton(this);option.setId(spatialIds[i]);option.setText(spatialNames[i]);option.setTextColor(GlassStyle.TEXT);option.setMinHeight(dp(48));spatialMode.addView(option);}movingPanel.addView(spatialMode);spatialControls=column(0);alternateControls=column(0);movingPanel.addView(alternateControls);movingPanel.addView(spatialControls);alternateSpeedLabel=text("",16,ACCENT,true);alternateControls.addView(alternateSpeedLabel);alternateSpeed=new SeekBar(this);alternateSpeed.setMax((EffectDefaults.ALTERNATE_MAX_MILLIS-EffectDefaults.ALTERNATE_MIN_MILLIS)/EffectDefaults.ALTERNATE_STEP_MILLIS);alternateSpeed.setProgress((EffectDefaults.ALTERNATE_MILLIS-EffectDefaults.ALTERNATE_MIN_MILLIS)/EffectDefaults.ALTERNATE_STEP_MILLIS);alternateControls.addView(alternateSpeed,new LinearLayout.LayoutParams(-1,dp(52)));alternateControls.addView(text("每0.05～2.00秒换一边，每档0.01秒。默认左侧发声0.20秒，再换右侧0.20秒，完整一轮0.40秒。先合并两侧声音再交替输出；已选声道复制时按所选声道处理。切换边缘短暂淡出、淡入，减轻爆音。左右交替与两种环绕效果只能选一个。",13,GlassStyle.MUTED,false));spatialControls.addView(text("效果调节",18,ACCENT,true));spatialPath=text("",16,ACCENT,true);spatialControls.addView(spatialPath);gap(spatialControls,12);effectLabel=text("",16,GlassStyle.TEXT,false);spatialControls.addView(effectLabel);gap(spatialControls,12);spatialControls.addView(text("循环时间：0.1～10秒（每档0.1秒）",14,GlassStyle.MUTED,false));cycle=new SeekBar(this);cycle.setMax(99);cycle.setProgress(29);spatialControls.addView(cycle,new LinearLayout.LayoutParams(-1,dp(52)));spatialControls.addView(text("移动幅度：0～300%",14,GlassStyle.MUTED,false));width=new SeekBar(this);width.setMax(EffectDefaults.MAX_WIDTH);width.setProgress(100);spatialControls.addView(width,new LinearLayout.LayoutParams(-1,dp(52)));distanceLabel=text("",14,ACCENT,false);spatialControls.addView(distanceLabel);distance=new SeekBar(this);distance.setMax(100);distance.setProgress(45);spatialControls.addView(distance,new LinearLayout.LayoutParams(-1,dp(52)));spatialControls.addView(text("空间距离：0保留贴耳效果，调高增加短时空间反射。不是实际米数。左右环绕沿左右移动，耳机环绕使用双耳模型绕头旋转；两者只能选一个。戴耳机试听，反射太强会改变原录音的清晰度。",13,GlassStyle.MUTED,false));
        surround=new Switch(this);
        android.content.SharedPreferences prefs=getPreferences(MODE_PRIVATE);if(!prefs.getBoolean("defaults13",false))prefs.edit().putInt("cycleTenths",30).putInt("width",100).putBoolean("defaults13",true).apply();if(!prefs.getBoolean("autoDefaults141",false))prefs.edit().putInt("autoDepthDb",30).putBoolean("autoDefaults141",true).apply();if(!prefs.getBoolean("spatialDefaults200",false)&&prefs.getBoolean("spatialDefaults162",false)&&(prefs.getInt("cycleTenths",45)!=45||prefs.getInt("width",200)!=200||prefs.getInt("distance",50)!=50))prefs.edit().putBoolean("spatialDefaults200",true).apply();if(!prefs.getBoolean("spatialDefaults200",false))prefs.edit().putInt("cycleTenths",EffectDefaults.CYCLE_TENTHS).putInt("width",EffectDefaults.WIDTH).putInt("distance",EffectDefaults.DISTANCE).putBoolean("spatialDefaults200",true).apply();int mode=Math.max(0,Math.min(4,prefs.getInt("mode",0)));int tenths=Math.max(1,Math.min(100,prefs.getInt("cycleTenths",30)));autoThreshold.setProgress(Math.max(0,Math.min(70,prefs.getInt("autoDepthDb",30))));channelMode.check(MODE_IDS[mode]);moving.setChecked(prefs.getBoolean("moving",false));surround.setChecked(prefs.getBoolean("surround",false));if(surround.isChecked())moving.setChecked(false);boolean alternating=prefs.getBoolean("alternating",false);if(alternating){moving.setChecked(false);surround.setChecked(false);}spatialMode.check(alternating?R.id.spatial_alternate:surround.isChecked()?R.id.spatial_headphone:moving.isChecked()?R.id.spatial_left:R.id.spatial_off);alternateSpeed.setProgress((Math.max(EffectDefaults.ALTERNATE_MIN_MILLIS,Math.min(EffectDefaults.ALTERNATE_MAX_MILLIS,prefs.getInt("alternateMillis",EffectDefaults.ALTERNATE_MILLIS)))-EffectDefaults.ALTERNATE_MIN_MILLIS)/EffectDefaults.ALTERNATE_STEP_MILLIS);distance.setProgress(Math.max(0,Math.min(100,prefs.getInt("distance",45))));cycle.setProgress(tenths-1);width.setProgress(Math.max(0,Math.min(EffectDefaults.MAX_WIDTH,prefs.getInt("width",EffectDefaults.WIDTH))));

        fine(cycle,"循环时间");fine(width,"移动幅度");fine(distance,"空间距离");fine(alternateSpeed,"交替间隔");
        delayEnabled=new Switch(this);delayRight=new Switch(this);
        delayEnabled.setText("声道延迟");delayRight.setText("改为右耳延迟");
        delayEnabled.setChecked(prefs.getBoolean("lagEnabled",false));delayRight.setChecked(prefs.getBoolean("lagRight",false));
        for(Switch sw:new Switch[]{delayEnabled,delayRight}){sw.setTextColor(GlassStyle.TEXT);sw.setMinHeight(dp(48));movingPanel.addView(sw);}
        delayLabel=text("",15,ACCENT,true);movingPanel.addView(delayLabel);
        delayTime=new SeekBar(this);delayTime.setMax(299);delayTime.setProgress(prefs.getInt("lag",49));movingPanel.addView(delayTime);fine(delayTime,"延迟");
        LinearLayout shortcuts=new LinearLayout(this);movingPanel.addView(shortcuts);
        for(int value:new int[]{10,20,50,100,200,300}){
          Button b=button((value<100?String.valueOf(value/100f):String.valueOf(value/100))+"s",false);
          b.setPadding(0,0,0,0);b.setTextSize(12);b.setMinWidth(0);
          b.setOnClickListener(v->{delayTime.setProgress(value-1);delayEnabled.setChecked(true);});
          shortcuts.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));
        }
        delayEnabled.setOnCheckedChangeListener((b,on)->updateEffects());delayRight.setOnCheckedChangeListener((b,on)->updateEffects());
        channelMode.setOnCheckedChangeListener((g,id)->updateEffects());spatialMode.setOnCheckedChangeListener((g,id)->{moving.setChecked(id==R.id.spatial_left);surround.setChecked(id==R.id.spatial_headphone);updateEffects();});SeekBar.OnSeekBarChangeListener effects=new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int p,boolean user){updateEffects();}};delayTime.setOnSeekBarChangeListener(effects);cycle.setOnSeekBarChangeListener(effects);width.setOnSeekBarChangeListener(effects);autoThreshold.setOnSeekBarChangeListener(effects);distance.setOnSeekBarChangeListener(effects);alternateSpeed.setOnSeekBarChangeListener(effects);Button saveDefault=button("设为默认",true);movingPanel.addView(saveDefault,new LinearLayout.LayoutParams(-1,dp(48)));saveDefault.setOnClickListener(v->mix.saveDefault(0));Button reset=button("恢复默认",false);movingPanel.addView(reset,new LinearLayout.LayoutParams(-1,dp(48)));reset.setOnClickListener(v->{if(mix.useDefault(0))return;delayTime.setProgress(49);delayRight.setChecked(false);if(spatialMode.getCheckedRadioButtonId()==R.id.spatial_alternate){alternateSpeed.setProgress((EffectDefaults.ALTERNATE_MILLIS-EffectDefaults.ALTERNATE_MIN_MILLIS)/EffectDefaults.ALTERNATE_STEP_MILLIS);updateEffects();return;}cycle.setProgress(EffectDefaults.CYCLE_TENTHS-1);width.setProgress(EffectDefaults.WIDTH);distance.setProgress(EffectDefaults.DISTANCE);updateEffects();});
    }
    private void showPanel(String title,LinearLayout panel){if(panel.getParent()!=null)((android.view.ViewGroup)panel.getParent()).removeView(panel);android.app.Dialog dialog=new android.app.Dialog(this,R.style.GlassDialog);LinearLayout wrap=column(0);wrap.setClipToPadding(false);TextView heading=text(title,21,GlassStyle.TEXT,true);heading.setPadding(dp(20),dp(8),dp(20),dp(8));wrap.addView(heading);ScrollView scroll=new ScrollView(this);scroll.addView(panel);wrap.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));Button done=button("完成",true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(52));lp.setMargins(dp(20),dp(8),dp(20),dp(8));wrap.addView(done,lp);done.setOnClickListener(v->dialog.dismiss());dialog.setContentView(wrap);effectsDialog=dialog;dialog.setOnDismissListener(d->{scroll.removeView(panel);if(effectsDialog==dialog)effectsDialog=null;});dialog.show();android.view.Window window=dialog.getWindow();if(window!=null){GlassWindow.apply(window);AdaptiveDialogLayout.apply(this,window,460);}}
    void chooseTimer() {
        if (playbackService == null || timerSheet != null) return;
        timerSheet = new SleepTimerSheet(this, minutes -> {
            if (playbackService != null) playbackService.setTimer(minutes);
            refresh();
        }, () -> {
            if (playbackService != null) playbackService.cancelTimer();
            refresh();
        });
        timerSheet.setOnDismissListener(dialog -> timerSheet = null);
        refreshTimerUi();
        timerSheet.show();
    }

    private void refreshTimerUi() {
        if (playbackService == null) return;
        playbackService.checkTimer();
        boolean active = playbackService.timerActive();
        long remaining = playbackService.timerRemaining();
        boolean finished = playbackService.timerFinished;
        String label = active ? SleepTimerSheet.remaining(remaining) + "后暂停" : finished ? "已到时" : "未开启";
        if (!label.contentEquals(timerStatus.getText())) timerStatus.setText(label);
        timerStatus.setTextColor(active ? ACCENT : LibraryStyle.MUTED);
        if (timerSheet != null) timerSheet.update(active, finished, remaining);
    }
    void showPage(int page) {
        Covers.stop();downloads.show(page==3);
        activePage = page;
        if(page!=0&&mix.focus>=0){mix.focus=-1;mix.layout();}if (page != 0) clearInlineControls();
        updateLibrarySelection();
        if (page == 4) collectionsPanel.render();
        String[] icons = {"play", "music", "video", "online", "queue"};
        for (int i = 0; i < pages.length; i++) {
            boolean selected = i == page;
            int tint = selected ? ACCENT : LibraryStyle.MUTED;
            pages[i].setVisibility(selected ? View.VISIBLE : View.GONE);
            tabs[i].setSelected(selected);
            tabs[i].setTextColor(tint);
            tabs[i].setBackground(GlassStyle.control(this, selected ? GlassStyle.Material.SELECTED : GlassStyle.Material.QUIET, 14));
            tabs[i].setCompoundDrawables(null, icon(icons[i], tint, 21), null, null);
        }
        miniDock.setVisibility(page != 0 && selectedUri != null ? View.VISIBLE : View.GONE);
        miniPlayer.setVisibility(miniDock.getVisibility());
        scheduleDetails();
    }
    private void updateLibrarySelection() {
        String uri = selectedUri == null ? "" : selectedUri.toString();
        for (LinearLayout rows : libraryRows) {
            if (rows == null) continue;
            for (int i = 0; i < rows.getChildCount(); i++) {
                View row = rows.getChildAt(i);
                if (!(row.getTag() instanceof String key)) continue;
                boolean selected = key.equals(uri);
                if (row.isActivated() != selected) LibraryStyle.card(row, selected);
                row.setSelected(selected);
            }
        }
    }
    private void renderLibrary(boolean video){
        LinearLayout rows=libraryRows[video?1:0];rows.removeAllViews();java.util.List<MediaLibrary.Entry> entries=library.list(video);LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);heading.addView(text(video?"视频":"音乐",28,GlassStyle.TEXT,true),new LinearLayout.LayoutParams(0,-2,1));Button add=button(video?"＋ 导入视频":"＋ 导入音乐",true);add.setTextSize(14);heading.addView(add,new LinearLayout.LayoutParams(dp(136),dp(48)));add.setOnClickListener(v->importFiles(video));rows.addView(heading);if(video)Covers.toggle(this,heading,"video",()->renderLibrary(true));int number=0;gap(rows,10);rows.addView(text(video?"退出页面，声音继续播放":"直接读取源文件",14,GlassStyle.MUTED,false));gap(rows,18);if(entries.isEmpty())rows.addView(LibraryStyle.empty(this,video?"video":"music",video?"还没有导入视频":"还没有导入音乐",video?"点上方的导入视频，从本机选择文件。":"点上方的导入音乐，从本机选择文件。"));
        for(MediaLibrary.Entry entry:entries){LinearLayout row=new LinearLayout(this);row.setTag(entry.uri());row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(10),dp(12),dp(4),dp(12));LibraryStyle.card(row,entry.uri().equals(selectedUri==null?"":selectedUri.toString()));android.widget.ImageView preview=new android.widget.ImageView(this);preview.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);preview.setBackground(GlassStyle.material(this, GlassStyle.Material.PANEL, 12));preview.setClipToOutline(true);preview.setImageDrawable(icon(video?"video":"music",ACCENT,28));row.addView(preview,new LinearLayout.LayoutParams(dp(video?100:52),dp(video?62:52)));LinearLayout labels=new LinearLayout(this);labels.setOrientation(LinearLayout.VERTICAL);labels.setPadding(dp(12),0,dp(4),0);TextView name=text(entry.name(),16,GlassStyle.TEXT,true);name.setMaxLines(2);labels.addView(name);TextView detail=text("源文件",12,GlassStyle.MUTED,false);labels.addView(detail);row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));row.addView(collectionsPanel.heart(MediaRef.local(entry)),new LinearLayout.LayoutParams(dp(48),dp(48)));Button info=LibraryStyle.more(this,entry.name());info.setContentDescription(entry.name()+"操作");row.addView(info,new LinearLayout.LayoutParams(dp(48),dp(48)));info.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle(entry.name()).setItems(new String[]{"加入清单","信息","下一首播放","移出列表","在播放器 A 播放","在播放器 B 播放","重命名原文件"},(d,which)->{if(which==6){renameDialog(entry);return;}MediaRef item=MediaRef.local(entry);if(which>=4){assignMix(item,which==5);return;}if(which==0)collectionsPanel.addTo(item);else if(which==1)collectionsPanel.information(item);else if(which==2)enqueueNext(item);else{library.remove(entry.uri());renderLibrary(video);}}).setNegativeButton("返回",null).show());row.setOnClickListener(v->{java.util.List<MediaRef> tracks=localQueue(video);int index=0;for(int j=0;j<tracks.size();j++)if(tracks.get(j).uri().equals(entry.uri())){index=j;break;}startQueue(tracks,index);});if(video)Covers.add(this,rows,row,preview,MediaRef.local(entry),"video",number++);else{LibraryStyle.addCard(rows,row);applyCachedDetails(entry,preview,detail);}}
        scheduleDetails();
    }
    private void applyCachedDetails(MediaLibrary.Entry entry,android.widget.ImageView preview,TextView detail){String duration=durationCache.get(entry.uri());if(duration!=null)detail.setText(duration);android.graphics.Bitmap cached=thumbnailCache.get(entry.uri());if(cached!=null)preview.setImageBitmap(cached);}
    private void scheduleDetails(){handler.removeCallbacks(readVisibleDetails);if(activePage>0 && activePage<3 && visible)handler.postDelayed(readVisibleDetails,100);}
    private void loadVisibleDetails(){
        if(destroyed || !visible || detailsBusy || activePage==0 || activePage>1 || player!=null && player.getPlaybackState()==Player.STATE_BUFFERING)return;
        LinearLayout rows=libraryRows[activePage-1];android.graphics.Rect visibleRect=new android.graphics.Rect();
        for(int i=0;i<rows.getChildCount();i++){View view=rows.getChildAt(i);if(!(view.getTag() instanceof String uri) || !view.getGlobalVisibleRect(visibleRect))continue;
            MediaLibrary.Entry entry=library.find(uri);if(entry==null)continue;LinearLayout row=(LinearLayout)view;android.widget.ImageView preview=(android.widget.ImageView)row.getChildAt(0);TextView detail=(TextView)((LinearLayout)row.getChildAt(1)).getChildAt(1);applyCachedDetails(entry,preview,detail);if(durationCache.containsKey(uri))continue;loadDetails(entry,preview,detail);break;
        }
    }
    private void loadDetails(MediaLibrary.Entry entry,android.widget.ImageView preview,TextView detail){detailsBusy=true;mediaReader.execute(()->{
        android.graphics.Bitmap thumb=null;String duration="源文件";android.media.MediaMetadataRetriever reader=new android.media.MediaMetadataRetriever();
        try{reader.setDataSource(this,Uri.parse(entry.uri()));String value=reader.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);if(value!=null)duration=time(Long.parseLong(value));if(entry.video() && android.os.Build.VERSION.SDK_INT>=27)thumb=reader.getScaledFrameAtTime(0,android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,dp(100),dp(62));}catch(Exception ignored){}finally{try{reader.release();}catch(Exception ignored){}}
        final android.graphics.Bitmap image=thumb;final String label=duration;handler.post(()->{detailsBusy=false;if(destroyed){if(image!=null)image.recycle();return;}durationCache.put(entry.uri(),label);if(image!=null)thumbnailCache.put(entry.uri(),image);detail.setText(label);if(image!=null)preview.setImageBitmap(image);scheduleDetails();});
    });}
    // GestureDetector.onSingleTapConfirmed delegates clicks to performClick.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private void createFullscreen(){
        fullscreenLayer=new GestureVideoLayout(this);fullscreenLayer.setBackgroundColor(Color.BLACK);fullscreenLayer.setVisibility(View.GONE);shell.addView(fullscreenLayer,new android.widget.FrameLayout.LayoutParams(-1,-1));fullVideo=new android.widget.FrameLayout(this);fullscreenLayer.addView(fullVideo,new android.widget.FrameLayout.LayoutParams(-1,-1));fullVideo.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->fitVideo());
        fullChrome=new android.widget.FrameLayout(this);fullscreenLayer.addView(fullChrome,new android.widget.FrameLayout.LayoutParams(-1,-1));Button close=iconButton("close",false);close.setContentDescription("退出全屏");android.widget.FrameLayout.LayoutParams closeLp=new android.widget.FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.START);closeLp.setMargins(dp(12),dp(12),0,0);fullChrome.addView(close,closeLp);close.setOnClickListener(v->exitFullscreen());
        gestureHud=text("",20,GlassStyle.TEXT,true);gestureHud.setGravity(Gravity.CENTER);gestureHud.setPadding(dp(20),dp(14),dp(20),dp(14));gestureHud.setBackground(GlassStyle.material(this, GlassStyle.Material.OVER_VIDEO, 18));gestureHud.setVisibility(View.GONE);fullscreenLayer.addView(gestureHud,new android.widget.FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        largeLayer=mix.new Overlay(fullChrome,0,false,close);
        mix.gestures(fullscreenLayer,0,gestureHud,largeLayer::toggle);
    }
    private void showGestureHud(String label){gestureHud.setText(label);gestureHud.setVisibility(View.VISIBLE);}
    private void updateVideoVisibility(){boolean video=player!=null && player.getCurrentTracks().isTypeSelected(C.TRACK_TYPE_VIDEO);if(!video && fullscreen)exitFullscreen();setPreviewVisible(video);if(video && !playbackService.dual && restoreFullscreen && visible){restoreFullscreen=false;enterFullscreen();}}
    void fitVideo(){android.widget.FrameLayout target=fullscreen?fullVideo:videoBox;if(target==null || surface==null)return;VideoFit.Size size=VideoFit.scale(target.getWidth(),target.getHeight(),videoRatio,mix.pref.getBoolean("complete0",true));if(size.width()==0)return;android.view.ViewGroup.LayoutParams current=surface.getLayoutParams();if(current.width!=size.width() || current.height!=size.height()){surface.setLayoutParams(new android.widget.FrameLayout.LayoutParams(size.width(),size.height(),Gravity.CENTER));}}
    private void enterFullscreen(){if(fullscreen || player==null || !player.getCurrentTracks().isTypeSelected(C.TRACK_TYPE_VIDEO))return;clearInlineControls();fullscreen=true;if(getRequestedOrientation()!=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)previousOrientation=getRequestedOrientation();player.clearVideoSurfaceView(surface);videoBox.removeView(surface);fullVideo.addView(surface,new android.widget.FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));appFrame.setVisibility(View.GONE);fullscreenLayer.setVisibility(View.VISIBLE);largeLayer.layer.setVisibility(View.VISIBLE);fullChrome.setVisibility(View.VISIBLE);if(android.os.Build.VERSION.SDK_INT>=33){fullBack=this::exitFullscreen;getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,fullBack);}player.setVideoSurfaceView(surface);setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);systemBars(true);shell.requestApplyInsets();shell.post(this::fitVideo);armFullscreenControls();refresh();}
    private void exitFullscreen(){if(!fullscreen)return;fullscreen=false;swiping=false;gestureHud.setVisibility(View.GONE);handler.removeCallbacks(hideGestureHud);handler.removeCallbacks(hideFullControls);if(android.os.Build.VERSION.SDK_INT>=33 && fullBack!=null){getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(fullBack);fullBack=null;}if(player!=null)player.clearVideoSurfaceView(surface);fullVideo.removeView(surface);videoBox.addView(surface,0,new android.widget.FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));fullscreenLayer.setVisibility(View.GONE);appFrame.setVisibility(View.VISIBLE);if(player!=null && visible)player.setVideoSurfaceView(surface);setRequestedOrientation(previousOrientation);systemBars(false);shell.requestApplyInsets();shell.post(this::fitVideo);refresh();}
    private void armFullscreenControls(){handler.removeCallbacks(hideFullControls);if(fullscreen&&largeLayer!=null)largeLayer.arm();}
    private void systemBars(boolean hide){if(android.os.Build.VERSION.SDK_INT>=30){android.view.WindowInsetsController controller=getWindow().getInsetsController();if(controller!=null){controller.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);if(hide)controller.hide(WindowInsets.Type.systemBars());else controller.show(WindowInsets.Type.systemBars());}}else getWindow().getDecorView().setSystemUiVisibility(hide?View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN:View.SYSTEM_UI_FLAG_LAYOUT_STABLE);}

    private void renameMessage(String text){android.widget.Toast.makeText(this,text,android.widget.Toast.LENGTH_LONG).show();}
    private void renameDialog(MediaLibrary.Entry e){
        if(exporting||copying){renameMessage("请等待文件处理完成");return;}
        String ext=FileTitle.suffix(e.name());
        LinearLayout box=column(18);box.setPadding(dp(22),dp(12),dp(22),dp(8));
        android.widget.EditText field=new android.widget.EditText(this);field.setSingleLine();field.setTextColor(GlassStyle.TEXT);
        field.setText(e.name().substring(0,e.name().length()-ext.length()));field.setSelectAllOnFocus(true);
        LinearLayout line=mix.line(false);line.addView(field,mix.weight());line.addView(text(ext,15,GlassStyle.MUTED,false));box.addView(line,-1,dp(54));
        box.addView(text("会修改设备上的原文件名，保留文件格式。",13,GlassStyle.MUTED,false));
        var dialog=new android.app.AlertDialog.Builder(this).setTitle("重命名原文件").setView(box).setNegativeButton("取消",null).setPositiveButton("保存",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            try{
                String name=FileTitle.build(field.getText().toString(),e.name());
                dialog.dismiss();if(!name.equals(e.name()))renameSource(e,name,0);
            }catch(IllegalArgumentException ex){field.setError(ex.getMessage());}
        });
        field.requestFocus();
    }
    private boolean persistRename(Uri uri){
        try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);return true;}catch(RuntimeException ignored){}
        try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);return true;}catch(RuntimeException ignored){}
        return false;
    }
    private void renameSource(MediaLibrary.Entry e,String name,int grant){
        Uri old=Uri.parse(e.uri());var resolver=getContentResolver();
        boolean writable=checkUriPermission(old,android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_WRITE_URI_PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
        if(grant==0&&!writable&&!"media".equals(old.getAuthority())){
            getSharedPreferences("rename213",0).edit().putString("old",e.uri()).putString("new",name).apply();
            try{
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(e.video()?"video/*":"audio/*")
                    .putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,old).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                renameMessage("请重新选中原文件，授权修改名称");startActivityForResult(pick,621);
            }catch(RuntimeException error){renameMessage("无法打开系统文件选择器");}
            return;
        }
        fileLookup.execute(()->{
            Uri result=null;
            if(grant!=622&&android.provider.DocumentsContract.isDocumentUri(this,old)){
                try{result=android.provider.DocumentsContract.renameDocument(resolver,old,name);}catch(Exception ignored){}
            }
            if(result==null&&android.os.Build.VERSION.SDK_INT>=30){
                try{
                    Uri media="media".equals(old.getAuthority())?old:android.provider.MediaStore.getMediaUri(this,old);
                    if(media!=null&&"media".equals(media.getAuthority())){
                        if(grant!=622){
                            var request=android.provider.MediaStore.createWriteRequest(resolver,java.util.Collections.singletonList(media));
                            handler.post(()->{
                                if(destroyed)return;
                                getSharedPreferences("rename213",0).edit().putString("old",e.uri()).putString("new",name).apply();
                                try{startIntentSenderForResult(request.getIntentSender(),622,null,0,0,0);}
                                catch(Exception ex){renameMessage("系统未能授权改名");}
                            });return;
                        }
                        var change=new android.content.ContentValues();change.put(OpenableColumns.DISPLAY_NAME,name);
                        if(resolver.update(media,change,null,null)==1){
                            result=old;
                            try{Uri doc=android.provider.MediaStore.getDocumentUri(this,media);
                                if(doc!=null&&!doc.equals(old)&&"com.android.externalstorage.documents".equals(old.getAuthority()))result=doc;
                            }catch(RuntimeException ignored){}
                        }
                    }
                }catch(Exception ignored){}
            }
            if(result==null){handler.post(()->renameMessage("改名失败，请检查文件权限、同名文件或存储位置是否只读"));return;}
            boolean retained=result.equals(old)||persistRename(result);
            nameCache.remove(result.toString());nameCache.remove(e.uri());
            String actual=displayName(result);String label="已选择文件".equals(actual)?name:actual;
            var changed=new MediaLibrary.Entry(result.toString(),label,e.video());
            handler.post(()->applyRename(e.uri(),changed,retained));
        });
    }
    private void applyRename(String old,MediaLibrary.Entry e,boolean retained){
        MediaRef item=MediaRef.local(e);library.renamed(old,e);collectionsPanel.renamed(old,item);
        var edit=mix.pref.edit();
        for(int i=0;i<20;i++)if(old.equals(mix.pref.getString("recent"+i,"")))edit.putString("recent"+i,e.uri());
        for(String k:new String[]{"a","b"})if(old.equals(mix.pref.getString(k,"")))edit.putString(k,e.uri()).putString(k+"n",e.name());
        edit.apply();
        if(selectedUri!=null&&old.equals(selectedUri.toString())){selectedUri=Uri.parse(e.uri());originalName=e.name();fileName.setText(e.name());nameResolved=true;}
        PlaybackService svc=playbackService;
        if(svc!=null){
            svc.queue.order.renamed(old,item);
            if(old.equals(svc.sourceUri)){
                svc.sourceUri=e.uri();svc.sourceName=e.name();
                svc.local(svc.player,item,svc.player.getCurrentPosition(),svc.player.getPlayWhenReady());
            }
            if(svc.trackB!=null&&old.equals(svc.trackB.uri()))svc.loadB(item,svc.second.getCurrentPosition(),svc.second.getPlayWhenReady());
            svc.saveState();
        }
        if(!destroyed){renderLibrary(e.video());refresh();renameMessage("已改名为 "+e.name()+(retained?"":"，下次打开可能需要重新授权"));}
    }
    private void importFiles(boolean video){Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(video?"video/*":"audio/*");intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(intent,video?104:103);}
    private String displayName(Uri uri){String cached=nameCache.get(uri.toString());if(cached!=null)return cached;String name="已选择文件";try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null && c.moveToFirst() && c.getString(0)!=null && !c.getString(0).isBlank())name=c.getString(0);}catch(RuntimeException ignored){}nameCache.put(uri.toString(),name);return name;}
    private void importDocuments(Intent data,Boolean kind,boolean open){
        ArrayList<Uri> uris=new ArrayList<>();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)uris.add(data.getClipData().getItemAt(i).getUri());}else if(data.getData()!=null)uris.add(data.getData());
        for(Uri uri:uris)if((data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION)!=0)if(!persistRename(uri)){status.setText("文件提供方未允许长期访问，下次可能需要重新导入。");}
        if(open && !uris.isEmpty())openFile(uris.get(0),0);
        fileLookup.execute(()->{ArrayList<MediaLibrary.Entry> entries=new ArrayList<>();for(Uri uri:uris){String mime=null;if(kind==null)try{mime=getContentResolver().getType(uri);}catch(RuntimeException ignored){}entries.add(new MediaLibrary.Entry(uri.toString(),displayName(uri),kind!=null?kind:mime!=null && mime.startsWith("video/")));}
            handler.post(()->{if(destroyed)return;for(MediaLibrary.Entry entry:entries){library.add(Uri.parse(entry.uri()),entry.name(),entry.video());if(playbackService!=null)playbackService.queue.order.update(MediaRef.local(entry));if(selectedUri!=null && selectedUri.toString().equals(entry.uri())){nameResolved=true;originalName=entry.name();fileName.setText(originalName);if(playbackService!=null)playbackService.sourceName=originalName;updateNotificationName();}}renderLibrary(false);renderLibrary(true);refresh();});});
    }

    private int copyMode(){for(int i=0;i<MODE_IDS.length;i++)if(channelMode.getCheckedRadioButtonId()==MODE_IDS[i])return i;return 0;}
    private void updateEffects(){
        if(channelMode==null || cycle==null || width==null || delayTime==null)return;
        double seconds=(cycle.getProgress()+1)/10.0;boolean alternating=spatialMode.getCheckedRadioButtonId()==R.id.spatial_alternate;int alternateMillis=EffectDefaults.ALTERNATE_MIN_MILLIS+alternateSpeed.getProgress()*EffectDefaults.ALTERNATE_STEP_MILLIS;spatialControls.setVisibility(alternating?View.GONE:View.VISIBLE);alternateControls.setVisibility(alternating?View.VISIBLE:View.GONE);alternateSpeedLabel.setText(String.format(Locale.CHINA,"每%.2f秒换一边 · 一轮%.2f秒",alternateMillis/1000.0,alternateMillis/500.0));
        soundProcessor.settings=new SoundEngine.Settings(copyMode(),moving.isChecked(),seconds,width.getProgress()/100.0,surround.isChecked(),-autoThreshold.getProgress(),distance.getProgress()/100.0,alternating,alternateMillis/1000.0,delayEnabled.isChecked()?(delayRight.isChecked()?-1:1)*(delayTime.getProgress()+1)*10:0);
        delayLabel.setText(String.format(Locale.CHINA,"%s耳延迟 %.2f 秒",delayRight.isChecked()?"右":"左",(delayTime.getProgress()+1)*.01));
        getPreferences(0).edit().putBoolean("lagEnabled",delayEnabled.isChecked()).putBoolean("lagRight",delayRight.isChecked()).putInt("lag",delayTime.getProgress()).apply();
        autoThresholdLabel.setText(String.format(Locale.CHINA,"自动补全检测阈值：%d分贝",autoThreshold.getProgress()));autoThreshold.setEnabled(copyMode()==4);
        effectLabel.setText(String.format(Locale.CHINA,"循环%.1f秒 · 幅度%d%%",seconds,width.getProgress()));
        if(channelSummary!=null){String[] labels={"保留原声道","左复制到右","右复制到左","单声道转双声道／居中","自动声道补全"};channelSummary.setText(labels[copyMode()]);movingSummary.setText(alternating?String.format(Locale.CHINA,"左右交替 · 每%.2f秒换边",alternateMillis/1000.0):surround.isChecked()?String.format(Locale.CHINA,"耳机环绕 · %.1f秒",seconds):moving.isChecked()?String.format(Locale.CHINA,"左右环绕 · %.1f秒",seconds):"未开启");}
        if(movingSummary!=null&&delayEnabled.isChecked())movingSummary.append(" · "+delayLabel.getText());
        spatialPath.setText(surround.isChecked()?"左 → 前 → 右 → 后 → 左":"左 → 中 → 右 → 中 → 左");
        distanceLabel.setText("空间距离："+distance.getProgress()+"%");getPreferences(MODE_PRIVATE).edit().putBoolean("alternating",alternating).putInt("alternateMillis",alternateMillis).putInt("distance",distance.getProgress()).putInt("autoDepthDb",autoThreshold.getProgress()).putBoolean("surround",surround.isChecked()).putInt("mode",copyMode()).putBoolean("moving",moving.isChecked()).putInt("cycleTenths",cycle.getProgress()+1).putInt("width",width.getProgress()).apply();
    }
    private void startExport(){
        if(selectedUri==null || player==null || exporting || copying)return;
        if(!player.getCurrentTracks().isTypeSelected(C.TRACK_TYPE_AUDIO)){exportStatus.setText("此文件没有可处理的音轨，或音轨编码不受支持。");return;}
        if(!getPreferences(MODE_PRIVATE).edit().remove("pendingFile").commit()){exportStatus.setText("无法更新处理状态，请检查手机存储空间后重试。");return;}
        boolean video=player.getCurrentTracks().isTypeSelected(C.TRACK_TYPE_VIDEO);
        String extension=video?".mp4":".m4a";
        exportName="改-"+originalName+(originalName.toLowerCase(Locale.ROOT).endsWith(extension)?"":extension);
        exportMime=video?"video/mp4":"audio/mp4";pendingExport=null;retrySave.setVisibility(View.GONE);
        exporting=true;player.pause();saveButton.setEnabled(false);cancelButton.setVisibility(View.VISIBLE);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        exporter.start(this,selectedUri,soundProcessor.settings,new MediaExport.Callback(){
            public void completed(File file){if(destroyed)return;exporting=false;pendingExport=file;cancelButton.setVisibility(View.GONE);exportStatus.setText("处理完成，请选择保存位置。");
                getPreferences(MODE_PRIVATE).edit().putString("pendingFile",file.getAbsolutePath()).putLong("pendingBytes",file.length()).putString("pendingName",exportName).putString("pendingMime",exportMime).commit();retrySave.setVisibility(View.VISIBLE);chooseDestination();
            }
            public void failed(String message){if(destroyed)return;exporting=false;finishExportUi();exportStatus.setText(message);}
        });
    }
    private void chooseDestination(){if(pendingExport==null || exporting || copying)return;Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT);save.addCategory(Intent.CATEGORY_OPENABLE);save.setType(exportMime);save.putExtra(Intent.EXTRA_TITLE,exportName);startActivityForResult(save,SAVE_FILE);}
    private void finishExportUi(){cancelButton.setVisibility(View.GONE);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);refresh();}
    private void saveCompletedFile(Uri destination){
        File source=pendingExport;if(source==null || !source.isFile()){finishExportUi();exportStatus.setText("处理缓存已失效，请重新处理后保存。选定位置可能有空文件。");return;}copying=true;saveButton.setEnabled(false);retrySave.setEnabled(false);exportStatus.setText("正在写入保存位置…");
        writer.execute(()->{
            String message;boolean success=false;
            try(FileInputStream input=new FileInputStream(source);OutputStream out=getContentResolver().openOutputStream(destination,"w")){
                if(out==null)throw new java.io.IOException("保存位置不可写");byte[] buffer=new byte[262144];int n;while((n=input.read(buffer))!=-1){if(Thread.currentThread().isInterrupted())throw new java.io.IOException("写入中断");out.write(buffer,0,n);}out.flush();message="已保存："+exportName+"\n位置："+destination;success=true;
            }catch(Exception error){message="保存失败："+error.getMessage()+"。该位置可能有未完成文件；可点保存重试。";}
            final String result=message;final boolean saved=success;handler.post(()->{if(destroyed)return;copying=false;retrySave.setEnabled(true);if(saved){pendingExport=null;getPreferences(MODE_PRIVATE).edit().remove("pendingFile").apply();retrySave.setVisibility(View.GONE);}finishExportUi();exportStatus.setText(result);});
        });
    }

    private void selectFile(){
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT); intent.addCategory(Intent.CATEGORY_OPENABLE); intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/*","video/*"});
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent,PICK_FILE);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==621||request==622){
            var prefs=getSharedPreferences("rename213",0);
            var entry=library.find(prefs.getString("old",""));String name=prefs.getString("new","");
            prefs.edit().clear().apply();
            if(result!=RESULT_OK||entry==null||name.isEmpty())return;
            if(request==621){
                Uri picked=data==null?null:data.getData();
                if(picked==null||!entry.uri().equals(picked.toString())){renameMessage("所选文件与原文件不一致，未改名");return;}
                persistRename(picked);
            }
            renameSource(entry,name,request);
            return;
        }
        if(request==OnlinePanel.EXPORT || request==OnlinePanel.IMPORT){onlinePanel.backupResult(request,result,data);return;}
        if(request==Downloads.PICK){downloads.picked(result==RESULT_OK?data:null);return;}
        if(request==SAVE_FILE){if(result==RESULT_OK && data!=null && data.getData()!=null)saveCompletedFile(data.getData());else{finishExportUi();exportStatus.setText("已取消选择保存位置，可重新处理并保存。");}return;}
        if((request==103 || request==104) && result==RESULT_OK && data!=null){importDocuments(data,request==104,false);return;}
        if(request==PICK_FILE && result==RESULT_OK && data!=null && data.getData()!=null)importDocuments(data,null,true);
    }
    private void openOnline(OnlineResolver.Result source,String link,String title,long position){
        handler.removeCallbacks(commitSeek);queuedSeek=C.TIME_UNSET;selectedUri=Uri.parse(link);onlinePlayback=true;pendingSource=false;pendingPlay=false;nameResolved=true;originalName=title;fileName.setText(title);status.setText("正在加载在线视频…");exportStatus.setText("在线音效即时生效。下载源视频后，可在视频列表处理并保存。");showPage(0);
        if(player==null){pendingOnline=source;pendingOnlineLink=link;pendingOnlineTitle=title;pendingOnlinePosition=position;return;}if(fullscreen)exitFullscreen();setPreviewVisible(false);playbackService.queue.attach(new MediaRef(link,title,true,OnlineLink.parse(link).platform()),onlinePanel.references());playbackService.playOnline(source,link,title,position);refresh();
    }
    private void openFile(Uri uri,long position){
        onlinePanel.cancelResolve();onlinePlayback=false;pendingOnline=null;if(playbackService!=null)playbackService.onlineUrl=null;
        handler.removeCallbacks(commitSeek);queuedSeek=C.TIME_UNSET;selectedUri=uri;updateLibrarySelection();MediaLibrary.Entry known=library.find(uri.toString());nameResolved=known!=null;originalName=known!=null?known.name():"正在读取文件名…";fileName.setText(originalName);if(!nameResolved)fileLookup.execute(()->{String resolved=displayName(uri);handler.post(()->{if(destroyed || !uri.equals(selectedUri))return;nameResolved=true;originalName=resolved;fileName.setText(resolved);if(playbackService!=null){MediaLibrary.Entry entry=library.find(uri.toString());playbackService.queue.order.update(new MediaRef(uri.toString(),resolved,entry!=null && entry.video(),""));if(uri.toString().equals(playbackService.sourceUri))playbackService.sourceName=resolved;}updateNotificationName();refresh();});});status.setText("正在读取文件…");
        if(player==null){pendingSource=true;pendingPosition=position;return;}
        playbackService.queue.attach(new MediaRef(uri.toString(),originalName,known!=null && known.video(),""),localQueue(known!=null && known.video()));player.setWakeMode(C.WAKE_MODE_LOCAL);if(fullscreen)exitFullscreen();pendingSource=false;player.pause();setPreviewVisible(false);playbackService.sourceUri=uri.toString();playbackService.sourceName=originalName;
        player.setMediaItem(new MediaItem.Builder().setUri(uri).setMediaMetadata(playbackService.mediaTitle(originalName)).build(),Math.max(0,position));player.prepare();if(pendingPlay){player.play();pendingPlay=false;}refresh();
    }
    private java.util.List<MediaRef> localQueue(boolean video){java.util.List<MediaRef> result=new ArrayList<>();for(MediaLibrary.Entry e:library.list(video))result.add(MediaRef.local(e));return result;}
    void startQueue(java.util.List<MediaRef> tracks,int index){if(playbackService==null){android.widget.Toast.makeText(this,"播放服务正在连接，请稍后重试",android.widget.Toast.LENGTH_SHORT).show();return;}if(index<0||index>=tracks.size())return;
        MediaRef item=tracks.get(index);
        Runnable start=()->startTop(tracks,index);
        if(playbackService.dual)mix.route(item,start);else start.run();}
    void startTop(List<MediaRef> tracks,int index){remember(tracks.get(index));onlinePanel.cancelResolve();if(fullscreen)exitFullscreen();playbackService.queue.start(tracks,index);showPage(0);refresh();}
    private void enqueueNext(MediaRef item){if(!item.playable()){android.widget.Toast.makeText(this,"1.7已移除抖音链接功能",android.widget.Toast.LENGTH_SHORT).show();return;}if(playbackService==null || playbackService.sourceUri==null){android.widget.Toast.makeText(this,"请先播放一个文件，再安排下一首",android.widget.Toast.LENGTH_SHORT).show();return;}playbackService.queue.enqueue(item);android.widget.Toast.makeText(this,"已加入下一首播放："+item.title(),android.widget.Toast.LENGTH_SHORT).show();}
    void showQueue() {
        if (playbackService == null) return;
        if (queuePanel != null) queuePanel.close();
        List<MediaRef> available = new ArrayList<>(localQueue(false));
        available.addAll(localQueue(true));
        available.addAll(onlinePanel.references());
        queuePanel = new QueuePanel(this, playbackService.queue, this::refresh, available);
        queuePanel.show();
    }
    void choosePlaybackMode(){if(playbackService==null)return;new android.app.AlertDialog.Builder(this).setTitle("播放模式").setSingleChoiceItems(PlaybackOrder.LABELS,playbackService.queue.order.mode(),(d,which)->{playbackService.queue.setMode(which);refresh();d.dismiss();}).setNegativeButton("返回",null).show();}
    private void refresh(){
        refreshTimerUi();
        if(player==null)return;mix.refresh();
        if(playbackService.sourceUri!=null && (selectedUri==null || !playbackService.sourceUri.equals(selectedUri.toString()))){handler.removeCallbacks(commitSeek);queuedSeek=C.TIME_UNSET;selectedUri=Uri.parse(playbackService.sourceUri);onlinePlayback=playbackService.onlineUrl!=null;originalName=playbackService.sourceName;nameResolved=true;fileName.setText(originalName);updateLibrarySelection();exportStatus.setText(onlinePlayback?"下载源视频后，可在视频列表处理并保存。":"戴耳机试听后，再保存当前效果。");}
        if(playbackService.queue.loading)status.setText("正在解析在线链接…");else if(!playbackService.queue.error.isEmpty())status.setText(playbackService.queue.error);
        long duration=player.getDuration(),position=player.getCurrentPosition();
        boolean ready=player.getPlaybackState()==Player.STATE_READY || player.getPlaybackState()==Player.STATE_ENDED;
        boolean canSeek=(ready || player.getPlaybackState()==Player.STATE_BUFFERING) && player.isCurrentMediaItemSeekable() && duration>0;
        seekBar.setEnabled(canSeek);for(Button b:seekButtons){b.setEnabled(canSeek);b.setAlpha(canSeek?1f:0.4f);}
        for(Button b:new Button[]{playButton,miniPlayButton})if(b!=null){b.setEnabled(ready || player.getPlaybackState()==Player.STATE_BUFFERING);b.setAlpha(b.isEnabled()?1f:0.4f);b.setContentDescription(player.getPlayWhenReady()?"暂停":"播放");setIcon(b,player.getPlayWhenReady()?"pause":"play",BG,b==playButton?24:22);}
        if(saveButton!=null){saveButton.setEnabled(ready && nameResolved && !onlinePlayback && !exporting && !copying);saveButton.setAlpha(saveButton.isEnabled()?1f:0.4f);}
        if(!dragging){clock.setText(time(position));durationLabel.setText(time(duration));seekBar.setProgress(duration>0?(int)Math.min(10000,position*10000.0/duration):0);}

        miniDock.setVisibility(activePage!=0 && selectedUri!=null?View.VISIBLE:View.GONE);
        miniPlayer.setVisibility(miniDock.getVisibility());
        String modeName = PlaybackOrder.LABELS[playbackService.queue.order.mode()];
        setTextWhenChanged(miniName, originalName);
        String playbackState = playbackService.queue.loading ? "正在加载" : player.isPlaying() ? "正在播放" : "已暂停";
        setTextWhenChanged(miniState, playbackState + " · " + modeName);
        setTextWhenChanged(playModeButton, modeName + " ▾");
        String modeDescription = "切换播放模式，当前" + modeName;
        playModeButton.setContentDescription(modeDescription);
        miniModeButton.setContentDescription(modeDescription);
        if(fullscreen || exporting || copying)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    private void setTextWhenChanged(TextView view, String value) {
        if (!value.contentEquals(view.getText())) view.setText(value);
    }

    // API 33+ uses the native back callback above; this override serves API 26-32 only.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed(){if(fullscreen)exitFullscreen();else if(mix.focus>=0){mix.focus=-1;mix.layout();}else super.onBackPressed();}
    @Override public void onConfigurationChanged(android.content.res.Configuration configuration) {
        super.onConfigurationChanged(configuration);renderLibrary(true);onlinePanel.refreshLibrary();
        shell.post(() -> {
            applyWindowLayout(appFrame.getWidth(), appFrame.getHeight());
            updatePreviewSize();
            fitVideo();
            if (timerSheet != null) timerSheet.updateWindowLayout();
            if (effectsDialog != null) AdaptiveDialogLayout.apply(this, effectsDialog.getWindow(), 460);
            if (queuePanel != null) queuePanel.updateWindowLayout();
        });
    }
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus && fullscreen)systemBars(true);}
    private String time(long ms){if(ms<0)ms=0;long s=ms/1000;return s>=3600?String.format(Locale.CHINA,"%d:%02d:%02d",s/3600,(s/60)%60,s%60):String.format(Locale.CHINA,"%02d:%02d",s/60,s%60);}
    private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private GradientDrawable round(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private Button button(String value, boolean primary) {
        return GlassStyle.button(this, value, 16, primary ? GlassStyle.Material.PRIMARY : GlassStyle.Material.PANEL);
    }
    private void gap(LinearLayout parent,int size){View v=new View(this);parent.addView(v,new LinearLayout.LayoutParams(1,dp(size)));}
    @Override protected void onStart(){super.onStart();visible=true;scheduleDetails();if(player!=null){if(fullscreen)player.setVideoSurfaceView(surface);else mix.attach();playbackService.checkTimer();}handler.post(update);}
    @Override protected void onStop(){visible=false;clearInlineControls();handler.removeCallbacks(update);if(player!=null)player.clearVideoSurfaceView(surface);Covers.stop();if(playbackService!=null){playbackService.saveState();mix.detach();mix.pref.edit().putInt("focused",mix.focus).putInt("page",activePage).putInt("biliTab",downloads.tab).putBoolean("videos",downloads.video).apply();}super.onStop();}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);if(selectedUri!=null){state.putString("uri",selectedUri.toString());state.putString("onlineTitle",originalName);state.putLong("position",player!=null?player.getCurrentPosition():pendingPosition);state.putBoolean("fullscreen",fullscreen);state.putInt("previousOrientation",previousOrientation);}}
    @Override protected void onDestroy(){if(android.os.Build.VERSION.SDK_INT>=33 && fullBack!=null){getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(fullBack);fullBack=null;}destroyed=true;if(timerSheet!=null)timerSheet.dismiss();if(effectsDialog!=null)effectsDialog.dismiss();if(queuePanel!=null)queuePanel.close();downloads.close();onlinePanel.close();exporter.cancel();writer.shutdownNow();mediaReader.shutdownNow();fileLookup.shutdownNow();handler.removeCallbacksAndMessages(null);if(player!=null){player.clearVideoSurfaceView(surface);player.removeListener(playerListener);}if(bound)unbindService(connection);super.onDestroy();}
}
