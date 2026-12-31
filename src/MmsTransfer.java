package cn.oneuiplus.sms;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.telephony.*;
import java.util.*;
import java.io.*;
import java.net.URI;
import static java.nio.charset.StandardCharsets.*;
import cn.oneuiplus.codec.pdu.*;
import static cn.oneuiplus.sms.MmsStore.*;

public final class MmsTransfer extends BroadcastReceiver {
 static final String AUTO="mms.auto", ROAM="mms.roam";
 static final long TIMEOUT=15*60*1000L;
 static SharedPreferences state(Context c){return c.getSharedPreferences("mms.jobs",0);}
 static GenericPdu parse(byte[] b)throws IOException{
  if(b==null||b.length<3||b.length>LIMIT)throw new IOException();
  GenericPdu p=new PduParser(b,true).parse();
  if(p==null)throw new IOException();
  return p;
 }
 static boolean auto(Context c,Row r){
  if(!Delivery.prefs(c).getBoolean(AUTO,false)||!Cards.allowed(c)||r.size<=0||r.size>LIMIT||r.expired()||
    !Cards.active(c).containsKey(r.sim)||Delivery.rules(c).check(r.party,r.title).filtered())return false;
  try{
   TelephonyManager m=c.getSystemService(TelephonyManager.class).createForSubscriptionId(r.sim);
   return Delivery.prefs(c).getBoolean(ROAM,false)||m.getServiceState()!=null&&!m.isNetworkRoaming();
  }catch(RuntimeException ex){return false;}
 }
 static void push(Context c,Intent event)throws Exception{
  if(!Delivery.active(c))return;
  GenericPdu message=parse(event.getByteArrayExtra("data"));
  if(!(message instanceof NotificationInd))return;
  int sim=Cards.source(event);
  if(!Features.valid(sim)){
   int slot=event.getIntExtra(SubscriptionManager.EXTRA_SLOT_INDEX,event.getIntExtra("slot",-1));
   if(slot>=0&&Cards.allowed(c))try{
    SubscriptionInfo info=c.getSystemService(SubscriptionManager.class).getActiveSubscriptionInfoForSimSlotIndex(slot);
    if(info!=null)sim=info.getSubscriptionId();
   }catch(RuntimeException ignored){}
  }
  Row r=incoming(c,(NotificationInd)message,sim);
  if(r==null)return;
  Delivery.prefs(c).edit().remove(Scope.key(false,"archive",Rules.address(r.party))).apply();
  Delivery.changed(c);alert(c,r);
  if(auto(c,r))download(c,r);
 }
 static String status(Context c,Row r){
  long t=state(c).getLong("start"+r.key(),0);
  if(t>0&&System.currentTimeMillis()-t>TIMEOUT)return r.pending()?"下载超时，可重试":"发送结果未确认，请勿重复发送";
  return state(c).getString("label"+r.key(),"");
 }
 static boolean busy(Context c,Row r){
  long t=state(c).getLong("start"+r.key(),0);
  return t>0&&System.currentTimeMillis()-t<=TIMEOUT;
 }
 static String location(String url)throws Exception{
  URI u=new URI(url);
  if(!("http".equalsIgnoreCase(u.getScheme())||"https".equalsIgnoreCase(u.getScheme()))||
    u.getHost()==null||u.getUserInfo()!=null||u.getFragment()!=null||url.length()>4096)throw new IOException();
  return url;
 }
 static int limit(Context c,int sim){
  try{
   int n=Cards.manager(c,sim).getCarrierConfigValues().getInt("maxMessageSize",300*1024);
   if(n>=32768)return Math.min(n,LIMIT);
  }catch(RuntimeException ignored){}
  return 300*1024;
 }
 static void download(Context c,Row r)throws Exception{
  Row fresh=one(c,r.id);
  if(!fresh.pending()||!fresh.key().equals(r.key())||fresh.expired()||fresh.size>LIMIT)throw new IOException();
  start(c,fresh,null);
 }
 static void submit(Context c,SendReq pdu,byte[] encoded,int sim)throws Exception{
  if(!Delivery.active(c)||!Cards.active(c).containsKey(sim)||encoded.length>limit(c,sim))throw new IOException();
  ContentValues v=new ContentValues();v.put("m_size",encoded.length);v.put("tr_id",raw(pdu.getTransactionId()));
  Row r=create(c,address(pdu.getTo()[0]),sim,4,SEND,v);
  try{parts(c,r,pdu);}catch(Exception e){c.getContentResolver().delete(r.uri(),null,null);throw e;}
  start(c,r,encoded);
 }
 static void start(Context c,Row r,byte[] bytes)throws Exception{
  if(!Delivery.active(c)||busy(c,r))throw new IOException();
  boolean get=bytes==null;
  String token=MmsFiles.create(c,bytes);
  String k=r.key();String prior=state(c).getString("token"+k,null);
  if(prior!=null)MmsFiles.drop(c,prior);
  try{
   if(!state(c).edit().putLong("start"+k,System.currentTimeMillis()).putString("token"+k,token)
     .putString("label"+k,get?"正在下载":"正在发送").commit())throw new IOException();
   SmsManager sm=Cards.manager(c,r.sim);
   Intent intent=new Intent(c,MmsTransfer.class).setAction("cn.oneuiplus.sms.MMS_RESULT."+token)
      .putExtra("id",r.id).putExtra("key",k).putExtra("download",get);
   PendingIntent pi=PendingIntent.getBroadcast(c,0,intent,PendingIntent.FLAG_ONE_SHOT|
    (get?PendingIntent.FLAG_IMMUTABLE:Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
   if(get){
    String url=location(r.url);
    if(url.endsWith("=")&&r.transaction!=null&&sm.getCarrierConfigValues().getBoolean("enabledTransID",false))
     url+=Uri.encode(r.transaction);
    sm.downloadMultimediaMessage(c,url,MmsFiles.uri(token),null,pi);
   }else sm.sendMultimediaMessage(c,MmsFiles.uri(token),null,null,pi);
  }catch(Exception ex){
   finish(c,r,token,get?"下载未启动，请检查原卡及移动网络":"发送未启动，请检查原卡",false);
   throw ex;
  }finally{Delivery.changed(c);}
 }
 static void finish(Context c,Row r,String token,String label,boolean success){
  String k=r.key();
  state(c).edit().remove("start"+k).remove("token"+k).putString("label"+k,label).commit();
  MmsFiles.drop(c,token);
  if(!r.incoming()&&Delivery.active(c)){
   ContentValues v=new ContentValues();v.put("msg_box",success?2:5);
   c.getContentResolver().update(r.uri(),v,"date=? AND msg_box=4",new String[]{""+r.time});
  }
  Delivery.changed(c);
 }
 static void ack(Context c,Row r){
  if(!Delivery.active(c)||r.transaction==null||r.transaction.isEmpty())return;
  try{
   NotifyRespInd reply=new NotifyRespInd(18,r.transaction.getBytes(ISO_8859_1),PduHeaders.STATUS_RETRIEVED);
   byte[] b=new PduComposer(c,reply).make();if(b==null)return;
   String token=MmsFiles.create(c,b);
   Intent i=new Intent(c,MmsTransfer.class).setAction("ack."+token);
   PendingIntent end=PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT);
   SmsManager sm=Cards.manager(c,r.sim);
   String url=sm.getCarrierConfigValues().getBoolean("enabledNotifyWapMMSC",false)?location(r.url):null;
   sm.sendMultimediaMessage(c,MmsFiles.uri(token),url,null,end);
  }catch(Exception ignored){}
 }
 static RetrieveConf retrieved(byte[] bytes)throws Exception{
  GenericPdu msg=parse(bytes);
  if(!(msg instanceof RetrieveConf))throw new IOException();
  RetrieveConf data=(RetrieveConf)msg;
  if(data.getRetrieveStatus()!=0&&data.getRetrieveStatus()!=PduHeaders.RETRIEVE_STATUS_OK)throw new IOException();
  return data;
 }
 interface Acknowledge { void send(Context c,Row r); }
 static void result(Context c,Intent i,int result,Acknowledge notifyCarrier)throws Exception{
  String action=i.getAction();if(action==null)return;
  if(action.startsWith("ack.")){MmsFiles.drop(c,action.substring(4));return;}
  String key=i.getStringExtra("key"),token=state(c).getString("token"+key,null);
  if(token==null||!action.equals("cn.oneuiplus.sms.MMS_RESULT."+token))return;
  if(!Delivery.active(c)){MmsFiles.drop(c,token);return;}
  Row r=one(c,i.getLongExtra("id",-1));if(!r.key().equals(key))return;
  boolean get=i.getBooleanExtra("download",false),ok=result==Activity.RESULT_OK;
  if(get!=r.pending()||get!=r.incoming())return;
  String label=get?"下载失败，可重试":"发送失败，请检查移动网络";
  if(ok)try{
   if(get){
    RetrieveConf data=retrieved(bytes(new FileInputStream(MmsFiles.file(c,token)),LIMIT));
    parts(c,r,data);label="已下载";
   }else{
    byte[] reply=i.getByteArrayExtra(SmsManager.EXTRA_MMS_DATA);
    if(reply!=null&&reply.length>0){
     GenericPdu msg=parse(reply);
     if(!(msg instanceof SendConf)||((SendConf)msg).getResponseStatus()!=PduHeaders.RESPONSE_STATUS_OK)throw new IOException();
    }
    label="已发送";
   }
  }catch(Exception e){ok=false;label=get?"解析或保存失败，可重试":"运营商未确认，请勿重复发送";}
  finish(c,r,token,label,ok);
  if(get&&ok){notifyCarrier.send(c,r);alert(c,one(c,r.id));}
  if(get&&!ok)alert(c,r);
  if(!get&&!ok)Delivery.notify(c,"彩信 · "+label,611);
 }
 public void onReceive(Context context,Intent event){
  PendingResult p=goAsync();int code=p.getResultCode();Context app=context.getApplicationContext();
  io.execute(()->{try{result(app,event,code,MmsTransfer::ack);}catch(Exception e){Delivery.notify(app,"彩信状态未确认，请打开彩信查看",611);}finally{p.finish();}});
 }
 static void clean(Context c){
  File[] files=c.getNoBackupFilesDir().listFiles();
  if(files!=null)for(File f:files)if(f.getName().matches("mms-[0-9a-f-]{36}")&&System.currentTimeMillis()-f.lastModified()>86400000)
   MmsFiles.drop(c,f.getName().substring(4));
 }
}
