package cn.oneuiplus.sms;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import cn.oneuiplus.codec.pdu.*;
import static cn.oneuiplus.sms.MmsStore.*;
import static cn.oneuiplus.sms.Home.*;
import static java.nio.charset.StandardCharsets.*;

final class MmsCompose {
 static final int PICK=371, SAVE=372;
 final Home h;
 String target="",caption="";
 Uri saving,photo;
 int sim=-1;
 AlertDialog dialog;
 boolean preparing;
 MmsCompose(Home home){h=home;}
 static PduPart part(String type,String name,byte[] bytes){
  PduPart p=new PduPart();p.setContentType(type.getBytes(US_ASCII));p.setContentLocation(name.getBytes(US_ASCII));
  p.setContentId(name.getBytes(US_ASCII));p.setName(name.getBytes(US_ASCII));
  if(type.startsWith("text/"))p.setCharset(106);
  p.setData(bytes);return p;
 }
 static SendReq build(String number,String message,byte[] picture){
  if(!number.matches("[+]?[0-9]{3,15}")||picture==null||picture.length==0)throw new IllegalArgumentException();
  SendReq req=new SendReq();req.setTo(new EncodedStringValue[]{new EncodedStringValue(number)});
  req.setDate(System.currentTimeMillis()/1000);
  PduBody body=new PduBody();
  String smil="<smil><head><layout><root-layout width=\"640\" height=\"640\"/>"+
   "<region id=\"Image\" width=\"640\" height=\"480\"/><region id=\"Text\" top=\"480\" height=\"160\" width=\"640\"/>"+
   "</layout></head><body><par dur=\"8000ms\"><img src=\"photo.jpg\" region=\"Image\"/>"+
   (message.isEmpty()?"":"<text src=\"note.txt\" region=\"Text\"/>")+"</par></body></smil>";
  body.addPart(part("application/smil","slides.smil",smil.getBytes(UTF_8)));
  body.addPart(part("image/jpeg","photo.jpg",picture));
  if(!message.isEmpty())body.addPart(part("text/plain","note.txt",message.getBytes(UTF_8)));
  req.setBody(body);return req;
 }
 static Bitmap decode(Context c,Uri source,int edge)throws IOException{
  return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(),source),(d,info,s)->{
   int w=info.getSize().getWidth(),height=info.getSize().getHeight();
   if(w<=0||height<=0||w>32768||height>32768)throw new IllegalArgumentException();
   double scale=Math.min(1.0,edge/(double)Math.max(w,height));
   d.setTargetSize(Math.max(1,(int)(w*scale)),Math.max(1,(int)(height*scale)));
   d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
  });
 }
 static byte[] jpeg(Bitmap image,int limit)throws IOException{
  Bitmap b=image;
  for(int k=0;k<6;k++){
   for(int quality:new int[]{88,70,52}){
    ByteArrayOutputStream buf=new ByteArrayOutputStream();
    if(b.compress(Bitmap.CompressFormat.JPEG,quality,buf)&&buf.size()<=limit)return buf.toByteArray();
   }
   b=Bitmap.createScaledBitmap(b,Math.max(1,b.getWidth()*3/4),Math.max(1,b.getHeight()*3/4),true);
  }
  throw new IOException();
 }
 void backup(Bundle b){
  b.putString("mediaTarget",target);b.putString("mediaCaption",caption);b.putInt("mediaSim",sim);
  if(saving!=null)b.putString("mediaSave",saving.toString());
 }
 void restore(Bundle b){
  target=b.getString("mediaTarget","");caption=b.getString("mediaCaption","");sim=b.getInt("mediaSim",-1);
  if(b.containsKey("mediaSave"))saving=Uri.parse(b.getString("mediaSave"));
 }
 void begin(String n){
  if(!Delivery.active(h)){h.toast("请先设为默认短信应用");return;}
  target=n;caption="";photo=null;h.cards.refresh();sim=h.cards.route(n);form();
 }
 void form(){
  if(dialog!=null&&dialog.isShowing())dialog.dismiss();
  LinearLayout page=h.col();h.pad(page,20,16);
  EditText to=h.input("收件人号码");to.setText(target);to.setSingleLine();to.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
  page.addView(to,F,W);h.gap(page,10);
  EditText body=h.input("添加文字（可选）");body.setText(caption);body.setMaxLines(4);body.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1500)});
  page.addView(body,F,W);h.gap(page,12);
  LinkedHashMap<Integer,String> labels=Cards.active(h);
  ArrayList<Integer> ids=new ArrayList<>(labels.keySet());
  TextView pick=h.button(labels.containsKey(sim)?labels.get(sim):"选择发送卡",h.ACCENT,h.TINT,()->{});
  pick.setOnClickListener(v->{
   if(ids.isEmpty()){h.toast("未检测到发送卡，请检查 SIM 权限");return;}
   new AlertDialog.Builder(h).setTitle("选择发送卡").setItems(labels.values().toArray(new String[0]),(d,i)->{
    sim=ids.get(i);pick.setText(labels.get(sim));
   }).show();
  });
  page.addView(pick,F,W);h.gap(page,10);
  if(photo!=null){
   ImageView preview=new ImageView(h);preview.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
   page.addView(preview,F,h.d(140));h.gap(page,10);Uri image=photo;
   io.execute(()->{try{Bitmap b=decode(h,image,640);h.runOnUiThread(()->preview.setImageBitmap(b));}
    catch(Exception e){h.runOnUiThread(()->h.toast("无法读取图片，请重新选择"));}});
  }
  page.addView(h.button(photo==null?"选择图片":"更换图片",h.ACCENT,h.FIELD,()->{
   target=to.getText().toString();caption=body.getText().toString();
   try{h.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),PICK);}
   catch(RuntimeException e){h.toast("未找到系统文件选择器");}
  }),F,W);
  h.gap(page,12);page.addView(h.txt("图片会压缩为静态 JPEG。发送前会再次确认号码、大小和费用提示。",13,h.SUB,false));
  ScrollView wrap=new ScrollView(h);wrap.addView(page);
  dialog=new AlertDialog.Builder(h).setTitle("新建图片彩信").setView(wrap).setNegativeButton("取消",null).setPositiveButton("下一步",null).show();
  AlertDialog form=dialog;
  form.getButton(-1).setOnClickListener(v->{
   if(preparing)return;
   target=Rules.address(to.getText().toString());caption=body.getText().toString();
   if(!target.matches("[+]?[0-9]{3,15}")){h.toast("请输入一个有效号码");return;}
   if(!labels.containsKey(sim)){h.toast("请选择发送卡");return;}
   if(photo==null){h.toast("请先选择图片");return;}
   preparing=true;form.getButton(-1).setEnabled(false);
   String number=target,msg=caption,card=labels.get(sim);int chosen=sim;Uri image=photo;
   io.execute(()->{
    try{
     int max=MmsTransfer.limit(h,chosen);
     byte[] jpg=jpeg(decode(h,image,1600),max-msg.getBytes(UTF_8).length-4096);
     SendReq req=build(number,msg,jpg);byte[] pdu=new PduComposer(h,req).make();
     if(pdu==null||pdu.length>max)throw new IOException();
     h.runOnUiThread(()->{
      preparing=false;if(h.isDestroyed()||!form.isShowing())return;
      form.getButton(-1).setEnabled(true);
      new AlertDialog.Builder(h).setTitle("确认发送图片彩信？")
       .setMessage(number+"\n"+card+"\n"+((pdu.length+1023)/1024)+" KB  ·  1 张图片"+(msg.isEmpty()?"":"\n\n"+msg)+"\n\n运营商可能收取彩信费用。发送后无法撤回。")
       .setNegativeButton("返回修改",null).setPositiveButton("确认发送",(d,i)->{
        form.dismiss();photo=null;target="";caption="";
        io.execute(()->{
         try{MmsTransfer.submit(h,req,pdu,chosen);h.runOnUiThread(()->h.toast("已提交，请在彩信中查看发送结果"));}
         catch(Exception e){h.runOnUiThread(()->h.toast("彩信提交异常，请核对原卡和发送记录"));}
        });
       }).show();
     });
    }catch(Exception e){h.runOnUiThread(()->{preparing=false;if(form.isShowing()){form.getButton(-1).setEnabled(true);h.toast("图片无法处理或超过运营商限制");}});}
   });
  });
 }
 void save(Attachment f){
  saving=f.uri;
  try{h.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
   .setType(f.mime).putExtra(Intent.EXTRA_TITLE,f.name()),SAVE);}
  catch(RuntimeException e){saving=null;h.toast("未找到保存位置");}
 }
 void result(int req,Uri uri){
  if(!Delivery.active(h)||!"content".equals(uri.getScheme())||MmsFiles.AUTH.equals(uri.getAuthority()))return;
  if(req==PICK){photo=uri;form();}
  else if(req==SAVE&&saving!=null){
   Uri src=saving;saving=null;
   if("mms".equals(uri.getAuthority())||"sms".equals(uri.getAuthority()))return;
   io.execute(()->{
    try(InputStream in=h.getContentResolver().openInputStream(src);OutputStream out=h.getContentResolver().openOutputStream(uri,"wt")){
     byte[] buf=new byte[16384];int n;
     while((n=in.read(buf))!=-1)out.write(buf,0,n);
     out.flush();h.runOnUiThread(()->h.toast("附件已保存"));
    }catch(Exception e){h.runOnUiThread(()->h.toast("保存失败，请检查存储空间"));}
   });
  }
 }
}
