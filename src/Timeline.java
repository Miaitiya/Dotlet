package cn.oneuiplus.sms;

import android.app.*;
import android.database.Cursor;
import android.os.CancellationSignal;
import android.provider.Telephony;
import android.view.*;
import android.widget.*;
import java.util.*;
import static cn.oneuiplus.sms.Home.*;

/** A read-only, bidirectional conversation around an arbitrary search hit. */
final class Timeline extends BaseAdapter {
 static final int STEP=32, MAX=STEP*5;
 final Library source;
 final Home h;
 final Home.Msg selected;
 final ArrayList<Home.Msg> data=new ArrayList<>();
 final ListView list;
 final TextView status;
 final AlertDialog dialog;
 final CancellationSignal cancel=new CancellationSignal();
 boolean earlier=true,later=true,busy,paused;
 Timeline(Library library,Home.Msg hit){
  source=library;h=source.h;selected=hit;
  LinearLayout page=h.col();h.pad(page,14,12);
  LinearLayout head=h.row();page.addView(head,F,W);
  h.flex(head,h.one(source.label(hit.n),18,h.INK,true));
  dialog=new AlertDialog.Builder(h).setView(page).create();
  head.addView(h.button("定位原文",h.ACCENT,h.TINT,this::locate));h.gap(head,4);
  head.addView(h.button("返回",h.ACCENT,0,dialog::dismiss));
  status=h.txt("",13,h.SUB,false);h.pad(status,4,10);page.addView(status,F,W);
  list=new ListView(h);list.setDivider(null);list.setDividerHeight(h.d(8));
  list.setAdapter(this);h.flex(page,list);
  list.setOnItemClickListener((p,v,i,id)->source.showMessage(data.get(i),false));
  list.setOnScrollListener(new AbsListView.OnScrollListener(){
   public void onScrollStateChanged(AbsListView v,int state){if(state!=0)paused=false;}
   public void onScroll(AbsListView v,int first,int visible,int total){
    if(paused||busy||total==0||visible==0||cancel.isCanceled())return;
    if(first<3&&earlier)load(-1);
    else if(first+visible>=total-2&&later)load(1);
   }
  });
  dialog.setOnDismissListener(d->{cancel.cancel();if(h.timeline==this)h.timeline=null;});
 }
 void open(){
  h.timeline=this;dialog.show();dialog.getWindow().setLayout(Math.min(h.width,h.d(600)),F);load(0);
 }
 void locate(){
  if(busy)return;
  for(int i=0;i<data.size();i++)if(selected.id.equals(data.get(i).id)){list.setSelectionFromTop(i,h.d(36));return;}
  load(0);
 }
 static ArrayList<Home.Msg> side(Home h,Home.Msg anchor,boolean older,CancellationSignal stop){
  return new ArrayList<>(MessageFeed.scan(h,anchor,older,STEP+1,stop,m->
    m.n.equals(anchor.n)&&m.trash==anchor.trash&&(m.trash||m.junk==anchor.junk)));
 }
 void load(int direction){
  if(busy||cancel.isCanceled())return;
  busy=true;status.setText("正在读取会话…");status.setOnClickListener(null);
  Home.Msg edge=direction==0?selected:data.get(direction<0?0:data.size()-1);
  Library.reader.execute(()->{
   try{
    ArrayList<Home.Msg> before=direction<=0?side(h,edge,true,cancel):null;
    ArrayList<Home.Msg> after=direction>=0?side(h,edge,false,cancel):null;
    h.runOnUiThread(()->{
     if(cancel.isCanceled()||h.isDestroyed())return;
     if(!Delivery.active(h)){dialog.dismiss();return;}
     int first=list.getFirstVisiblePosition();
     int y=list.getChildCount()>0?list.getChildAt(0).getTop():0;
     if(direction==0){data.clear();data.add(selected);}
     if(before!=null){
      earlier=before.size()>STEP;
      if(earlier)before.remove(STEP);
      Collections.reverse(before);data.addAll(0,before);first+=before.size();
     }
     if(after!=null){
      later=after.size()>STEP;
      if(later)after.remove(STEP);
      data.addAll(after);
     }
     int extra=data.size()-MAX;
     if(extra>0){
      if(direction<0){data.subList(MAX,data.size()).clear();later=true;}
      else{data.subList(0,extra).clear();first-=extra;earlier=true;}
     }
     notifyDataSetChanged();
     list.setSelectionFromTop(direction==0?before.size():Math.max(0,first),direction==0?h.d(36):y);
     status.setText(source.folder(selected)+"  ·  浏览不会标记已读"+(!earlier?"  ·  已到最早":""));
     busy=false;
    });
   }catch(RuntimeException e){
    h.runOnUiThread(()->{
     if(cancel.isCanceled()||h.isDestroyed())return;
     busy=false;paused=true;status.setText("读取失败，点此重试");
     status.setOnClickListener(v->{paused=false;load(direction);});
    });
   }
  });
 }
 public int getCount(){return data.size();}
 public Home.Msg getItem(int i){return data.get(i);}
 public long getItemId(int i){Home.Msg m=data.get(i);return m.mms==null?m.sourceId():-m.sourceId();}
 public boolean hasStableIds(){return true;}
 public View getView(int pos,View convert,ViewGroup parent){
  Home.Msg m=getItem(pos);boolean focus=selected.id.equals(m.id);
  LinearLayout card;
  if(convert==null){
   card=h.col();h.pad(card,14,12);
   card.addView(h.txt("",12,h.SUB,false),F,W);h.gap(card,5);
   TextView body=h.txt("",16,h.INK,false);body.setLineSpacing(h.d(2),1.08f);card.addView(body,F,W);
  }else card=(LinearLayout)convert;
  card.setBackground(h.shape(focus?h.TINT:h.FIELD,16));
  TextView time=(TextView)card.getChildAt(0);
  time.setTextColor(focus?h.ACCENT:h.SUB);
  time.setText((focus?"定位  ·  ":"")+source.date.format(new Date(m.date))+"  ·  "+(m.type==1?"收到":Dispatch.state(h,m))+Marks.badges(h,m));
  ((TextView)card.getChildAt(2)).setText(source.highlight(m.preview(),false));
  return card;
 }
}
