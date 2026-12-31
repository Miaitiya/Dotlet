package cn.oneuiplus.sms;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import cn.oneuiplus.sms.Home.Msg;
import static cn.oneuiplus.sms.Home.*;
import static cn.oneuiplus.sms.TopicModel.NAMES;

final class Topics {
 final Home h;
 int selected=-1;
 private static volatile TopicModel model;
 private static volatile boolean attempted;
 Topics(Home h){this.h=h;}
 static String key(String id){return "topic:"+id;}
 static int valid(int id){return id>=0&&id<NAMES.length?id:-1;}
 boolean active(){return selected>=0&&h.mail.current()==Mailboxes.INBOX;}
 String title(){return (selected<0?"收信箱":NAMES[selected])+"  ▾";}
 int automatic(Msg m){
  if(!attempted)synchronized(Topics.class){
   if(!attempted){
    try{model=new TopicModel(h.getAssets().open("topics.bin"));}catch(IOException ignored){}
    attempted=true;
   }
  }
  return SenderTopic.classify(model,m.n,m.mms==null?m.body:m.mms.summary(),Brands.enabled(h)?Brands.index(h):null);
 }
 // Recent rows are precomputed on the loader. History scans only need inference for scoped queries.
 int category(Msg m){
  if(m.automatic<0)m.automatic=automatic(m);
  int chosen=valid(h.pref.getInt(key(m.id),-1));
  return chosen<0?m.automatic:chosen;
 }
 void choose(int id){
  h.mail.dismiss();selected=valid(id);h.ops.chosen.clear();h.search="";h.stayList();
 }
 int[] counts(){
  int[] total=new int[NAMES.length+1];
  for(Msg m:h.messages)if(h.mail.of(m)==Mailboxes.INBOX){total[0]++;total[category(m)+1]++;}
  return total;
 }
 void show(View anchor){
  h.mail.dismiss();
  int[] total=counts();
  int[] icons={R.drawable.g_filter,R.drawable.g_person,R.drawable.g_shield,R.drawable.g_box,
   R.drawable.g_card,R.drawable.g_arrow,R.drawable.g_bell,R.drawable.g_ticket,R.drawable.g_leaf};
  LinearLayout stack=h.col();h.pad(stack,8,8);
  TextView title=h.one("智能分类  ·  最近来信",13,h.SUB,true);h.pad(title,13,9);stack.addView(title,F,W);
  for(int i=0;i<total.length;i++){
   final int id=i-1;boolean on=id==selected;
   LinearLayout line=h.row();h.pad(line,13,6);line.setMinimumHeight(h.d(46));line.setSelected(on);
   line.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x308baaff),h.shape(on?h.TINT:0,16),null));
   ImageView icon=new ImageView(h);icon.setImageResource(icons[i]);icon.setColorFilter(on?h.ACCENT:h.SUB);
   line.addView(icon,h.d(21),h.d(21));h.gap(line,14);
   h.flex(line,h.one(i==0?"全部消息":NAMES[id],16,on?h.ACCENT:h.INK,on));
   line.addView(h.one(""+total[i],14,on?h.ACCENT:h.SUB,on));
   line.setOnClickListener(v->choose(id));stack.addView(line,F,W);
  }
  ScrollView scroll=new ScrollView(h);scroll.addView(stack);
  Rect r=new Rect();anchor.getWindowVisibleDisplayFrame(r);int[] xy=new int[2];anchor.getLocationOnScreen(xy);
  int space=Math.max(h.d(100),r.bottom-xy[1]-anchor.getHeight()-h.d(18));
  int width=Math.min(h.d(264),h.width-h.d(34));
  stack.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.UNSPECIFIED);
  PopupWindow p=new PopupWindow(scroll,width,Math.min(space,stack.getMeasuredHeight()+h.d(2)),true);
  android.graphics.drawable.GradientDrawable bg=h.shape(h.dark?0xff242e44:h.SURFACE,23);
  bg.setStroke(Math.max(1,h.d(.6f)),h.dark?0xff394663:h.DIVIDER);
  p.setBackgroundDrawable(bg);p.setOutsideTouchable(true);p.setElevation(h.d(12));
  p.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
  p.setOnDismissListener(()->{if(h.mail.popup==p)h.mail.popup=null;});
  h.mail.popup=p;p.showAsDropDown(anchor,0,h.d(5),Gravity.START);
 }
 void correct(Msg m){
  String[] labels=new String[NAMES.length+1];labels[0]="自动识别 · "+NAMES[m.automatic];
  System.arraycopy(NAMES,0,labels,1,NAMES.length);
  int saved=valid(h.pref.getInt(key(m.id),-1));
  new AlertDialog.Builder(h).setTitle("更改这条消息的分类")
    .setSingleChoiceItems(labels,saved+1,(d,index)->{d.dismiss();assign(m,index-1);})
    .setNegativeButton("取消",null).show();
 }
 void assign(Msg m,int id){
  SharedPreferences.Editor edit=h.edit();
  if(valid(id)<0)edit.remove(key(m.id));else edit.putInt(key(m.id),id);
  edit.apply();
  if(active()&&selected!=category(m))h.stayList();else h.draw();
  h.toast((id<0?"已恢复自动识别 · ":"已改为 · ")+NAMES[category(m)]);
 }
}
