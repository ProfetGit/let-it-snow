dofile("draw_lib.lua")
dofile("polish.lua")
-- brick chimney with a stone lip
save("brick", gen(function(x,y) if y%3==2 then return "#C9B8B0" end
  if (x + (y//3)*2) % 4 == 3 then return "#C9B8B0" end
  return hash(x//4,y//3,101)<35 and "#8E3A30" or "#A8473A" end))
save("stone", gen(function(x,y) return y==0 and "#A6A8B8" or hash(x,y,103)<25 and "#6E7085" or "#83869A" end))
save("soot", gen(function(x,y) return "#241C26" end))
-- smoke puff, eight painted frames: a small curl swells, billows and breaks into wisps
local smoke = {
 {{8,9,1.6}},
 {{8,9,2.6},{9.5,7.5,1.8}},
 {{7,9,3.2},{10,7,3.0}},
 {{6,9.5,3.4},{9.5,6.5,3.8},{11,10,2.6}},
 {{5,9.5,3.2},{9,5.5,4.0},{11.5,9.5,3.2}},
 {{4.5,10,2.7},{8.5,5,3.3},{12,9,2.6}},
 {{3.8,10,1.9},{8.5,4.2,2.3},{12.5,9.5,1.8}},
 {{3,10.5,1.0},{8.5,3.2,1.3},{13,10,1.0}},
}
for i,blobs in ipairs(smoke) do
  local p = {}
  local function inside(x,y) for _,b in ipairs(blobs) do if (x+0.5-b[1])^2+(y+0.5-b[2])^2 <= b[3]^2 then return true end end return false end
  for y=0,15 do for x=0,15 do if inside(x,y) then
    local c = "#C3C9DC"
    if not inside(x+1,y) or not inside(x,y+1) then c = "#6F779B"
    elseif not inside(x+2,y+2) then c = "#939BBA"
    elseif not inside(x-2,y-2) then c = "#EEF1FA" end
    -- the near side of each ball reads as its own lump
    for _,b in ipairs(blobs) do local d = math.sqrt((x+0.5-b[1])^2+(y+0.5-b[2])^2)
      if b[3] > 2.5 and d <= b[3] and d > b[3]-1 and x+0.5-b[1] > 0 and y+0.5-b[2] > 0 and c ~= "#6F779B" then c = "#939BBA" end end
    p[PA.key(x,y)] = c end end end
  PA.save_pixels(OUT.."smoke"..(i-1), 16, 16, p)
end
-- aurora and twinkling stars, 48 steps that wrap
local F = 48
for f=0,F-1 do
  local ph = 2*math.pi*f/F
  for side=0,1 do
    PA.save_pixels(OUT..string.format("au%d_%02d", side, f), N, N, gen(function(x,y)
      local c = y < 9 and "#18235A" or y < 17 and "#202F6C" or y < 25 and "#2C4282" or y < 32 and "#3D5A9C" or "#5679B6"
      local u = x + side*40
      local w = math.floor(11 + 3*math.sin(u/7.0 - ph) + 1.2*math.sin(u/3.5 + 2*ph) + 0.5)
      local tail = 5 + math.floor(1.5*math.sin(u/5.0 - 2*ph) + 0.5)
      if y >= w-3 and y < w+tail then c = mixc(c, "#56E8A8", y < w and 0.18 or y < w+2 and 0.62 or 0.28) end
      if hash(x,y,91+side) < 1 and y < 24 then
        local t = (hash(x,y,7) + f*100//F) % 100
        c = t < 18 and "#FFFFFF" or t < 70 and "#9FB4E8" or "#6C80BC" end
      if side == 1 then local dx,dy = x-9.5, y-9.5
        if dx*dx+dy*dy < 17 then c = "#FFF3C4"; if (dx+1.5)^2+(dy+1)^2 < 2 or (dx-2)^2+(dy-2)^2 < 1.5 then c = "#E8D9A0" end
        elseif dx*dx+dy*dy < 30 then c = "#3A4C8C" end end
      return c end))
  end
end
pane("pane_l", "right", {{3,14,8,190},{4,14,8,190},{3,19,4,110},{4,19,4,110}}, 50)
pane("pane_r", "left", {{29,45,8,150},{30,45,8,150}}, 50)
