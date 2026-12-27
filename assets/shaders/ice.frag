// A whole glacier (or a piece of one that falls) on one rectangle. v_p is the place in cells, y down. u_cells has a pixel for each cell:
// R its kind, G how whole it is, B how lately it was struck, A whether there is ice.
#ifdef GL_ES
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
#endif
varying vec2 v_p;
uniform sampler2D u_cells;
uniform sampler2D u_facet;
uniform vec2 u_size;
uniform float u_px;     // how many cells a pixel of the screen is
uniform float u_time;
uniform float u_light;  // how much daylight there is

const vec3 DARK = vec3(.055, .231, .263);
const vec3 TEAL = vec3(.239, .475, .486);
const vec3 SEA = vec3(.498, .714, .706);
const vec3 PALE = vec3(.863, .922, .902);
const vec3 WARM = vec3(.988, .871, .737);

vec4 cell(vec2 c) {
  if (c.x < 0. || c.x >= u_size.x || c.y >= u_size.y || c.y < 0.) return vec4(0.);
  return texture2D(u_cells, (c + .5) / u_size);
}

void main() {
  vec4 wob = texture2D(u_facet, v_p * .19); vec4 far = texture2D(u_facet, v_p * .061 + .31);
  // Its outline wanders: broadly, and in small nicks.
  vec2 p = v_p + (vec2(wob.b, texture2D(u_facet, v_p.yx * .19 + .43).b) - .5) * .42 + (vec2(far.b, texture2D(u_facet, v_p.yx * .061 + .77).b) - .5) * .62;
  vec2 c = floor(p); vec2 q = p - c;
  vec4 me = cell(c);
  if (me.a < .5) discard;
  float l = cell(c + vec2(-1., 0.)).a, r = cell(c + vec2(1., 0.)).a, u = c.y < 1. ? 1. : cell(c + vec2(0., -1.)).a, d = cell(c + vec2(0., 1.)).a;
  // How far the open air is to each side, and through the corners.
  float ex = min(l < .5 ? q.x : 9., r < .5 ? 1. - q.x : 9.); float ey = min(u < .5 ? q.y : 9., d < .5 ? 1. - q.y : 9.);
  vec2 n = ex < ey ? vec2(l < .5 && q.x < .5 ? -1. : 1., 0.) : vec2(0., u < .5 && q.y < .5 ? -1. : 1.);
  float edge = min(ex, ey);
  const float ROUND = .42;
  if (ex < ROUND && ey < ROUND) {
    vec2 k = vec2(ROUND - ex, ROUND - ey); edge = ROUND - length(k);
    n = normalize(k) * vec2(l < .5 && q.x < .5 ? -1. : 1., u < .5 && q.y < .5 ? -1. : 1.);
  }
  float cx = q.x < .5 ? -1. : 1.; float cy = q.y < .5 ? -1. : 1.;
  if (edge > 8. && !(c.y < 1. && cy < 0.) && cell(c + vec2(cx, cy)).a < .5) {
    vec2 k = vec2(q.x < .5 ? q.x : 1. - q.x, q.y < .5 ? q.y : 1. - q.y); edge = length(k); n = vec2(cx, cy) * k / max(edge, .001);
  }
  float cover = smoothstep(0., u_px * 1.6, edge);
  if (cover <= 0.) discard;

  vec4 f = texture2D(u_facet, p * .125);
  float brush = texture2D(u_facet, p * vec2(.31, .37) + .2).g;
  float kind = floor(me.r * 255. / 40. + .5);
  // The body: chiselled faces, darker the deeper inside, warmer where the low sun gets to it.
  float inside = smoothstep(.05, 1.1, edge > 8. ? 1.1 : edge);
  float shade = f.r * .62 + brush * .26 - inside * .2;
  vec3 col = mix(TEAL, SEA, smoothstep(.12, .42, shade)); col = mix(col, PALE, smoothstep(.46, .78, shade) * .8);
  if (kind > .5 && kind < 1.5) {        // a neck: frosted, brittle, light
    float grain = texture2D(u_facet, p * .5).g * .6 + brush * .4;
    col = mix(vec3(.93, .95, .91), vec3(.70, .85, .83), smoothstep(.35, .62, grain));
    col = mix(col, TEAL, smoothstep(.17, .13, texture2D(u_facet, p * .34 + .13).a) * .75);
    col += .1 * smoothstep(.75, 1., sin(u_time * 2.2 - v_p.y * 1.3 + v_p.x * .7));
  } else if (kind > 2.5 && kind < 3.5) { // old ice: dark and dense
    col = mix(DARK, TEAL, smoothstep(.15, .75, shade + .12)); col = mix(col, SEA, smoothstep(.7, .95, shade) * .6);
  } else if (kind > 3.5 && kind < 4.5) { // rock
    float g = f.r * .7 + brush * .3; col = mix(vec3(.13, .15, .16), vec3(.35, .33, .31), smoothstep(.2, .8, g)); col = mix(col, vec3(.55, .5, .45), smoothstep(.8, 1., g) * .7);
  } else if (kind > 4.5) {              // around the find: clear ice
    col = mix(vec3(.16, .40, .43), vec3(.36, .62, .63), smoothstep(.2, .7, shade + .15));
  }
  // Cracks spread as the cell is worn down.
  float worn = 1. - me.g;
  float line = smoothstep(worn * .42 + .015, worn * .42 - .03, f.a) * step(.03, worn);
  float shine = smoothstep(worn * .42 + .06, worn * .42 + .01, texture2D(u_facet, p * .125 + vec2(.006, .008)).a) * step(.03, worn);
  col = mix(col, PALE, shine * .55); col = mix(col, DARK, line * .85);
  // The cut edge: light where it faces the sun, deep teal where it turns away, laid on with a dry brush.
  float lit = dot(n, normalize(vec2(-.55, -.83)));
  float rough = edge + (brush - .5) * .16;
  col = mix(col, mix(PALE, WARM, .35 * u_light), smoothstep(.19, .12, rough) * smoothstep(.1, .5, lit));
  col = mix(col, DARK, smoothstep(.2, .1, rough) * smoothstep(.05, .6, -lit) * .72);
  // Snow lies on what faces up.
  if (u < .5 && kind < 4.5) { float snow = .17 + (wob.b - .4) * .55; col = mix(col, vec3(.965, .97, .94), smoothstep(snow, snow - .05, q.y)); }
  col = mix(col, vec3(1., .98, .94), me.b * .85);
  gl_FragColor = vec4(col, cover);
}
