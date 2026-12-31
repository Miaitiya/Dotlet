package cn.oneuiplus.sms;
import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import cn.oneuiplus.sms.Home.Msg;
import java.util.*;
import static cn.oneuiplus.sms.Home.*;

final class ActionBarUI {
 final Home h;final Operations ops;
 ActionBarUI(Home home){h=home;ops=h.ops;}
 void add(LinearLayout bar,int icon,String label,Runnable click){
  LinearLayout item=h.col();item.setGravity(Gravity.CENTER);h.pad(item,0,9);
  item.setContentDescription(label);item.setTooltipText(label);
  item.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x338e9fbf),h.shape(0,14),null));
  item.setOnClickListener(v->{dismiss();click.run();});
  ImageView image=new ImageView(h);image.setImageResource(icon);
  int color=icon==R.drawable.trash?h.RED:h.INK;image.setColorFilter(color);
  item.addView(image,h.d(23),h.d(23));h.gap(item,5);
  TextView caption=h.one(label,12,color,false);caption.setGravity(Gravity.CENTER);
  caption.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  item.addView(caption,F,h.d(18));h.flex(bar,item);
 }
 void show(LinearLayout left){
  LinearLayout head=h.row();left.addView(head,F,W);
  TextView close=h.button("×",h.INK,h.SURFACE,ops::clear);h.pad(close,0,0);close.setTextSize(24);close.setContentDescription("退出选择");
  head.addView(close,h.d(42),h.d(42));h.gap(head,10);
  h.flex(head,h.one("已选 "+ops.chosen.size()+" 项",21,h.INK,true));
  boolean full=ops.chosen.size()==h.groups.size();
  head.addView(h.button(full?"取消全选":"全选",h.ACCENT,h.TINT,()->{
   if(full)ops.clear();else{ops.chosen.addAll(h.groups.keySet());h.draw();}
  }));
  h.gap(left,14);
  LinearLayout bar=h.row();bar.setBackground(h.shape(h.SURFACE,22));left.addView(bar,F,W);
  fill(bar,new LinkedHashSet<>(ops.chosen),ops.picked(),false);
  if(h.bin.open){h.gap(left,12);return;}
  h.gap(left,10);
  TextView hint=h.one(h.topics.active()?"已读和删除仅限此分类，归档按会话生效":h.search.isEmpty()?"点按其他会话可以多选":"已读和删除仅处理匹配的短信",13,h.SUB,false);
  h.pad(hint,8,4);left.addView(hint,F,W);h.gap(left,8);
 }
 private PopupWindow popup;
 private boolean refreshPending;
 // A new SMS must not move the buttons underneath a finger or join a pending action.
 boolean deferRefresh(){
  if(popup==null||!popup.isShowing())return false;
  refreshPending=true;
  return true;
 }
 void dismiss(){
  if(popup!=null)popup.dismiss();
 }
 // Keep the thread open. Never borrow the list's selection for a one-thread action.
 void threadMenu(View anchor,String number){
  dismiss();
  if(ops.selecting()||!number.equals(h.current)||!anchor.isAttachedToWindow())return;
  Set<String> numbers=Collections.singleton(number);
  List<Msg> active=h.groups.get(number);
  List<Msg> rows=active==null?Collections.emptyList():new ArrayList<>(active);
  if(rows.isEmpty()){more(numbers,rows,true);return;}
  LinearLayout bar=h.row();h.pad(bar,4,3);
  int width=Math.min(h.d(386),h.detailPane.getWidth()-h.d(h.wide?36:20));
  PopupWindow window=new PopupWindow(bar,width,W,true);
  popup=window;
  android.graphics.drawable.GradientDrawable bg=h.shape(h.dark?0xff242e44:h.SURFACE,22);
  bg.setStroke(Math.max(1,h.d(.6f)),h.dark?0xff394663:h.DIVIDER);
  window.setBackgroundDrawable(bg);
  window.setElevation(h.d(10));
  window.setOutsideTouchable(true);
  window.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
  window.setOnDismissListener(()->{
   if(popup!=window)return;
   popup=null;
   if(refreshPending){
    refreshPending=false;
    h.frame.post(()->{if(h.started&&!h.isFinishing()&&!h.isDestroyed())h.load();});
   }
  });
  fill(bar,numbers,rows,true);
  window.showAsDropDown(anchor,0,h.d(7),Gravity.END);
 }
 private void fill(LinearLayout bar,Set<String> numbers,List<Msg> rows,boolean thread){
  if(h.bin.open){
   add(bar,R.drawable.restore,"恢复",()->h.bin.change(rows,false));
   add(bar,R.drawable.trash,"永久删除",()->ops.confirm(rows));
   if(thread)add(bar,R.drawable.more,"更多",()->more(numbers,rows,true));
   return;
  }
  boolean pinned=Scope.every(numbers,ops::pinned),muted=Scope.every(numbers,ops::muted);
  boolean archive=ops.archive;
  add(bar,pinned?R.drawable.unpin:R.drawable.pin,pinned?"取消置顶":"置顶",
   ()->ops.flag(numbers,"pin",!pinned,pinned?"已取消置顶":"已置顶"));
  add(bar,muted?R.drawable.sound:R.drawable.mute,muted?"恢复通知":"静音",
   ()->{if(muted)ops.mute(numbers,0);else ops.silence(numbers);});
  if(h.box)add(bar,R.drawable.restore,"恢复",()->ops.move(rows,false));
  else if(!h.mail.outbox)add(bar,archive?R.drawable.restore:R.drawable.archive,archive?"移回":"归档",
   ()->ops.flag(numbers,"archive",!archive,archive?"已取消归档":"已归档"));
  if(!h.mail.sent&&!h.mail.outbox)add(bar,R.drawable.read,"已读",()->{
   if(!thread){ops.write(rows,true,false,false,false);return;}
   boolean unread=false;
   for(Msg m:rows)if(m.type==1&&m.unread){unread=true;break;}
   if(!unread){h.toast("没有未读短信");return;}
   ops.write(rows,true,false,false,true);h.draw();
  });
  add(bar,R.drawable.trash,"删除",()->ops.confirm(rows));
  add(bar,R.drawable.more,"更多",()->more(numbers,rows,thread));
 }
 void copy(String text){
  h.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("短信",text));
  if(android.os.Build.VERSION.SDK_INT<33)h.toast("已复制");
 }
 class Menu {
  ArrayList<String> labels=new ArrayList<>();ArrayList<Runnable> commands=new ArrayList<>();
  void put(String label,Runnable cmd){labels.add(label);commands.add(cmd);}
  void show(String title){
   new AlertDialog.Builder(h).setTitle(title).setItems(labels.toArray(new String[0]),(d,i)->commands.get(i).run()).setNegativeButton("取消",null).show();
  }
 }
 void more(Set<String> numbers,List<Msg> rows,boolean thread){
  Menu menu=new Menu();
  if(thread){
   String n=numbers.iterator().next();
   menu.put("搜索本会话历史",()->new Library(h,n).open(true));
   menu.put("关键词拦截",h::settings);
   if(!h.box&&!h.bin.open&&h.draft!=null)menu.put("定时发送",()->Planner.start(h));
   menu.put("收藏夹",()->new Library(h,"",true).open(false));
  }
  if(!h.bin.open&&!h.mail.sent&&!h.mail.outbox&&!rows.isEmpty()){
   menu.put("标为未读",()->ops.markUnread(rows));
   if(!h.box)menu.put("移入拦截箱",()->ops.move(rows,true));
  }
  if(numbers.size()==1){
   String n=numbers.iterator().next();
   if(!h.bin.open&&AllowPanel.valid(n)){
    AllowPanel allow=new AllowPanel(h);
    menu.put(allow.action(n),()->allow.toggle(n));
   }
   menu.put("复制号码",()->{copy(n);if(!thread)ops.clear();});
  }
  menu.show("会话操作");
 }
 void message(Msg m){
  Menu menu=new Menu();
  if(m.mms!=null&&!h.bin.open)menu.put("查看彩信",()->h.media.detail(m.mms));
  if(m.type==1&&h.mail.of(m)==Mailboxes.INBOX){menu.put("更改分类 · "+TopicModel.NAMES[h.topics.category(m)],()->h.topics.correct(m));}
  menu.put("复制短信",()->copy(m.body));
  menu.put("选择文字",()->{
   ScrollView wrap=new ScrollView(h);
   TextView text=h.txt(m.body,17,h.INK,false);text.setTextIsSelectable(true);h.pad(text,24,16);wrap.addView(text);
   new AlertDialog.Builder(h).setTitle("长按选择文字").setView(wrap).setPositiveButton("完成",null).show();
  });
  if(h.bin.open){
   menu.put("恢复短信",()->h.bin.change(Collections.singletonList(m),false));
   menu.put("永久删除",()->ops.confirm(Collections.singletonList(m)));
   menu.show("回收站");return;
  }
  Marks.menu(h,m,menu,()->{h.draw();});
  if(m.mms==null)menu.put("转发为草稿",()->{
   EditText target=h.input("收件人号码");target.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
   new AlertDialog.Builder(h).setTitle("转发短信").setView(target).setMessage("仅填入草稿，发送前仍需确认。")
    .setNegativeButton("取消",null).setPositiveButton("下一步",(d,i)->{
     String n=Rules.address(target.getText().toString());
     if(!n.matches("[+]?[0-9]{3,15}")){h.toast("请检查号码");return;}
     h.remember();String prev=h.drafts.get(n);
     h.drafts.save(n,prev.isEmpty()?m.body:prev+"\n"+m.body);h.startCompose(n);
    }).show();
  });
  menu.put("复制号码",()->copy(m.n));
  if(m.type==1){
   if(AllowPanel.valid(m.n)){
    AllowPanel allow=new AllowPanel(h);
    menu.put(allow.action(m.n),()->allow.toggle(m.n));
   }
   menu.put(m.unread?"标为已读":"标为未读",()->ops.write(Collections.singletonList(m),m.unread,false,false,false));
   menu.put(m.junk?"恢复到收信箱":"移入拦截箱",()->ops.move(Collections.singletonList(m),!m.junk));
  }
  if(!m.locked&&Scope.canDelete(m.type))menu.put("移入回收站",()->ops.confirm(Collections.singletonList(m)));
  menu.show(m.label()+"  ·  "+h.time(m.date));
 }
}
