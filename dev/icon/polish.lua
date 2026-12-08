dofile("draw_lib.lua")
-- stand: dark spruce boards, gold, emblem plaque
save("board", gen(function(x,y) if y%4==3 then return "#3B2416" end
  local h = hash(x//7,y,81); return y%4==0 and "#8A5A36" or h<30 and "#6A4128" or "#744A2D" end))
save("plinth", gen(function(x,y) return y==0 and "#6E462B" or hash(x//5,y,83)<30 and "#3E2617" or "#482D1B" end))
save("gold", gen(function(x,y) return y==0 and "#FFF0A8" or y==1 and "#FFD45C" or hash(x//3,y,85)<25 and "#D9992F" or "#E8AE3C" end))
do local p = {}
  rect(p,0,0,9,7,"#B77D22"); rect(p,0,0,9,1,"#FFF0A8"); rect(p,0,1,1,6,"#FFD45C"); rect(p,1,1,7,5,"#24356E")
  for _,q in ipairs({{4,1},{4,2},{4,3},{4,4},{4,5},{2,3},{3,3},{5,3},{6,3},{2,1},{6,1},{3,2},{5,2},{3,4},{5,4},{2,5},{6,5}}) do p[PA.key(q[1],q[2])] = "#EAF6FF" end
  save("emblem", p) end
-- night inside the glass; the moon only on the left wall
local function sky(name, moon, aurora)
  PA.save_pixels(OUT..name, N, N, gen(function(x,y)
    local c = y < 9 and "#18235A" or y < 17 and "#202F6C" or y < 25 and "#2C4282" or y < 32 and "#3D5A9C" or "#5679B6"
    if aurora then local w = math.floor(11 + 3*math.sin(x/7.0) + 0.5)
      if y >= w-3 and y < w+5 then c = mixc(c, "#56E8A8", y < w and 0.18 or y < w+2 and 0.62 or 0.28) end end
    if hash(x,y,91) < 1 and y < 24 then c = "#CFE2FF" end
    if moon then local dx,dy = x-9.5, y-9.5
      if dx*dx+dy*dy < 17 then c = "#FFF3C4"; if (dx+1.5)^2+(dy+1)^2 < 2 or (dx-2)^2+(dy-2)^2 < 1.5 then c = "#E8D9A0" end
      elseif dx*dx+dy*dy < 30 then c = "#3A4C8C" end end
    return c end))
end
sky("sky_l", false, false); sky("sky_r", true, false); sky("aur_l", false, true); sky("aur_r", true, true)
-- floor 40x40 in cabin coordinates (px = x+20, pz = z+20)
local function floor(name, level)
  PA.save_pixels(OUT..name, N, N, gen(function(px,pz) if px>=40 or pz>=40 then return nil end
    local x,z = px-19.5, pz-19.5
    local c = hash(px//3,pz//3,95)<18 and "#E6F0FD" or "#F2F8FF"
    if level >= 2 then
      local function near(x0,x1,z0,z1,d) return x>x0-d and x<x1+d and z>z0-d and z<z1+d end
      if near(-7,9,-3,10,2.5) then c = "#CBDAF2" end
      if (x+10)^2+(z+10.5)^2 < 90 then c = "#D2E0F4" end
      if (x-11)^2+(z-11)^2 < 20 then c = "#D8E5F6" end
      -- lamp light spilling from door, windows and lantern
      local function glow(gx,gz,rx,rz) local d = ((x-gx)/rx)^2+((z-gz)/rz)^2
        if d < 0.35 then c = "#FFE3A0" elseif d < 1 then c = "#FCEFD2" end end
      glow(-1,13.5,5,4); glow(5.5,13.5,3.5,3); glow(-10,3,3,4.5); glow(-14.5,4,5,5)
      -- footprints to the door
      for i,s in ipairs({{-2,12},{-1,14},{-4,15},{-3,17},{-6,18}}) do
        if math.abs(x-s[1])<=0.6 and math.abs(z-s[2])<=0.6 then c = "#B4C4E4" end end
    end
    return c end))
end
floor("floor1", 1); floor("floor2", 2)
-- glass: the two front panes leave their shared edge open so nothing crosses the cabin
function pane(name, open, glints, tall)
  local spr = Sprite(N, N, ColorMode.RGB); local img = spr.cels[1].image
  local function put(x,y,a,c) c = c or {214,238,255}; img:drawPixel(x,y,app.pixelColor.rgba(c[1],c[2],c[3],a)) end
  local W = 40
  local H = tall or 40
  for y=0,H-1 do for x=0,W-1 do
    local edge = x==0 or y==0 or x==W-1 or y==H-1
    if edge then
      local a = 255
      if (open=="left" and x==0) or (open=="right" and x==W-1) then a = (y < 7 or y > H-7) and 200 or 55
        if y==0 or y==H-1 then a = 255 end end
      if open=="top" then a = (x==0 or y==0) and 255 or 150 end
      put(x,y,a)
    else put(x,y,8) end
  end end
  for _,s in ipairs(glints) do for i=0,s[3]-1 do put(s[1]+i, s[2]-i, s[4], {245,252,255}) end end
  spr:saveCopyAs(OUT..name..".png"); spr:close()
end
pane("pane_l", "right", {{3,12,8,190},{4,12,8,190},{3,17,4,110},{4,17,4,110}})
pane("pane_r", "left", {{29,36,8,150},{30,36,8,150}})
pane("pane_t", "top", {})
-- pumpkin face for the snow golem
do local p = {}
  rect(p,0,0,6,6,"#D9822B"); rect(p,0,0,6,1,"#F0A044"); rect(p,1,2,1,1,"#3A1E08"); rect(p,4,2,1,1,"#3A1E08"); rect(p,1,4,4,1,"#3A1E08"); rect(p,2,3,1,1,"#3A1E08")
  save("pumpkin", p, {["#3A1E08"]=true}) end
save("pumpkinside", gen(function(x,y) return y==0 and "#F0A044" or x%3==2 and "#B96A1E" or "#D9822B" end))
PA.save_pixels(OUT.."lamp", N, N, gen(function(x,y) if x==0 or y==0 or x==3 or y==3 then return "#FFB638" end return "#FFF4B8" end))
do local p = {}
  rect(p,0,0,5,9,"#3A2415"); rect(p,1,1,3,8,"#7A4E2C"); rect(p,1,1,3,3,"#FFD873"); rect(p,2,1,1,3,"#7A4E2C"); rect(p,3,5,1,1,"#FFD45C")
  save("door", p, {["#FFD873"]=true}) end
save("lit", (function() local p = {}
  rect(p,0,0,6,6,"#3A2415"); rect(p,1,1,4,4,"#FFC84A"); rect(p,1,1,4,2,"#FFE58A"); rect(p,1,1,2,1,"#FFF8D0"); rect(p,2,1,1,4,"#8A5A30"); rect(p,1,3,4,1,"#8A5A30")
  return p end)(), {["#FFC84A"]=true,["#FFE58A"]=true,["#FFF8D0"]=true})
do local p = {}
  local rows = { "ggggggggggggg", "gbbbbwbwbbbbg", "gbwwbbwbbwwbg", "gbbbwwwwwbbbg", "gbwwbbwbbwwbg", "GGGGGGGGGGGGG" }
  local col = { g="#FFE68A", G="#B77D22", b="#24356E", w="#F4FAFF" }
  for y,row in ipairs(rows) do for x=1,#row do p[PA.key(x-1,y-1)] = col[row:sub(x,x)] end end
  save("plaque", p) end
