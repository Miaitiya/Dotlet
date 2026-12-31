package cn.oneuiplus.sms;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.util.*;

public final class MmsFiles extends ContentProvider {
 static final String AUTH="cn.oneuiplus.sms.transfer";
 static Uri uri(String token){return Uri.parse("content://"+AUTH+"/"+token);}
 static File file(Context c,String id){
  if(id==null||!id.matches("[0-9a-f-]{36}"))throw new IllegalArgumentException();
  return new File(c.getNoBackupFilesDir(),"mms-"+id);
 }
 static String create(Context c,byte[] b)throws IOException{
  String token=UUID.randomUUID().toString();
  try(FileOutputStream f=new FileOutputStream(file(c,token))){if(b!=null)f.write(b);}
  return token;
 }
 static void drop(Context c,String id){
  c.revokeUriPermission(uri(id),Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION);
  file(c,id).delete();
 }
 public boolean onCreate(){return true;}
 @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  String id=uri.getLastPathSegment();
  if(!uri(id).equals(uri))throw new FileNotFoundException();
  File f=file(getContext(),id);
  if(!f.isFile())throw new FileNotFoundException();
  int flags;
  if(mode.equals("r"))flags=ParcelFileDescriptor.MODE_READ_ONLY;
  else if(mode.equals("w")||mode.equals("wt"))flags=ParcelFileDescriptor.MODE_WRITE_ONLY|ParcelFileDescriptor.MODE_TRUNCATE;
  else throw new FileNotFoundException();
  return ParcelFileDescriptor.open(f,flags);
 }
 public Cursor query(Uri u,String[] p,String s,String[] a,String o){return null;}
 public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
 public String getType(Uri u){return "application/vnd.wap.mms-message";}
}
