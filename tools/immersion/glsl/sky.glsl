#if defined OVERWORLD && defined VALE_IMMERSION
    #ifdef VALE_STARS
        vec3 ValeStarlight(float star, vec2 cell) {
            vec3 base = 40.0 * star * vec3(0.38, 0.4, 0.5);
            if (star <= 0.0) return base;
            // Use the quantized star coordinate so color and phase follow the star.
            float id = fract(dot(cell, vec2(741.4, 318.7)));
            float pulse = sin(id * 126.0 + frameTimeCounter * (1.8 + 2.6 * id));
            vec3 tint = mix(vec3(0.73, 0.98, 1.34), vec3(1.48, 1.06, 0.68), id * id);
            return base * mix(vec3(1.0), tint * (1.16 + 0.25 * pulse), 0.008 * VALE_STARS_I);
        }
    #endif

    #ifdef VALE_METEORS
        vec3 ValeMeteor(vec3 ray) {
            float clockTime = frameTimeCounter / float(VALE_INTERVAL);
            float age = fract(clockTime) * float(VALE_INTERVAL);
            if (age > 1.25) return vec3(0.0);
            float id = floor(clockTime) + float(worldDay);
            vec3 seed = fract(vec3(0.618034, 0.414214, 0.754878) * id + 0.37);
            float angle = seed.x * 6.2831853;
            vec3 heading = vec3(cos(angle), 0.0, sin(angle));
            vec3 across = vec3(-heading.z, 0.0, heading.x) * sign(seed.y - 0.5);
            vec3 origin = normalize(heading + vec3(0.0, 0.48 + seed.z, 0.0));
            vec3 down = cross(cross(origin, vec3(0.0, -1.0, 0.0)), origin);
            vec3 track = normalize(across + down * (0.35 + seed.y));
            float facing = dot(ray, origin);
            if (facing < 0.72) return vec3(0.0);
            vec2 uv = vec2(dot(ray, track), dot(ray, cross(track, origin))) / facing;
            float behind = age * 0.69 - 0.22 - uv.x;
            float width = max(0.0012, 1.7 / viewHeight);
            float d = length(vec2(min(behind, 0.0), uv.y)) / width;
            float tail = exp2(-max(behind, 0.0) * 15.0);
            float fade = smoothstep(0.0, 0.14, age) * (1.0 - smoothstep(0.72, 1.25, age));
            vec3 beam = vec3(0.61, 0.84, 1.0) * (exp2(-d*d) + 0.09 * exp2(-0.08*d*d));
            return beam * fade * tail * (1.2 + 2.5 * pow(tail, 8.0));
        }
    #endif

    #ifdef VALE_CIRRUS
        // The pack's green noise channel is already spatially correlated.
        // Anisotropic sampling and a slower warp layer produce fine, curved veils.
        float ValeVeil(vec3 ray) {
            vec2 p = (cameraPosition.xz + ray.xz * (520.0 / (ray.y + 0.13))) * 0.00037;
            p -= vec2(0.0015, 0.00075) * frameTimeCounter;
            vec2 uv = mat2(0.78, -0.55, 0.39, 1.1) * p;
            float field = texture2DLod(noisetex, uv * 0.74, 0.0).g;
            uv.y += field * 0.042;
            float bands = texture2DLod(noisetex, uv * vec2(1.1, 3.4), 0.0).g;
            uv.x += bands * 0.027;
            float detail = texture2DLod(noisetex, uv * vec2(2.2, 10.2) + 0.42, 0.0).g;
            float fine = texture2DLod(noisetex, uv * vec2(6.4, 24.0) - frameTimeCounter * 0.001, 0.0).g;
            return smoothstep(0.52, 0.78, 0.36 * field + 0.31 * bands + 0.21 * detail + 0.12 * fine);
        }
    #endif

    #if defined VALE_CIRRUS || defined VALE_METEORS
        #define VALE_SKY_ACTIVE 1
        void ValeSky(inout vec3 sky, vec3 viewDir, float elevation, float sunDot) {
            if (elevation < 0.02 || isEyeInWater != 0) return;
            vec3 ray = normalize(mat3(gbufferModelViewInverse) * viewDir);
            float visibility = smoothstep(0.02, 0.26, elevation) * invRainFactor;
            #ifdef VALE_METEORS
                if (nightFactor > 0.03)
                    sky += ValeMeteor(ray) * visibility * smoothstep(0.03, 0.48, nightFactor);
            #endif
            #ifdef VALE_CIRRUS
                float sunset = (1.0 - smoothstep(0.0, 0.76, noonFactor)) * sunFactor;
                float glow = pow(max(sunDot, 0.0), 6.0);
                vec3 day = mix(vec3(1.04, 1.13, 1.24), vec3(1.37, 0.69, 0.46), sunset);
                vec3 veil = mix(vec3(0.14, 0.18, 0.29), day * (1.0 + glow * 0.73), sunFactor);
                float alpha = ValeVeil(ray) * visibility * (0.0052 * VALE_CIRRUS_I);
                sky = mix(sky, veil, min(alpha, 0.85) * (1.0 - 0.8 * glow));
            #endif
        }
    #endif
#endif
