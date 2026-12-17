// Split direct and ambient light before material shading. Leave emission alone.
#define VALE_LIGHT_ACTIVE 1
float valeDusk = 1.0 - smoothstep(0.08, 0.81, noonFactor);
vec3 valeSun = mix(vec3(1.12, 1.045, 0.98), vec3(1.29, 0.93, 0.76), valeDusk);
vec3 valeFill = mix(vec3(0.85, 0.94, 1.035), vec3(0.84, 0.89, 1.16), valeDusk);
vec3 valeKeyTint = mix(vec3(0.98, 1.16, 1.34), valeSun, sunVisibility2);
vec3 valeSkyTint = mix(vec3(0.86, 0.97, 1.09), valeFill, sunVisibility2);
float valeStrength = 0.01 * VALE_LIGHT_I;
vec3 lightColor = mix(clearLightColor, rainLightColor, rainFactor)
                * mix(vec3(1.0), mix(valeKeyTint, vec3(0.88, 0.97, 1.12), rainFactor), valeStrength);
vec3 ambientColor = mix(clearAmbientColor, rainAmbientColor, rainFactor)
                  * mix(vec3(1.0), mix(valeSkyTint, vec3(0.81, 0.90, 1.01), rainFactor), valeStrength);
