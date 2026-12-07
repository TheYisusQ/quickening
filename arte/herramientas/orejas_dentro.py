"""Cuanto de cada oreja queda dentro de la cabeza al girarla en cada eje (convenio de Blockbench).

Uso: python arte/herramientas/orejas_dentro.py <modelo.bbmodel>

Sirve para saber hacia que lado de cada eje se mete la oreja en la cabeza (los limites de
CowGeoRenderer.limitEar). El .geo.json cambia el signo de X e Y respecto a Blockbench; Z no.
"""
import json,math,sys
d=json.load(open(sys.argv[1],encoding='utf-8'))
el={e['name']:e for e in d['elements']}; gr={g['name']:g for g in d['groups']}
head=el['head']
def rot(p,o,r):
    x,y,z=p[0]-o[0],p[1]-o[1],p[2]-o[2]
    a,b,c=[math.radians(v) for v in r]
    y1=y*math.cos(a)-z*math.sin(a); z1=y*math.sin(a)+z*math.cos(a)
    x2=x*math.cos(b)+z1*math.sin(b); z2=-x*math.sin(b)+z1*math.cos(b)
    x3=x2*math.cos(c)-y1*math.sin(c); y3=x2*math.sin(c)+y1*math.cos(c)
    return (x3+o[0],y3+o[1],z2+o[2])
def frac(name,dr):
    e=el[name]; g=gr[name]; f,t=e['from'],e['to']; r=[g['rotation'][i]+dr[i] for i in range(3)]
    hf,ht=head['from'],head['to']; N=8; n=ins=0
    for i in range(N+1):
     for j in range(N+1):
      for k in range(N+1):
        q=rot([f[0]+(t[0]-f[0])*i/N,f[1]+(t[1]-f[1])*j/N,f[2]+(t[2]-f[2])*k/N],g['origin'],r)
        n+=1; ins+= all(hf[a]+0.05<q[a]<ht[a]-0.05 for a in range(3))
    return ins/n
for name in ('right_ear','left_ear'):
  for ax in range(3):
    print(name,'xyz'[ax],' '.join(f"{dv:+}:{frac(name,[dv if a==ax else 0 for a in range(3)]):.2f}" for dv in (-40,-30,-20,-10,-5,0,5,10,20,30,40)))
