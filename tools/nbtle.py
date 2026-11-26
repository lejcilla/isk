import struct
class R:
    def __init__(s,b,le=True): s.b=b; s.p=0; s.e='<' if le else '>'
    def u(s,f,n):
        v=struct.unpack_from(s.e+f,s.b,s.p)[0]; s.p+=n; return v
    def str(s):
        n=s.u('H',2); v=s.b[s.p:s.p+n].decode('utf-8','replace'); s.p+=n; return v
    def payload(s,t):
        if t==1: return s.u('b',1)
        if t==2: return s.u('h',2)
        if t==3: return s.u('i',4)
        if t==4: return s.u('q',8)
        if t==5: return s.u('f',4)
        if t==6: return s.u('d',8)
        if t==7: n=s.u('i',4); v=list(s.b[s.p:s.p+n]); s.p+=n; return ('B',v)
        if t==8: return s.str()
        if t==9:
            et=s.u('b',1); n=s.u('i',4); return ('L',et,[s.payload(et) for _ in range(n)])
        if t==10:
            d={}
            while True:
                tt=s.u('b',1)
                if tt==0: break
                k=s.str(); d[k]=(tt,s.payload(tt))
            return d
        if t==11: n=s.u('i',4); v=[s.u('i',4) for _ in range(n)]; return ('I',v)
        if t==12: n=s.u('i',4); v=[s.u('q',8) for _ in range(n)]; return ('J',v)
        raise Exception('bad tag %d'%t)
def read_le(b):
    r=R(b); t=r.u('b',1); name=r.str(); return r.payload(t)
def plain(v):
    if isinstance(v,tuple) and len(v)==2 and isinstance(v[0],int): return plain(v[1])
    if isinstance(v,dict): return {k:plain(x) for k,x in v.items()}
    if isinstance(v,tuple):
        if v[0]=='L': return [plain(x) for x in v[2]]
        return v[1]
    return v
