"""Package fixed reference poses and the actual mod textures in one local viewer."""
from pathlib import Path
import argparse, base64, json, struct, os
from io import BytesIO
os.environ['OPENBLAS_NUM_THREADS']='1'
os.environ['OMP_NUM_THREADS']='1'
here=Path(__file__).resolve().parent
from fire_pilot_preview import faces, geom, image_view, ASSETDIR

descriptions=[
('fire','Огненный','Огненный дракон','#ff9852','Обугленные пластины расходятся по огненным швам. Жар проступает сквозь края крыльев.'),
('ice','Ледяной','Ледяной дракон','#9ee4ff','Кристаллические грани складываются в зубчатую кромку. Белые снежинки лежат на полупрозрачном льду.'),
('water','Водный','Водный дракон','#53e0d5','Жемчужные точки тянутся по бокам. Через синие плавники проходит гребень волны с белой пеной.'),
('forest','Лесной','Лесной дракон','#b8e369','Побеги с белыми цветами обвивают тело. На крыльях видны жилки крупных листьев, на лапах проступает кора.'),
('ghost','Призрачный','Призрачный дракон','#71f6c6','Сквозь тёмную чешую проступают рёбра. Мятные завитки тянутся к прорезям в крыльях.'),
('nether','Незер','Дракон Незера','#ff8a86','Багровые щитки, светлые концы костяных рогов и узор золотой цепи с рубином.'),
('aether','Эфир','Эфирный дракон','#ffdc78','На белом оперении чередуются голубые тени и золотые кончики перьев. Грудь и лоб украшены солнечным знаком.'),
('end','Край','Дракон Края','#dea0ff','Обсидиановая чешуя, аметистовые гребни и затмение среди звёздных просветов.'),
('crown_mother','Мать драконов','Мать драконов','#f2bf75','На бордовых крыльях горит знак короны. Золотые зубцы повторяются на боках и гребнях.')]
def encode(blob):
    return base64.b64encode(blob).decode('ascii')
def png(path):
    return 'data:image/png;base64,'+encode(path.read_bytes())
def geometry(pose):
    out=[]
    for q,uv,normal,group,name in faces(geom(pose)):
        category=1 if group=='head' else 2 if group=='wing-1' else 3 if name=='back' else 0
        for i in [0,1,2,0,2,3]:
            out.extend((*q[i],*uv[i],*normal,category))
    return encode(struct.pack('<'+'f'*len(out),*out))
def render(key,n):
    size,angle,pose,group,fill=[
        ((876,480),(.11,-1,-.38),'glide',None,.93),
        ((864,410),(-.88,-.36,-.56),'stand',None,.92),
        ((472,283),(-.84,-.24,-.56),'stand','head',.90),
        ((570,450),(-.73,-1,-.32),'glide','wing-1',.93)
    ][n]
    view=image_view(size,angle,pose,group=(lambda g,k:g==group) if group else None,isolated=bool(group),padding=fill,breed=key)
    buf=BytesIO()
    view.save(buf,format="PNG")
    return "data:image/png;base64,"+encode(buf.getvalue())


def build(out):
    payload={'frames':[geometry('glide'),geometry('stand')],'entries':[]}
    for k,short,title,tone,note in descriptions:
        maps=[png(ASSETDIR/k/(part+'.png')) for part in ('body','glow','saddle' if k!='crown_mother' else 'body')]
        payload['entries'].append(dict(key=k,title=title,short=short,tone=tone,note=note,maps=maps,views=[render(k,n) for n in range(4)]))
    content=(here/'atlas_template.html').read_text('utf-8')
    out.parent.mkdir(parents=True,exist_ok=True)
    out.write_text(content.replace('ASSETS_HERE',json.dumps(payload,separators=(',',':'),ensure_ascii=False)),'utf-8',newline='\n')
    print(out.name,out.stat().st_size)


if __name__=='__main__':
    args=argparse.ArgumentParser(description="Build a standalone offline WebGL texture inspector")
    args.add_argument('out',type=Path)
    build(args.parse_args().out)
