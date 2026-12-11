exec(open('dev/page/read.py').read())
rot=p['Rotation']; pos=p['Pos']; print('pos',pos,'rot',rot)
bx,by,bz=px-8,py-8,pz-8
cmds=['tune snow.phase 20','cmd gamerule random_tick_speed 0','cmd time set 12000','cmd weather rain','cam 0 45 0 0 0','wait 40','cmd fill ~-8 ~30 ~-8 ~8 ~44 ~8 air strict']
for y in range(14):
  for x in range(17):
    for z in range(17):
      n,pr=block(bx+x,by+y,bz+z)
      if n in('air','cave_air'): continue
      s='minecraft:'+n+('['+','.join(f'{k}={v}' for k,v in pr.items())+']' if pr else '')
      cmds.append(f'cmd setblock ~{x-8} ~{y+30} ~{z-8} {s} strict')
cmds+=[f'cam {pos[0]-bx-8:.2f} {pos[1]-by+30:.2f} {pos[2]-bz-8:.2f} {rot[0]:.1f} {rot[1]:.1f}','wait 500','cmd weather clear','wait 100','shot view 1']
open(os.path.expanduser('~/.cache/lis_shots/rep.txt'),'w').write('\n'.join(cmds)+'\n'); print(len(cmds))
print([(n,block(px+a,py+b,pz+c)) for n,a,b,c in (('at',0,0,0),('below',0,-1,0),('below2',0,-2,0))])
