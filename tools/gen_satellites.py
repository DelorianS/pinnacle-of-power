"""Bake original sky sprites from lit spheres, turbulent bands and impact basins."""
from pathlib import Path
import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parents[1]/'src/main/resources/assets/pinnacleofpower/textures/environment'
N = 512
y,x = np.mgrid[-1:1:complex(N),-1:1:complex(N)]
x,y=x*1.14,y*1.14
r=np.hypot(x,y)
z=np.sqrt(np.maximum(0,1-r*r))
clip=lambda v:np.clip(v,0,1)


def noise(rng,x,y,k):
    a=rng.standard_normal((k,k))
    i,j=np.floor(x*k).astype(int),np.floor(y*k).astype(int)
    u,v=x*k-i,y*k-j
    u,v=u*u*(3-2*u),v*v*(3-2*v)
    return ((1-u)*a[i%k,j%k]+u*a[(i+1)%k,j%k])*(1-v)+((1-u)*a[i%k,(j+1)%k]+u*a[(i+1)%k,(j+1)%k])*v


def bake(name,base,dark,rim,phase,seed,gas=False):
    rng=np.random.default_rng(seed)
    u=(x+.34*z)*.34
    v=(y+.17*z)*.34
    turbulence=sum(noise(rng,u,v,5*2**i)*.56**i for i in range(7))
    light=np.sqrt(1-phase**2)*(-.93*x-.37*y)+phase*z
    if gas:
        lat=y-.22*z+.037*turbulence
        # Curl a storm into the zonal flow.
        a,b=x+.36,y-.14
        swirl=4*np.exp(-16*(a*a+4*b*b))
        lat+=b*(np.cos(swirl)-1)+.5*a*np.sin(swirl)
        tone=.81+.13*np.sin(16*lat)+.075*np.sin(50*lat)+.06*np.cos(90*lat)+.035*turbulence
    else:
        relief=.13*turbulence
        for _ in range(116):
            cx,cy=rng.uniform(-1,1,2)
            rad=rng.uniform(.04,.38)**2
            d=np.hypot(x-cx,y-cy)/rad
            relief+=.045*np.exp(-((d-1)*9)**2)-.075*clip((1-d)*12)
        dy,dx=np.gradient(relief)
        light=light+np.clip((dx+.4*dy)*2,-.25,.25)*clip(light*5)
        tone=np.clip(.85+relief,.31,1.22)
    daylight=clip(light*2.4+.13)**.62
    color=np.array(dark)+((np.array(base)-np.array(dark))*(daylight*tone*(.58+.42*clip(light)))[...,None])
    limb=clip(1-z)**2.7
    color+=np.array(rim)*((.12+.67*clip(light+.35))*limb)[...,None]
    outside=r>1
    color[outside]=np.array(rim)
    alpha=np.where(outside, .44*np.exp(-np.abs(1-r)*39)*clip(light+.6),1)
    image=np.dstack((color,255*alpha))
    Image.fromarray(np.clip(image,0,255).astype('uint8')).save(OUT/(name+'.png'))


def companion():
    # Small amber photosphere with a long smooth falloff, separate from the vanilla star.
    d=clip((r-.29)/.012)
    glow=np.exp(-np.maximum(0,r-.30)*5)*clip((1-r)*4)
    sprite=np.dstack((np.full_like(r,255),248-122*d,207-183*d,255*((1-d)+d*.74*glow)))
    Image.fromarray(sprite.astype('uint8')).save(OUT/'twin_sun.png')


if __name__=='__main__':
    companion()
    bake('chalk_moon',[252,223,190],[65,56,79],[255,215,161],.36,31)
    bake('ice_moon',[207,234,252],[36,56,91],[126,213,255],-.32,27)
    bake('ember_moon',[238,119,79],[49,17,38],[255,99,47],-.56,63)
    bake('jade_moon',[169,231,190],[39,29,56],[78,242,183],.06,54)
    bake('banded_giant',[197,216,193],[33,43,75],[160,228,244],.55,21,True)
    bake('amber_giant',[255,184,124],[95,56,88],[255,181,130],.28,99,True)
