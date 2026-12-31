package cn.oneuiplus.sms;
import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Telephony;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.text.SimpleDateFormat;

public class Home extends Appearance {

 static final int F=-1,W=-2;
 boolean wide,box,detail,demo=true,started;
 int width,seq;boolean loaded;
 HistoryDialog history;
 Library library;
 final Mailboxes mail=new Mailboxes(this);
 final Topics topics=new Topics(this);
 final MmsHub media=new MmsHub(this);
 Timeline timeline;
 final Recycle bin=new Recycle(this);
 final Glow glow=new Glow(this);
 final People people=new People(this);
 String alertId;
 final Cards cards=new Cards(this);
 final Operations ops=new Operations(this);
 final ActionBarUI actions=new ActionBarUI(this);
 String current="",search="";
 LinearLayout frame,content;
 EditText draft;ScrollView listScroll,threadScroll;
 LinearLayout detailPane;
 View selectedRow;
 int listY;
 String listKey="";
 // Restore during layout so no frame can show the top before the desired position.
 static final class PositionedScroll extends ScrollView {
  int pending;
  PositionedScroll(Context c,int y){super(c);pending=y;}
  int position(){return pending>=0?pending:getScrollY();}
  @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
   super.onLayout(changed,l,t,r,b);
   if(pending>=0&&getChildCount()>0&&b>t){
    int y=pending;pending=-1;scrollTo(0,y);
   }
  }
 }
 SharedPreferences pref;
 final ExecutorService io=Executors.newSingleThreadExecutor();
 final DraftShelf drafts=new DraftShelf(this);
 final List<Msg> messages=new ArrayList<>();
 final Map<String,List<Msg>> groups=new LinkedHashMap<>();
 class Msg {
  int automatic=-1;
  String id,n,body;long date;int type,sub=-1;Rules.Hit hit;boolean junk,unread,trash,locked,systemLocked;
  AiMode.Block aiBlock=AiMode.Block.NONE;
  String blockedBy(){
   if(aiBlock!=AiMode.Block.NONE)return "AI 拦截 · "+aiBlock.label;
   return hit.filtered()?"规则拦截 · "+hit.reason:"已移入拦截箱";
  }
  final MmsStore.Row mms;
  long sourceId(){return mms!=null?mms.id:Long.parseLong(id.split("_")[0]);}
  String preview(){return mms==null?body:"[彩信] "+body;}
  Msg(String id,String n,String b,long time,int type,Rules rules){this(id,n,b,time,type,rules,null);}
  Msg(String id,String n,String b,long time,int type,Rules rules,MmsStore.Row media){
   mms=media;
   this.id=id;locked=pref.getBoolean(Marks.lock(id),false);trash=pref.contains(Features.binKey(id));this.n=n;body=b;date=time;this.type=type;
   hit=mms!=null?new Rules.Hit("彩信","彩信"):type==1?rules.check(n,b):new Rules.Hit("短信","已发送");
   if(type==1&&hit.aiCandidate&&!pref.contains("box:"+id))
    aiBlock=AiMode.Block.saved(pref.getString(AiMode.key(id),null));
   junk=type==1&&pref.getBoolean("box:"+id,hit.filtered()||aiBlock!=AiMode.Block.NONE);
  }
  String label(){
   return people.name(n);
  }
  String sampleLabel(){
   switch(n){case "10001":return "青禾驿站";case "10002":return "云端账号";case "10003":return "星海银行";case "10004":return "小林";case "10005":return "山城出行";case "10006":return "城市书店";case "10007":return "生活广场";default:return n;}
  }
 }
 int d(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 GradientDrawable shape(int color,float r){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(d(r));return g;}
 void pad(View v,int x,int y){v.setPadding(d(x),d(y),d(x),d(y));}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 TextView txt(String s,int size,int color,boolean bold){
  TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setIncludeFontPadding(false);
  if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setGravity(Gravity.CENTER_VERTICAL);return v;
 }
 TextView one(String s,int size,int color,boolean bold){TextView v=txt(s,size,color,bold);v.setSingleLine();v.setEllipsize(TextUtils.TruncateAt.END);return v;}
 TextView button(String s,int fg,int bg,Runnable r){
  TextView t=txt(s,14,fg,true);pad(t,12,9);t.setGravity(Gravity.CENTER);t.setMinHeight(d(40));t.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x448e9fbf),shape(bg,24),null));t.setOnClickListener(x->r.run());return t;
 }
 void gap(LinearLayout l,int dp){l.addView(new Space(this),d(dp),d(dp));}
 void flex(LinearLayout l,View v){l.addView(v,l.getOrientation()==1?new LinearLayout.LayoutParams(F,0,1):new LinearLayout.LayoutParams(0,W,1));}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 EditText input(String hint){
  EditText e=new EditText(this);e.setTextSize(16);e.setHint(hint);e.setTextColor(INK);e.setHintTextColor(SUB);e.setBackground(shape(FIELD,19));pad(e,14,11);return e;
 }
 SharedPreferences.Editor edit(){return pref.edit();}
 String time(long t){
  Calendar today=Calendar.getInstance(),then=Calendar.getInstance();then.setTimeInMillis(t);
  return new SimpleDateFormat(today.get(Calendar.DAY_OF_YEAR)==then.get(Calendar.DAY_OF_YEAR)&&today.get(Calendar.YEAR)==then.get(Calendar.YEAR)?"HH:mm":"M月d日",Locale.CHINA).format(new Date(t));
 }
 void remember(){
  draft=null;
 }
 void openThread(String n){remember();current=n;detail=true;draw();glow.enter(detailPane);}
 void markRead(List<Msg> items){
  if(!bin.open&&items!=null&&detail&&started&&!ops.selecting())ops.write(items,true,false,false,true);
 }
 void stayList(){remember();detail=false;current="";draw();glow.enter(listScroll);}
 void pickFolder(boolean junk){mail.select(junk?Mailboxes.BLOCKED:Mailboxes.INBOX);}
 final String[] fields={"_id","address","body","date","type","read","sub_id","locked"};
 Msg fromRow(Cursor c,Rules rules){
  String n=c.getString(1),body=c.getString(2);if(n==null||body==null)return null;
  Msg m=new Msg(c.getString(0)+"_"+c.getLong(3),Rules.address(n),body,c.getLong(3),c.getInt(4),rules);
  m.unread=m.type==1&&c.getInt(5)==0;m.sub=c.isNull(6)?-1:c.getInt(6);m.systemLocked=c.getInt(7)!=0;m.locked|=m.systemLocked;return m;
 }
 void load(){
  final int token=++seq;final boolean preview=!Delivery.active(this);
  final Rules rules=Delivery.rules(this);
  final boolean refresh=people.dirty||demo!=preview;
  final Directory existing=people.book;
  final String selectedNumber=current,alert=alertId;
  io.execute(()->{
   List<Msg> results=new ArrayList<>();long now=System.currentTimeMillis();boolean failed=false;
   if(preview){
    String[][] seed={{"10001","【青禾驿站】快递已到南门服务站，取件码 8-26-03，请于今晚 9 点前取件。"},{"10002","【云端账号】登录验证码 268491，5 分钟内有效，请勿转发。"},{"10003","【星海银行】您的尾号 0628 账户消费 38.50 元，余额请在客户端查看。"},{"10004","我到楼下了，老地方见。"},{"10005","【山城出行】您预约的车辆已到达，请在北门上车。"},{"10006","【城市书店】您预订的书已到店，可凭订单到服务台领取。"},{"10007","【生活广场】限 时 促 销，全场低至三折，回复ＴＤ退订。"},{"10690088","您的贷款额度已到账，点击领取，退订回 T。"},{"10690122","线上兼职，佣金日结，刷单返现，加微了解。"},{"10001","【青禾驿站】快递已送达南门，取件码 3-18-12。"}};
    Msg parcel=new Msg("demo_sf","95338","【顺丰速运】您的快件已到达南门服务站，请凭取件码 6-18-02 领取。",now-30000,1,rules);
    parcel.sub=101;parcel.unread=!pref.getBoolean("read:"+parcel.id,false);
    if(!pref.getBoolean("removed:"+parcel.id,false))results.add(parcel);
    String[][] hints={{"10680111","您已开通百万保障，如不取消每月将扣费，请下载会议软件开启屏幕共享办理退保"},{"10680222","【山谷茶铺】第二杯半价，周末到店买一送一，会员专享优惠"}};
    for(int i=0;i<hints.length;i++){
     Msg tip=new Msg("sample_ai"+i,hints[i][0],hints[i][1],now-40000-10000*i,1,rules);
     tip.sub=102;tip.unread=!pref.getBoolean("read:"+tip.id,false);
     if(!pref.getBoolean("removed:"+tip.id,false))results.add(tip);
    }
    Msg sent=new Msg("demo_out","10004","好，待会儿见。",now-55000,2,rules);sent.sub=101;if(!pref.getBoolean("removed:"+sent.id,false))results.add(sent);
    int ix=0;
    for(String[] a:seed){
     Msg sample=new Msg("demo"+ix,a[0],a[1],now-60000L*(1+ix*26L+(ix==9?1440:0)),1,rules);
     sample.sub=ix%2==0?101:102;sample.unread=!pref.getBoolean("read:"+sample.id,ix>2);
     if(!pref.getBoolean("removed:"+sample.id,false))results.add(sample);
     ix++;
    }
   }else{
    try(Cursor c=getContentResolver().query(Telephony.Sms.CONTENT_URI,fields,"type=1",null,"date DESC, _id DESC")){
     if(c==null)failed=true;
     int loadedCount=0;
     while(c!=null&&loadedCount<1000&&c.moveToNext()){
      Msg m=fromRow(c,rules);
      if(m!=null){results.add(m);if(!m.trash)loadedCount++;}
     }
     bin.older(results,rules,fields);
    }catch(RuntimeException e){failed=true;}
   }
   if(!preview){
    try{MessageFeed.recent(this,results,rules,alert);}catch(RuntimeException ignored){failed=true;}
    results.sort(MessageFeed.ORDER);
   }
   for(Msg m:results)if(m.type==1&&!m.junk&&!m.trash)m.automatic=topics.automatic(m);
   final Directory contacts;
   if(preview){
    contacts=new Directory();
    for(Msg m:results)if(!m.n.equals(m.sampleLabel()))contacts.add(m.n,m.sampleLabel(),0);
   }else contacts=refresh||!People.enabled(this)?People.read(this):existing;
   final Map<Long,Bitmap> thumbs=preview?Collections.emptyMap():People.photos(this,contacts,results);
   final Brands brands=Brands.load(this,contacts,results,selectedNumber);
   final boolean err=failed;
   runOnUiThread(()->{
    if(isDestroyed()||token!=seq)return;
    if(preview==demo&&alertId==null&&preview!=Delivery.active(this)&&actions.deferRefresh())return;
    remember();
    if(preview!=demo){mail.reset();cards.chosen.clear();bin.open=false;ops.chosen.clear();ops.archive=false;current="";detail=false;box=false;search="";}
    if(preview==Delivery.active(this)){load();return;}
    people.dirty=false;people.book=contacts;people.thumbs=thumbs;people.brands=brands;
    loaded=true;demo=preview;cards.refresh();messages.clear();messages.addAll(results);
    if(alertId!=null){
     boolean found=false;
     for(Msg m:results)if(m.id.equals(alertId)&&!m.trash&&!m.junk){
      mail.reset();ops.chosen.clear();bin.open=false;box=false;ops.archive=ops.archived(m.n);search="";
      current=m.n;detail=true;found=true;break;
     }
     if(!found){Alerts.remove(this,Collections.singletonList(alertId));toast("该短信已移出当前列表");}
     alertId=null;
    }
    draw();
    if(err)toast("读取失败，请检查默认短信应用与权限");
   });
  });
 }
 void draw(){
  if(content==null||width<=0)return;
  remember();boolean split=width>=d(600);
  String key=demo+":"+mail.current()+":"+topics.selected+":"+search;
  if(!key.equals(listKey)){listY=0;listKey=key;}
  else if(listScroll!=null)listY=((PositionedScroll)listScroll).position();
  actions.dismiss();detailPane=null;selectedRow=null;
  wide=split;listScroll=null;threadScroll=null;
  drafts.reset();content.removeAllViews();groups.clear();
  String term=Directory.text(search),numeric=Directory.queryDigits(search);
  for(Msg m:messages){
   if(mail.of(m)==mail.current()&&(!topics.active()||topics.category(m)==topics.selected)&&Directory.matches(term,numeric,m.label(),m.n,m.preview()))
    groups.computeIfAbsent(m.n,k->new ArrayList<>()).add(m);
  }
  if(loaded)ops.chosen.retainAll(groups.keySet());
  if(ops.selecting()){current="";detail=false;}
  if(!ops.selecting()&&wide&&!groups.containsKey(current)&&!detail){
   current=groups.isEmpty()?"":groups.keySet().iterator().next();
   for(String number:groups.keySet())if(ops.pinned(number)){current=number;break;}
  }
  if(!wide&& !detail)current="";
  markRead(groups.get(current));
  if(wide||!detail){
   LinearLayout left=col();content.addView(left,wide?Math.min(d(418),Math.max(d(308),Math.round(width*.42f))):F,F);
   int inset=wide?12:15;left.setPadding(d(inset),d(9),d(inset),d(8));
   if(ops.selecting())actions.show(left);
   else{
    LinearLayout top=row();left.addView(top,F,W);
    boolean tight=(wide?Math.min(d(418),Math.max(d(308),Math.round(width*.42f))):width)<d(344);
    top.addView(glow.new Brick(-1),d(tight?24:29),d(tight?24:29));gap(top,tight?6:9);
    TextView brand=one("Dotlet",29,INK,true);brand.setLetterSpacing(-.05f);
    brand.setAutoSizeTextTypeUniformWithConfiguration(15,29,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    top.addView(brand,new LinearLayout.LayoutParams(0,d(48),1));
    int hit=d(tight?43:48);
    top.addView(glow.icon(R.drawable.g_gear,demo?"设置 · 演示模式":"设置",INK,0,this::mode),hit,hit);
    top.addView(glow.icon(R.drawable.g_plus,"新建短信",INK,0,this::compose),hit,hit);
    top.addView(glow.icon(R.drawable.g_search,"搜索联系人、企业、号码或短信",INK,SURFACE,this::query),hit,hit);
    boolean global=search.isEmpty()&&mail.current()==Mailboxes.INBOX&&!topics.active();
    ImageView read=glow.icon(R.drawable.g_done,global?"全部已读":"当前已读",Color.WHITE,FILL,ops::all);
    read.setTooltipText(global?"全部已读，包括归档和拦截箱":"标记当前列表为已读");
    if(bin.open)read=glow.icon(R.drawable.g_trash,search.isEmpty()?"清空回收站":"删除匹配",RED,WARN,bin::empty);
    if(!mail.sent&&!mail.outbox){gap(top,tight?3:6);top.addView(read,hit,hit);}
    if(!search.isEmpty()){
     gap(left,8);
     TextView query=button("×   "+search,ACCENT,SURFACE,()->{search="";stayList();});
     query.setSingleLine();query.setEllipsize(TextUtils.TruncateAt.END);
     query.setContentDescription("清除搜索 "+search);left.addView(query,F,W);
    }
    if(search.isEmpty()&&mail.current()==Mailboxes.INBOX&&!topics.active())drafts.header(left);
    gap(left,8);mail.nav(left);gap(left,9);
   if(bin.open){
    TextView help=txt("仅在 Dotlet 隐藏，不自动清空。长按可多选恢复。",12,SUB,false);pad(help,6,6);left.addView(help,F,W);
   }
   }
   listScroll=new PositionedScroll(this,groups.isEmpty()?0:listY);listScroll.setBackground(shape(SURFACE,24));listScroll.setClipToOutline(true);listScroll.setVerticalScrollBarEnabled(false);flex(left,listScroll);
   LinearLayout rows=col();rows.setBackground(shape(SURFACE,24));pad(rows,5,5);rows.setDividerDrawable(glow.divider());rows.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);listScroll.addView(rows);
   if(groups.isEmpty()){
    TextView e=txt(!search.isEmpty()?"没有匹配的短信":bin.open?"回收站为空":box?"暂无拦截记录":ops.archive?"暂无归档会话":mail.sent?"还没有已发送的消息":mail.outbox?"没有待处理的消息":"暂无来信",15,SUB,false);pad(e,20,35);rows.addView(e);
   }
   for(boolean pin:new boolean[]{true,false})for(List<Msg> g:groups.values())if(ops.pinned(g.get(0).n)==pin)renderRow(rows,g);

   if(!ops.selecting()){
    gap(rows,4);rows.addView(button(topics.active()?"浏览此分类的历史记录":"浏览全部记录",ACCENT,FIELD,()->{Library lib=new Library(this,"");lib.local=true;lib.open(false);}),F,W);
   }
   if(demo){
    TextView e=txt("演示模式  ·  点设置 → 默认应用接入",12,SUB,false);e.setGravity(Gravity.CENTER);pad(e,0,9);left.addView(e,F,W);
   }
  }
  if(wide||detail){
   LinearLayout right=col();detailPane=right;right.setBackground(shape(SURFACE,wide?25:0));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,F,1);
   if(wide)lp.setMargins(0,d(10),d(12),d(12));content.addView(right,lp);
   thread(right,mail.thread(current));
  }
 }
 void tab(LinearLayout nav,String title,boolean active,Runnable click){
  LinearLayout item=col();item.setGravity(Gravity.CENTER);
  item.setOnClickListener(v->click.run());item.setSelected(active);
  item.setContentDescription(title);
  TextView label=one(title,15,active?(dark?0xffe3efff:Color.WHITE):SUB,true);
  label.setGravity(Gravity.CENTER);
  label.setAutoSizeTextTypeUniformWithConfiguration(11,15,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  label.setBackground(shape(active?(dark?0xff2a487e:FILL):0,21));
  item.addView(label,F,d(40));
  nav.addView(item,new LinearLayout.LayoutParams(0,d(48),1f));
 }
 void highlight(View v,boolean active){
  v.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x338e9fbf),shape(active?TINT:0,18),null));
  v.setSelected(active);
 }
 void selectRow(View row,String number,TextView count){
  if(ops.selecting()){ops.toggle(number);return;}
  if(!wide||detailPane==null){openThread(number);return;}
  if(detail&&number.equals(current))return;
  // Keep the list, focused position and all asynchronously drawn hints attached.
  remember();
  if(selectedRow!=null&&selectedRow!=row)highlight(selectedRow,false);
  selectedRow=row;highlight(row,true);
  current=number;detail=true;
  List<Msg> items=groups.get(current);
  markRead(items);
  if(count!=null&&started)count.setVisibility(View.GONE);
  actions.dismiss();detailPane.removeAllViews();threadScroll=null;
  thread(detailPane,mail.thread(current));glow.enter(threadScroll);
 }
 void renderRow(LinearLayout rows,List<Msg> items){
  Msg m=items.get(0);LinearLayout l=row();l.setMinimumHeight(d(wide?72:77));pad(l,10,wide?11:14);
  boolean checked=ops.chosen.contains(m.n);
  if(wide&&m.n.equals(current))selectedRow=l;
  highlight(l,checked||selectedRow==l);
  String name=m.label();
  if(ops.selecting()){
   TextView badge=txt(checked?"✓":"",17,Color.WHITE,true);
   badge.setGravity(Gravity.CENTER);
   GradientDrawable ring=shape(checked?FILL:FIELD,24);ring.setStroke(d(2),checked?FILL:SUB);badge.setBackground(ring);
   l.addView(badge,d(40),d(40));l.setSelected(checked);
  }else l.addView(glow.avatar(m.n,m),d(40),d(40));
  gap(l,11);
  LinearLayout info=col(),line=row();flex(l,info);info.addView(line,F,W);
  TextView label=one(name,16,INK,true);
  if(name.equals(m.n))label.setEllipsize(TextUtils.TruncateAt.MIDDLE);
  flex(line,label);
  gap(line,4);
  if(ops.pinned(m.n)||ops.muted(m.n)){
   line.addView(one((ops.pinned(m.n)?"置顶":"")+(ops.muted(m.n)?" 静音":""),11,ACCENT,true));gap(line,5);
  }
  int unread=0;for(Msg x:items)if(x.unread)unread++;
  TextView indicator=unread>0&&!box&&!bin.open?txt(unread==1?"":unread>99?"99+":""+unread,11,Color.WHITE,true):null;
  if(indicator!=null){
   indicator.setContentDescription(unread+" 条未读");
   indicator.setBackground(shape(dark&&unread==1?0xff6498ff:FILL,unread==1?2:10));
   if(unread!=1)pad(indicator,5,1);else indicator.setRotation(-9);
   LinearLayout.LayoutParams badgeParams=new LinearLayout.LayoutParams(unread==1?d(8):W,unread==1?d(8):W);
   badgeParams.setMarginEnd(d(6));line.addView(indicator,badgeParams);
  }
  line.addView(txt(time(m.date),12,SUB,false));gap(info,5);
  String body=m.preview();
  String prefix="【"+name+"】";
  if(body.startsWith(prefix)&&body.length()>prefix.length())body=body.substring(prefix.length());
  AiHints preview=new AiHints(this,m,true);
  flex(preview,one(body,14,SUB,false));info.addView(preview,F,W);
  if(mail.current()==Mailboxes.INBOX&&search.isEmpty()&&!topics.active())drafts.preview(info,m.n,preview);
  l.setOnLongClickListener(v->{ops.toggle(m.n);return true;});
  l.setOnClickListener(v->selectRow(v,m.n,indicator));rows.addView(l,F,W);
 }

 void thread(LinearLayout right,List<Msg> items){
  if(current.isEmpty()){
   TextView e=txt(ops.selecting()?"请在左侧选择会话":"选择一个会话",18,SUB,false);e.setGravity(Gravity.CENTER);right.addView(e,F,F);return;
  }
  LinearLayout title=row();pad(title,wide?18:10,14);right.addView(title,F,W);
  if(!wide)title.addView(glow.icon(R.drawable.g_back,"返回列表",INK,0,this::stayList),d(44),d(44));
  BrandIndex.Entry company=people.brand(current);
  Msg latest=items==null||items.isEmpty()?null:items.get(0);
  title.addView(glow.avatar(current,latest),d(42),d(42));gap(title,11);
  LinearLayout names=col();flex(title,names);
  String name=latest==null?people.name(current):latest.label();
  TextView heading=one(name,18,INK,true);
  if(name.equals(current))heading.setEllipsize(TextUtils.TruncateAt.MIDDLE);
  names.addView(heading);gap(names,2);
  names.addView(one(demo?"演示会话  ·  "+current:company!=null?current+"  ·  本地黄页":name.equals(current)?"本地消息":current,12,SUB,false));
  String number=current;
  ImageView overflow=glow.icon(R.drawable.more,"会话操作",INK,0,v->actions.threadMenu(v,number));
  title.addView(overflow,d(46),d(46));
  View line=new View(this);line.setBackgroundColor(DIVIDER);
  LinearLayout.LayoutParams rule=new LinearLayout.LayoutParams(F,Math.max(1,d(.65f)));rule.setMargins(d(18),0,d(18),0);right.addView(line,rule);
  ScrollView scroll=new PositionedScroll(this,Integer.MAX_VALUE/2);threadScroll=scroll;flex(right,scroll);
  LinearLayout timeline=col();pad(timeline,18,18);scroll.addView(timeline);
  if(!demo&&items!=null&&!items.isEmpty()&&(topics.active()||items.size()>50||messages.size()>=1000||!search.isEmpty())){
   Msg anchor=items.get(Math.min(49,items.size()-1));
   timeline.addView(button("浏览完整会话",ACCENT,TINT,()->new Timeline(new Library(this,anchor.n),anchor).open()),F,W);
   gap(timeline,14);
  }
  if(items!=null)for(int i=Math.min(items.size(),50)-1;i>=0;i--){
   Msg m=items.get(i);boolean incoming=m.type==1;
   LinearLayout block=new AiHints(this,m,false);block.setGravity(incoming?Gravity.START:Gravity.END);
   String state=incoming?(m.junk?"  ·  "+m.blockedBy():m.hit.reason.equals("白名单")?"  ·  "+m.hit.reason:""):Dispatch.state(this,m);
   if(incoming&&mail.current()==Mailboxes.INBOX&&!topics.active())state+="  ·  "+TopicModel.NAMES[topics.category(m)];
   String sim=cards.tag(m.sub);
   if(m.mms!=null)sim=sim.isEmpty()?"彩信":sim+"  ·  彩信";
   TextView caption=txt(time(m.date)+(sim.isEmpty()?"":"  ·  "+sim)+(incoming?"":"  ·  ")+state+Marks.badges(this,m),12,m.type==5?RED:SUB,false);
   Dispatch.timeout(this,m,caption,time(m.date)+(sim.isEmpty()?"":"  ·  "+sim)+"  ·  ");
   caption.setGravity(Gravity.CENTER);block.addView(caption,F,W);gap(block,12);
   TextView body=txt(m.mms!=null&&!bin.open?m.body:m.preview(),16,INK,false);body.setOnLongClickListener(v->{actions.message(m);return true;});body.setLineSpacing(d(2),1.12f);pad(body,15,13);
   body.setBackground(glow.bubble(incoming));
   body.setMaxWidth(Math.max(d(180),Math.min(d(460),Math.round(width*(wide?.47f:.8f)))));
   if(m.mms!=null&&!bin.open){
    media.bubble(block,m,body,incoming);
    String action=m.mms.pending()?(m.mms.expired()?"已过期 · 查看详情":"查看下载选项"):m.mms.files.isEmpty()?"查看彩信":"查看附件  ·  "+m.mms.files.size()+" 个";
    gap(block,7);block.addView(button(action,ACCENT,TINT,()->media.detail(m.mms)),W,W);
   }else block.addView(body,W,W);
   if(bin.open){
    gap(block,10);block.addView(button("恢复短信",ACCENT,TINT,()->bin.change(Collections.singletonList(m),false)));
   }else if(Dispatch.retryable(this,m)){
    gap(block,8);block.addView(button("重新发送",ACCENT,TINT,()->Dispatch.retry(this,m)));
   }else if(incoming){
    if(m.junk){gap(block,10);block.addView(button("恢复到收信箱",ACCENT,TINT,()->ops.move(Collections.singletonList(m),false)));}
    else if(m.mms==null){
     String otp=Features.code(m.body);
     String key=otp.isEmpty()?Features.pickup(m.body):otp;
     if(!key.isEmpty())glow.quick(block,m,key,!otp.isEmpty());
    }
   }
   timeline.addView(block,F,W);gap(timeline,18);
  }

  if(bin.open)return;
  if(box||!current.matches("[+]?[0-9]{3,15}")){
   TextView hint=txt(box?"仅在 Dotlet 中隔离，可逐条恢复":"此发件人不支持回复",13,SUB,false);pad(hint,18,20);right.addView(hint);return;
  }
  Planner.summary(this,right);
  LinearLayout composer=row();pad(composer,14,12);right.addView(composer,F,W);
  draft=input(demo?"试写草稿，不会发送":"输入短信");draft.setMaxLines(4);
  drafts.bind(draft,current);
  cards.composer(composer);
  if(!demo){String target=current;composer.addView(glow.icon(R.drawable.g_plus,"发送图片彩信",ACCENT,TINT,()->media.compose.begin(target)),d(38),d(38));gap(composer,6);}
  flex(composer,draft);gap(composer,9);
  ImageView send=glow.icon(R.drawable.g_arrow,"发送短信，长按定时发送",Color.WHITE,FILL,this::send);
  send.setOnLongClickListener(v->{Planner.start(this);return true;});
  composer.addView(send,d(44),d(44));
 }
 void send(){
  if(demo||!Delivery.active(this)){toast("演示模式不会发送短信");return;}
  String body=draft.getText().toString(),n=current;
  if(body.trim().isEmpty()){toast("请先输入短信");return;}
  int id=cards.route(n);
  if(id<0){cards.select(n);return;}
  int segments;
  try{segments=Cards.manager(this,id).divideMessage(body).size();}
  catch(RuntimeException ex){toast("无法确认发送卡，请重新选择");cards.select(n);return;}
  if(segments>10){toast("短信将拆分为 "+segments+" 段，最多支持 10 段，请缩短内容");return;}
  new AlertDialog.Builder(this).setTitle("发送给 "+(people.name(n).equals(n)?n:people.name(n)+"（"+n+"）")+"？").setMessage("使用 "+cards.labels.get(id)+" 发送，共 "+segments+" 段，可能产生短信费用。")
   .setNeutralButton("换卡",(x,y)->cards.select(n))
   .setNegativeButton("取消",null).setPositiveButton("确认发送",(x,y)->{
    try{Delivery.send(this,n,body,id);cards.chosen.remove(n);if(body.equals(drafts.get(n))){drafts.save(n,"");if(draft!=null&&n.equals(current))draft.setText("");}}
    catch(RuntimeException e){toast("发送失败，请检查 SIM 卡、权限或短信长度");load();}
   }).show();
 }
 void compose(){
  if(demo){textCompose();return;}
  new AlertDialog.Builder(this).setTitle("新建").setItems(new String[]{"文字短信","图片彩信"},(d,i)->{
   if(i==0)textCompose();else media.compose.begin("");
  }).show();
 }
 void textCompose(){
  if(drafts.file(demo).getAll().isEmpty()){people.compose();return;}
  new AlertDialog.Builder(this).setItems(new String[]{"新建短信","继续编辑草稿"},(d,i)->{
   if(i==0)people.compose();else drafts.show();
  }).show();
 }
 void startCompose(String target){
  String n=Rules.address(target);
  if(!n.matches("[+]?[0-9]{3,15}")){toast("请检查号码");return;}
  mail.reset();bin.open=false;ops.chosen.clear();ops.archive=ops.archived(n);search="";box=false;openThread(n);
  BrandIndex.Entry company=people.brand(n);
  if(company!=null&&!people.brands.photos.containsKey(company.id))load();
 }
 void query(){new Library(this,"").open(true);}
 void mode(){Codes.options(this);}
 @Override public void onRequestPermissionsResult(int code,String[] names,int[] grants){
  super.onRequestPermissionsResult(code,names,grants);
  if(code==People.REQUEST){people.use(People.allowed(this));return;}
  if(code==25){load();toast(Cards.allowed(this)?"已刷新 SIM 卡":"未授权，仅可使用系统默认卡");}
 }
 void defaultApp(){
  AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(demo?"当前为演示模式":"默认短信应用");
  if(demo)dialog.setMessage("示例只在本机显示。彩信收发为测试功能，实际可用性受运营商影响，暂不支持 RCS。")
   .setPositiveButton("申请默认短信角色",(a,b)->{
    RoleManager r=getSystemService(RoleManager.class);
    if(r.isRoleAvailable(RoleManager.ROLE_SMS))startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_SMS),31);
   });
  else dialog.setMessage("短信和彩信按号码合并。点搜索可浏览全部历史。「全部已读」会标记所有来信，包括归档、回收站和拦截箱。拦截不会删除系统消息。暂不支持 RCS。")
   .setPositiveButton("默认应用设置",(a,b)->startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)));
  dialog.setNegativeButton("关闭",null).show();
 }
 String exportRules;
 EditText editor;Switch smart;
 AlertDialog rulesWindow;
 KeywordPanel keywords;
 void settings(){
  keywords=new KeywordPanel(this);
  keywords.show("");
 }
 void refreshFilter(){
  remember();detail=false;current="";load();
 }
 void advanced(){
  LinearLayout pane=col();pad(pane,20,10);ScrollView scroll=new ScrollView(this);scroll.addView(pane);
  smart=new Switch(this);smart.setText("过滤营销和刷单短信");smart.setChecked(pref.getBoolean("smart",true));smart.setTextColor(INK);pane.addView(smart,F,d(46));
  pane.addView(txt("每行一条规则，按顺序优先匹配白名单、黑名单、验证码及取件和交易保护、关键词、正则、自动过滤。",14,SUB,false));
  gap(pane,10);pane.addView(txt("+号码 放行    -号码 拦截\n直接输入关键词，或用 / 开头写正则\n正则支持 .  [字符集]  | 分支。匹配时忽略空格、标点及大小写。",13,ACCENT,false));
  gap(pane,10);editor=input("示例\n+10086\n-10690000\n免息借款\n/领[券奖]|清仓");editor.setMinLines(5);editor.setMaxLines(9);editor.setGravity(Gravity.TOP);editor.setText(pref.getString("rules",""));pane.addView(editor,F,W);
  gap(pane,10);LinearLayout files=row();pane.addView(files);
  files.addView(button("导入规则",ACCENT,TINT,()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain"),41)));
  gap(files,10);files.addView(button("导出规则",ACCENT,TINT,()->{exportRules=editor.getText().toString();startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"Dotlet-rules.txt"),42);}));
  gap(pane,10);pane.addView(txt("导入替换编辑区内容，保存后生效。#cnplus-paused: 开头为暂停的关键词。",12,SUB,false));
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("高级规则").setView(scroll).setNegativeButton("取消",null).setPositiveButton("保存",null).show();
  rulesWindow=dialog;
  dialog.getButton(-1).setOnClickListener(v->{
   String script=editor.getText().toString();
   try{new Rules(script,smart.isChecked());}catch(IllegalArgumentException e){editor.setError(e.getMessage());return;}
   edit().putString("rules",script).putBoolean("smart",smart.isChecked()).apply();
   dialog.dismiss();remember();detail=false;current="";load();
  });
 }
 @Override protected void onActivityResult(int req,int result,Intent data){
  super.onActivityResult(req,result,data);
  if(req==MmsCompose.PICK||req==MmsCompose.SAVE){
   if(result==RESULT_OK&&data!=null&&data.getData()!=null)media.compose.result(req,data.getData());
   return;
  }
  if(result!=RESULT_OK||data==null||data.getData()==null)return;
  try{
   if(req==41&&editor!=null){
    try(java.io.InputStream in=getContentResolver().openInputStream(data.getData())){
     byte[] buf=new byte[16385];int count=0,len;
     while(count<buf.length&&(len=in.read(buf,count,buf.length-count))>0)count+=len;
     if(count>=buf.length)throw new java.io.IOException();
     String text=new String(buf,0,count,"UTF-8").replaceFirst("^\uFEFF","");
     new Rules(text,true);editor.setText(text);toast("已预览，请核对后保存");
    }
   }
   if(req==42&&exportRules!=null)try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){out.write(exportRules.getBytes("UTF-8"));toast("已导出");}
  }catch(Exception ex){toast("操作失败，请检查文件与规则");}
 }
 final BroadcastReceiver updates=new BroadcastReceiver(){public void onReceive(Context c,Intent i){if(!actions.deferRefresh())load();media.reload();}};
 void back(){if(ops.selecting())ops.clear();else if(detail&&!wide)stayList();else if(mail.secondary())mail.back();else if(mail.sent)mail.select(Mailboxes.INBOX);else if(topics.active())topics.choose(-1);else finish();}
 @Override public void onBackPressed(){back();}
 @Override public void onCreate(Bundle b){
  super.onCreate(b);pref=Delivery.prefs(this);DailyAlarm.restoreAsync(this);
  if(b!=null){
   listY=b.getInt("listY");listKey=b.getString("listKey","");
   bin.open=b.getBoolean("bin");ops.archive=b.getBoolean("archive");
   Bundle routes=b.getBundle("routes");if(routes!=null)for(String k:routes.keySet())cards.chosen.put(k,routes.getInt(k));
   if(b.containsKey("chosen"))ops.chosen.addAll(b.getStringArrayList("chosen"));
   box=b.getBoolean("box");current=b.getString("n","");detail=b.getBoolean("detail");search=b.getString("q","");demo=b.getBoolean("demo");}
  if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::back);
  frame=col();frame.setBackground(glow.sky());content=row();frame.addView(content,F,F);setContentView(frame);
  frame.setOnApplyWindowInsetsListener((v,in)->{
   if(Build.VERSION.SDK_INT>=30){
    Insets edge=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
    v.setPadding(edge.left,edge.top,edge.right,edge.bottom);
   }
   return in;
  });
  content.addOnLayoutChangeListener((v,l,t,r,bm,ol,ot,or,ob)->{
   if(width!=r-l&&r>l){width=r-l;content.post(()->{draw();});}
  });
  if(b!=null){media.compose.restore(b);topics.selected=Topics.valid(b.getInt("topic",-1));mail.sent=b.getBoolean("sent");mail.outbox=b.getBoolean("outbox");mail.origin=b.getInt("origin");}
  if(b==null)handle(getIntent());
  else if(b.containsKey("keywordDraft")){
   keywords=new KeywordPanel(this);keywords.show(b.getString("keywordDraft",""));
  }else if(b.containsKey("editRules")){
   advanced();editor.setText(b.getString("editRules"));smart.setChecked(b.getBoolean("smart"));
  }
 }
 void handle(Intent i){
  String mediaKey=MmsStore.route(this,i);if(mediaKey!=null){alertId=mediaKey;return;}
  if(MmsStore.OPEN.equals(i.getAction())){content.post(media::open);return;}
  String pending=Alerts.route(this,i);
  if(pending!=null){alertId=pending;return;}
  if(Intent.ACTION_SENDTO.equals(i.getAction())&&i.getData()!=null){
   String n=Rules.address(i.getData().getSchemeSpecificPart().split("\\?",2)[0]);
   if(!n.matches("[+]?[0-9]{3,15}"))return;
   if("mms".equals(i.getScheme())||"mmsto".equals(i.getScheme())){content.post(()->media.compose.begin(n));return;}
   demo=!Delivery.active(this);String s=i.getStringExtra("sms_body");
   if(s!=null&&drafts.get(n).isEmpty())drafts.save(n,s);startCompose(n);
  }
 }
 @Override public void onNewIntent(Intent i){super.onNewIntent(i);handle(i);if(alertId!=null)load();}
 @Override public void onSaveInstanceState(Bundle b){
  super.onSaveInstanceState(b);media.compose.backup(b);b.putInt("topic",topics.selected);b.putBoolean("sent",mail.sent);b.putBoolean("outbox",mail.outbox);b.putInt("origin",mail.origin);b.putString("n",current);b.putBoolean("detail",detail);b.putBoolean("demo",demo);b.putBoolean("box",box);b.putString("q",search);
  Bundle routes=new Bundle();for(Map.Entry<String,Integer> route:cards.chosen.entrySet())routes.putInt(route.getKey(),route.getValue());
  b.putBundle("routes",routes);b.putBoolean("bin",bin.open);b.putBoolean("archive",ops.archive);b.putStringArrayList("chosen",new ArrayList<>(ops.chosen));
  b.putInt("listY",listScroll==null?listY:((PositionedScroll)listScroll).position());b.putString("listKey",listKey);
  if(keywords!=null)keywords.save(b);
  if(rulesWindow!=null&&rulesWindow.isShowing()){
   b.putString("editRules",editor.getText().toString());b.putBoolean("smart",smart.isChecked());
  }

 }
 @Override public void onStart(){
  super.onStart();started=true;MmsStore.io.execute(()->MmsTransfer.clean(this));
  IntentFilter f=new IntentFilter("cn.oneuiplus.sms.CHANGE");
  if(Build.VERSION.SDK_INT>=33)registerReceiver(updates,f,RECEIVER_NOT_EXPORTED);else registerReceiver(updates,f);
 }
 @Override public void onResume(){super.onResume();InboxGuard.retry(this,null);media.reload();people.dirty=true;load();
  if(Delivery.active(this)&&Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0&&!pref.getBoolean("asked",false)){
   edit().putBoolean("asked",true).apply();requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},12);
  }
 }
 @Override public void onStop(){actions.dismiss();if(timeline!=null)timeline.dialog.dismiss();if(library!=null)library.dialog.dismiss();if(history!=null)history.close();started=false;unregisterReceiver(updates);mail.dismiss();super.onStop();}
 @Override public void onDestroy(){io.shutdown();super.onDestroy();}
}
