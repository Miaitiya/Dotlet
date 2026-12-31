package cn.oneuiplus.sms;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.regex.Pattern;
import static cn.oneuiplus.sms.Home.*;

final class Glow {
 private final Home h;
 Glow(Home home){h=home;}
 Drawable sky(){
  GradientDrawable glow=new GradientDrawable();
  glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
  glow.setGradientCenter(.76f,0f);
  glow.setGradientRadius(h.d(408));
  glow.setColors(new int[]{h.dark?0xff1e3456:0xffd5e7ff,h.dark?0x001e3456:0x00d5e7ff});
  GradientDrawable base=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
      new int[]{h.dark?0xff182339:0xffe9e9ff,h.BG,h.BG});
  return new LayerDrawable(new Drawable[]{base,glow});
 }
 void enter(View v){
  if(v==null||!android.animation.ValueAnimator.areAnimatorsEnabled())return;
  v.setTranslationY(h.d(6));v.setAlpha(.8f);
  v.animate().translationY(0).alpha(1f).setDuration(170)
   .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
 }
 ImageView icon(int id,String label,int fg,int bg,Runnable action){
  return icon(id,label,fg,bg,v->action.run());
 }
 ImageView icon(int id,String label,int fg,int bg,View.OnClickListener action){
  ImageView v=new ImageView(h);
  v.setImageResource(id);v.setColorFilter(fg);
  v.setScaleType(ImageView.ScaleType.FIT_CENTER);h.pad(v,10,10);
  v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x338e9fbf),h.shape(bg,32),h.shape(Color.WHITE,32)));
  v.setContentDescription(label);v.setTooltipText(label);
  v.setOnClickListener(action);return v;
 }
 static final int[] GLYPHS={R.drawable.g_box,R.drawable.g_shield,R.drawable.g_person,
  R.drawable.g_ticket,R.drawable.g_leaf,R.drawable.g_card,R.drawable.g_bell};
 static final int[][] DAY={
  {0xffffbea4,0xff873e24},{0xffb9d3ff,0xff174da8},{0xffb0ecd7,0xff116459},
  {0xffd6c6ff,0xff5a3a8e},{0xffffe69a,0xff795119},{0xffffc3d4,0xff8c2d52},{0xffc2e8ff,0xff246187}};
 static final int[][] NIGHT={
  {0xff423840,0xffffb088},{0xff2e3d57,0xff96c1ff},{0xff294449,0xff81e6c3},
  {0xff383958,0xffcfafff},{0xff41413d,0xffffd673},{0xff463748,0xffffa8c5},{0xff294053,0xff95daff}};
 static final Pattern PACKAGE=Pattern.compile("快递|驿站|包裹|快件|取件码|取货码|提货码|取餐码");
 static final Pattern EVENT=Pattern.compile("影院|电影票|场次|车票|演出|检票|航班");
 static final Pattern SHOP=Pattern.compile("会员|促销|折扣|茶铺|优惠|餐厅|书店|退订");
 static final int[] TOPIC_GLYPHS={2,1,0,5,3,6,4,6};
 int category(Home.Msg m){
  if(m==null)return 2;
  if(m.type==1&&m.automatic>=0&&!m.junk&&!m.trash)return TOPIC_GLYPHS[h.topics.category(m)];
  String s=m.body,t=m.hit.type;
  if("验证".equals(t))return 1;
  if("取件".equals(t)||PACKAGE.matcher(s).find())return 0;
  if("交易".equals(t)||s.contains("银行"))return 5;
  if(EVENT.matcher(s).find())return 3;
  if(SHOP.matcher(s).find())return 4;
  return m.n.startsWith("106")||m.n.length()<=6?6:2;
 }
 View avatar(String n,Home.Msg m){
  View image=h.people.icon(n,null);
  return image!=null?image:new Brick(category(m));
 }
 final class Brick extends ImageView {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  final int color;
  Brick(int type){
   super(Glow.this.h);
   setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
   if(type<0){color=0xff3777ff;setRotation(-8);}
   else{
    int[] palette=(h.dark?NIGHT:DAY)[type];color=palette[0];
    setImageResource(GLYPHS[type]);setColorFilter(palette[1]);setScaleType(ScaleType.FIT_CENTER);
    setPadding(h.d(9),h.d(11),h.d(9),h.d(7));
   }
  }
  @Override protected void onDraw(Canvas c){
   c.save();c.scale(getWidth()/40f,getHeight()/40f);
   p.setColor(color);
   c.drawRoundRect(11,0,18,10,2.6f,2.6f,p);c.drawRoundRect(22,0,29,10,2.6f,2.6f,p);
   c.drawRoundRect(1,4,39,40,11,11,p);
   p.setColor(getDrawable()==null?0xff204fd4:0x14000000);
   c.drawRoundRect(1,4,39,40,11,11,p);
   p.setColor(color);c.drawRoundRect(1,4,39,37,11,11,p);
   if(getDrawable()==null){p.setColor(Color.WHITE);c.drawRoundRect(11,18,29,24,3,3,p);}
   c.restore();super.onDraw(c);
  }
 }
 Drawable divider(){
  return new ColorDrawable(h.DIVIDER){
   @Override public int getIntrinsicHeight(){return Math.max(1,h.d(.6f));}
   @Override public void draw(Canvas c){
    Rect b=getBounds();c.save();c.clipRect(b.left+h.d(61),b.top,b.right-h.d(10),b.bottom);super.draw(c);c.restore();
   }
  };
 }
 GradientDrawable bubble(boolean incoming){
  GradientDrawable bg=h.shape(incoming?h.FIELD:h.TINT,20);
  float r=h.d(20),a=incoming?h.d(7):r,b=incoming?r:h.d(7);
  bg.setCornerRadii(new float[]{a,a,b,b,r,r,r,r});return bg;
 }
 void quick(LinearLayout parent,Home.Msg m,String code,boolean otp){
  h.gap(parent,12);
  LinearLayout card=h.row();h.pad(card,15,12);
  card.setBackground(h.shape(h.dark?0xff233655:0xffe4efff,18));
  LinearLayout label=h.col();h.flex(card,label);
  String title=otp?"短信验证码":m.body.contains("取餐码")?"取餐码":m.body.contains("取货码")?"取货码":m.body.contains("提货码")?"提货码":"取件码";
  label.addView(h.txt(title,13,h.SUB,false));h.gap(label,2);
  TextView digits=h.one(code,24,h.INK,true);digits.setLetterSpacing(.035f);
  digits.setAutoSizeTextTypeUniformWithConfiguration(12,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  label.addView(digits,F,h.d(34));h.gap(card,8);
  TextView copy=h.button("复制",h.ACCENT,h.SURFACE,()->{
   Codes.clip(h,code,title);if(otp)Codes.dismiss(h,m.id);
  });
  Drawable glyph=h.getDrawable(R.drawable.g_copy).mutate();glyph.setTint(h.ACCENT);
  glyph.setBounds(0,0,h.d(17),h.d(17));copy.setCompoundDrawables(glyph,null,null,null);
  copy.setCompoundDrawablePadding(h.d(5));copy.setContentDescription("复制"+title);
  card.addView(copy);parent.addView(card,F,W);
 }
 LinearLayout group(LinearLayout parent){
  LinearLayout panel=h.col();panel.setBackground(h.shape(h.SURFACE,20));
  h.pad(panel,16,14);parent.addView(panel,F,W);h.gap(parent,12);return panel;
 }
}
