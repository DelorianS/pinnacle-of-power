// The eight material strips are shared by all finishes. Require both companion
// maps and the steel / wrap F0 signature before overriding Vale's defaults.
if (textureSize(tex, 0) == ivec2(64, 512) &&
    textureSize(normals, 0) == ivec2(64, 512) &&
    textureSize(specular, 0) == ivec2(64, 512) &&
    abs(texelFetch(specular, ivec2(0, 0), 0).g * 255.0 - 230.0) < 0.5 &&
    abs(texelFetch(specular, ivec2(0, 320), 0).g * 255.0 - 9.0) < 0.5) {
    vec2 xy = texture2D(normals, texCoord).rg * 2.0 - 1.0;
    vec3 localNormal = vec3(xy, sqrt(max(0.0, 1.0 - dot(xy, xy))));
    normalM = normalize(localNormal * tbnMatrix);
    vec4 alloy = texture2D(specular, texCoord);
    bool metal = alloy.g >= 229.5 / 255.0;
    smoothnessG = alloy.r * alloy.r;
    smoothnessD = smoothnessG * (metal ? 1.0 : 0.25);
    highlightMult = smoothnessG * (metal ? 3.0 : 0.65);
    if (metal) materialMask = OSIEBCA * 101.0;
    if (alloy.a < 1.0) emission = max(emission, alloy.a);
}
