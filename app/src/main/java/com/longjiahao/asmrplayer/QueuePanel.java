package com.longjiahao.asmrplayer;

import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Live queue controls; reordering does not prepare or seek the playing media. */
public final class QueuePanel {
 private final Activity activity;private final QueuePlayer queue;private final Runnable changed;
 private final List<MediaRef> available;
 private AlertDialog picker;
 private final Handler main=new Handler(Looper.getMainLooper());
 private boolean editing;private ScrollView viewport;private LinearLayout rows;private Button mode;private Dialog dialog;private int index=-2,orderMode=-1;private List<MediaRef> displayed=Collections.emptyList(),pending=Collections.emptyList();
 private final Runnable tick=new Runnable(){public void run(){if(dialog==null || !dialog.isShowing())return;if(index!=queue.order.index() || orderMode!=queue.order.mode() || !displayed.equals(queue.order.items()) || !pending.equals(queue.order.nextUp()))render();main.postDelayed(this,500);}};
 public QueuePanel(Activity activity,QueuePlayer queue,Runnable changed,List<MediaRef> available){this.activity=activity;this.queue=queue;this.changed=changed;this.available=List.copyOf(available);}
 public void close(){main.removeCallbacks(tick);if(picker!=null)picker.dismiss();if(dialog!=null)dialog.dismiss();}
 public void show(){editing=false;
  LinearLayout panel=column();panel.setPadding(dp(16),dp(18),dp(16),dp(12));
  android.widget.TextView handle=LibraryStyle.text(activity,"━",20,true);
  handle.setGravity(Gravity.CENTER);panel.addView(handle,new LinearLayout.LayoutParams(-1,dp(36)));
  handle.setOnTouchListener(new View.OnTouchListener(){
   float y;
   public boolean onTouch(View v,MotionEvent e){
    if(e.getAction()==0)y=e.getRawY();
    if(e.getAction()==1&&dialog!=null){
     if(e.getRawY()-y>dp(46))dialog.dismiss();
     if(y-e.getRawY()>dp(36))dialog.getWindow().setLayout(dialog.getWindow().getAttributes().width,-1);
    }return true;
   }
  });
  LinearLayout header=new LinearLayout(activity);header.setGravity(Gravity.CENTER_VERTICAL);header.addView(LibraryStyle.text(activity,"播放列表",23,true),new LinearLayout.LayoutParams(0,-2,1));Button edit=button("编辑");header.addView(edit);edit.setOnClickListener(v->{editing=!editing;edit.setText(editing?"完成":"编辑");render();});
  Button close=button("关闭");header.addView(close);panel.addView(header);
  mode=button("");LibraryStyle.card(mode,false);panel.addView(mode,new LinearLayout.LayoutParams(-1,dp(48)));mode.setOnClickListener(v->chooseMode());
  TextView hint=LibraryStyle.text(activity,"编辑可排序或批量移出 · 下滑顶部收起",13,false);hint.setPadding(0,dp(12),0,dp(8));panel.addView(hint);
  ScrollView scroll=new ScrollView(activity);viewport=scroll;rows=column();scroll.addView(rows);panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout footer = new LinearLayout(activity);
  footer.setPadding(0, dp(8), 0, 0);
  Button add = GlassStyle.button(activity,"添加到列表",14,GlassStyle.Material.PRIMARY);
  add.setOnClickListener(v -> chooseItems());
  LinearLayout.LayoutParams addSize = new LinearLayout.LayoutParams(0, -2, 1);
  addSize.setMarginEnd(dp(8));
  footer.addView(add, addSize);
  Button next=button("播放下一首");
  next.setOnClickListener(v->{queue.next(true);changed.run();render();});
  footer.addView(next,new LinearLayout.LayoutParams(0,dp(48),1));
  panel.addView(footer);
  dialog=new Dialog(activity,R.style.GlassDialog);dialog.setContentView(panel);close.setOnClickListener(v->dialog.dismiss());dialog.setOnDismissListener(d->main.removeCallbacks(tick));dialog.show();android.view.Window window=dialog.getWindow();if(window!=null){GlassWindow.apply(window);updateWindowLayout();}render();main.postDelayed(tick,500);
 }
 private void chooseItems() {
  Set<String> inQueue = new HashSet<>();
  for (MediaRef item : queue.order.items()) inQueue.add(item.uri());
  for (MediaRef item : queue.order.nextUp()) inQueue.add(item.uri());
  List<MediaRef> choices = new ArrayList<>();
  for (MediaRef item : available) {
   if (item.playable() && inQueue.add(item.uri())) choices.add(item);
  }
  AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle("添加到播放列表")
          .setNegativeButton("返回", null);
  if (choices.isEmpty()) {
   builder.setMessage(available.isEmpty()
           ? "先到音乐或视频页导入文件，或到在线页保存链接。"
           : "已导入的音乐、视频和已保存的链接都在队列里了。");
  } else {
   String[] labels = new String[choices.size()];
   boolean[] checked = new boolean[choices.size()];
   for (int i=0;i<choices.size();i++) {
    MediaRef item = choices.get(i);
    labels[i] = item.title() + " · " + LibraryStyle.type(item);
   }
   builder.setMultiChoiceItems(labels, checked, (d,index,selected) -> {
    checked[index] = selected;
    if (picker != null) picker.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(anyChecked(checked));
   });
   builder.setPositiveButton("添加", (d,which) -> {
    List<MediaRef> selection = new ArrayList<>();
    for (int i=0;i<choices.size();i++) if (checked[i]) selection.add(choices.get(i));
    int added = queue.order.append(selection);
    changed.run();
    render();
    Toast.makeText(activity,added > 0 ? "已添加"+added+"项" : "所选条目已在列表中",Toast.LENGTH_SHORT).show();
   });
  }
  picker = builder.create();
  picker.setOnDismissListener(d -> picker = null);
  picker.show();
  if (!choices.isEmpty()) picker.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
 }

 private boolean anyChecked(boolean[] checked) {
  for (boolean selected : checked) if (selected) return true;
  return false;
 }
 void updateWindowLayout(){if(dialog!=null&&dialog.isShowing())AdaptiveDialogLayout.apply(activity,dialog.getWindow(),620);}
 private void chooseMode(){new AlertDialog.Builder(activity).setTitle("播放模式").setSingleChoiceItems(PlaybackOrder.LABELS,queue.order.mode(),(d,which)->{queue.setMode(which);changed.run();render();d.dismiss();}).setNegativeButton("返回",null).show();}
 private void render(){
  index=queue.order.index();orderMode=queue.order.mode();displayed=queue.order.items();pending=queue.order.nextUp();mode.setText("播放模式："+PlaybackOrder.LABELS[orderMode]+"  ▾");rows.removeAllViews();
  if(editing){
   Button multi=button("批量移出 / 清空");rows.addView(multi);multi.setOnClickListener(v->{
    List<MediaRef> snapshot=new ArrayList<>(pending);int n=snapshot.size();snapshot.addAll(displayed);
    String[] titles=snapshot.stream().map(MediaRef::title).toArray(String[]::new);
    boolean[] flags=new boolean[titles.length];
    AlertDialog dlg=new AlertDialog.Builder(activity).setTitle("只移出队列，保留文件").setMultiChoiceItems(titles,flags,(d,i,on)->flags[i]=on)
     .setPositiveButton("移出所选",(d,w)->{if(!queue.order.items().equals(snapshot.subList(n,snapshot.size()))||!queue.order.nextUp().equals(snapshot.subList(0,n)))return;
      for(int j=flags.length-1;j>=0;j--)if(flags[j]){if(j<n)queue.order.removeNextUp(j);else queue.order.remove(j-n);}changed.run();render();})
     .setNeutralButton("全选",null).setNegativeButton("取消",null).show();
    dlg.getButton(-3).setOnClickListener(b->{for(int j=0;j<flags.length;j++){flags[j]=true;dlg.getListView().setItemChecked(j,true);}});
   });
  }
  if(!pending.isEmpty()){label("优先下一首 · "+pending.size()+"项");for(int i=0;i<pending.size();i++)card(pending.get(i),i,pending.size(),true);}
  label("当前队列 · "+displayed.size()+"项");
  if(displayed.isEmpty()){TextView empty=LibraryStyle.text(activity,"列表为空，点下方的「添加到列表」。",15,false);empty.setPadding(dp(16),dp(24),dp(16),dp(24));LibraryStyle.card(empty,false);LibraryStyle.addCard(rows,empty);}
  for(int i=0;i<displayed.size();i++)card(displayed.get(i),i,displayed.size(),false);
 }
 private void card(MediaRef item,int position,int size,boolean priority){
  LinearLayout card=column();card.setPadding(dp(12),dp(12),dp(12),dp(8));LibraryStyle.card(card,!priority && position==index);
  LinearLayout top=new LinearLayout(activity);top.setGravity(Gravity.CENTER_VERTICAL);top.addView(Covers.thumb(activity,item),new LinearLayout.LayoutParams(dp(44),dp(44)));
  LinearLayout labels=column();labels.setPadding(dp(12),0,0,0);TextView name=LibraryStyle.text(activity,item.title(),16,true);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);labels.addView(name);TextView detail=LibraryStyle.text(activity,(!priority && position==index?"正在播放 · ":priority?"待播 · ":(position+1)+" · ")+LibraryStyle.type(item),12,false);detail.setPadding(0,dp(7),0,0);labels.addView(detail);top.addView(labels,new LinearLayout.LayoutParams(0,-2,1));card.addView(top);
  if(!priority)card.setOnClickListener(v->{int selected=locate(queue.order.items(),item,position);if(selected>=0){queue.select(selected);changed.run();}render();});
  LinearLayout controls=new LinearLayout(activity);controls.setGravity(Gravity.END);Button up=button("↑ 上移"),down=button("↓ 下移");up.setEnabled(position>0);down.setEnabled(position<size-1);up.setAlpha(position>0?1:.35f);down.setAlpha(position<size-1?1:.35f);
  Button remove = button("移出");
  remove.setTextColor(GlassStyle.DESTRUCTIVE);
  remove.setContentDescription("从播放列表移出"+item.title());
  remove.setOnClickListener(v -> remove(item, position, priority));
  controls.addView(remove,new LinearLayout.LayoutParams(0,dp(48),1));
  controls.addView(up,new LinearLayout.LayoutParams(0,dp(48),1));
  controls.addView(down,new LinearLayout.LayoutParams(0,dp(48),1));
  if(editing)card.addView(controls);
  else if(!priority && position==index){name.setTextColor(GlassStyle.ACCENT);viewport.post(()->viewport.scrollTo(0,Math.max(0,card.getTop()-dp(55))));}
  if(editing){
   card.setOnLongClickListener(v->v.startDragAndDrop(android.content.ClipData.newPlainText("位置","排序"),new android.view.View.DragShadowBuilder(v),new int[]{position,priority?1:0},0));
   card.setOnDragListener((v,e)->{
    if(!(e.getLocalState() instanceof int[] f)||f[1]!=(priority?1:0))return false;
    if(e.getAction()==android.view.DragEvent.ACTION_DROP&&f[0]!=position){if(priority)queue.order.moveNextUp(f[0],position);else queue.order.move(f[0],position);changed.run();render();}return true;
   });
  }
  up.setOnClickListener(v->move(item,position,-1,priority));down.setOnClickListener(v->move(item,position,1,priority));LibraryStyle.addCard(rows,card);
 }
 private void remove(MediaRef item, int hint, boolean priority) {
  List<MediaRef> list = priority ? queue.order.nextUp() : queue.order.items();
  int position = locate(list,item,hint);
  if (position < 0) return;
  boolean playing = !priority && position == queue.order.index();
  if (priority) queue.order.removeNextUp(position);
  else queue.order.remove(position);
  changed.run();
  render();
  Toast.makeText(activity, playing ? "已移出，当前内容继续播放" : "已移出播放列表", Toast.LENGTH_SHORT).show();
 }
 private int locate(List<MediaRef> list,MediaRef item,int hint){if(hint>=0 && hint<list.size() && list.get(hint).uri().equals(item.uri()))return hint;for(int i=0;i<list.size();i++)if(list.get(i).uri().equals(item.uri()))return i;return -1;}
 private void move(MediaRef item,int hint,int direction,boolean priority){List<MediaRef> fresh=priority?queue.order.nextUp():queue.order.items();int from=locate(fresh,item,hint),to=from+direction;if(from>=0 && to>=0 && to<fresh.size()){if(priority)queue.order.moveNextUp(from,to);else queue.order.move(from,to);changed.run();}render();}
 private void label(String value){TextView label=LibraryStyle.text(activity,value,15,true);label.setPadding(0,dp(10),0,dp(12));rows.addView(label);}
 private Button button(String value){Button b=new Button(activity);b.setText(value);b.setTextColor(LibraryStyle.ACCENT);b.setTextSize(14);b.setAllCaps(false);b.setMinimumWidth(0);b.setMinimumHeight(0);b.setElevation(0);b.setStateListAnimator(null);b.setBackground(GlassStyle.control(activity,GlassStyle.Material.QUIET,12));return b;}
 private LinearLayout column(){LinearLayout l=new LinearLayout(activity);l.setOrientation(LinearLayout.VERTICAL);return l;}
 private int dp(int value){return LibraryStyle.dp(activity,value);}
}
