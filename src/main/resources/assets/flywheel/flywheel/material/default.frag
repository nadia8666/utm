layout(location = 1) out vec4 VeilDynamicAlbedo;
layout(location = 2) out vec4 VeilDynamicNormal;

void flw_materialFragment() {
    VeilDynamicAlbedo = flw_fragColor;
    VeilDynamicNormal = vec4(normalize(mat3(flw_view) * flw_vertexNormal), 1.0);
}
