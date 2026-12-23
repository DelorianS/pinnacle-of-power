#version 150
uniform vec4 Observer;
uniform vec4 Flight;
uniform vec4 Atmosphere;
uniform vec4 Surface;
in vec3 ray;
in vec3 radial;
in vec4 pigment;
in vec2 ground;
in float height;
out vec4 fragColor;

const vec3 sun=vec3(-.790,.47,-.394);

float hash(vec2 p) {
    vec3 v=fract(p.xyx*vec3(.1031,.1030,.0973));
    v+=dot(v,v.yzx+33.33);
    return fract((v.x+v.y)*v.z);
}
float field(vec2 p) {
    vec2 i=floor(p), f=fract(p);
    f=f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),
               mix(hash(i+vec2(0,1)),hash(i+1.0),f.x),f.y);
}
float turbulence(vec2 p) {
    float sum=0.0, weight=.52;
    for(int i=0;i<5;i++) {
        sum+=weight*field(p);
        p=mat2(1.67,1.22,-1.22,1.67)*p+17.34;
        weight*=.49;
    }
    return sum;
}

vec3 rollOff(vec3 result) {
    // Smooth highlight roll-off for bright ice, water reflections and the lit limb.
    return min(result,vec3(.76))+.24*(1.0-exp(-max(vec3(0.0),result-.76)/.24));
}

void main() {
    vec3 dir=normalize(ray);
    vec3 air=Atmosphere.rgb;
    vec3 haze=mix(air,vec3(.99,.91,.84),.48);
    float space=Flight.x;
    float altitude=Observer.y-Surface.x;
    if(pigment.a==0.0) {
        if(Flight.w<.5) discard;
        // Closest approach of the view ray to the sphere, including outside the silhouette.
        float r=Observer.w;
        float limb=(r+altitude)*length(dir.xz)-r;
        float glow=exp(-max(0.0,limb)/(.021*r))*step(dir.y,0.0);
        float scatter=clamp(dot(normalize(vec3(dir.x,0,dir.z)),sun)*.58+.52,.08,1.0);
        vec3 halo=air*(.48+scatter)+vec3(.25,.28,.32)*glow;
        vec3 sky=mix(haze,air*.74,smoothstep(-.08,.45,dir.y));
        float daylight=1.0-smoothstep(.0,.75,space);
        fragColor=vec4(mix(halo,sky,daylight),max(daylight,glow*(.45+.54*scatter)));
        return;
    }
    vec3 n=normalize(radial);
    float face=dot(-dir,n);
    if(face<-.08) discard;
    vec3 terrain=normalize(cross(dFdx(ray),dFdy(ray)));
    // Beyond the fog boundary no surface contribution survives at ground level.
    float distanceToEye=length(ray);
    if(space==0.0 && distanceToEye>=1550.0) {
        fragColor=vec4(rollOff(haze),Flight.y);
        return;
    }
    if(dot(terrain,n)<0.0) terrain=-terrain;
    float light=dot(n,sun);
    float day=smoothstep(-.15,.26,light);
    float incidence=max(.0,dot(terrain,sun));
    float facing=max(.0,face);
    vec3 base=pigment.rgb;
    float sea=smoothstep(.91,.99,pigment.a);
    float emissive=clamp((.50-pigment.a)*2.8,0.0,1.0)*step(.12,pigment.a);
    float high=smoothstep(300.0,2100.0,altitude);
    float grain=field(ground*.046);
    float relief=height/(70.0+abs(height));
    float weather=turbulence(ground/720.0);
    vec3 albedo=base*(.71+.19*grain+.23*relief+.22*weather);
    float direct=mix(incidence,max(0.0,light),.52*high);
    vec3 color=albedo*(vec3(.045,.065,.13)+day*(vec3(.28,.32,.4)+vec3(1.04,.96,.82)*direct));
    color+=base*emissive*vec3(.96,.85,.65)*(1.0-.72*high);
    vec3 reflection=reflect(dir,n);
    color+=vec3(1,.89,.72)*pow(max(0.0,dot(reflection,sun)),42.0)*sea*day*.95;

    if(Surface.y>.5) {
        // Coruscant's streets repeat on a 48 m grid. Power districts are larger than a single lot.
        vec2 street=abs(mod(ground,48.0)-24.0);
        float lane=1.0-smoothstep(1.0,4.0,min(street.x,street.y));
        float district=field(ground/343.0);
        float power=smoothstep(.38,.76,district)*(.23+.77*grain);
        float walls=1.0-smoothstep(.1,.6,abs(dot(terrain,n)));
        vec2 glass=vec2(ground.x+ground.y,height);
        float lit=step(.53,hash(floor(glass/vec2(3.0,5.0))));
        float rows=step(.52,fract(height*.2))*step(.18,fract(glass.x/3.0));
        vec3 lamps=mix(vec3(.35,.69,1),vec3(1,.63,.23),step(.52,grain));
        color+=walls*lamps*rows*(.08+.52*lit)*(1.0-smoothstep(145.0,570.0,distanceToEye));
        vec3 metal=mix(vec3(.12,.14,.20),vec3(.54,.52,.51),weather);
        color=mix(color,metal*(.19+day*(.36+direct))*(.55+.64*grain),high*.80);
        color+=vec3(1.0,.54,.19)*(lane*.48+power*.95)*(.18+.82*(1.0-day));
        color+=vec3(.33,.74,1.0)*smoothstep(.73,.98,grain)*.38;
    }
    // Gas giants use cloud noise for their surface even with zero cloud opacity.
    float density=Atmosphere.w;
    if(Surface.z<.5) density*=smoothstep(140.0,430.0,altitude);
    if(density>0.0 || Surface.z>.5) {
        // Separate cloud altitude. Project back up the sightline, with grazing angles
        // limited by the cloud shell. Folds drift over stationary mountain ridges.
        float deck=Surface.z>.5 ? 36.0 : 175.0;
        float offset=min(deck-height,max(.0,altitude-height))/max(.28,facing);
        vec2 p=(ground-dir.xz*offset+vec2(Surface.w*1.44,0))/900.0;
        float belt=turbulence(p*.86);
        p+=vec2(belt,field(p.yx*1.4))*.84;
        if(Surface.z>.5) p=vec2(p.x*.44,p.y*2.55);
        float cloud=turbulence(p*3.55);
        float cover=smoothstep(.47,.79,cloud*.62+belt*.48)*density;
        vec3 white=mix(vec3(.15,.2,.31),vec3(.95,.96,1.0),day)*(.6+.46*max(.0,light)+.32*cloud);
        if(Surface.z>.5 && pigment.a<.09) {
            color=mix(vec3(.39,.18,.11),vec3(1.0,.77,.48),cloud)*(.13+day);
            cover*=.74;
        }
        color=mix(color,white,cover);
    }
    vec3 groundColor=color;
    if(space<1.0) {
        float fog=1.0-exp(-distanceToEye*.00158);
        fog=max(fog,smoothstep(650.0,1550.0,distanceToEye));
        groundColor=mix(color,haze,fog);
    }
    vec3 orbital=color;
    if(space>0.0) {
        float limb=pow(1.0-clamp(facing,0.0,1.0),3.8);
        orbital=color*(1.0-.28*limb)+air*(.07+.74*limb)*(.22+.78*day)
                +vec3(.42,.47,.54)*pow(limb,3.0)*(.32+.68*day);
    }
    vec3 result=mix(groundColor,orbital,space);
    fragColor=vec4(rollOff(result),Flight.y);
}
