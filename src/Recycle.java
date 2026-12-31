package cn.oneuiplus.sms;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.provider.Telephony;
import java.util.*;
import cn.oneuiplus.sms.Home.Msg;

final class Recycle {
 final Home h;
 boolean open;
 Recycle(Home home){h=home;}
 void show(){
  h.mail.reset();h.box=false;h.ops.archive=false;h.search="";open=true;h.stayList();
 }
 void accept(List<Msg> rows){
  ArrayList<Msg> snapshot=new ArrayList<>();
  for(Msg m:rows)if(!m.trash&&Features.trashable(m.type,m.locked))snapshot.add(m);
  if(snapshot.isEmpty()){h.toast("锁定或发送中的短信无法移入回收站");return;}
  boolean demo=h.demo;
  new AlertDialog.Builder(h).setTitle("移入回收站？").setMessage("所选 "+snapshot.size()+" 条消息及其附件会在 Dotlet 中隐藏，可随时恢复。系统短信库保留原文，其他短信应用仍可看到。不会自动清空。")
   .setNegativeButton("取消",null).setPositiveButton("移入",(d,i)->{
    if(h.demo!=demo||open)return;
    change(snapshot,true);
   }).show();
 }
 void change(List<Msg> rows,boolean on){
  SharedPreferences.Editor e=h.edit();long now=System.currentTimeMillis();int count=0;
  for(Msg m:rows)if(m.trash!=on&&(!on||(!m.locked&&!h.pref.contains(Marks.lock(m.id))))){
   if(on)e.putLong(Features.binKey(m.id),now);
   else{
    e.remove(Features.binKey(m.id));
    if(m.mms==null&&m.type==1&&!Features.code(m.body).isEmpty())e.putBoolean(Features.keepKey(m.id),true);
   }
   m.trash=on;count++;
   if(on)Codes.dismiss(h,m.id);
  }
  e.apply();
  if(on&&!h.demo){List<String> hidden=new ArrayList<>();for(Msg m:rows)if(m.mms!=null)MmsStore.cancel(h,m.mms);else hidden.add(m.id);Alerts.remove(h,hidden);}
  h.ops.clear();h.load();
  h.toast(on?"已移入回收站 · "+count+" 条":"已按当前分类恢复 · "+count+" 条");
 }
 void empty(){
  List<Msg> rows=new ArrayList<>();
  for(List<Msg> group:h.groups.values())rows.addAll(group);
  if(rows.isEmpty()){h.toast("没有可删除的短信");return;}
  h.ops.confirm(rows);
 }
 // Fetch older soft-deleted and AI-blocked rows by ID, even when they fall outside the main page.
 void older(List<Msg> out,Rules rules,String[] projection){
  Set<String> wanted=new HashSet<>();
  for(String key:h.pref.getAll().keySet()){
   if(!key.startsWith("recycle:")&&!key.startsWith("aiBox:"))continue;
   String id=key.substring(key.indexOf(':')+1);
   if(id.matches("[0-9]+_[0-9]+"))wanted.add(id);
  }
  for(Msg m:out)wanted.remove(m.id);
  List<String> ids=new ArrayList<>(wanted);
  for(int start=0;start<ids.size();start+=80){
   List<String> chunk=ids.subList(start,Math.min(start+80,ids.size()));
   String query=String.join(" OR ",Collections.nCopies(chunk.size(),"(_id=? AND date=?)"));
   try(Cursor c=h.getContentResolver().query(Telephony.Sms.CONTENT_URI,projection,query,Scope.args(chunk),"date DESC")){
    while(c!=null&&c.moveToNext()){
     Msg m=h.fromRow(c,rules);if(m!=null&&(m.trash||m.aiBlock!=AiMode.Block.NONE))out.add(m);
    }
   }
  }
  if(!ids.isEmpty())out.sort((a,b)->Long.compare(b.date,a.date));
 }
}
