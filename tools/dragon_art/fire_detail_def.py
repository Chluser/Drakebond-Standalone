"""Fire pilot: Forge builder code and the turntable consume these same local boxes.
Camera and texture coordinates are separate. A positive Z horn points toward the tail."""
from dataclasses import dataclass
from math import radians
from pathlib import Path
UV={
 # Dedicated unused texels below the feet and above the wing strips.
 'socket': (194,112,(5,5,6)), 'shaft': (218,112,(3,3,7)),
 'blade': (240,112,(2,2,5)), 'point': (240,123,(1,1,3)),
 'brow': (194,125,(2,3,7)),
 'forepad':(194,140,(9,4,5)), 'hindpad':(224,140,(9,4,4)),
 'digit': (194,157,(2,2,4)), 'nail':(210,157,(2,2,3)), 'tip':(222,157,(1,1,2))
}
@dataclass(frozen=True)
class Piece:
 name:str
 parent:str
 mat:str
 pos:tuple
 angles:tuple
 origin:tuple

def head():
 out=[]
 for sign,side in ((-1,'r'),(1,'l')):
  root='horn_'+side
  out.extend((
    Piece(root,'mount','socket',(sign*5.7,-6.8,-1.7),(27,sign*36,0),(-2.5,-2.5,-1.5)),
    Piece(root+'_shaft',root,'shaft',(0,0,3.8),(3,sign*8,0),(-1.5,-1.5,-.35)),
    Piece(root+'_blade',root+'_shaft','blade',(0,0,6.1),(19,-sign*18,0),(-1,-1,-.4)),
    Piece(root+'_tip',root+'_blade','point',(0,0,4.0),(14,-sign*10,0),(-.5,-.5,-.3)),
    Piece('cheek_'+side,'mount','brow',(sign*7.7,-4,-1.8),(8,sign*10,sign*5),(-1,-1.5,-2.3))
  ))
 return out
def toes(hind):
 p=4 if hind else 5
 out=[Piece('toe_pad','mount','hindpad' if hind else 'forepad',(0,0,0),(0,0,0),(-4.5,-2,-p))]
 for i in (-1,0,1):
  name=('outer','centre','inner')[i+1]
  pos=(i*2.85,-.35,-p+(1.45 if i else .45))
  out.extend((
    Piece(name,'mount','digit',pos,(-5,-i*10,0),(-1,-1,-3.55)),
    Piece(name+'_nail',name,'nail',(0,0,-3.05),(11,-i*1.5,0),(-1,-.90,-2.8)),
    Piece(name+'_tip',name+'_nail','tip',(0,0,-2.35),(10,0,0),(-.5,-.6,-1.85))
  ))
 return out

def jfloat(n):
 return format(n,'.7g')+'f'

def emit_func(name,parts):
 s=['    static void '+name+'(PartDefinition mount) {']
 for p in parts:
  u,v,sz=UV[p.mat]
  vals=lambda arr:', '.join(jfloat(x) for x in arr)
  s.append('        var '+p.name+' = '+p.parent+'.addOrReplaceChild("fire_'+p.name+'", CubeListBuilder.create().texOffs('+str(u)+', '+str(v)+').addBox('+vals((*p.origin,*sz))+'),')
  s.append('                PartPose.offsetAndRotation('+vals((*p.pos,*(radians(n) for n in p.angles)))+'));')
 return '\n'.join(s+['    }'])
def generate():
 return '''package ru.drakebond.legacy.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Original Fire-only horn, cheek and toe details. Generated from tools/dragon_art/fire_detail_def.py. */
final class FireDragonDetails {
    private FireDragonDetails() {}
'''+ '\n\n'.join([emit_func('head',head()),emit_func('fore',toes(False)),emit_func('hind',toes(True))])+'\n}\n'
if __name__=='__main__':
 path=Path(__file__).resolve().parents[2]/'src/main/java/ru/drakebond/legacy/client/FireDragonDetails.java'
 path.write_text(generate())
