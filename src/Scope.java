package cn.oneuiplus.sms;
import java.util.*;

final class Scope {
 static String key(boolean demo,String action,String n){return (demo?"sample:":"sms:")+action+":"+n;}
 static boolean visible(boolean spam,boolean archived,boolean box,boolean archive){
  return spam?box:!box&&archived==archive;
 }
 static boolean canDelete(int type){return type==1||type==2||type==5;}
 static String where(int count,boolean delete){
  if(count<1||count>100)throw new IllegalArgumentException();
  String guard=delete?"type IN (1,2,5) AND locked=0":"type=1";
  return guard+" AND ("+String.join(" OR ",Collections.nCopies(count,"(_id=? AND date=?)"))+")";
 }
 static String[] args(List<String> batch){
  String[] out=new String[batch.size()*2];int i=0;
  for(String id:batch){
   if(!id.matches("[0-9]+_[0-9]+"))throw new IllegalArgumentException("Invalid SMS key");
   for(String part:id.split("_"))out[i++]=part;
  }
  return out;
 }
 static <T> void toggle(Set<T> chosen,T key){
  if(!chosen.remove(key))chosen.add(key);
 }
 static <T> boolean every(Collection<T> keys,java.util.function.Predicate<T> check){
  for(T k:keys)if(!check.test(k))return false;
  return !keys.isEmpty();
 }
}
