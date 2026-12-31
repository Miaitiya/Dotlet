package cn.oneuiplus.sms;

import static cn.oneuiplus.sms.AiText.Hint;

/** Only unhandled incoming texts reach AI routing. Persist a stable code, never the body. */
enum AiMode {
    CONSERVATIVE("保守","只显示 AI 提示，不自动移入拦截箱。"),
    BALANCED("均衡","拦截高置信度营销短信。疑似诈骗留在收信箱并警告。"),
    STRICT("严格","拦截商业营销和疑似诈骗。可能误拦，请定期查看拦截箱。");

    final String title, summary;
    AiMode(String title,String summary){this.title=title;this.summary=summary;}
    static AiMode from(String value){
        if(value==null)return BALANCED;
        for(AiMode m:values())if(m.name().equals(value))return m;
        return CONSERVATIVE;
    }
    static String key(String id){return "aiBox:"+id;}
    enum Block {
        NONE(""), MARKETING("均衡 · 商业营销"),
        STRICT_AD("严格 · 商业营销"), SCAM("严格 · 疑似诈骗");
        final String label;
        Block(String label){this.label=label;}
        static Block saved(String code){
            if(code!=null)for(Block b:values())if(b.name().equals(code))return b;
            return NONE;
        }
    }
    Block decide(Rules.Hit rule,Hint raw,Hint reviewed){
        if(!rule.aiCandidate || this==CONSERVATIVE)return Block.NONE;
        // A fraud prediction softened to AD by the text review isn't a high-confidence AD.
        if(reviewed==Hint.AD && raw==Hint.AD)
            return this==BALANCED?Block.MARKETING:Block.STRICT_AD;
        if(this==STRICT && raw==Hint.FRAUD){
            if(reviewed==Hint.FRAUD)return Block.SCAM;
            if(reviewed==Hint.AD)return Block.STRICT_AD;
        }
        return Block.NONE;
    }
}
