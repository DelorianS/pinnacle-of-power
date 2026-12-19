#if defined OVERWORLD && defined VALE_IMMERSION
    #ifdef VALE_MIST
        void ValeMist(inout vec3 scene, vec3 ray, float sunDot, float dist, float outside) {
            // Integrate four layers up to the closest surface, including distant terrain.
            float path = min(dist, 136.0);
            if (path < 6.0) return;
            float dusk = 1.0 - smoothstep(0.05, 0.55, abs(SdotU));
            float humidity = (1.0 - 0.86 * inDry) * (0.58 + 0.9 * dusk + 0.68 * rainFactor);
            float density = 0.0;
            vec2 drift = frameTimeCounter * vec2(0.0024, 0.0012);
            for (int i = 0; i < 4; i++) {
                vec3 pos = cameraPosition + ray * (path * (float(i) + 0.5) * 0.25);
                float cloud = texture2DLod(noisetex, pos.xz * 0.0022 - drift, 0.0).g;
                float height = max(pos.y - 62.0, 0.0);
                float layer = exp2(-height * 0.046) * smoothstep(32.0, 61.0, pos.y);
                density += mix(0.10, 1.0, layer) * (0.22 + smoothstep(0.36, 0.79, cloud));
            }
            float scatter = pow(max(sunDot, 0.0), 5.0) * invRainFactor;
            vec3 day = mix(vec3(0.63, 0.78, 0.94), vec3(1.05, 0.64, 0.43), dusk);
            day += vec3(0.72, 0.48, 0.23) * scatter;
            vec3 tint = mix(vec3(0.135, 0.18, 0.29), day, sunFactor);
            tint = mix(tint, vec3(0.42, 0.50, 0.59) * (0.39 + 0.61 * sunFactor), rainFactor);
            float depth = (path - 6.0) * 0.00185 * density * humidity * outside;
            float alpha = 1.0 - exp2(-depth * (0.01 * VALE_MIST_I));
            // Preserve bright emissive details and the sun against the mist.
            scene = mix(scene, tint, min(alpha, 0.60) / (1.0 + 0.44 * dot(scene, scene)));
        }
    #endif

    #ifdef VALE_FIREFLIES
        vec3 ValeFireflies(vec3 ray, float dist, float outside) {
            float activity = inRainy * invRainFactor * outside * smoothstep(0.02, 0.36, nightFactor);
            activity *= 1.0 - smoothstep(0.18, 0.60, abs(ray.y));
            if (activity < 0.002 || dist < 1.0) return vec3(0.0);
            // Walk center planes along the dominant axis. The mote's offset
            // stays below 0.2 cells, keeping the same cell across view changes.
            vec3 axis = abs(ray.x) > abs(ray.z) ? vec3(1,0,0) : vec3(0,0,1);
            float stepSize = 4.0 / abs(dot(ray, axis));
            float first = (0.5 - fract(dot(cameraPosition, axis) * 0.25)) * 4.0 / dot(ray, axis);
            vec3 glow = vec3(0.0);
            for (int i = 0; i < 5; i++) {
                float plane = first + stepSize * float(i);
                if (plane > dist + 1.3 || plane > 17.3) break;
                vec3 cell = floor((cameraPosition + ray * plane) * 0.25);
                vec2 uv = (cell.xz + cell.y * vec2(17.0, 31.0) + 0.5) / 128.0;
                vec3 seed = texture2DLod(noisetex, uv, 0.0).rgb;
                if (seed.r < 0.68) continue;
                float t = frameTimeCounter * (0.76 + seed.b * 0.53);
                vec3 motion = sin(t * vec3(0.81, 1.34, 1.0) + seed.bgr * 23.0);
                vec3 point = (cell + 0.5) * 4.0 - cameraPosition + (seed - 0.5) * 0.9 + motion * 0.32;
                float z = dot(point, ray);
                float fade = smoothstep(1.0, 2.8, z) * (1.0 - smoothstep(10.0, 16.0, z));
                fade *= smoothstep(0.0, 0.2, dist - z);
                vec3 delta = point - ray * z;
                float r2 = dot(delta, delta);
                float size = 0.012 + 0.74 * z / viewHeight;
                float blink = smoothstep(-0.55, 0.95, sin(t * 2.2 + seed.g * 25.0));
                glow += (exp2(-r2 / max(size*size, 0.0001)) * 1.85 + 0.14 * exp2(-r2 * 94.0))
                      * vec3(0.95, 1.0, 0.32) * fade * blink;
            }
            return glow * activity * (0.01 * VALE_FIREFLIES_I);
        }
    #endif

    #if defined VALE_MIST || defined VALE_FIREFLIES
        #define VALE_AIR_ACTIVE 1
        void ValeAir(inout vec3 scene, vec3 ray, float sunDot, float dist) {
            if (isEyeInWater != 0 || heavyFog) return;
            float outside = smoothstep(0.32, 0.91, eyeBrightnessM) * (1.0 - maxBlindnessDarkness);
            if (outside < 0.001) return;
            #ifdef VALE_MIST
                ValeMist(scene, ray, sunDot, dist, outside);
            #endif
            #ifdef VALE_FIREFLIES
                scene += ValeFireflies(ray, dist, outside);
            #endif
        }
    #endif
#endif
