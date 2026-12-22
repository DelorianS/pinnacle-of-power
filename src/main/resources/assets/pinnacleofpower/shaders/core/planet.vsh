#version 150
in vec3 Position;
in vec4 Color;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 Observer;   // eye relative to mesh origin, curvature radius
uniform vec4 Flight;     // space fraction, visibility, far plane, in orbit
uniform vec4 Surface;    // datum, city, gas giant, time
uniform vec2 Origin;

out vec3 ray;
out vec3 radial;
out vec4 pigment;
out vec2 ground;
out float height;

void main() {
    pigment=Color;
    float depth;
    if(Color.a==0.0) {
        ray=transpose(mat3(ModelViewMat))*Position;
        gl_Position=ProjMat*vec4(Position,1);
        radial=vec3(0,1,0);
        height=0.0;
        ground=vec2(0);
        depth=.77;
    } else {
        vec2 delta=Position.xz-Observer.xz;
        float metres=length(delta);
        float theta=metres/Observer.w;
        vec2 along=delta*(sin(theta)/max(.0001,metres));
        radial=vec3(along.x,cos(theta),along.y);
        height=Position.y-Surface.x;
        // At orbital scales, filter vertical relief so a single tower cannot break the limb.
        float relief=height*mix(1.0,.30,Flight.x);
        float cityFilter=max(smoothstep(300.0,1000.0,metres),smoothstep(220.0,1500.0,Observer.y-Surface.x));
        relief*=1.0-.94*Surface.y*cityFilter;
        ray=radial*(Observer.w+relief);
        ray.y-=Observer.w+Observer.y-Surface.x;
        ground=Origin+Position.xz;
        gl_Position=ProjMat*ModelViewMat*vec4(ray,1);
        depth=.31+.41*length(ray)/(length(ray)+max(250.0,Observer.y-Surface.x));
    }
    // Put the entire curved world behind vanilla chunks, preserving relative depth
    // within the mesh even when the horizon is many times the camera's far plane.
    gl_Position.z=gl_Position.w*(ProjMat[3].z/(Flight.z*depth)-ProjMat[2].z);
}
