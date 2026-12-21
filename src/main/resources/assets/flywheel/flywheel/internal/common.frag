#ifndef _FLW_OIT
layout(location = 1) out vec4 VeilDynamicAlbedo;
layout(location = 2) out vec4 VeilDynamicNormal;
#endif

void flw_materialFragment() {
    #ifndef _FLW_OIT
    VeilDynamicAlbedo = flw_fragColor;
    VeilDynamicNormal = vec4(normalize(mat3(flw_view) * flw_vertexNormal), 1.0);
    #endif
}
