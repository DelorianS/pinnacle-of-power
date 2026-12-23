// The bridge packs XZ slices vertically. Hardware filters within each slice.
#ifdef VALE_VOLUME
#if defined VALE_IMMERSION && COLORED_LIGHTING_INTERNAL == 0
    #define VALE_VOLUME_ACTIVE
    uniform sampler2D valeVolume;
    vec3 ValeBlockLight(vec3 base, vec3 pos, vec3 face, float lm, float strength) {
        if (lm < 0.02 || dot(pos,pos) > 1369.0 || textureSize(valeVolume,0) != ivec2(48,1536)) return base;
        vec3 origin = floor(texelFetch(valeVolume,ivec2(0),0).rgb * 255.0 + 0.5);
        vec3 cell = mod(cameraPosition - origin + 64.0,250.0) - 64.0 + pos + face * 0.48;
        vec3 edge = min(cell,vec3(48.0,32.0,48.0)-cell);
        float fade = smoothstep(1.5,8.0,min(edge.x,min(edge.y,edge.z)));
        if (fade <= 0.0) return base;
        float layer = cell.y - 0.5;
        vec2 uv = vec2(cell.x,cell.z + floor(layer)*48.0) / vec2(48.0,1536.0);
        vec3 light = mix(textureLod(valeVolume,uv,0.0).rgb,
                         textureLod(valeVolume,uv+vec2(0,1.0/32.0),0.0).rgb,fract(layer));
        float peak = max(light.r,max(light.g,light.b));
        // Keep vanilla block-light falloff and occlusion. Unmapped light wins
        // wherever it is much brighter than the local colored contribution.
        float weight = fade * smoothstep(0.06,0.50,peak) * smoothstep(0.17,0.70,peak / max(lm,0.01));
        vec3 hue = light / max(peak,0.01);
        vec3 tint = vec3(0.007) + hue * hue * 0.38;
        return mix(base,tint * strength,weight * 0.01 * VALE_VOLUME_I);
    }
#endif
#endif
