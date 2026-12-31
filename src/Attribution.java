package cn.oneuiplus.sms;

import android.app.AlertDialog;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class Attribution {
 static void show(Home h){
  String[] names={"模型、训练数据与企业黄页","Apache License 2.0","ONNX Runtime 许可","ONNX Runtime 第三方声明"};
  String[] files={"NOTICE.md","mms/LICENSE","onnxruntime/LICENSE","onnxruntime/ThirdPartyNotices.txt"};
  new AlertDialog.Builder(h).setTitle("Dotlet · 来源与许可").setItems(names,(d,i)->{
   h.io.execute(()->{
    try(BufferedReader r=new BufferedReader(new InputStreamReader(h.getAssets().open(files[i]),StandardCharsets.UTF_8))){
     StringBuilder text=new StringBuilder();
     for(String s;(s=r.readLine())!=null;)text.append(s).append('\n');
     h.runOnUiThread(()->{
      if(h.isFinishing()||h.isDestroyed())return;
      ScrollView scroll=new ScrollView(h);
      TextView body=h.txt(text.toString(),14,h.INK,false);
      body.setTextIsSelectable(true);body.setLineSpacing(h.d(3),1f);h.pad(body,22,16);
      scroll.setBackgroundColor(h.BG);scroll.addView(body);
      new AlertDialog.Builder(h).setTitle(names[i]).setView(scroll).setPositiveButton("完成",null).show();
     });
    }catch(IOException e){h.runOnUiThread(()->h.toast("无法读取声明"));}
   });
  }).setNegativeButton("关闭",null).show();
 }
}
