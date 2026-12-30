// More shadow detail close to the player, less far away.
vec3 bendShadow(vec3 p) {
    float factor = length(p.xy) * 0.88 + 0.12;
    return vec3(p.xy / factor, p.z * 0.25);
}
