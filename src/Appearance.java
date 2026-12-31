package cn.oneuiplus.sms;
import android.app.*;
import android.os.Bundle;
import android.content.res.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

abstract class Appearance extends Activity {
 // The two applications use the same tokens but store their preferences independently.
 protected boolean dark;
 protected int BG, SURFACE, FIELD, INK, SUB, ACCENT, FILL, TINT, RED, WARN, DIVIDER;
 private int choice;
 private static final String[] MODES={"跟随系统","浅色","深色"};

 @Override protected void onCreate(Bundle state) {
  choice=getSharedPreferences("appearance",MODE_PRIVATE).getInt("mode",0);
  boolean night=(getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
  dark=choice==0?night:choice==2;
  setTheme(dark?R.style.Night:R.style.Day);
  super.onCreate(state);
  BG=dark?0xff0d111c:0xffeff3fa;
  SURFACE=dark?0xff1a202f:0xffffffff;
  FIELD=dark?0xff101522:0xffeff3fb;
  INK=dark?0xfff1f5ff:0xff16223b;
  SUB=dark?0xffa6b5ce:0xff566784;
  ACCENT=dark?0xff9cc2ff:0xff205ad9;
  FILL=dark?0xff316af4:0xff2863ee;
  TINT=dark?0xff293e63:0xffdfebff;
  RED=dark?0xffffa396:0xffa63628;
  WARN=dark?0xff442623:0xffffece7;
  DIVIDER=dark?0xff2b3446:0xffe7ecf5;
  Window w=getWindow();
  w.setStatusBarColor(0);
  w.setNavigationBarColor(0);
  w.setNavigationBarContrastEnforced(false);
  w.setBackgroundDrawable(new ColorDrawable(BG));
  if(android.os.Build.VERSION.SDK_INT>=30){
   int bars=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
   w.getDecorView();
   WindowInsetsController c=w.getInsetsController();
   if(c!=null)c.setSystemBarsAppearance(dark?0:bars,bars);
  }else w.getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
 }
 protected int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 protected String themeName(){return MODES[choice];}
 protected void chooseMode(){
  new AlertDialog.Builder(this).setTitle("外观")
    .setSingleChoiceItems(MODES,choice,(dialog,index)->{
     dialog.dismiss();
     if(index==choice)return;
     getSharedPreferences("appearance",MODE_PRIVATE).edit().putInt("mode",index).apply();
     recreate();
    }).setNegativeButton("取消",null).show();
 }
}
