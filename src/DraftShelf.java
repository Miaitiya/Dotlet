package cn.oneuiplus.sms;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static cn.oneuiplus.sms.Home.*;

// Stored separately from routing rules. Never mix demo and real recipients.
final class DraftShelf {
 final Home h;
 DraftShelf(Home h){this.h=h;}
 private TextView shelf;
 private final Map<String,java.util.function.Consumer<String>> previews=new HashMap<>();
 void reset(){shelf=null;previews.clear();}
 void header(LinearLayout left){
  shelf=h.button("",h.ACCENT,h.SURFACE,this::show);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(F,W);
  lp.topMargin=h.d(6);left.addView(shelf,lp);
  count();
 }
 private void count(){
  if(shelf==null)return;
  int size=file(h.demo).getAll().size();
  shelf.setText("草稿箱  ·  "+size);
  shelf.setVisibility(size==0?View.GONE:View.VISIBLE);
 }
 void preview(LinearLayout info,String n,View normal){
  TextView pending=h.one("",14,h.ACCENT,false);
  info.addView(pending,F,W);
  java.util.function.Consumer<String> render=value->{
   normal.setVisibility(value.isEmpty()?View.VISIBLE:View.GONE);
   pending.setVisibility(value.isEmpty()?View.GONE:View.VISIBLE);
   pending.setText(value.isEmpty()?"":"草稿  ·  "+value);
  };
  previews.put(n,render);render.accept(get(n));
 }
 SharedPreferences file(boolean demo){
  return h.getSharedPreferences(demo?"demo_drafts":"sms_drafts",0);
 }
 String get(String n){return file(h.demo).getString(n,"");}
 void save(String n,String body){save(h.demo,n,body);}
 void save(boolean demo,String n,String body){
  if(!n.matches("[+]?[0-9]{3,15}"))return;
  SharedPreferences prefs=file(demo);
  String value=body;
  String old=prefs.getString(n,"");
  if(value.equals(old))return;
  SharedPreferences.Editor e=prefs.edit();
  if(value.isEmpty())e.remove(n);else e.putString(n,value);
  e.apply();
  if(h.demo==demo){
   if(old.isEmpty()!=value.isEmpty())count();
   java.util.function.Consumer<String> row=previews.get(n);
   if(row!=null)row.accept(value);
  }
 }
 void bind(EditText input,String n){
  final boolean demo=h.demo;
  input.setText(get(n));input.setSelection(input.length());
  input.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int at,int count,int after){}
   public void onTextChanged(CharSequence s,int at,int before,int count){}
   public void afterTextChanged(Editable text){
    if(h.draft==input&&h.demo==demo)save(demo,n,text.toString());
   }
  });
 }
 void show(){
  boolean demo=h.demo;
  List<String> numbers=new ArrayList<>(file(demo).getAll().keySet());
  if(numbers.isEmpty()){h.toast("暂无草稿");return;}
  Collections.sort(numbers);
  ScrollView scroll=new ScrollView(h);LinearLayout list=h.col();h.pad(list,16,10);scroll.addView(list);
  AlertDialog dialog=new AlertDialog.Builder(h).setTitle("本机草稿 · "+numbers.size()).setView(scroll)
   .setNegativeButton("关闭",null).create();
  for(String n:numbers){
   LinearLayout row=h.row();row.setBackground(h.shape(h.FIELD,17));h.pad(row,12,10);
   LinearLayout text=h.col();h.flex(row,text);
   String name=h.people.name(n);
   text.addView(h.one(name.equals(n)?n:name+"  ·  "+n,16,h.INK,true));
   h.gap(text,5);text.addView(h.one(get(n),14,h.SUB,false));
   row.setOnClickListener(v->{dialog.dismiss();if(h.demo==demo)h.startCompose(n);});
   row.addView(h.glow.icon(R.drawable.g_trash,"删除这份草稿",h.RED,0,()->{
    new AlertDialog.Builder(h).setTitle("删除给 "+n+" 的草稿？")
     .setMessage("仅清除草稿，已收发短信保留。").setNegativeButton("取消",null)
     .setPositiveButton("删除",(d,i)->{
       if(h.demo!=demo)return;
       save(n,"");
       if(n.equals(h.current)&&h.draft!=null)h.draft.setText("");
       dialog.dismiss();h.draw();
     }).show();
   }),h.d(44),h.d(44));
   list.addView(row,F,W);h.gap(list,8);
  }
  dialog.show();
 }
}
