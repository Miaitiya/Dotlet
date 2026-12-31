package cn.oneuiplus.sms;
import android.app.*;
import android.database.Cursor;
import android.graphics.*;
import android.os.*;
import android.provider.Telephony;
import android.text.*;
import android.text.style.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.text.SimpleDateFormat;
import static cn.oneuiplus.sms.Home.*;

/** Browse all SMS without filling the conversation tree with years of messages. */
final class Library {
 static final int SIZE=40;
 static final ExecutorService reader=Executors.newSingleThreadExecutor();
 final Home h;
 final String sender;
 final boolean demo, favorites;
 final List<Home.Msg> examples;
 final Directory contacts;
 final BrandIndex brands;
 final ArrayList<Home.Msg> anchors=new ArrayList<>();
 final SimpleDateFormat date=new SimpleDateFormat("yyyy/M/d  HH:mm",Locale.CHINA);
 final LinearLayout rows;
 final EditText field;
 final TextView status,prev,next,scope;
 final ScrollView scroll;
 final AlertDialog dialog;
 final String folder;
 final int topic;
 CancellationSignal task;
 String term="";
 boolean local;
 int page;
 Library(Home home,String n){this(home,n,false);}
 Library(Home home,String n,boolean favorites){
  this.favorites=favorites;
  h=home;sender=n;demo=h.demo;
  examples=demo?new ArrayList<>(h.messages):Collections.emptyList();
  contacts=h.people.book;brands=h.people.brands.index;
  folder=Mailboxes.names[h.mail.current()];
  topic=!favorites&&h.topics.active()?h.topics.selected:-1;
  local=topic>=0||!sender.isEmpty()||(!favorites&&h.mail.current()!=Mailboxes.INBOX);
  LinearLayout panel=h.col();h.pad(panel,16,14);
  LinearLayout title=h.row();panel.addView(title,F,W);
  title.addView(h.glow.new Brick(-1),h.d(24),h.d(24));h.gap(title,9);
  h.flex(title,h.one(favorites?"收藏夹":"短信历史",20,h.INK,true));
  dialog=new AlertDialog.Builder(h).setView(panel).create();
  title.addView(h.button("关闭",h.ACCENT,0,dialog::dismiss));
  h.gap(panel,8);
  LinearLayout bar=h.row();panel.addView(bar,F,W);
  field=h.input("姓名、企业、号码或正文");field.setSingleLine();
  field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);field.setText(favorites?"":h.search);field.setSelection(field.length());
  field.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEARCH){submit();return true;}return false;});
  h.flex(bar,field);h.gap(bar,8);
  bar.addView(h.glow.icon(R.drawable.g_search,"搜索历史短信",Color.WHITE,h.FILL,this::submit),h.d(46),h.d(46));
  h.gap(panel,8);
  LinearLayout filters=h.row();panel.addView(filters,F,W);
  scope=h.button("",h.ACCENT,h.TINT,()->{local=!local;submit();});
  filters.addView(scope);h.gap(filters,6);
  if(sender.isEmpty())filters.addView(h.button("筛选当前列表",h.SUB,0,()->{
   dialog.dismiss();h.search=field.getText().toString().trim();h.stayList();
  }));
  else h.flex(filters,h.one(h.people.name(sender),13,h.SUB,false));
  if(favorites)filters.setVisibility(View.GONE);
  h.gap(panel,6);
  rows=h.col();scroll=new ScrollView(h);scroll.addView(rows);
  panel.addView(scroll,new LinearLayout.LayoutParams(F,0,1));
  h.gap(panel,6);
  LinearLayout nav=h.row();panel.addView(nav,F,W);
  prev=h.button("上一页",h.ACCENT,h.FIELD,()->read(page-1));
  next=h.button("下一页",h.ACCENT,h.FIELD,()->read(page+1));
  status=h.one("",13,h.SUB,false);status.setGravity(Gravity.CENTER);
  nav.addView(prev);h.flex(nav,status);nav.addView(next);
  dialog.setOnDismissListener(d->{if(task!=null)task.cancel();if(h.library==this)h.library=null;});
 }
 void open(boolean focus){
  h.library=this;dialog.show();
  Window w=dialog.getWindow();
  w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  w.setLayout(Math.min(h.width,h.d(560)),ViewGroup.LayoutParams.MATCH_PARENT);
  term=field.getText().toString().trim();read(0);
  if(focus)field.postDelayed(()->{if(dialog.isShowing()){field.requestFocus();h.getSystemService(InputMethodManager.class).showSoftInput(field,0);}},230);
 }
 void submit(){
  h.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(field.getWindowToken(),0);
  term=field.getText().toString().trim();anchors.clear();read(0);
 }
 String label(String n){
  Directory.Entry e=contacts.byNumber.get(n);
  if(e!=null)return e.name;
  BrandIndex.Entry brand=brands==null?null:brands.lookup(n,false);
  return brand==null?n:brand.name;
 }
 String folder(Home.Msg m){
  return Mailboxes.names[Mailboxes.of(m,h.pref.getBoolean(Scope.key(demo,"archive",m.n),false))];
 }
 boolean accept(Home.Msg m,boolean scoped){
  if(favorites)return !m.trash&&Marks.saved(h,m);
  if(!scoped)return true;
  if(!sender.isEmpty()&&!sender.equals(m.n))return false;
  if(topic>=0)return folder.equals(folder(m))&&h.topics.category(m)==topic;
  if(!sender.isEmpty()&&folder.equals("收信箱"))return !m.junk&&!m.trash;
  return folder.equals(folder(m));
 }
 void read(int index){
  if(index<0||index>anchors.size())return;
  if(task!=null)task.cancel();
  final CancellationSignal job=task=new CancellationSignal();
  final Home.Msg anchor=index==0?null:anchors.get(index-1);
  final String q=Directory.text(term),digits=Directory.queryDigits(term);
  final boolean scoped=local;
  prev.setEnabled(false);next.setEnabled(false);
  scope.setText((scoped?(topic>=0?TopicModel.NAMES[topic]:sender.isEmpty()?folder:"本会话"):"全部短信")+"  ⇄");
  status.setText("查找中…");rows.removeAllViews();
  reader.execute(()->{
   ArrayList<Home.Msg> found=new ArrayList<>();
   boolean error=false;
   try{
    if(demo){
     boolean start=anchor==null;
     for(Home.Msg m:examples){
      if(!start){start=anchor.id.equals(m.id);continue;}
      if(accept(m,scoped)&&Directory.matches(q,digits,label(m.n),m.n,m.body))found.add(m);
      if(found.size()>SIZE)break;
     }
    }else{
     found.addAll(MessageFeed.scan(h,anchor,true,SIZE+1,job,m->accept(m,scoped)&&
      Directory.matches(q,digits,label(m.n),m.n,m.preview())));
    }
   }catch(RuntimeException ex){error=true;}
   boolean failed=error;
   h.runOnUiThread(()->{
    if(job.isCanceled()||!dialog.isShowing()||h.isDestroyed())return;
    if(h.demo!=demo||demo==Delivery.active(h)){dialog.dismiss();return;}
    page=index;
    while(anchors.size()>index)anchors.remove(anchors.size()-1);
    boolean more=!failed&&found.size()>SIZE;
    if(more){found.remove(SIZE);anchors.add(found.get(SIZE-1));}
    prev.setEnabled(index>0);next.setEnabled(more);
    prev.setAlpha(index>0?1:.35f);next.setAlpha(more?1:.35f);
    status.setText("第 "+(index+1)+" 页 · "+(failed?0:found.size())+" 条");
    if(failed||found.isEmpty()){
     TextView empty=h.txt(failed?"无法读取历史短信，请检查默认短信应用和权限":favorites&&term.isEmpty()?"暂无收藏，长按短信气泡即可收藏":"没有匹配的短信",15,h.SUB,false);
     h.pad(empty,10,26);rows.addView(empty);
    }else for(Home.Msg m:found)render(m);
    scroll.scrollTo(0,0);
   });
  });
 }
 CharSequence highlight(String text,boolean shortForm){
  if(term.isEmpty())return text;
  int at=-1;
  for(int i=0;i+term.length()<=text.length();i++)if(text.regionMatches(true,i,term,0,term.length())){at=i;break;}
  if(at<0)return text;
  int from=shortForm&&at>24?at-12:0;
  if(from>0&&Character.isLowSurrogate(text.charAt(from)))from--;
  String prefix=from==0?"":"…";
  SpannableString result=new SpannableString(prefix+text.substring(from));
  int offset=at-from+prefix.length();
  result.setSpan(new BackgroundColorSpan(h.dark?0xff56451c:0xffffe197),offset,offset+term.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  return result;
 }
 void render(Home.Msg m){
  LinearLayout item=h.col();h.pad(item,12,11);
  item.setBackground(h.shape(h.FIELD,16));
  LinearLayout top=h.row();item.addView(top,F,W);
  TextView name=h.one("",15,h.INK,true);name.setText(highlight(label(m.n),false));h.flex(top,name);
  h.gap(top,5);top.addView(h.txt(folder(m)+Marks.badges(h,m),12,m.junk?h.RED:h.ACCENT,true));
  h.gap(item,5);
  TextView snippet=h.txt("",14,h.INK,false);
  snippet.setMaxLines(2);snippet.setEllipsize(TextUtils.TruncateAt.END);
  snippet.setText(highlight(m.preview(),true));item.addView(snippet,F,W);
  h.gap(item,6);
  item.addView(h.one(date.format(new Date(m.date))+"   ·   "+(m.type==1?"收到":Dispatch.state(h,m)),12,m.type==5?h.RED:h.SUB,false));
  item.setOnClickListener(v->showMessage(m));
  if(!m.trash)item.setOnLongClickListener(v->{markMenu(m);return true;});
  rows.addView(item,F,W);h.gap(rows,7);
 }
 void markMenu(Home.Msg m){
  ActionBarUI.Menu menu=h.actions.new Menu();
  Marks.menu(h,m,menu,()->{h.draw();if(dialog.isShowing())read(page);});
  menu.show(label(m.n));
 }
 void showMessage(Home.Msg m){showMessage(m,true);}
 void showMessage(Home.Msg m,boolean context){
  LinearLayout card=h.col();h.pad(card,20,18);
  card.addView(h.txt(label(m.n),19,h.INK,true));
  if(!label(m.n).equals(m.n))card.addView(h.txt(m.n,14,h.SUB,false));
  h.gap(card,8);
  String sim=h.cards.tag(m.sub);
  card.addView(h.txt(date.format(new Date(m.date))+" · "+folder(m)+(sim.isEmpty()?"":" · "+sim),13,h.SUB,false));
  if(m.type!=1)card.addView(h.txt(Dispatch.state(h,m),13,m.type==5?h.RED:h.SUB,false));
  h.gap(card,12);
  TextView text=h.txt("",16,h.INK,false);text.setText(highlight(m.preview(),false));text.setTextIsSelectable(true);
  text.setLineSpacing(h.d(3),1.1f);card.addView(text,F,W);
  if(m.mms==null&&!m.junk&&!m.trash&&m.type==1){
   String otp=Features.code(m.body),key=otp.isEmpty()?Features.pickup(m.body):otp;
   if(!key.isEmpty())h.glow.quick(card,m,key,!otp.isEmpty());
  }
  AlertDialog[] detail=new AlertDialog[1];
  if(m.mms!=null&&!m.trash){
   h.gap(card,12);card.addView(h.button("查看彩信及附件",h.ACCENT,h.TINT,()->{detail[0].dismiss();h.media.detail(m.mms);}),F,W);
  }
  if(context&&!demo){
   h.gap(card,12);
   card.addView(h.button("查看会话前后文",h.ACCENT,h.TINT,()->{
    detail[0].dismiss();new Timeline(this,m).open();
   }),F,W);
  }
  if(!m.trash){
   h.gap(card,12);
   card.addView(h.button((Marks.saved(h,m)?"★ 已收藏":"收藏")+(m.locked?"  ·  已锁定":"  ·  锁定"),h.ACCENT,h.TINT,()->{
    detail[0].dismiss();if(h.timeline!=null)h.timeline.dialog.dismiss();markMenu(m);
   }),F,W);
  }
  ScrollView wrap=new ScrollView(h);wrap.addView(card);
  AlertDialog.Builder b=new AlertDialog.Builder(h).setView(wrap).setNegativeButton("返回",null)
   .setNeutralButton("复制",(d,i)->Codes.clip(h,m.body,"短信"));
  if(!m.junk&&!m.trash&&m.n.matches("[+]?[0-9]{3,15}")){
   if(Dispatch.retryable(h,m))b.setPositiveButton("重新发送",(d,i)->Dispatch.retry(h,m));
   else b.setPositiveButton("写短信",(d,i)->{if(h.timeline!=null)h.timeline.dialog.dismiss();dialog.dismiss();h.startCompose(m.n);});
  }
  detail[0]=b.show();
 }
}
