"""Entity material strips and matching LabPBR 1.3 maps for the procedural hilts."""
from pathlib import Path
import numpy as np
from PIL import Image

out=Path("src/main/resources/assets/pinnacleofpower/textures/fx")
rng=np.random.default_rng(1127)
maps=[np.full((512,64,4),255,dtype=np.uint8) for i in range(3)]
y,x=np.mgrid[:64,:64]
border=np.minimum.reduce([x,63-x,y,63-y])
bevel=np.clip((6-border)/4,0,1)
# Steel, gold, copper, blackened alloy, ceramic, wrap, lit inserts, chrome.
for index,(smooth,f0) in enumerate([(192,230),(217,231),(184,234),(154,255),
                                     (155,11),(52,9),(178,10),(238,255)]):
    albedo,normal,spec=[m[64*index:64*(index+1)] for m in maps]
    grain=rng.normal(0,1,(64,64))*.35+rng.normal(0,1,(64,1))
    if index==5:
        grain+=np.sin((x+y)*1.5)+np.sin((x-y)*1.5)
    if index in [4,6,7]: grain*=.3
    value=np.clip(242+grain*4+bevel*9,0,255)
    albedo[:,:,:3]=value[:,:,None]
    dy,dx=np.gradient(grain*.026-bevel*.45)
    normal[:,:,0]=np.clip(128-127*dx,0,255)
    normal[:,:,1]=np.clip(128-127*dy,0,255)
    spec[:,:,0]=np.clip(smooth+grain*6+bevel*12,0,255)
    spec[:,:,1]=f0
    spec[:,:,2]=0
    if index==6: spec[:,:,3]=96
for suffix,texture in zip(['','_n','_s'],maps):
    Image.fromarray(texture).save(out/f'hilt{suffix}.png')
