"""Run from repository root with Python and NumPy."""
from pathlib import Path
import numpy as np, struct, json, collections, random, re, unicodedata, hashlib, sys
T=Path('training')
def norm(s):
 s=unicodedata.normalize('NFKC',s[:240]).lower()
 return re.sub('[^a-z\u3400-\u9fff#]','',re.sub('[0-9]+','#',s))
def keys(s):
 a=list(map(ord,s))
 return sorted(set(a+[(x<<16)|y for x,y in zip(a,a[1:])]))
rnd=random.Random(98)
check=[(int(x[0]),x[2:]) for x in (T/'check.tsv').read_text('utf8').splitlines()]
extra=[(int(x[0]),x[2:]) for x in (T/'extra.tsv').read_text('utf8').splitlines()]
seen={norm(s) for _,s in check+extra}
data=[[] for _ in range(8)]
def add(y,s):
 a=norm(s)
 if len(a)>=2 and a not in seen:
  seen.add(a);data[y].append(a)
lines=[s.split('|')[1:] for s in (T/'seeds.txt').read_text('utf8').splitlines()]
for i in range(8):
 for b in lines[2*i+1]:
  add(i,b)
  for a in lines[2*i]:add(i,a+b)
synthetic=list(map(len,data))
freq=collections.Counter(k for group in data for s in group for k in keys(s))
ids={k:i for i,k in enumerate(sorted(k for k,v in freq.items() if v>=2))}
def encode(s):return np.array([ids[k] for k in keys(s) if k in ids],dtype=np.int32)
X=[[encode(s) for s in group] for group in data]
W=np.zeros((len(ids),8));B=np.zeros(8)
for epoch in range(14):
 batch=[(i,x) for i,group in enumerate(X) for x in group+rnd.choices(group,k=max(map(len,X))-len(group))]
 rnd.shuffle(batch)
 lr=.74/(1+epoch*.2)
 for y,x in batch:
  t=max(1,len(x))**-.5
  z=W[x].sum(axis=0)*t+B
  p=np.exp(z-z.max());p/=p.sum();p[y]-=1
  W[x]-=lr*t*p
  B-=.025*lr*p
scale=abs(W).max()/127
Q=np.rint(W/scale).astype(np.int8)
buf=struct.pack('>iii9f',0x44545031,len(ids),8,scale,*B)
buf+=b''.join(struct.pack('>I',k)+Q[i].tobytes() for k,i in ids.items())
Path('assets').mkdir(exist_ok=True)
Path('assets/topics.bin').write_bytes(buf)
def predict(s):
 x=encode(norm(s))
 return int(np.argmax(Q[x].sum(axis=0)*scale/max(1,len(x))**.5+B))
metrics={'labels':'个人消息 验证码 快递外卖 金融消费 交通出行 生活服务 商业营销 其他通知'.split(),'synthetic':synthetic,'legacy_weak':[len(a)-b for a,b in zip(data,synthetic)],'total':sum(map(len,data)),'features':len(ids),'bytes':len(buf),'sha256':hashlib.sha256(buf).hexdigest()}
for tag,rows in [('manual',check),('fresh',extra)]:
 out=[predict(s) for y,s in rows]
 matrix=np.zeros((8,8),dtype=int)
 for (y,s),p in zip(rows,out):matrix[y,p]+=1
 metrics[tag]=dict(n=len(rows),correct=int(matrix.trace()),confusion=matrix.tolist())
 if tag=='manual':(T/'expected.txt').write_text(''.join(map(str,out)),encoding='ascii')
(T/'metrics.json').write_text(json.dumps(metrics,ensure_ascii=False,indent=1),encoding='utf8')
print(str(metrics)[:400])
print([(k,v['correct'],v['n']) for k,v in metrics.items() if type(v)==dict])
