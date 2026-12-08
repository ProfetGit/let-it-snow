dofile("/home/emppu/Projects/Minecraft Datapacks/.claude/skills/pack-icon-animation/assets/pixel_art.lua")
OUT = "/home/emppu/Projects/Minecraft Datapacks/mods/LetItSnow/dev/icon/sprites/"
N = 64
function hex(h) return tonumber(h:sub(2,3),16), tonumber(h:sub(4,5),16), tonumber(h:sub(6,7),16) end
function mixc(h, to, t)
  local r,g,b = hex(h); local R,G,B = hex(to)
  return string.format("#%02X%02X%02X", math.floor(r+(R-r)*t+0.5), math.floor(g+(G-g)*t+0.5), math.floor(b+(B-b)*t+0.5))
end
function hash(x,y,s) local n = (x*374761393 + y*668265263 + s*2246822519) % 4294967296; n = ((n ~ (n >> 13)) * 1274126177) % 4294967296; return (n >> 8) % 100 end
-- every face is saved lit (top), left (one step cooler) and right (two steps)
function save(name, px, glow)
  local l, r = {}, {}
  for k,v in pairs(px) do
    local keep = glow and glow[v]
    l[k] = keep and v or mixc(v, "#4A5FA8", 0.09)
    r[k] = keep and v or mixc(v, "#2C3A78", 0.20)
  end
  PA.save_pixels(OUT .. name, N, N, px)
  PA.save_pixels(OUT .. name .. "_l", N, N, l)
  PA.save_pixels(OUT .. name .. "_r", N, N, r)
end
function gen(f) local p = {}; for y=0,N-1 do for x=0,N-1 do local c = f(x,y); if c then p[PA.key(x,y)] = c end end end; return p end
function rect(p, x, y, w, h, c) for j=y,y+h-1 do for i=x,x+w-1 do p[PA.key(i,j)] = c end end end

