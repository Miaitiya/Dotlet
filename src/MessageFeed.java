package cn.oneuiplus.sms;

import android.content.*;
import android.database.Cursor;
import android.os.CancellationSignal;
import android.provider.Telephony;
import java.util.*;
import java.util.function.Predicate;
import cn.oneuiplus.sms.Home.Msg;

/** SMS dates are milliseconds. MMS dates are seconds. Equal dates sort by transport then provider ID. */
final class MessageFeed {
 static final Comparator<Msg> ORDER=(a,b)->{
  int c=Long.compare(b.date,a.date);
  if(c==0)c=Boolean.compare(a.mms!=null,b.mms!=null);
  return c!=0?c:Long.compare(b.sourceId(),a.sourceId());
 };
 static Msg wrap(Home h,MmsStore.Row r,Rules rules){
  String n=Rules.address(r.party);
  if(n.isEmpty())n="未知彩信 "+r.id;
  String body=r.summary().trim();
  String extra=r.pending()?(r.expired()?"下载已过期":"待下载"):r.files.isEmpty()?"":r.files.get(0).label()+(r.files.size()>1?"等 "+r.files.size()+" 个附件":"");
  Msg m=h.new Msg(r.msgKey(),n,body.isEmpty()?extra:body,r.time*1000L,r.box,rules,r);
  m.unread=r.incoming()&&!r.read;m.sub=r.sim;m.systemLocked=r.locked;m.locked|=r.locked;
  return m;
 }
 static void recent(Home h,List<Msg> out,Rules rules,String alert){
  // Read the two directions separately. A busy subscription feed cannot crowd out all sent texts.
  Set<String> ids=new HashSet<>();
  for(Msg m:out)ids.add(m.id);
  for(String where:new String[]{"type=2","type IN (4,5,6)"}){
   try(Cursor c=h.getContentResolver().query(Telephony.Sms.CONTENT_URI,h.fields,where,null,"date DESC, _id DESC")){
    int n=0;while(c!=null&&n<1000&&c.moveToNext()){
     Msg m=h.fromRow(c,rules);
     if(m!=null&&ids.add(m.id)){out.add(m);if(!m.trash)n++;}
    }
   }
  }
  int count=0;
  try(Cursor c=h.getContentResolver().query(MmsStore.BASE,MmsStore.FIELDS,MmsStore.WHERE,null,"date DESC, _id DESC")){
   if(c==null)return;
   while(c.moveToNext()){
    MmsStore.Row r=MmsStore.read(c);
    if(++count>160&&r.read&&!r.msgKey().equals(alert)&&!h.pref.contains(Features.binKey(r.msgKey()))&&!h.pref.contains("box:"+r.msgKey()))continue;
    try{MmsStore.fill(h,r);out.add(wrap(h,r,rules));}catch(RuntimeException ignored){}
   }
  }
 }
 static List<Msg> scan(Home h,Msg anchor,boolean older,int take,CancellationSignal stop,Predicate<Msg> accept){
  List<Msg> result=new ArrayList<>();
  String cmp=older?"<":">",order=older?" DESC":" ASC";
  Rules rules=Delivery.rules(h);
  for(int kind=0;kind<=1;kind++){
   boolean media=kind==1;
   String where=media?MmsStore.WHERE:"type IN (1,2,4,5,6)";
   String[] args=null;
   if(anchor!=null){
    String date=media?"(date*1000)":"date";
    String value=Long.toString(anchor.date);
    if(media==(anchor.mms!=null)){
     where+=" AND ("+date+cmp+"? OR ("+date+"=? AND _id"+cmp+"?))";
     args=new String[]{value,value,Long.toString(anchor.sourceId())};
    }else{
     where+=" AND "+date+cmp+(media==older?"=":"")+"?";
     args=new String[]{value};
    }
    // A computed SQLite expression lacks column affinity. Compare with an integer literal.
    if(media)where=where.replace("(date*1000)","CAST(date*1000 AS INTEGER)");
   }
   int hits=0;
   try(Cursor c=h.getContentResolver().query(media?MmsStore.BASE:Telephony.Sms.CONTENT_URI,
      media?MmsStore.FIELDS:h.fields,where,args,"date"+order+", _id"+order,stop)){
    if(c==null)throw new IllegalStateException();
    while(hits<take&&c.moveToNext()){
     stop.throwIfCanceled();
     Msg m;
     if(media){
      MmsStore.Row r=MmsStore.read(c);MmsStore.fill(h,r);m=wrap(h,r,rules);
     }else m=h.fromRow(c,rules);
     if(m!=null&&accept.test(m)){result.add(m);hits++;}
    }
   }catch(RuntimeException ex){stop.throwIfCanceled();if(!media)throw ex;}
  }
  result.sort(older?ORDER:ORDER.reversed());
  if(result.size()>take)result.subList(take,result.size()).clear();
  return result;
 }
}
