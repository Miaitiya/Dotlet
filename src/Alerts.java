package cn.oneuiplus.sms;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Telephony;
import android.service.notification.StatusBarNotification;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

public final class Alerts extends BroadcastReceiver {
 static final int ID=101;
 static final String KEYS="dotlet.pending",TOKEN="dotlet.token",OPEN="cn.oneuiplus.sms.OPEN.";
 private static final ExecutorService worker=Executors.newSingleThreadExecutor();
 static void deliver(Delivery receiver,Context context,Intent intent){
  PendingResult pending=receiver.goAsync();
  Context app=context.getApplicationContext();
  worker.execute(()->{
   try{if(Delivery.active(app))receiver.receive(app,intent);}
   catch(RuntimeException failure){InboxGuard.notice(app,"来信处理异常，请检查短信服务与存储空间");}
   finally{pending.finish();}
  });
 }
 static boolean ours(StatusBarNotification s){return s.getId()==ID&&s.getTag()!=null&&s.getTag().startsWith("thread-");}
 static String[] keys(Notification n){
  String[] keys=n.extras.getStringArray(KEYS);return keys==null?new String[0]:keys;
 }
 static String tag(String number){return "thread-"+UUID.nameUUIDFromBytes(number.getBytes(StandardCharsets.UTF_8));}
 static void show(Context c,String number,String key,String body,AiText.Hint hint,int sub){
  try{
   String contact=People.contactName(c,number);
   BrandIndex.Entry brand=contact==null&&Brands.enabled(c)?Brands.index(c).lookup(number,false):null;
   String name=contact!=null?contact:brand==null?number:brand.name+" · "+number;
   post(c,number,key,body,name,brand,hint,sub);
  }catch(RuntimeException ex){Delivery.notify(c,"收到新短信",10);}
 }
 private static synchronized void post(Context c,String number,String key,String body,String name,BrandIndex.Entry brand,AiText.Hint hint,int sub){
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  if(!Delivery.active(c)||!nm.areNotificationsEnabled())return;
  nm.createNotificationChannel(new NotificationChannel("incoming","短信提醒",NotificationManager.IMPORTANCE_DEFAULT));
  String tag=tag(number);String[] prev=null;
  for(StatusBarNotification s:nm.getActiveNotifications())if(ours(s)&&tag.equals(s.getTag()))prev=keys(s.getNotification());
  String[] ids=Directory.merge(prev,key);
  String token=UUID.randomUUID().toString();
  Bundle extras=new Bundle();extras.putStringArray(KEYS,ids);extras.putString(TOKEN,token);
  PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,Home.class).setAction(OPEN+token).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE);
  PendingIntent mark=PendingIntent.getBroadcast(c,0,new Intent(c,Alerts.class).setAction("read."+token).putExtra(KEYS,ids),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_ONE_SHOT);
  Notification.Action.Builder read=new Notification.Action.Builder((android.graphics.drawable.Icon)null,"标为已读",mark);
  if(Build.VERSION.SDK_INT>=31)read.setAuthenticationRequired(true);
  Notification cover=new Notification.Builder(c,"incoming").setSmallIcon(R.drawable.bubble).setContentTitle("Dotlet").setContentText("收到新短信").build();
  String text=ids.length+" 条新短信";
  if(Preview.mode(c)!=Preview.NEVER)text=(ids.length>1?"["+ids.length+"] ":"")+Preview.text(c,body,text);
  if(hint!=AiText.Hint.NONE&&AiEngine.enabled(c))text="AI 提示 · "+hint.label+"  ·  "+text;
  Notification.Builder builder=new Notification.Builder(c,"incoming");
  if(brand!=null){
   android.graphics.Bitmap image=Brands.photo(c,brand);
   if(image!=null)builder.setLargeIcon(image);
  }
  try{QuickReply.add(c,builder,token,number,key,sub,hint);}catch(RuntimeException ignored){}
  Preview.apply(c,builder,cover);
  Notification n=builder.setCategory(Notification.CATEGORY_MESSAGE)
    .setSmallIcon(R.drawable.bubble).setContentTitle(name).setContentText(text)
    .setContentIntent(open).addAction(read.build()).setNumber(ids.length)
    .setLocalOnly(true).addExtras(extras).build();
  nm.notify(tag,ID,n);
 }
 // The exported Home activity accepts a route only while its random, app-issued notification token is active.
 static String route(Context c,Intent i){
  String action=i.getAction();
  if(action==null||!action.startsWith(OPEN)||!Delivery.active(c))return null;
  for(StatusBarNotification s:c.getSystemService(NotificationManager.class).getActiveNotifications()){
   if(!ours(s))continue;
   Notification n=s.getNotification();String token=n.extras.getString(TOKEN);
   if(token!=null&&action.equals(OPEN+token)){
    String[] ids=keys(n);if(ids.length>0)return ids[ids.length-1];
   }
  }
  return null;
 }
 static synchronized void clear(Context c){
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  for(StatusBarNotification s:nm.getActiveNotifications())if(ours(s))nm.cancel(s.getTag(),ID);
 }
 static synchronized void remove(Context c,Collection<String> completed){
  if(completed.isEmpty())return;
  Set<String> done=new HashSet<>(completed);
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  for(StatusBarNotification s:nm.getActiveNotifications()){
   if(!ours(s))continue;
   Notification old=s.getNotification();String[] before=keys(old),left=Directory.subtract(before,done);
   if(left.length==before.length)continue;
   if(left.length==0){nm.cancel(s.getTag(),ID);continue;}
   Bundle b=new Bundle();b.putStringArray(KEYS,left);
   Notification updated=Notification.Builder.recoverBuilder(c,old).addExtras(b).setOnlyAlertOnce(true)
     .setContentText(left.length+" 条新短信").setNumber(left.length).build();
   nm.notify(s.getTag(),ID,updated);
  }
 }
 @Override public void onReceive(Context c,Intent event){
  String[] ids=event.getStringArrayExtra(KEYS);
  if(ids==null||ids.length==0||!Delivery.active(c)||!Codes.unlocked(c))return;
  PendingResult pending=goAsync();
  worker.execute(()->{
   try{
    ContentValues values=new ContentValues();values.put("read",1);values.put("seen",1);
    List<String> all=Arrays.asList(ids);
    for(int a=0;a<all.size();a+=80){
     if(!Delivery.active(c))return;
     List<String> part=all.subList(a,Math.min(a+80,all.size()));
     c.getContentResolver().update(Telephony.Sms.CONTENT_URI,values,Scope.where(part.size(),false),Scope.args(part));
    }
    remove(c,all);Delivery.changed(c);
   }catch(RuntimeException e){Delivery.notify(c,"标记失败，请检查默认短信设置",11);}
   finally{pending.finish();}
  });
 }
 public static final class Role extends BroadcastReceiver {
  @Override public void onReceive(Context c,Intent event){
   if(Telephony.Sms.Intents.ACTION_DEFAULT_SMS_PACKAGE_CHANGED.equals(event.getAction())&&!Delivery.active(c)){
    DailyAlarm.roleLost(c);c.getSystemService(NotificationManager.class).cancelAll();Delivery.changed(c);
   }
  }
 }
}
