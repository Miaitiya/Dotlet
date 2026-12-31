package cn.oneuiplus.sms;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.database.Cursor;
import android.provider.Telephony;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.text.SimpleDateFormat;
import static cn.oneuiplus.sms.Home.*;

public final class Cleanup extends JobService {
 static final long DAY=86400000L;
 static final int JOB=704;
 static final String AUTO="cleanupEnabled";
 static final ExecutorService worker=Executors.newSingleThreadExecutor();
 static boolean protectedId(SharedPreferences p,String id,String number){
  return p.contains(Features.keepKey(id))||p.contains(Features.binKey(id))||p.contains(Marks.lock(id))||p.contains(Marks.star(id))
    ||p.contains("box:"+id)||p.contains(AiMode.key(id))||p.getBoolean(Scope.key(false,"archive",number),false)
    ||p.getBoolean(Scope.key(false,"pin",number),false);
 }
 static final class Match {
  final String id,n;
  final long time;
  Match(String id,String n,long t){this.id=id;this.n=n;time=t;}
 }
 static List<Match> find(Context c,Set<String> restrict){
  if(!Delivery.active(c))throw new IllegalStateException();
  long cutoff=System.currentTimeMillis()-7*DAY;
  SharedPreferences p=Delivery.prefs(c);Rules rules=Delivery.rules(c);
  List<Match> result=new ArrayList<>();
  try(Cursor cur=c.getContentResolver().query(Telephony.Sms.CONTENT_URI,
      new String[]{"_id","date","address","body"},"type=1 AND read=1 AND locked=0 AND date>0 AND date<?",
      new String[]{Long.toString(cutoff)},"date DESC, _id DESC")){
   if(cur==null)throw new IllegalStateException();
   while(cur.moveToNext()){
    if(Thread.currentThread().isInterrupted())throw new CancellationException();
    String id=cur.getString(0)+"_"+cur.getLong(1);
    if(restrict!=null&&!restrict.contains(id))continue;
    String raw=cur.getString(2),body=cur.getString(3);
    if(raw==null||body==null)continue;
    String n=Rules.address(raw);
    if(protectedId(p,id,n)||!Features.disposableCode(body))continue;
    if(!"验证".equals(rules.check(n,body).type))continue;
    result.add(new Match(id,n,cur.getLong(1)));
   }
  }
  return result;
 }
 // On the main thread, recheck user flags immediately before the single local update.
 static int move(Context c,List<Match> rows){
  if(!Delivery.active(c))return 0;
  Rules rules=Delivery.rules(c);SharedPreferences p=Delivery.prefs(c);
  SharedPreferences.Editor e=p.edit();
  long now=System.currentTimeMillis();int count=0;
  for(Match m:rows){
   if(protectedId(p,m.id,m.n)||rules.allow.contains(m.n)||rules.deny.contains(m.n))continue;
   e.putLong(Features.binKey(m.id),now);count++;
  }
  e.putLong("cleanupLast",now).putInt("cleanupCount",count).apply();
  if(count>0)Delivery.changed(c);
  return count;
 }
 static boolean active(Context c){return Delivery.prefs(c).getBoolean(AUTO,false);}
 static void arm(Context c){
  if(!active(c)||!Delivery.active(c))return;
  JobScheduler jobs=c.getSystemService(JobScheduler.class);
  if(jobs.getPendingJob(JOB)!=null)return;
  int result=jobs.schedule(new JobInfo.Builder(JOB,new ComponentName(c,Cleanup.class))
    .setPersisted(true).setPeriodic(DAY).build());
  if(result!=JobScheduler.RESULT_SUCCESS)throw new IllegalStateException();
 }
 static void disable(Context c){
  if(active(c))Delivery.prefs(c).edit().putBoolean(AUTO,false).apply();
  c.getSystemService(JobScheduler.class).cancel(JOB);
 }
 private Future<?> work;
 private JobParameters running;
 @Override public boolean onStartJob(JobParameters job){
  if(!active(this)||!Delivery.active(this))return false;
  running=job;
  work=worker.submit(()->{
   try{
    List<Match> rows=find(this,null);
    new android.os.Handler(getMainLooper()).post(()->{
     if(running!=job)return;
     try{if(active(this))move(this,rows);}
     finally{running=null;jobFinished(job,false);}
    });
   }catch(RuntimeException ex){
    new android.os.Handler(getMainLooper()).post(()->{if(running==job){running=null;jobFinished(job,false);}});
   }
  });
  return true;
 }
 @Override public boolean onStopJob(JobParameters job){
  running=null;if(work!=null)work.cancel(true);return false;
 }

 static void open(Home h){
  if(h.demo||!Delivery.active(h)){h.toast("成为默认短信应用后可清理真实验证码");return;}
  LinearLayout panel=h.col();h.pad(panel,20,10);
  AlertDialog dialog=new AlertDialog.Builder(h).setTitle("验证码清理").setView(panel)
    .setNegativeButton("关闭",null).create();
  TextView note=h.txt("只整理 7 天前已读、能明确提取数字验证码的来信。跳过收藏、锁定、置顶、归档、白名单、手动恢复和交易类等短信。只移入回收站，不永久删除。",14,h.SUB,false);
  note.setLineSpacing(h.d(3),1);panel.addView(note);
  long last=h.pref.getLong("cleanupLast",0);
  if(last>0){
   h.gap(panel,10);panel.addView(h.txt("上次检查 "+stamp(last)+" · 已移入 "+h.pref.getInt("cleanupCount",0)+" 条",13,h.ACCENT,false));
  }
  h.gap(panel,12);panel.addView(h.button("预览并手动清理",h.ACCENT,h.TINT,()->{dialog.dismiss();preview(h,false);}),F,W);
  h.gap(panel,8);
  panel.addView(h.button(active(h)?"自动清理已开启 · 点击关闭":"开启每日自动清理",h.ACCENT,h.FIELD,()->{
   dialog.dismiss();
   if(active(h)){disable(h);h.toast("自动清理已关闭");}else preview(h,true);
  }),F,W);
  dialog.show();
 }
 static String stamp(long t){return new SimpleDateFormat("yyyy/M/d HH:mm",Locale.CHINA).format(new Date(t));}
 static void preview(Home h,boolean auto){
  AlertDialog progress=new AlertDialog.Builder(h).setMessage("正在本机检查已读验证码…").setNegativeButton("取消",null).show();
  worker.execute(()->{
   try{
    List<Match> rows=find(h,null);
    h.runOnUiThread(()->{
     if(!progress.isShowing()||h.isDestroyed()||h.isFinishing())return;
     progress.dismiss();if(!Delivery.active(h))return;
     ScrollView wrap=new ScrollView(h);LinearLayout panel=h.col();wrap.addView(panel);h.pad(panel,20,12);
     String notice=auto?"开启后由系统每天安排一次检查，符合条件的短信自动移入回收站。可随时关闭。":"确认后移入回收站，仍可恢复。";
     panel.addView(h.txt(notice+" 以下仅显示日期和号码末四位。",14,h.SUB,false));
     Set<String> ids=new HashSet<>();
     for(Match m:rows){
      ids.add(m.id);if(ids.size()>40)continue;
      h.gap(panel,9);panel.addView(h.txt(stamp(m.time)+"   ·   …"+m.n.substring(Math.max(0,m.n.length()-4)),14,h.INK,false));
     }
     if(rows.size()>40)panel.addView(h.txt("另有 "+(rows.size()-40)+" 条",13,h.SUB,false));
     AlertDialog.Builder b=new AlertDialog.Builder(h).setTitle("符合条件 "+rows.size()+" 条").setView(wrap).setNegativeButton("取消",null);
     if(auto)b.setPositiveButton("确认开启",(d,i)->{
      if(!Delivery.active(h))return;
      try{h.edit().putBoolean(AUTO,true).apply();arm(h);h.toast("已开启，首次清理由系统安排");}
      catch(RuntimeException e){disable(h);h.toast("系统未能安排自动清理");}
     });
     else if(!rows.isEmpty())b.setPositiveButton("移入回收站",(d,i)->worker.execute(()->{
      try{
       List<Match> checked=find(h,ids);
       h.runOnUiThread(()->{
        if(h.isDestroyed()||!Delivery.active(h))return;
        int count=move(h,checked);h.toast("已移入回收站 · "+count+" 条");
       });
      }catch(RuntimeException e){h.runOnUiThread(()->h.toast("未能复核，请稍后再试"));}
     }));
     b.show();
    });
   }catch(RuntimeException ex){h.runOnUiThread(()->{if(!h.isDestroyed()){progress.dismiss();h.toast("暂时无法读取短信");}});}
  });
 }
}
