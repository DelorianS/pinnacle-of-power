#if defined OVERWORLD && defined VALE_IMMERSION
    #ifdef VALE_GUSTS
        #define VALE_WIND_ACTIVE 1
        // Two wave fronts travel together across grass and the canopy.
        // Both terrain and the shadow pass sample the unscaled position.
        vec2 ValeWind(vec3 pos) {
            float t = frameTimeCounter * WAVING_SPEED;
            float front = dot(pos.xz, vec2(0.26, 0.13)) - t * 1.7;
            float crosswind = dot(pos.xz, vec2(-0.12, 0.17)) - t * 0.61;
            float gust = smoothstep(-0.45, 0.96, sin(front + 1.4 * sin(crosswind)));
            float flutter = sin(2.7 * front + 3.2 * crosswind + pos.y * 0.35);
            vec2 bend = vec2(0.82, 0.42) * (0.12 + 0.88 * gust);
            bend += vec2(-0.13, 0.26) * flutter * gust;
            float storm = mix(1.0, 1.65 * WAVING_I_RAIN_MULT * 0.01, rainFactor);
            return bend * (0.01 * VALE_GUSTS_I * min(WAVING_I, 2.0) * storm);
        }
    #endif
#endif
