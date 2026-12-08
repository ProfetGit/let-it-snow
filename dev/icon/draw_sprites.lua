dofile("/home/emppu/Projects/Minecraft Datapacks/.claude/skills/pack-icon-animation/assets/pixel_art.lua")
local OUT = "/home/emppu/Projects/Minecraft Datapacks/mods/LetItSnow/dev/icon/sprites/"
local N = 64
local function hex(h) return tonumber(h:sub(2,3),16), tonumber(h:sub(4,5),16), tonumber(h:sub(6,7),16) end
local function mixc(h, to, t)
  local r,g,b = hex(h); local R,G,B = hex(to)
  return string.format("#%02X%02X%02X", math.floor(r+(R-r)*t+0.5), math.floor(g+(G-g)*t+0.5), math.floor(b+(B-b)*t+0.5))
end
local function hash(x,y,s) local n = (x*374761393 + y*668265263 + s*2246822519) % 4294967296; n = ((n ~ (n >> 13)) * 1274126177) % 4294967296; return (n >> 8) % 100 end
-- every face is saved lit (top), left (one step cooler) and right (two steps)
local function save(name, px, glow)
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
local function gen(f) local p = {}; for y=0,N-1 do for x=0,N-1 do local c = f(x,y); if c then p[PA.key(x,y)] = c end end end; return p end
local function rect(p, x, y, w, h, c) for j=y,y+h-1 do for i=x,x+w-1 do p[PA.key(i,j)] = c end end end

save("snow", gen(function(x,y) local h = hash(x//2,y//2,3); return h<10 and "#DCE9FA" or h<18 and "#FFFFFF" or "#F2F8FF" end))
-- ragged lower hem of a snow cap: rows 0..1 solid, drips below
local drip = {3,2,2,3,4,4,2,2,3,2,2,5,5,3,2,2}
save("hem", gen(function(x,y) local d = drip[x%16+1]; if y>=d then return nil end return y==d-1 and "#BFD6F5" or (y==0 and "#FFFFFF" or "#EAF3FF") end))
local ice = {0,5,5,0,0,0,2,0,0,0,7,7,0,0,3,0}
save("icicles", gen(function(x,y) local d = ice[x%16+1]; if y>=d then return nil end
  if y==d-1 then return "#EAF8FF" end return (x%16==1 or x%16==10 or x%16==6) and "#D2ECFF" or "#8CC0F2" end))

save("dirt", gen(function(x,y) local h = hash(x,y,9); return h<16 and "#6B4A33" or h<30 and "#9C7050" or h<34 and "#7E7A74" or "#85603F" end))
save("grassside", gen(function(x,y) local h = hash(x,y,9)
  if y < 3 + (hash(x,0,5)%3) then return y==0 and "#8FC456" or "#6FA63C" end
  return h<16 and "#6B4A33" or h<30 and "#9C7050" or "#85603F" end))

local function planks(a,b,c,d) return gen(function(x,y) if y%4==3 then return a end
  if (x + (y//4)*7) % 16 == 0 then return a end
  local h = hash(x//3,y,11); return h<18 and b or h<30 and d or c end) end
save("planks", planks("#5A3A22","#8A5D36","#9C6D3F","#AF7F4B"))
save("roofwood", planks("#33200F","#4C3118","#5A3C1F","#684726"))
save("log", gen(function(x,y) local h = hash(x,y//5,21); return (x%4==0) and "#3A2716" or h<30 and "#4F361F" or "#664728" end))

-- window 12x12 with a snow frame, warm light behind
do local p = {}
  rect(p,0,0,12,12,"#3A2716"); rect(p,1,1,10,10,"#FFC84A")
  rect(p,1,1,10,3,"#FFE58A"); rect(p,2,2,3,2,"#FFF6C8")
  rect(p,5,1,2,10,"#5A3A22"); rect(p,1,5,10,2,"#5A3A22")
  for _,q in ipairs({{1,4},{2,4},{1,3},{7,4},{7,3},{8,4},{1,10},{2,10},{3,10},{1,9},{2,9},{1,8},{4,10},{7,10},{8,10},{9,10},{10,10},{10,9},{9,9},{10,8},{10,4},{4,4}}) do p[PA.key(q[1],q[2])] = "#F2F8FF" end
  save("window", p, {["#FFC84A"]=true,["#FFE58A"]=true,["#FFF6C8"]=true}) end

-- cow, original markings
local hide, hide2, patch, patch2 = "#6E4526", "#7E512E", "#F1EADC", "#DCD2C0"
local function coat(x,y) local h = hash(x//2,y//2,31); return h<25 and hide2 or hide end
local function blobs(list) return gen(function(x,y)
  for _,b in ipairs(list) do local dx,dy = (x+0.5-b[1])/b[3], (y+0.5-b[2])/b[4]
    if dx*dx+dy*dy < 1 then return hash(x,y,33)<20 and patch2 or patch end end
  return coat(x,y) end) end
save("cow_side", blobs({{5,6,4,4},{13,3,3.5,3}}))
save("cow_front", blobs({{9,9,3,3}}))
save("cow_top", blobs({}))
do local p = gen(function(x,y) if x<8 and y<8 then return coat(x,y) end end)
  rect(p,3,0,2,4,patch); rect(p,0,5,8,3,"#BFB7AE"); rect(p,1,6,1,1,"#4A3A34"); rect(p,6,6,1,1,"#4A3A34")
  rect(p,0,3,2,1,"#FFFFFF"); rect(p,1,3,1,1,"#1A1210"); rect(p,6,3,2,1,"#FFFFFF"); rect(p,6,3,1,1,"#1A1210")
  save("cow_face", p) end
save("cow_leg", gen(function(x,y) if y>=10 then return y==10 and "#3A322E" or "#2A2422" end; if y>=7 then return patch2 end; return coat(x,y) end))
save("horn", gen(function(x,y) return y<1 and "#F4EEDC" or "#CFC6AA" end))
save("udder", gen(function(x,y) return "#E7A0A0" end))
-- breath puff and snowflakes (flat, face the camera)
PA.sprite_from_grid(OUT.."puff", {
 "................","................","................","................",
 "......www.......","....wwwwww.ww...","...wwwwwwwwwww..","..wwwwwwwwwwsw..",
 "..wwwwwwwwwwss..","...swwwwwwsss...","....sssswss.....","......sss.......",
 "................","................","................","................"},{w="#FFFFFF",s="#C4D8F4"})
PA.sprite_from_grid(OUT.."flake", {
 ".....w.....",".w..www..w.","..w..w..w..","...w.w.w...",".w..www..w.","wwwwwwwwwww",
 ".w..www..w.","...w.w.w...","..w..w..w..",".w..www..w.",".....w....."},{w="#FFFFFF"})
PA.sprite_from_grid(OUT.."flake_s", {"..w..","..w..","wwwww","..w..","..w.."},{w="#E4F0FF"})

-- round 2: needles, the director's skin (lit / left / right), snow globe glass and base
save("needles", gen(function(x,y) local h = hash(x,y,41); return h<22 and "#24503F" or h<34 and "#438066" or "#2F6650" end))
do local spr = Sprite{ fromFile = "/home/emppu/Projects/Minecraft Datapacks/media/Skin/omppumies-freshmoves.png" }
  if spr.colorMode ~= ColorMode.RGB then app.command.ChangePixelFormat{format="rgb"} end
  local img = Image(spr.spec); img:drawSprite(spr, 1)
  local p, pc = {}, app.pixelColor
  for it in img:pixels() do local v = it(); if pc.rgbaA(v) > 127 then p[PA.key(it.x,it.y)] = string.format("#%02X%02X%02X", pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) end end
  spr:close(); save("skin", p) end
do -- globe on a 64px canvas: centre 32,28 radius 24
  local back, front, base = {}, {}, {}
  for y=0,63 do for x=0,63 do
    local dx,dy = x+0.5-32, y+0.5-28; local d = math.sqrt(dx*dx+dy*dy)
    if d <= 24 then
      back[PA.key(x,y)] = (dy < -9) and "#2B3C78" or (dy < 5) and "#3A5598" or "#4D72B6"
      if d > 22.5 then front[PA.key(x,y)] = (dx+dy < -6) and "#EAF6FF" or (dx+dy > 14) and "#6F9AD0" or "#A9D0F4" end
      local a = math.deg(math.atan(dy,dx))
      if d > 18.5 and d <= 20.5 and a > -165 and a < -108 then front[PA.key(x,y)] = "#EAF6FF" end
      if d > 18.5 and d <= 20.5 and a > -102 and a < -94 then front[PA.key(x,y)] = "#EAF6FF" end
    end
    local function trap(y0,y1,w0,w1) if y>=y0 and y<y1 then local w = w0 + (w1-w0)*(y-y0)/(y1-y0); if math.abs(dx) <= w then return true, dx/w end end end
    local ok, u = trap(47,60,17,22)
    if ok then
      local c = u < -0.55 and "#A8744A" or u < 0.35 and "#8A5A34" or "#654022"
      if y == 47 then c = "#C8925E" elseif y == 48 then c = "#F4C84E" elseif y == 49 then c = "#B8862C" elseif y >= 57 then c = "#432A17" end
      base[PA.key(x,y)] = c
    end
  end end
  PA.save_pixels(OUT.."globe_back", 64, 64, back); PA.save_pixels(OUT.."globe_front", 64, 64, front); PA.save_pixels(OUT.."globe_base", 64, 64, base) end

-- 3D globe base: six light steps per material, grooves painted in
for i=0,5 do
  local t = i/5
  local function m(c) return t < 0.5 and mixc(c, "#1E1230", (0.5-t)*1.1) or mixc(c, "#FFE8C0", (t-0.5)*0.55) end
  PA.save_pixels(OUT.."wood"..i, N, N, gen(function(x,y) local h = hash(x//3,y,51); return m(y%5==4 and "#5A361C" or h<25 and "#7E5030" or "#8E5C36") end))
  PA.save_pixels(OUT.."gold"..i, N, N, gen(function(x,y) return m(y==0 and "#FFE68A" or "#E0A93A") end))
  PA.save_pixels(OUT.."bank"..i, N, N, gen(function(x,y) return t < 0.5 and mixc("#F2F8FF", "#6E86BC", (0.5-t)*0.9) or "#F2F8FF" end))
end
do local p = {}
  rect(p,0,0,7,7,"#3A2716"); rect(p,1,1,5,5,"#FFC84A"); rect(p,1,1,5,2,"#FFE58A")
  rect(p,3,1,1,5,"#5A3A22"); rect(p,1,3,5,1,"#5A3A22")
  rect(p,1,5,2,1,"#F2F8FF"); rect(p,4,5,2,1,"#F2F8FF"); rect(p,1,4,1,1,"#F2F8FF"); rect(p,5,4,1,1,"#F2F8FF"); rect(p,0,7,7,1,"#F2F8FF")
  save("win7", p, {["#FFC84A"]=true,["#FFE58A"]=true}) end

-- square globe: gold trim, night sky walls, a vanilla-style glass pane
save("trim", gen(function(x,y) return y==0 and "#FFE68A" or hash(x//2,y,61)<20 and "#F4C250" or "#E0A93A" end))
PA.save_pixels(OUT.."sky", N, N, gen(function(x,y)
  if hash(x,y,71) < 2 and y < 28 then return "#EAF3FF" end
  return y < 10 and "#1F2C60" or y < 20 and "#2A3C78" or y < 29 and "#38528F" or "#4A6CA8" end))
do local W = 40
  local spr = Sprite(N, N, ColorMode.RGB); local img = spr.cels[1].image
  local function put(x,y,r,g,b,a) img:drawPixel(x,y,app.pixelColor.rgba(r,g,b,a)) end
  for y=0,W-1 do for x=0,W-1 do
    if x==0 or y==0 or x==W-1 or y==W-1 then put(x,y,214,238,255,255)
    else put(x,y,190,225,255,14) end
  end end
  for _,s in ipairs({{4,12,9},{4,17,5},{27,35,7},{31,35,3}}) do
    for i=0,s[3]-1 do put(s[1]+i, s[2]-i, 235,248,255,210) end
  end
  spr:saveCopyAs(OUT.."pane.png"); spr:close() end
