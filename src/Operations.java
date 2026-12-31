package cn.oneuiplus.sms;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.provider.Telephony;
import java.util.*;
import cn.oneuiplus.sms.Home.Msg;

// Contextual operations use a snapshot of message IDs. New arrivals are never
// included in a destructive confirmation that was already on screen.
final class Operations {
 final Home h;
 final LinkedHashSet<String> chosen=new LinkedHashSet<>();
 boolean archive;
 Operations(Home home){h=home;}
 String key(String action,String n){return Scope.key(h.demo,action,n);}
 boolean pinned(String n){return h.pref.getBoolean(key("pin",n),false);}
 boolean archived(String n){return h.pref.getBoolean(key("archive",n),false);}
 boolean muted(String n){return h.pref.getLong(key("mute",n),0)>System.currentTimeMillis();}
 boolean selecting(){return !chosen.isEmpty();}
 void toggle(String n){
  h.remember();h.detail=false;h.current="";Scope.toggle(chosen,n);h.draw();
 }
 void clear(){chosen.clear();h.stayList();}
 List<Msg> picked(){
  List<Msg> out=new ArrayList<>();
  for(String n:chosen)if(h.groups.containsKey(n))out.addAll(h.groups.get(n));
  return out;
 }
 void flag(Set<String> numbers,String field,boolean on,String label){
  SharedPreferences.Editor e=h.edit();
  for(String n:numbers){
   if(on)e.putBoolean(key(field,n),true);else e.remove(key(field,n));
  }
  e.apply();
  if(selecting()||"archive".equals(field))clear();else h.draw();
  h.toast(label);
 }
 void mute(Set<String> numbers,long hours){
  SharedPreferences.Editor e=h.edit();
  for(String n:numbers){
   if(hours==0)e.remove(key("mute",n));
   else e.putLong(key("mute",n),hours<0?Long.MAX_VALUE:System.currentTimeMillis()+hours*3600000L);
  }
  e.apply();if(selecting())clear();else h.draw();h.toast(hours==0?"已恢复通知":"已静音，短信仍会收到");
 }
 void silence(Set<String> numbers){
  boolean demo=h.demo;
  new AlertDialog.Builder(h).setTitle("暂停会话通知").setItems(new String[]{"1 小时","8 小时","24 小时","直到手动恢复","恢复通知"},
   (dlg,i)->{if(demo==h.demo)mute(numbers,new long[]{1,8,24,-1,0}[i]);}).setNegativeButton("取消",null).show();
 }
 void move(List<Msg> items,boolean junk){
  SharedPreferences.Editor e=h.edit();int count=0;
  for(Msg m:items)if(m.type==1){
   e.putBoolean("box:"+m.id,junk).remove(AiMode.key(m.id));m.aiBlock=AiMode.Block.NONE;m.junk=junk;count++;
   if(!junk)e.remove(key("archive",m.n));
  }
  if(count==0){h.toast("没有可移动的来信");return;}
  e.apply();if(!junk)archive=false;
  if(junk&&!h.demo){List<String> hidden=new ArrayList<>();for(Msg m:items)if(m.type==1){if(m.mms!=null){MmsStore.cancel(h,m.mms);continue;}hidden.add(m.id);Codes.dismiss(h,m.id);}Alerts.remove(h,hidden);}
  clear();h.toast((junk?"已移入拦截箱 · ":"已恢复到收信箱 · ")+count+" 条");
 }
 void all(){
  boolean global=h.mail.current()==Mailboxes.INBOX&&!h.topics.active()&&h.search.isEmpty();
  List<Msg> rows=new ArrayList<>();
  if(global)rows.addAll(h.messages);else for(List<Msg> g:h.groups.values())rows.addAll(g);
  write(rows,true,false,global,false);
 }
 void markUnread(List<Msg> messages){
  Set<String> seen=new HashSet<>();
  List<Msg> rows=new ArrayList<>();
  for(Msg m:messages)if(m.type==1&&seen.add(m.n))rows.add(m);
  write(rows,false,false,false,false);
 }
 void confirm(List<Msg> items){
  if(!h.bin.open){h.bin.accept(items);return;}
  ArrayList<Msg> snapshot=new ArrayList<>();
  for(Msg m:items)if(m.trash&&h.pref.contains(Features.binKey(m.id))&&Features.trashable(m.type,m.locked))snapshot.add(m);
  if(snapshot.isEmpty()){h.toast("没有可永久删除的短信");return;}
  boolean preview=h.demo;
  String note=preview?"仅移除所选演示短信。":"将从系统消息库永久删除这 "+snapshot.size()+" 条消息及其附件，无法撤销。其他短信应用也将无法查看。";
  new AlertDialog.Builder(h).setTitle("永久删除 "+snapshot.size()+" 条消息？")
    .setMessage(note+"\n\n仅处理当前列表中选中的内容，跳过锁定或发送中的短信。")
    .setNegativeButton("取消",null).setPositiveButton("删除",(d,i)->{
     if(preview==h.demo&&h.bin.open)write(snapshot,false,true,false,false);
    }).show().getButton(-1).setTextColor(h.RED);
 }
 private void dismissNotification(){
  // Don't clear the shared alert if a different unseen SMS still needs it.
  try(Cursor c=h.getContentResolver().query(Telephony.Sms.CONTENT_URI,new String[]{"_id"},"type=1 AND read=0 AND seen=0",null,null)){
   if(c!=null&&!c.moveToFirst())h.getSystemService(NotificationManager.class).cancel(10);
  }catch(RuntimeException ignored){}
 }
 private int update(List<String> ids,boolean read,boolean delete,boolean all){
  ContentResolver r=h.getContentResolver();
  ContentValues v=new ContentValues();v.put("read",read?1:0);v.put("seen",1);
  if(!Delivery.active(h))throw new SecurityException();
  if(all)return r.update(Telephony.Sms.CONTENT_URI,v,"type=1 AND read=0",null);
  int total=0;
  for(int from=0;from<ids.size();from+=80){
   List<String> batch=ids.subList(from,Math.min(from+80,ids.size()));
   String where=Scope.where(batch.size(),delete);
   String[] args=Scope.args(batch);
   total+=delete?r.delete(Telephony.Sms.CONTENT_URI,where,args):r.update(Telephony.Sms.CONTENT_URI,v,where,args);
  }
  return total;
 }
 void write(List<Msg> items,boolean read,boolean delete,boolean all,boolean auto){
  ArrayList<String> ids=new ArrayList<>();ArrayList<Msg> media=new ArrayList<>();
  SharedPreferences.Editor e=h.edit();
  for(Msg m:items){
   if(!delete&&(m.type!=1||m.unread!=read))continue;
   if(m.mms!=null){media.add(m);if(!delete){m.unread=!read;m.mms.read=read;}continue;}
   ids.add(m.id);
   if(h.demo){
    if(delete)e.putBoolean("removed:"+m.id,true);
    else e.putBoolean("read:"+m.id,read);
   }
   if(!delete)m.unread=!read;
  }
  if(delete&&h.demo)for(String id:ids)e.remove(Features.binKey(id)).remove(Features.keepKey(id)).remove(Topics.key(id)).remove(Marks.star(id)).remove(Marks.lock(id));
  int expected=ids.size()+media.size();
  if(auto&&expected==0)return;
  if(!auto&&!all&&expected==0){
   clear();h.toast(read?"没有未读短信":"没有可标为未读的短信");return;
  }
  if(!auto){chosen.clear();h.remember();h.detail=false;h.current="";}
  String label=delete?"已删除":read?"已标为已读":"已标为未读";
  if(h.demo){
   e.apply();
   if(!auto){h.toast(label+" · "+ids.size()+" 条");h.load();}
   return;
  }
  h.io.execute(()->{
   int count=0;boolean failed=false;
   try{
    count=update(ids,read,delete,all);
    if(all||!media.isEmpty())count+=MmsStore.change(h,media,read,delete,all);
    if(delete&&count==expected){
     SharedPreferences.Editor cleanup=h.edit();
     for(String id:ids)cleanup.remove(Features.keepKey(id)).remove(Topics.key(id)).remove(Marks.star(id)).remove(Marks.lock(id)).remove(Features.binKey(id)).remove("box:"+id).remove(AiMode.key(id)).remove("error:"+id).remove("retried:"+id);
     for(Msg m:media)cleanup.remove(Topics.key(m.id)).remove(Marks.star(m.id)).remove(Marks.lock(m.id)).remove(Features.binKey(m.id)).remove("box:"+m.id);
     cleanup.apply();
    }
    if(delete||read){
     String key=h.pref.getString("codeKey","");
     if(all||ids.contains(key))Codes.dismiss(h,key);
     if(all)Alerts.clear(h);else Alerts.remove(h,ids);
     dismissNotification();
    }
   }catch(RuntimeException ex){failed=true;}
   final boolean error=failed;final int changed=count;
   h.runOnUiThread(()->{
    if(h.isDestroyed()||h.isFinishing())return;
    if(error)h.toast("操作未完成，请检查默认短信应用和权限");
    else if(!auto)h.toast(delete&&changed!=expected?"已删除 "+changed+" 条，其余已跳过":label+" · "+changed+" 条");
    if(!auto||error||changed!=expected){
     if(auto)h.detail=false;
     h.load();
    }
   });
  });
 }
}
