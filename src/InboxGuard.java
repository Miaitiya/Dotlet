package cn.oneuiplus.sms;

import android.app.NotificationManager;
import android.app.job.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.Telephony;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

/** Only incoming SMS. Never resubmit an outgoing text when recovering a write. */
public final class InboxGuard extends JobService {
 static final int JOB=705, NOTICE=705;
 static final ExecutorService repair=Executors.newSingleThreadExecutor();
 static final Uri INBOX=Telephony.Sms.Inbox.CONTENT_URI;
 static final String[] COLUMNS={"address","body","date","date_sent","sub_id","read","seen"};
 interface Sink { Uri insert(ContentValues values); }
 static File folder(Context c){return new File(c.getNoBackupFilesDir(),"pending-inbox");}
 static File[] files(Context c){
  File dir=folder(c);
  if(!dir.exists())return new File[0];
  File[] list=dir.listFiles((d,n)->n.endsWith(".pending"));
  if(list==null)throw new IllegalStateException();
  return list;
 }
 static synchronized int count(Context c){
  try{return files(c).length;}catch(RuntimeException ex){return -1;}
 }
 static AtomicFile save(Context c,ContentValues v)throws Exception{
  File dir=folder(c);
  if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
  AtomicFile f=new AtomicFile(new File(dir,UUID.randomUUID()+".pending"));
  JSONObject json=new JSONObject();
  for(String k:COLUMNS)if(v.containsKey(k))json.put(k,v.get(k));
  FileOutputStream out=f.startWrite();
  try{out.write(json.toString().getBytes(StandardCharsets.UTF_8));f.finishWrite(out);}
  catch(Exception ex){f.failWrite(out);throw ex;}
  if(!f.getBaseFile().isFile())throw new IOException();
  return f;
 }
 static ContentValues open(AtomicFile f)throws Exception{
  JSONObject json=new JSONObject(new String(f.readFully(),StandardCharsets.UTF_8));
  ContentValues v=new ContentValues();
  for(String k:new String[]{"address","body"})v.put(k,json.getString(k));
  for(String k:new String[]{"date","date_sent"})v.put(k,json.getLong(k));
  for(String k:new String[]{"read","seen","sub_id"})if(json.has(k))v.put(k,json.getInt(k));
  return v;
 }
 static boolean alreadyStored(Context c,ContentValues v){
  // A provider may commit before the caller gets its result. Only reconcile this exact arrival.
  try(Cursor r=c.getContentResolver().query(INBOX,new String[]{"address","body","sub_id","date_sent"},
     "date=?",new String[]{v.getAsString("date")},null)){
   if(r==null)throw new IllegalStateException();
   while(r.moveToNext()){
    if(Objects.equals(r.getString(0),v.getAsString("address"))&&Objects.equals(r.getString(1),v.getAsString("body"))
      &&(!v.containsKey("sub_id")||r.getInt(2)==v.getAsInteger("sub_id"))
      &&r.getLong(3)==v.getAsLong("date_sent"))return true;
   }
   return false;
  }
 }
 static void notice(Context c,String msg){
  try{Delivery.notify(c,msg,NOTICE);}catch(RuntimeException ignored){}
 }
 static void schedule(Context c){
  try{
   JobScheduler jobs=c.getSystemService(JobScheduler.class);
   if(jobs.getPendingJob(JOB)==null)jobs.schedule(new JobInfo.Builder(JOB,new ComponentName(c,InboxGuard.class))
     .setMinimumLatency(30000).setBackoffCriteria(60000,JobInfo.BACKOFF_POLICY_EXPONENTIAL).setPersisted(true).build());
  }catch(RuntimeException ignored){}
 }
 static synchronized Uri store(Context c,ContentValues v,Sink sink){
  AtomicFile temp=null;
  try{temp=save(c,v);}catch(Exception ignored){} // Storage pressure must not block the provider.
  Uri row;
  try{
   row=sink.insert(v);
   if(row==null)throw new IllegalStateException();
  }catch(RuntimeException ex){
   if(temp!=null){
    schedule(c);notice(c,"有来信待保存，稍后自动重试。可在设置中检查短信服务。");
   }else notice(c,"来信写入和临时保存均失败，请检查存储空间与权限。");
   return null;
  }
  if(temp!=null)temp.delete();
  return row;
 }
 static synchronized int restore(Context c,Sink sink){
  if(!Delivery.active(c))return count(c);
  int restored=0,attempts=0;
  File[] entries;
  try{entries=files(c);}catch(RuntimeException e){return -1;}
  Arrays.sort(entries,Comparator.comparingLong(File::lastModified));
  for(File file:entries){
   if(++attempts>25||!Delivery.active(c))break;
   try{
    AtomicFile temp=new AtomicFile(file);
    ContentValues v=open(temp);
    if(!alreadyStored(c,v)){
     if(!Delivery.active(c)||sink.insert(v)==null)continue;
     restored++;
    }
    temp.delete();
   }catch(Exception ignored){} // Retain if the query result is uncertain.
  }
  int left=count(c);
  if(left==0&&entries.length>0)c.getSystemService(NotificationManager.class).cancel(NOTICE);
  if(restored>0){
   Delivery.changed(c);
   notice(c,"已补存 "+restored+" 条短信，请查看收信箱或拦截箱"+(left>0?"，还有 "+left+" 条待保存":""));
  }
  return left;
 }
 static void retry(Context context,Runnable done){
  Context c=context.getApplicationContext();
  repair.execute(()->{
   try{
    if(Delivery.active(c)&&restore(c,v->c.getContentResolver().insert(INBOX,v))!=0)schedule(c);
   }finally{if(done!=null)done.run();}
  });
 }
 @Override public boolean onStartJob(JobParameters p){
  repair.execute(()->{
   boolean repeat=true;
   try{repeat=Delivery.active(this)&&restore(this,v->getContentResolver().insert(INBOX,v))!=0;}
   finally{jobFinished(p,repeat);}
  });return true;
 }
 @Override public boolean onStopJob(JobParameters p){return true;}
}
