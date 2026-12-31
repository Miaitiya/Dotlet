package cn.oneuiplus.sms;

import android.graphics.Canvas;
import android.view.*;
import android.widget.*;
import static cn.oneuiplus.sms.AiText.Hint;

/** Enqueue on first draw, not when Home builds up to 1000 off-screen messages. */
final class AiHints extends LinearLayout {
    private final Home home;
    private final String body;
    private final boolean compact;
    private boolean requested;
    private final boolean alreadyLabelled;

    AiHints(Home h,Home.Msg m,boolean compact) {
        super(h);
        this.home=h;
        this.compact=compact;
        alreadyLabelled=!compact&&m.junk&&(m.aiBlock==AiMode.Block.MARKETING||m.aiBlock==AiMode.Block.STRICT_AD);
        body=m.type==1&&!m.trash&&AiEngine.enabled(h)?m.body:null;
        setOrientation(compact?HORIZONTAL:VERTICAL);
        setGravity(compact?Gravity.CENTER_VERTICAL:Gravity.START);
    }
    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if(!requested&&body!=null) {
            requested=true;
            AiEngine.request(home,body,this::display);
        }
    }
    private void display(Hint hint) {
        if(!isAttachedToWindow()||hint==Hint.NONE) return;
        if(alreadyLabelled&&hint==Hint.AD)return;
        boolean risky=hint==Hint.FRAUD;
        int fg=hint==Hint.CHECK?home.SUB:risky?home.RED:(home.dark?0xffffcf86:0xff885308);
        int bg=hint==Hint.CHECK?home.FIELD:risky?home.WARN:(home.dark?0xff483521:0xffffefcf);
        if(compact) {
            TextView label=home.one(hint==Hint.AD?"营销":hint.label,12,fg,true);
            label.setBackground(home.shape(bg,7));
            home.pad(label,6,2);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(Home.W,Home.W);
            p.setMarginEnd(home.d(6));
            addView(label,0,p);
        } else {
            TextView note=home.txt(risky?"AI 提示 · 疑似诈骗\n请通过官方渠道核实，勿转账或透露验证码。":hint==Hint.CHECK?"AI 提示 · 待核实，请通过官方渠道确认":"AI 提示 · 商业营销",14,fg,true);
            home.pad(note,12,9);
            note.setBackground(home.shape(bg,14));
            LayoutParams p=new LayoutParams(Home.W,Home.W);
            p.topMargin=home.d(10);
            addView(note,1,p);
        }
    }
    static void options(Home h,LinearLayout panel) {
        if(!Bundled.risk){panel.addView(h.txt("未附带风险模型，号码与关键词规则仍可使用。",13,h.SUB,false));return;}
        panel.addView(h.txt("AI 拦截",15,h.ACCENT,true));
        Switch toggle=new Switch(h);
        toggle.setText("本地 AI 识别");
        toggle.setTextColor(h.INK);
        toggle.setTextSize(15);
        toggle.setChecked(AiEngine.enabled(h));
        panel.addView(toggle,-1,h.d(46));

        LinearLayout modes=h.row();
        modes.setBackground(h.shape(h.FIELD,22));
        h.pad(modes,3,3);
        panel.addView(modes,-1,-2);
        h.gap(panel,8);
        TextView summary=h.txt("",14,h.INK,true);
        panel.addView(summary,-1,-2);
        h.gap(panel,4);
        TextView help=h.txt("切换前可预览历史分类。手动处理、白名单和原有规则优先。验证码、取件和交易通知受保护。",13,h.SUB,false);
        panel.addView(help,-1,-2);
        TextView status=h.txt("模型暂不可用，仍按原有规则收信。可关闭后重新开启。",13,h.RED,true);
        panel.addView(status);
        h.gap(panel,10);
        TextView scan=h.button("扫描历史短信",h.ACCENT,h.TINT,()->{});
        TextView undo=h.button("",h.ACCENT,0,()->{});
        TextView tip=h.txt("仅还原上次整理的分类，保留当前档位和后续手动操作。",12,h.SUB,false);
        panel.addView(scan,-1,-2);panel.addView(undo,-1,-2);panel.addView(tip,-1,-2);
        Runnable refresh=()->{
            int size=h.pref.getStringSet(HistoryScan.undoKey(h.demo),java.util.Collections.emptySet()).size();
            undo.setVisibility(size==0?GONE:VISIBLE);
            tip.setVisibility(size==0?GONE:VISIBLE);
            undo.setText("撤销上次整理 · "+size+" 条");
            boolean enabled=toggle.isChecked();
            AiMode selected=AiEngine.mode(h);
            scan.setVisibility(enabled?VISIBLE:GONE);
            modes.setVisibility(enabled?VISIBLE:GONE);
            help.setVisibility(enabled?VISIBLE:GONE);
            status.setVisibility(enabled&&AiEngine.unavailable()?VISIBLE:GONE);
            summary.setText(enabled?selected.summary:"已关闭 AI 提示与拦截。原有关键词和号码规则仍然生效。");
            for(int i=0;i<modes.getChildCount();i++){
                TextView b=(TextView)modes.getChildAt(i);
                boolean active=b.getTag()==selected;
                b.setSelected(active);
                b.setTextColor(active?0xffffffff:h.SUB);
                b.setBackground(h.shape(active?h.FILL:0,20));
            }
        };
        scan.setOnClickListener(v->new HistoryDialog(h,AiEngine.mode(h),refresh).open(false));
        undo.setOnClickListener(v->new HistoryDialog(h,AiEngine.mode(h),refresh).open(true));
        for(AiMode choice:AiMode.values()){
            TextView b=h.button(choice.title,h.SUB,0,()->{
                new HistoryDialog(h,choice,refresh).open(false);
            });
            h.pad(b,1,6);
            b.setTag(choice);
            b.setContentDescription(choice.title+"模式");
            h.flex(modes,b);
        }
        refresh.run();
        toggle.setOnCheckedChangeListener((v,on)->{
            AiEngine.setEnabled(h,on);
            refresh.run();
            h.draw();
        });
    }
}
