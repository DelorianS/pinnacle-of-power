#if defined OVERWORLD && defined VALE_IMMERSION
    #ifdef VALE_RIPPLES
        #define VALE_RAIN_ACTIVE 1
        // Keep each expanding wave inside its cell. Offset the second grid
        // so neighboring impacts can overlap without a nine-cell search.
        vec2 ValeDrop(vec2 p, float time) {
            vec2 cell = floor(p);
            vec3 seed = texture2DLod(noisetex, (cell + 0.5) / 128.0, 0.0).rgb;
            float age = fract(time + seed.r);
            vec2 radial = fract(p) - 0.5 + (seed.gb - 0.5) * 0.32;
            float r = length(radial);
            float x = (r - 0.295 * age) * 36.0;
            float slope = x * exp2(-x*x) - 0.38 * (x+2.3) * exp2(-(x+2.3)*(x+2.3));
            float fade = smoothstep(0.0, 0.16, age) * (1.0 - smoothstep(0.38, 1.0, age));
            return radial * (slope * fade / max(r, 0.002));
        }

        void ValeRain(inout vec3 surface, vec2 p, float sky, float dist, float facing) {
            float wet = rainFactor * inRainy * smoothstep(0.90, 1.0, sky);
            wet *= smoothstep(0.8, 0.99, facing) * (1.0 - smoothstep(9.0, 24.0, dist));
            if (wet < 0.001 || isEyeInWater != 0) return;
            float t = frameTimeCounter * 1.36;
            vec2 rings = ValeDrop(p * 0.94, t) + ValeDrop(p * 1.28 + 29.4, t * 1.23);
            vec3 delta = mat3(gbufferModelView) * vec3(rings.x, 0.0, rings.y);
            surface = normalize(surface + delta * (wet * 0.0024 * VALE_RIPPLES_I));
        }
    #endif
#endif
