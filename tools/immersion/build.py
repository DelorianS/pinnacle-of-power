"""Build a personal Vale shader pack from an unmodified r5.10.1 archive."""
import argparse
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

ROOT = Path(__file__).resolve().parent
ORIGINAL = "f40440916515ce17ce51f86a974b3fcbf40b29a776138ab2d31d3a2a6cc5a928"
EFFECTS = ["VOLUME", "LIGHT", "CIRRUS", "MIST", "GUSTS", "RIPPLES", "FIREFLIES", "STARS", "METEORS"]
SLIDERS = ["VOLUME", "LIGHT", "CIRRUS", "MIST", "GUSTS", "RIPPLES", "FIREFLIES", "STARS"]


def patch(files):
    def insert(path, anchor, content, *, before=False):
        key = "shaders/" + path
        data = files[key]
        marker = anchor.encode()
        if data.count(marker) != 1:
            raise ValueError(f"Expected a unique hook in {path} at {anchor!r}")
        extra = content.encode()
        files[key] = data.replace(marker, extra + marker if before else marker + extra)

    # Integrated PBR normally only requests the tangent frame for generated normals.
    for program in ("hand", "entities"):
        path = f"program/gbuffers_{program}.glsl"
        key = "shaders/" + path
        guard = b"#if defined GENERATED_NORMALS || defined CUSTOM_PBR"
        if files[key].count(guard) != 5:
            raise ValueError(f"Unexpected tangent setup in {path}")
        files[key] = files[key].replace(guard, guard + b" || defined IPBR && defined IS_IRIS")
        insert(path, "        #else\r\n            #ifdef CUSTOM_PBR", """
            #ifdef IS_IRIS
                #include "/lib/vale/hilt.glsl"
            #endif
""", before=True)

    controls = ["VALE_IMMERSION", "<empty>"]
    definitions = ["    #define VALE_IMMERSION"]
    for effect in EFFECTS:
        option = "VALE_" + effect
        controls.append(option)
        definitions.append("    #define " + option)
        if effect == "VOLUME":
            controls.append("VALE_VOLUME_I")
            definitions.append("    #define VALE_VOLUME_I 100 //[25 50 75 100]")
        elif effect in SLIDERS:
            controls.append(option + "_I")
            definitions.append("    #define " + option + "_I 100 //[25 50 75 100 125 150 175 200]")
        else:
            controls.append("VALE_INTERVAL")
            definitions.append("    #define VALE_INTERVAL 12 //[4 8 12 20 30 60]")
    insert("lib/common.glsl", "//User Settings//", "\n" + "\n".join(definitions) + "\n")
    insert("shaders.properties", "[MATERIAL_SETTINGS] [OTHER_SETTINGS]",
           " [VALE]\n    screen.VALE=" + " ".join(controls))
    insert("shaders.properties", "sliders=", " ".join(f"VALE_{k}_I" for k in SLIDERS) + " ")
    lang = (ROOT / "en_US.lang").read_bytes()
    for name in controls:
        if name != "<empty>" and f"option.{name}=".encode() not in lang:
            raise ValueError("Missing label for " + name)
    files["shaders/lang/en_US.lang"] += b"\n" + lang
    files["shaders/pack.json"] = json.dumps({
        "shaderDescription": "Vale | Personal edit of Complementary Reimagined r5.10.1 by EminGT, https://www.complementary.dev/"
    }).encode()

    for path in (ROOT / "glsl").glob("*.glsl"):
        files["shaders/lib/vale/" + path.name] = path.read_bytes()

    def include(name):
        return f'\n#include "/lib/vale/{name}.glsl"\n'

    insert("shaders.properties", "texture.noise=lib/textures/noise.png",
           "\n    customTexture.valeVolume=valelight:volume")
    main = "lib/lighting/mainLighting.glsl"
    insert(main, "//Lighting Includes//", include("volume"))
    insert(main, "vec3 blockLighting = lightmapXM * blocklightCol;", """
    #ifdef VALE_VOLUME_ACTIVE
        blockLighting = ValeBlockLight(blockLighting, playerPos, worldGeoNormal, lightmap.x, lightmapXM);
    #endif
""")
    files["shaders/block.properties"] += (
        b"\nblock.19996=pinnacleofpower:cyan_sign pinnacleofpower:pink_sign pinnacleofpower:orange_sign\n")
    insert("program/gbuffers_terrain.glsl", '#include "/lib/materials/materialHandling/terrainMaterials.glsl"', """
    if (mat == 19996) {
        float tube = smoothstep(0.42,0.87,max(colorP.r,max(colorP.g,colorP.b)));
        color.rgb = colorP;
        emission = 2.35 * tube;
        lmCoordM.x *= 0.32;
        noDirectionalShading = true;
    }
""")
    lighting = "lib/colors/lightAndAmbientColors.glsl"
    insert(lighting, "        vec3 lightColor   = mix(clearLightColor", """
        #ifdef VALE_IMMERSION
            #ifdef VALE_LIGHT
                #include "/lib/vale/light.glsl"
            #endif
        #endif
        #ifndef VALE_LIGHT_ACTIVE
""", before=True)
    insert(lighting, "vec3 ambientColor = mix(clearAmbientColor, rainAmbientColor, rainFactor);",
           "\n        #endif")
    waves = "lib/materials/materialMethods/wavingBlocks.glsl"
    insert(waves, "vec3 GetRawWave(", include("wind"), before=True)
    for material, strength in [("Foliage", "1.0"), ("Leaves", "0.55")]:
        insert(waves, f"void DoWave_{material}(inout vec3 playerPos, vec3 worldPos, float waveMult) {{",
               f"\n    #ifdef VALE_WIND_ACTIVE\n        vec2 gust = ValeWind(worldPos) * {strength};\n    #endif")
    for anchor in ["wave.z = wave.z * 8.0 + wave.y * 4.0;", "wave *= vec3(4.0, 3.0, 8.0);"]:
        # Keep the pack's indoor and snow attenuation.
        insert(waves, anchor, "\n    #ifdef VALE_WIND_ACTIVE\n        wave.xz += gust;\n    #endif")
    insert("program/gbuffers_water.glsl", "float GetLinearDepth(", include("rain"), before=True)
    insert("lib/materials/specificMaterials/translucents/water.glsl",
           "    #if WATER_STYLE >= 2 || defined PHYSICS_OCEAN_V3", """
    #if defined VALE_RAIN_ACTIVE && !defined PHYSICS_OCEAN_V3
        ValeRain(normalM, worldPos.xz, lmCoordM.y, lViewPos, abs(NdotU));
    #endif
""", before=True)
    insert("lib/atmospherics/stars.glsl", "float GetStarNoise(", include("sky"), before=True)
    insert("lib/atmospherics/stars.glsl", "    return 40.0 * star", """
    #if defined OVERWORLD && defined VALE_IMMERSION && defined VALE_STARS
        return ValeStarlight(star, starCoord);
    #endif
""", before=True)
    for path, anchor, args in [
        ("program/gbuffers_skybasic.glsl", "        color.rgb += starColor;",
         "color.rgb, nViewPos, VdotU, VdotS"),
        ("lib/materials/materialMethods/reflectionBackground.glsl",
         "        skyReflection += GetStars(starCoord, RVdotU, RVdotS);",
         "skyReflection, nViewPosR, RVdotU, RVdotS"),
    ]:
        insert(path, anchor, f"\n        #ifdef VALE_SKY_ACTIVE\n            ValeSky({args});\n        #endif")
    insert("program/composite1.glsl", "float GetLinearDepth(", include("air"), before=True)
    insert("program/composite1.glsl", "    #ifdef IMPROVED_RAIN", """
    #ifdef VALE_AIR_ACTIVE
        ValeAir(color, mat3(gbufferModelViewInverse) * nViewPos, dot(nViewPos, sunVec), lViewPos);
    #endif
""", before=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    if hashlib.sha256(args.source.read_bytes()).hexdigest() != ORIGINAL:
        parser.error("This patch requires the original ComplementaryReimagined_r5.10.1.zip")
    if args.output.resolve() == args.source.resolve():
        parser.error("Choose a separate output ZIP")
    with ZipFile(args.source) as src:
        files = {name: src.read(name) for name in src.namelist()}
    patch(files)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(args.output, "w", ZIP_DEFLATED) as out:
        for name, data in files.items():
            out.writestr(name, data)
    with ZipFile(args.output) as result:
        if result.testzip():
            raise ValueError("Archive verification failed")
    print(args.output.resolve())


if __name__ == "__main__":
    main()
