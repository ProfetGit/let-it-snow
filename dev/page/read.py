import gzip,zlib,struct,io,os,collections
S=os.environ.get('LW') or os.path.expanduser('~/.cache/studio/clients/snow-scene/saves/Snow Scene')
def rd(b):
    f=io.BytesIO(b); u=lambda c,n: struct.unpack('>'+c,f.read(n))[0]
    s=lambda: f.read(u('H',2)).decode('utf-8','replace')
    def v(t):
        if t in (1,2,3,4,5,6): return u({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[t],{1:1,2:2,3:4,4:8,5:4,6:8}[t])
        if t==7: return f.read(u('i',4))
        if t==8: return s()
        if t==9:
            e=u('b',1); return [v(e) for _ in range(u('i',4))]
        if t==10:
            d={}
            while True:
                e=u('b',1)
                if not e: return d
                k=s(); d[k]=v(e)
        if t==11: return [u('i',4) for _ in range(u('i',4))]
        if t==12: return [u('q',8) for _ in range(u('i',4))]
    t=u('b',1); s(); return v(t)
p=rd(gzip.open(S+'/players/data/'+os.listdir(S+'/players/data')[0]).read())
px,py,pz=[int(x//1) for x in p['Pos']]; print('player',px,py,pz)
cache={}
def chunk(cx,cz):
    if (cx,cz) not in cache:
        r=open(f'{S}/dimensions/minecraft/overworld/region/r.{cx>>5}.{cz>>5}.mca','rb').read()
        i=4*((cx&31)+32*(cz&31)); off=int.from_bytes(r[i:i+3],'big')*4096
        n=int.from_bytes(r[off:off+4],'big')
        c=rd(zlib.decompress(r[off+5:off+4+n])) if off else {'sections':[]}
        cache[cx,cz]={s['Y']:s.get('block_states') for s in c['sections']}
    return cache[cx,cz]
def block(x,y,z):
    bs=chunk(x>>4,z>>4).get(y>>4)
    if not bs: return ('air',{})
    pal=bs['palette']
    if len(pal)==1: e=pal[0]
    else:
        b=max(4,(len(pal)-1).bit_length()); per=64//b; i=((y&15)<<8)|((z&15)<<4)|(x&15)
        e=pal[((bs['data'][i//per]&0xffffffffffffffff)>>(i%per*b))&((1<<b)-1)]
    if isinstance(e,str): return (e.split(':')[1],{})
    return ((e.get('id') or e['']).split(':')[1],e.get('properties',{}))
