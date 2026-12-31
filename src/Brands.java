package cn.oneuiplus.sms;

import android.content.Context;
import android.graphics.*;
import android.util.LruCache;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Brands {
 static final String SETTING="brandDirectory";
 static boolean enabled(Context c){return Bundled.directory && Delivery.prefs(c).getBoolean(SETTING,true);}
 private static BrandIndex data;
 private static final LruCache<String,Bitmap> cache=new LruCache<>(64);
 // Both callers run on worker threads. Never keep the Activity or the SMS text.
 static synchronized BrandIndex index(Context c){
  if(data==null){
   try(InputStream in=c.getAssets().open("brands.tsv")){
    data=BrandIndex.parse(new InputStreamReader(in,StandardCharsets.UTF_8));
   }catch(IOException ex){data=new BrandIndex();}
  }
  return data;
 }
 static Bitmap photo(Context c,BrandIndex.Entry brand){
  Bitmap b=cache.get(brand.id);
  if(b!=null)return b;
  try(InputStream in=c.getAssets().open("brands/"+brand.id+".png")){
   BitmapFactory.Options opt=new BitmapFactory.Options();
   opt.inJustDecodeBounds=true;
   in.mark(128*1024);
   BitmapFactory.decodeStream(in,null,opt);
   if(opt.outWidth<=0||opt.outHeight<=0)return null;
   in.reset();
   opt.inJustDecodeBounds=false;opt.inSampleSize=1;
   while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>160)opt.inSampleSize*=2;
   b=BitmapFactory.decodeStream(in,null,opt);
   if(b!=null)cache.put(brand.id,b);
   return b;
  }catch(IOException|RuntimeException ex){return null;}
 }
 final BrandIndex index;
 final Map<String,Bitmap> photos=new HashMap<>();
 Brands(BrandIndex index){this.index=index;}
 static Brands load(Context c,Directory contacts,List<Home.Msg> messages,String current){
  if(!enabled(c))return new Brands(null);
  Brands b=new Brands(index(c));
  b.add(c,contacts,current);
  for(Home.Msg m:messages)b.add(c,contacts,m.n);
  return b;
 }
 private void add(Context c,Directory d,String n){
  BrandIndex.Entry brand=index.lookup(n,d.byNumber.containsKey(n));
  if(brand!=null&&!photos.containsKey(brand.id))photos.put(brand.id,photo(c,brand));
 }
}
