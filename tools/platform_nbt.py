# Writes a GameTest structure: a 15x8x15 box, stone floor, air above (gzipped NBT).
import gzip, struct, sys
def tag_name(n): b=n.encode(); return struct.pack('>H',len(b))+b
def compound(items):  # items: list of (type,name,payload)
    out=b''
    for t,n,p in items: out+=bytes([t])+tag_name(n)+p
    return out+b'\x00'
def t_int(v): return struct.pack('>i',v)
def t_str(s): b=s.encode(); return struct.pack('>H',len(b))+b
def t_list(t,elems): return bytes([t])+struct.pack('>i',len(elems))+b''.join(elems)
W,H,D=15,8,15
palette=[compound([(8,'Name',t_str('minecraft:stone'))]), compound([(8,'Name',t_str('minecraft:air'))])]
blocks=[]
for x in range(W):
  for y in range(H):
    for z in range(D):
      st=0 if y==0 else 1
      blocks.append(compound([(9,'pos',t_list(3,[t_int(x),t_int(y),t_int(z)])),(3,'state',t_int(st))]))
root=compound([(3,'DataVersion',t_int(3955)),(9,'size',t_list(3,[t_int(W),t_int(H),t_int(D)])),
  (9,'palette',t_list(10,palette)),(9,'blocks',t_list(10,blocks)),(9,'entities',t_list(10,[]))])
data=b'\x0a'+tag_name('')+root
with gzip.open(sys.argv[1],'wb') as f: f.write(data)
