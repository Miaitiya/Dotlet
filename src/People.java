package cn.oneuiplus.sms;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static cn.oneuiplus.sms.Home.F;
import static cn.oneuiplus.sms.Home.W;

final class People {
 static final int REQUEST=32;
 final Home h;
 Directory book=new Directory();
 Brands brands=new Brands(null);
 Map<Long,Bitmap> thumbs=Collections.emptyMap();
 boolean dirty=true;
 People(Home h){this.h=h;}
 static boolean allowed(Context c){return c.checkSelfPermission(Manifest.permission.READ_CONTACTS)==0;}
 static boolean enabled(Context c){return Delivery.prefs(c).getBoolean("people",false)&&allowed(c);}
 static String contactName(Context c,String n){
  if(!enabled(c)||Directory.digits(n).isEmpty())return null;
  List<String> aliases=new ArrayList<>();aliases.add(n);
  if(n.matches("[0-9]{5,15}")){aliases.add("+86"+n);aliases.add("0086"+n);}
  for(String alias:aliases){
   Uri uri=Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,Uri.encode(alias));
   try(Cursor rows=c.getContentResolver().query(uri,new String[]{ContactsContract.PhoneLookup.NUMBER,ContactsContract.PhoneLookup.DISPLAY_NAME},null,null,null)){
    while(rows!=null&&rows.moveToNext()){
     String name=rows.getString(1);
     if(n.equals(Directory.digits(rows.getString(0)))&&name!=null&&!name.trim().isEmpty())return name.trim();
    }
   }catch(RuntimeException ignored){}
  }
  return null;
 }
 static Directory read(Context c){
  Directory d=new Directory();
  if(!enabled(c))return d;
  try{
   Uri uri=Phone.CONTENT_URI;
   try(Cursor rows=c.getContentResolver().query(uri,new String[]{Phone.NUMBER,Phone.DISPLAY_NAME,Phone.PHOTO_ID},null,null,Phone.SORT_KEY_PRIMARY+" ASC")){
    while(rows!=null&&rows.moveToNext()){
     d.add(rows.getString(0),rows.getString(1),rows.getLong(2));
    }
   }
  }catch(RuntimeException e){return new Directory();}
  return d;
 }
 static Map<Long,Bitmap> photos(Context c,Directory d,List<Home.Msg> rows){
  Map<Long,Bitmap> out=new HashMap<>();
  if(!enabled(c))return out;
  for(Home.Msg m:rows){
   if(out.size()>=64)break;
   Directory.Entry e=d.byNumber.get(m.n);
   if(e==null||e.photo<=0||out.containsKey(e.photo))continue;
   out.put(e.photo,null);
   Uri uri=ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI,e.photo);
   try(Cursor cur=c.getContentResolver().query(uri,new String[]{ContactsContract.CommonDataKinds.Photo.PHOTO},null,null,null)){
    if(cur!=null&&cur.moveToFirst()){
     byte[] data=cur.getBlob(0);
     if(data==null||data.length>1024*1024)continue;
     BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
     BitmapFactory.decodeByteArray(data,0,data.length,opt);opt.inSampleSize=1;
     while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>160)opt.inSampleSize*=2;
     opt.inJustDecodeBounds=false;out.put(e.photo,BitmapFactory.decodeByteArray(data,0,data.length,opt));
    }
   }catch(RuntimeException ignored){}
  }
  return out;
 }
 BrandIndex.Entry brand(String n){
  return brands.index==null?null:brands.index.lookup(n,book.byNumber.containsKey(n));
 }
 String name(String n){
  Directory.Entry e=book.byNumber.get(n);
  if(e!=null)return e.name;
  BrandIndex.Entry company=brand(n);
  return company==null?n:company.name;
 }
 View icon(String n,View fallback){
  Directory.Entry e=book.byNumber.get(n);
  Bitmap b=e==null?null:thumbs.get(e.photo);
  BrandIndex.Entry company=brand(n);
  if(company!=null)b=brands.photos.get(company.id);
  if(b==null)return fallback;
  ImageView avatar=new ImageView(h);android.graphics.drawable.GradientDrawable bg=h.shape(0xffffffff,32);
  bg.setStroke(1,0x18000000);avatar.setBackground(bg);
  avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);avatar.setClipToOutline(true);avatar.setImageBitmap(b);
  avatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return avatar;
 }
 void use(boolean on){
  if(on&&!allowed(h)){
   if(h.pref.getBoolean("askedContacts",false)&&!h.shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)){
    h.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+h.getPackageName())));
    h.toast("允许通讯录权限后，返回设置开启联系人");return;
   }
   h.edit().putBoolean("askedContacts",true).apply();h.requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},REQUEST);return;
  }
  h.edit().putBoolean("people",on).apply();dirty=true;
  if(!on){book=new Directory();thumbs=Collections.emptyMap();Alerts.clear(h);}
  h.load();h.toast(on?"已开启本机联系人":"已关闭联系人显示");
 }
 void options(LinearLayout panel,AlertDialog dialog){
  panel.addView(h.txt("通讯录与通知",15,h.ACCENT,true));
  if(!h.demo){
   Switch sw=new Switch(h);sw.setText("显示联系人姓名和头像");sw.setChecked(enabled(h));sw.setTextColor(h.INK);
   panel.addView(sw,F,h.d(44));
   panel.addView(h.txt("开启后读取本机通讯录，用于显示姓名、头像、按姓名搜索和选择号码。不会上传，不影响拦截规则。",13,h.SUB,false));
   sw.setOnCheckedChangeListener((b,on)->{dialog.dismiss();use(on);});
  }else panel.addView(h.txt("演示使用虚构联系人。设为默认短信应用后可选择读取本机通讯录。",13,h.SUB,false));
  Switch labels=new Switch(h);labels.setEnabled(Bundled.directory);labels.setText(Bundled.directory?"显示企业名称和头像":"未附带企业黄页");labels.setChecked(Brands.enabled(h));labels.setTextColor(h.INK);
  panel.addView(labels,F,h.d(44));
  panel.addView(h.txt("按完整号码匹配离线黄页，已开启的本机联系人优先。无需通讯录权限，不写入联系人。匹配结果不能证明发件人身份。",13,h.SUB,false));
  labels.setOnCheckedChangeListener((b,on)->{
   h.edit().putBoolean(Brands.SETTING,on).apply();
   if(!on)Alerts.clear(h);
   h.load();
  });
  Preview.options(h,panel);
 }
 void compose(){
  LinearLayout panel=h.col();h.pad(panel,20,12);
  boolean names=h.demo||enabled(h);
  EditText number=h.input(names?"联系人姓名或号码":"收件人号码");number.setSingleLine(true);
  if(!names)number.setInputType(InputType.TYPE_CLASS_PHONE);
  panel.addView(number,F,W);h.gap(panel,8);
  ScrollView scroll=new ScrollView(h);LinearLayout list=h.col();scroll.addView(list);panel.addView(scroll,F,W);
  AlertDialog d=new AlertDialog.Builder(h).setTitle("新建短信").setView(panel).setNegativeButton("取消",null).setPositiveButton("下一步",null).create();
  Runnable refresh=()->{
   list.removeAllViews();
   if(!names){
    list.addView(h.button("开启联系人选择",h.ACCENT,h.FIELD,()->{d.dismiss();h.mode();}),F,W);return;
   }
   for(Directory.Entry e:book.find(number.getText().toString(),20)){
    LinearLayout line=h.row();h.pad(line,8,10);
    TextView letter=h.txt(Directory.initial(e.name),16,h.ACCENT,true);
    letter.setGravity(Gravity.CENTER);letter.setBackground(h.shape(h.TINT,22));
    line.addView(icon(e.number,letter),h.d(38),h.d(38));h.gap(line,12);
    LinearLayout t=h.col();t.addView(h.one(e.name,16,h.INK,true));t.addView(h.one(e.number,14,h.SUB,false));h.flex(line,t);
    line.setOnClickListener(v->{d.dismiss();h.startCompose(e.number);});list.addView(line,F,W);
   }
   if(list.getChildCount()==0)list.addView(h.txt("没有匹配的联系人，也可以直接输入号码。",14,h.SUB,false));
   scroll.scrollTo(0,0);
  };
  number.addTextChangedListener(new TextWatcher(){
   public void onTextChanged(CharSequence s,int a,int b,int c){refresh.run();}
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void afterTextChanged(Editable e){}
  });
  refresh.run();d.show();
  d.getButton(-1).setOnClickListener(v->{
   String raw=Directory.digits(number.getText().toString());
   if(raw.isEmpty()){number.setError("请点选联系人或输入完整号码");return;}
   d.dismiss();h.startCompose(raw);
  });
 }
}
