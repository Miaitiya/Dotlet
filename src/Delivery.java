package cn.oneuiplus.sms;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Telephony;
import android.telephony.*;
import java.util.*;
public class Delivery extends BroadcastReceiver {
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("local",0);}
 static Rules rules(Context c){return new Rules(prefs(c).getString("rules",""),prefs(c).getBoolean("smart",true));}
 static boolean active(Context c){
  android.app.role.RoleManager rm=c.getSystemService(android.app.role.RoleManager.class);
  return rm!=null&&rm.isRoleHeld(android.app.role.RoleManager.ROLE_SMS);
 }
 static void changed(Context c){c.sendBroadcast(new Intent("cn.oneuiplus.sms.CHANGE").setPackage(c.getPackageName()));}
 static void notify(Context c,String msg,int id){
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("incoming","短信提醒",NotificationManager.IMPORTANCE_DEFAULT));
  PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,Home.class),PendingIntent.FLAG_IMMUTABLE);
  try{nm.notify(id,new Notification.Builder(c,"incoming").setSmallIcon(R.drawable.bubble).setContentTitle("Dotlet").setContentText(msg)
   .setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build());}catch(SecurityException ignored){}
 }
 @Override public void onReceive(Context c,Intent i){
  if(!Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(i.getAction()))return;
  Alerts.deliver(this,c,i);
 }
 void receive(Context c,Intent i){
  SmsMessage[] parts=Telephony.Sms.Intents.getMessagesFromIntent(i);
  if(parts==null||parts.length==0||parts[0]==null)return;
  String a=parts[0].getOriginatingAddress();if(a==null)a="未知号码";
  StringBuilder b=new StringBuilder();
  for(SmsMessage p:parts)if(p!=null&&p.getMessageBody()!=null)b.append(p.getMessageBody());
  String text=b.toString();
  Rules.Hit h=rules(c).check(a,text);
  AiMode mode=AiEngine.mode(c);
  boolean enabled=AiEngine.enabled(c);
  ContentValues v=new ContentValues();v.put("address",a);v.put("body",b.toString());v.put("date",System.currentTimeMillis());
  v.put("date_sent",parts[0].getTimestampMillis());v.put("read",0);v.put("seen",h.filtered()?1:0);
  int sub=Cards.source(i);if(sub>=0)v.put("sub_id",sub);
  Uri u=InboxGuard.store(c,v,row->c.getContentResolver().insert(InboxGuard.INBOX,row));
  if(u==null)return;
  try{
   if(!h.filtered()){
    String key=ContentUris.parseId(u)+"_"+v.getAsLong("date");
    String number=Rules.address(a);
    SharedPreferences prefs=prefs(c);
    AiText.Hint raw=AiText.Hint.NONE,hint=AiText.Hint.NONE;
    AiMode.Block block=AiMode.Block.NONE;
    if(enabled){
     try{
      raw=AiEngine.incoming(c,text,h.aiCandidate&&mode!=AiMode.CONSERVATIVE);
      hint=HintPolicy.review(raw,text);
      // Recheck after the bounded wait. A newly added allow entry or manual move wins.
      if(h.aiCandidate&&AiEngine.enabled(c)&&mode==AiEngine.mode(c)&&!prefs.contains("box:"+key)){
       block=mode.decide(rules(c).check(a,text),raw,hint);
      }
     }catch(RuntimeException|LinkageError failure){hint=AiText.Hint.NONE;block=AiMode.Block.NONE;}
    }
    if(block!=AiMode.Block.NONE){
     prefs.edit().putString(AiMode.key(key),block.name()).apply();
     // Never mark as read or modify the body. Only suppress the system unseen count.
     ContentValues seen=new ContentValues();seen.put("seen",1);
     try{c.getContentResolver().update(u,seen,"date=?",new String[]{v.getAsString("date")});}
     catch(RuntimeException ignored){}
    }else{
     prefs.edit().remove(Scope.key(false,"archive",number)).apply();
     if(prefs.getLong(Scope.key(false,"mute",number),0)<=System.currentTimeMillis()){
      String code=Features.code(text);
      if(code.isEmpty())Alerts.show(c,number,key,text,hint,sub);
      else try{Codes.post(c,key,code,false,hint);}
      catch(RuntimeException ex){notify(c,"收到验证码",10);}
     }
    }
   }
  }catch(RuntimeException e){notify(c,"来信已保存，提醒处理异常，请打开 Dotlet 查看",11);}
  finally{changed(c);}
 }
 public static class Media extends BroadcastReceiver {
  public void onReceive(Context c,Intent i){
   if(!Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION.equals(i.getAction())||!"application/vnd.wap.mms-message".equals(i.getType()))return;
   PendingResult p=goAsync();Context app=c.getApplicationContext();
   MmsStore.io.execute(()->{try{MmsTransfer.push(app,i);}catch(Exception ex){
    Delivery.notify(app,"彩信通知处理失败，请检查默认短信应用和网络",612);
   }finally{p.finish();}});
  }
 }
 public static class Reply extends Service{
  public IBinder onBind(Intent i){return null;}
  public int onStartCommand(Intent i,int flags,int id){
   if(i!=null&&TelephonyManager.ACTION_RESPOND_VIA_MESSAGE.equals(i.getAction())&&i.getData()!=null&&active(this)){
    String n=Rules.address(i.getData().getSchemeSpecificPart()),text=i.getStringExtra(Intent.EXTRA_TEXT);
    if(text!=null&&!text.trim().isEmpty()&&n.matches("[+]?[0-9]{3,15}"))try{int sub=Cards.source(i);send(this,n,text,sub<0?Cards.system():sub);}catch(RuntimeException e){Delivery.notify(this,"快捷回复发送失败",13);}
   }
   stopSelf(id);return START_NOT_STICKY;
  }
 }
 static void send(Context c,String n,String text,int sub){
  if(!active(c)||!n.matches("[+]?[0-9]{3,15}")||text.trim().isEmpty())throw new IllegalArgumentException();
  SmsManager sm=Cards.manager(c,sub);
  ArrayList<String> parts=sm.divideMessage(text);
  if(parts.size()>10)throw new IllegalArgumentException();
  ContentValues v=new ContentValues();v.put("address",n);v.put("body",text);v.put("date",System.currentTimeMillis());v.put("read",1);v.put("type",4);v.put("sub_id",sub);
  Uri target=c.getContentResolver().insert(Telephony.Sms.CONTENT_URI,v);
  if(target==null)throw new IllegalStateException();
  long id=ContentUris.parseId(target);
  long sentAt=v.getAsLong("date");
  prefs(c).edit().putInt("parts"+id,parts.size()).putLong("started"+id,sentAt).apply();
  try{
   ArrayList<PendingIntent> results=new ArrayList<>();
   for(int p=0;p<parts.size();p++)results.add(PendingIntent.getBroadcast(c,p,new Intent(c,Status.class).setData(target).putExtra("started",sentAt),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT));
   sm.sendMultipartTextMessage(n,null,parts,results,null);
  }catch(RuntimeException e){finish(c,target,e instanceof SecurityException?-2:-3,sentAt);throw e;}
  changed(c);
 }
 static void finish(Context c,Uri u,int result,long expected){
  boolean ok=result==Activity.RESULT_OK;
  long id=ContentUris.parseId(u);
  long date=prefs(c).getLong("started"+id,0);
  if(date!=expected)return;
  String k="parts"+ContentUris.parseId(u);int left=prefs(c).getInt(k,0);
  if(left<=0)return;
  if(ok&&left>1){prefs(c).edit().putInt(k,left-1).apply();return;}
  SharedPreferences.Editor e=prefs(c).edit().remove(k).remove("started"+id);
  if(!ok&&date>0)e.putInt("error:"+id+"_"+date,result);
  e.apply();
  if(!active(c))return;
  ContentValues v=new ContentValues();v.put("type",ok?2:5);
  try{c.getContentResolver().update(u,v,date==0?"type=4":"type=4 AND date=?",date==0?null:new String[]{Long.toString(date)});}catch(RuntimeException ignored){}
  if(!ok)notify(c,"短信发送失败 · "+Dispatch.reason(result),13);
  changed(c);
 }
 public static class Status extends BroadcastReceiver {
  public void onReceive(Context c,Intent i){if(i.getData()!=null)finish(c,i.getData(),getResultCode(),i.getLongExtra("started",0));}
 }
}

