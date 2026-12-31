package cn.oneuiplus.sms;

import android.view.*;
import cn.oneuiplus.sms.Home.Msg;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import java.util.*;
import static cn.oneuiplus.sms.Home.*;

final class Mailboxes {
 static final int INBOX=0,SENT=1,BLOCKED=2,ARCHIVE=3,BIN=4,OUTBOX=5;
 static final String[] names={"收信箱","已发送","拦截箱","归档","回收站","发送中与失败"};
 final Home h;
 boolean sent,outbox;
 int origin=INBOX;
 PopupWindow popup;
 Mailboxes(Home h){this.h=h;}
 int current(){
  return h.bin.open?BIN:h.box?BLOCKED:h.ops.archive?ARCHIVE:outbox?OUTBOX:sent?SENT:INBOX;
 }
 boolean secondary(){return current()>=BLOCKED;}
 void reset(){h.topics.selected=-1;sent=false;outbox=false;origin=INBOX;}
 void select(int folder){
  dismiss();if(!secondary())origin=current();
  h.bin.open=folder==BIN;h.box=folder==BLOCKED;h.ops.archive=folder==ARCHIVE;
  sent=folder==SENT;outbox=folder==OUTBOX;
  h.ops.chosen.clear();h.search="";h.stayList();
 }
 void back(){select(origin);}
 static int of(Msg m,boolean archived){
  if(m.trash)return BIN;
  if(m.junk)return BLOCKED;
  if(m.type!=1&&m.type!=2)return OUTBOX;
  if(archived)return ARCHIVE;
  return m.type==2?SENT:INBOX;
 }
 int of(Msg m){return of(m,h.ops.archived(m.n));}
 // Inbox previews stay ordered by the last arrival. A reply belongs in the conversation, not its inbox preview.
 List<Msg> thread(String n){
  if(h.topics.active()||current()!=INBOX||!h.search.isEmpty()||n.isEmpty())return h.groups.get(n);
  ArrayList<Msg> rows=new ArrayList<>();
  for(Msg m:h.messages)if(n.equals(m.n)&&!m.trash&&!m.junk)rows.add(m);
  return rows;
 }
 void nav(LinearLayout parent){
  LinearLayout bar=h.row();parent.addView(bar,F,W);
  int here=current();
  if(secondary()){
   bar.addView(h.glow.icon(R.drawable.g_back,"返回"+names[origin],h.INK,0,this::back),h.d(44),h.d(46));
   h.gap(bar,5);h.flex(bar,h.one(names[here],19,h.INK,true));
  }else{
   LinearLayout tabs=h.row();tabs.setBackground(h.shape(h.SURFACE,24));h.pad(tabs,4,0);
   h.flex(bar,tabs);
   h.tab(tabs,here==INBOX?h.topics.title():names[INBOX],here==INBOX,()->{if(here==INBOX)h.topics.show(tabs);else select(INBOX);});
   h.tab(tabs,names[SENT],here==SENT,()->select(SENT));
  }
  h.gap(bar,8);
  ImageView menu=h.glow.icon(R.drawable.more,"更多信箱",h.INK,h.SURFACE,v->show(v));
  menu.setTooltipText("更多信箱");bar.addView(menu,h.d(44),h.d(44));
 }
 void dismiss(){if(popup!=null)popup.dismiss();}
 void show(View anchor){
  dismiss();
  LinearLayout column=h.col();h.pad(column,7,7);
  int[] counts=new int[names.length];
  for(Msg m:h.messages)counts[of(m)]++;
  int[] icons={0,0,R.drawable.g_shield,R.drawable.archive,R.drawable.trash,R.drawable.g_arrow};
  for(int i=BLOCKED;i<=OUTBOX;i++){
   if(i==OUTBOX&&counts[i]==0)continue;
   final int id=i;
   LinearLayout line=h.row();line.setMinimumHeight(h.d(52));h.pad(line,13,5);
   boolean active=i==current();
   line.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x308baaff),h.shape(active?h.TINT:0,16),null));
   ImageView glyph=new ImageView(h);glyph.setImageResource(icons[i]);glyph.setColorFilter(active?h.ACCENT:h.INK);
   line.addView(glyph,h.d(21),h.d(21));h.gap(line,13);
   h.flex(line,h.one(names[i],16,active?h.ACCENT:h.INK,true));
   if(counts[i]>0){h.gap(line,8);line.addView(h.one(counts[i]>99?"99+":""+counts[i],13,h.SUB,false));}
   line.setOnClickListener(v->select(id));column.addView(line,F,W);
  }
  PopupWindow p=new PopupWindow(column,Math.min(h.d(248),h.width-h.d(28)),W,true);
  GradientDrawable bg=h.shape(h.dark?0xff242e44:h.SURFACE,23);
  bg.setStroke(Math.max(1,h.d(.6f)),h.dark?0xff394663:h.DIVIDER);
  p.setBackgroundDrawable(bg);p.setOutsideTouchable(true);p.setElevation(h.d(12));
  p.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
  p.setOnDismissListener(()->{if(popup==p)popup=null;});popup=p;
  p.showAsDropDown(anchor,0,h.d(6),Gravity.END);
 }
}
