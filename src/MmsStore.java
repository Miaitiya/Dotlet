package cn.oneuiplus.sms;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.Telephony;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import static java.nio.charset.StandardCharsets.*;
import cn.oneuiplus.codec.pdu.*;

final class MmsStore {
 static final ExecutorService io=Executors.newSingleThreadExecutor();
 static final Uri BASE=Telephony.Mms.CONTENT_URI;
 static final int LIMIT=8*1024*1024, NOTIFY=130, RECEIVE=132, SEND=128, ID=610;
 static final String OPEN="cn.oneuiplus.sms.MEDIA";
 static final String[] FIELDS={"_id","date","m_type","msg_box","sub_id","sub","sub_cs","read","ct_l","tr_id","exp","m_size","locked"};
 static final String WHERE="m_type IN (128,130,132) AND msg_box IN (1,2,4,5)";
 static class Row {
  long id,time,expires,size; int type,box,sim; String party="",title="",url="",transaction="",text="";
  boolean read,locked;
  String msgKey(){return "mms:"+id+"_"+time;}
  List<Attachment> files=new ArrayList<>();
  Uri uri(){return ContentUris.withAppendedId(BASE,id);}
  Uri child(String child){return Uri.withAppendedPath(uri(),child);}
  boolean incoming(){return box==1;}
  boolean pending(){return type==NOTIFY;}
  boolean expired(){return expires>0&&expires<System.currentTimeMillis()/1000;}
  String key(){return id+"-"+time;}
  String summary(){return (title.isEmpty()?"":title+"  ")+text;}
 }
 static class Attachment {
  Uri uri;String mime;
  Attachment(Uri u,String m){uri=u;mime=m;}
  String label(){return mime.startsWith("image/")?"图片":mime.startsWith("video/")?"视频":mime.startsWith("audio/")?"音频":"附件";}
  String name(){String ext=android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
   return "Dotlet-"+uri.getLastPathSegment()+"."+(ext==null?"bin":ext);}
 }
 static String raw(byte[] b){return b==null?"":new String(b,ISO_8859_1);}
 static String decode(String s,int cs){
  if(s==null)return "";
  if(cs<=0||cs==3||cs==4)return s;
  for(int i=0;i<s.length();i++)if(s.charAt(i)>255)return s;
  String decoded=new EncodedStringValue(cs,s.getBytes(ISO_8859_1)).getString();
  return decoded.indexOf('\ufffd')>=0?s:decoded;
 }
 static String address(EncodedStringValue value){
  return value==null?"":value.getString().replaceFirst("(?i)/TYPE=.*$","").trim();
 }
 static Row read(Cursor c){
  Row r=new Row();r.id=c.getLong(0);r.time=c.getLong(1);r.type=c.getInt(2);r.box=c.getInt(3);r.sim=c.isNull(4)?-1:c.getInt(4);
  r.title=decode(c.getString(5),c.getInt(6));r.read=c.getInt(7)!=0;r.url=c.getString(8);
  r.transaction=c.getString(9);r.expires=c.getLong(10);r.size=c.getLong(11);r.locked=c.getInt(12)!=0;return r;
 }
 static Row one(Context c,long id)throws IOException{
  try(Cursor cur=c.getContentResolver().query(BASE,FIELDS,WHERE+" AND _id=?",new String[]{""+id},null)){
   if(cur==null||!cur.moveToFirst())throw new IOException();
   Row r=read(cur);fill(c,r);return r;
  }
 }
 static void fill(Context c,Row r){
  ContentResolver cr=c.getContentResolver();
  try(Cursor a=cr.query(r.child("addr"),new String[]{"address","type"},null,null,null)){
   while(a!=null&&a.moveToNext()){
    if(a.getInt(1)!=(r.incoming()?137:151)||a.isNull(0))continue;
    r.party+=(r.party.isEmpty()?"":"、")+a.getString(0).replaceFirst("(?i)/TYPE=.*$","");
   }
  }
  if(r.pending())return;
  try(Cursor p=cr.query(r.child("part"),new String[]{"_id","ct","text","chset"},null,null,"seq ASC")){
   while(p!=null&&p.moveToNext()){
    if(p.isNull(1))continue;
    String ct=p.getString(1).toLowerCase(Locale.ROOT).split(";",2)[0];
    Uri uri=Uri.parse("content://mms/part/"+p.getLong(0));
    if("text/plain".equals(ct)){
     String body=p.getString(2);
     if(body==null)try{body=new EncodedStringValue(p.getInt(3),bytes(cr.openInputStream(uri),65536)).getString();}catch(Exception ignored){}
     if(body!=null)r.text+=(r.text.isEmpty()?"":"\n")+body;
    }else if(!ct.equals("application/smil"))r.files.add(new Attachment(uri,ct));
   }
  }
 }
 static int unread(Context c){
  try(Cursor cur=c.getContentResolver().query(BASE,new String[]{"_id"},WHERE+" AND read=0 AND msg_box=1",null,null)){
   return cur==null?0:cur.getCount();
  }catch(RuntimeException e){return 0;}
 }
 static List<Row> list(Context c,int page){
  ArrayList<Row> out=new ArrayList<>();
  try(Cursor cur=c.getContentResolver().query(BASE,FIELDS,WHERE,null,"date DESC, _id DESC")){
   if(cur==null)throw new IllegalStateException();
   int skip=page*20;
   SharedPreferences p=Delivery.prefs(c);
   while(out.size()<21&&cur.moveToNext()){
    Row r=read(cur);
    if(p.contains(Features.binKey(r.msgKey()))||p.getBoolean("box:"+r.msgKey(),false))continue;
    if(skip>0){skip--;continue;}
    out.add(r);
   }
  }
  for(Row r:out)fill(c,r);return out;
 }
 static byte[] bytes(InputStream stream,int max)throws IOException{
  try(InputStream in=stream;ByteArrayOutputStream out=new ByteArrayOutputStream()){
   if(in==null)throw new IOException();
   byte[] buf=new byte[16384];int len;
   while((len=in.read(buf))!=-1){if(len+out.size()>max)throw new IOException("size");out.write(buf,0,len);}
   return out.toByteArray();
  }
 }
 static Row create(Context c,String party,int sim,int box,int type,ContentValues v)throws IOException{
  if(!Delivery.active(c))throw new IOException();
  v.put("sub_id",sim);v.put("date",System.currentTimeMillis()/1000);v.put("m_type",type);v.put("msg_box",box);
  v.put("read",box==1?0:1);v.put("seen",box==1?0:1);v.put("v",18);
  if(!party.isEmpty())try{v.put("thread_id",Telephony.Threads.getOrCreateThreadId(c,party));}catch(RuntimeException ignored){}
  ContentResolver cr=c.getContentResolver();
  Uri uri=cr.insert(BASE,v);if(uri==null)throw new IOException();
  Row r=new Row();r.id=ContentUris.parseId(uri);
  try{
   if(!party.isEmpty())addAddress(c,r,party,box==1?137:151);
   return one(c,r.id);
  }catch(Exception e){cr.delete(r.uri(),null,null);throw new IOException(e);}
 }
 static void addAddress(Context c,Row r,String party,int type)throws IOException{
  ContentValues addr=new ContentValues();addr.put("address",party);addr.put("type",type);addr.put("charset",106);
  if(c.getContentResolver().insert(r.child("addr"),addr)==null)throw new IOException();
 }
 static Row incoming(Context c,NotificationInd ni,int sim)throws Exception{
  String url=raw(ni.getContentLocation()),tx=raw(ni.getTransactionId());
  if(url.isEmpty()||url.length()>4096||tx.length()>512)throw new IOException();
  try(Cursor cur=c.getContentResolver().query(BASE,new String[]{"_id"},"ct_l=? AND tr_id=? AND sub_id=? AND msg_box=1",
        new String[]{url,tx,""+sim},null)){
   if(cur!=null&&cur.moveToFirst())return null;
  }
  ContentValues v=new ContentValues();v.put("ct_l",url);v.put("tr_id",tx);v.put("m_size",ni.getMessageSize());v.put("exp",ni.getExpiry());
  subject(v,ni.getSubject());
  return create(c,address(ni.getFrom()),sim,1,NOTIFY,v);
 }
 static void subject(ContentValues v,EncodedStringValue sub){
  if(sub!=null){v.put("sub",raw(sub.getTextString()));v.put("sub_cs",sub.getCharacterSet());}
 }
 static void parts(Context c,Row r,MultimediaMessagePdu pdu)throws Exception{
  ContentResolver cr=c.getContentResolver();PduBody parts=pdu.getBody();
  if(parts==null||parts.getPartsNum()==0||parts.getPartsNum()>64)throw new IOException();
  List<Uri> inserted=new ArrayList<>();
  try{
   for(int i=0;i<parts.getPartsNum();i++){
    PduPart part=parts.getPart(i);String mime=raw(part.getContentType()).toLowerCase(Locale.ROOT).split(";",2)[0];
    byte[] data=part.getData();if(data==null||data.length==0)continue;
    if(!mime.matches("[a-z0-9.+_-]+/[a-z0-9.+_-]+"))throw new IOException();
    boolean smil="application/smil".equals(mime),text="text/plain".equals(mime)||smil;
    ContentValues v=new ContentValues();v.put("ct",mime);v.put("seq",smil?-1:i);
    if(part.getContentId()!=null)v.put("cid",raw(part.getContentId()));
    String name=raw(part.getContentLocation()).replaceAll("[^a-zA-Z0-9._-]","_");
    if(name.isEmpty()||name.length()>100)name="media"+i;
    v.put("cl",name);
    if(text){
     String value=new EncodedStringValue(part.getCharset()==0?106:part.getCharset(),data).getString();
     v.put("chset",106);v.put("text",value);
    }
    Uri u=cr.insert(r.child("part"),v);if(u==null)throw new IOException();inserted.add(u);
    if(!text)try(OutputStream out=cr.openOutputStream(u)){if(out==null)throw new IOException();out.write(data);}
   }
   if(inserted.isEmpty())throw new IOException();
   ContentValues changes=new ContentValues();subject(changes,pdu.getSubject());
   if(pdu instanceof RetrieveConf){
    RetrieveConf msg=(RetrieveConf)pdu;
    changes.put("m_type",RECEIVE);changes.put("ct_t",raw(msg.getContentType()));changes.put("m_id",raw(msg.getMessageId()));
    if(msg.getDate()>0)changes.put("date_sent",msg.getDate());
    if(r.party.isEmpty()&&!address(msg.getFrom()).isEmpty())addAddress(c,r,address(msg.getFrom()),137);
   }else changes.put("ct_t",raw(((SendReq)pdu).getContentType()));
   if(cr.update(r.uri(),changes,"m_type=?",new String[]{""+r.type})!=1)throw new IOException();
  }catch(Exception e){
   for(Uri u:inserted)try{cr.delete(u,null,null);}catch(RuntimeException ignored){}
   throw e;
  }
 }
 static void readByUser(Context c,Row r){
  if(!Delivery.active(c)||!r.incoming())return;
  ContentValues v=new ContentValues();v.put("read",1);v.put("seen",1);
  c.getContentResolver().update(r.uri(),v,"date=?",new String[]{""+r.time});
  c.getSystemService(NotificationManager.class).cancel("media-"+r.id,ID);
 }
 static String route(Context c,Intent intent){
  String action=intent.getAction();
  if(action==null||!action.startsWith(OPEN+".")||!Delivery.active(c))return null;
  for(android.service.notification.StatusBarNotification note:c.getSystemService(NotificationManager.class).getActiveNotifications()){
   Bundle b=note.getNotification().extras;
   if(note.getId()==ID&&action.equals(b.getString("mediaRoute")))return b.getString("mediaKey");
  }
  return null;
 }
 static void cancel(Context c,Row r){
  c.getSystemService(NotificationManager.class).cancel("media-"+r.id,ID);
 }
 static int change(Context c,List<Home.Msg> items,boolean read,boolean delete,boolean all){
  if(!Delivery.active(c))throw new SecurityException();
  ContentResolver cr=c.getContentResolver();ContentValues v=new ContentValues();
  v.put("read",read?1:0);v.put("seen",1);
  if(all){
   int changed=cr.update(BASE,v,"msg_box=1 AND m_type IN (130,132) AND read=0",null);
   clearAlerts(c);return changed;
  }
  int changed=0;
  for(Home.Msg m:items){
   Row r=m.mms;
   if(r==null)continue;
   if(delete&&(m.locked||Delivery.prefs(c).getBoolean(Marks.lock(m.id),false)||!Delivery.prefs(c).contains(Features.binKey(m.id))||MmsTransfer.busy(c,r)))continue;
   String[] args={Long.toString(r.id),Long.toString(r.time),Integer.toString(r.box)};
   String guard="_id=? AND date=? AND msg_box=? AND "+(delete?"locked=0 AND msg_box IN (1,2,5)":"msg_box=1");
   int count=delete?cr.delete(BASE,guard,args):cr.update(BASE,v,guard,args);
   if(count==1&&(delete||read))cancel(c,r);
   changed+=count;
  }
  return changed;
 }
 static void clearAlerts(Context c){
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  for(android.service.notification.StatusBarNotification s:nm.getActiveNotifications())if(s.getId()==ID)nm.cancel(s.getTag(),ID);
 }
 static void alert(Context c,Row r){
  if(!Delivery.active(c)||Delivery.prefs(c).getBoolean("box:"+r.msgKey(),false)||Delivery.prefs(c).contains(Features.binKey(r.msgKey()))||Delivery.prefs(c).getLong(Scope.key(false,"mute",Rules.address(r.party)),0)>System.currentTimeMillis())return;
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  if(!nm.areNotificationsEnabled())return;
  nm.createNotificationChannel(new NotificationChannel("mms","彩信",NotificationManager.IMPORTANCE_DEFAULT));
  String title=(r.party.isEmpty()?"新彩信":r.party+"  ·  彩信");
  String status=MmsTransfer.status(c,r);
  String msg=r.pending()&&!status.isEmpty()?status:Preview.text(c,r.summary(),r.pending()?"点按下载彩信":"收到一条彩信");
  Notification cover=new Notification.Builder(c,"mms").setSmallIcon(R.drawable.bubble).setContentTitle("Dotlet").setContentText("收到彩信").build();
  String token=OPEN+"."+UUID.randomUUID().toString();
  Intent i=new Intent(c,Home.class).setAction(token).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  Notification.Builder b=new Notification.Builder(c,"mms").setSmallIcon(R.drawable.bubble).setContentTitle(title)
    .setContentText(msg).setAutoCancel(false).setOnlyAlertOnce(true).setLocalOnly(true).setCategory(Notification.CATEGORY_MESSAGE)
    .setContentIntent(PendingIntent.getActivity(c,0,i,PendingIntent.FLAG_IMMUTABLE));
  Bundle route=new Bundle();route.putString("mediaRoute",token);route.putString("mediaKey",r.msgKey());b.addExtras(route);
  Preview.apply(c,b,cover);
  nm.notify("media-"+r.id,ID,b.build());
 }
}
