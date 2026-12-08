-- Snow on the lettering and drifts in the banner's corners, on the same 8 px grid as the title.
dofile("/home/emppu/Projects/Minecraft Datapacks/.claude/skills/pack-icon-animation/assets/pixel_art.lua")
local OUT = "/home/emppu/Projects/Minecraft Datapacks/mods/LetItSnow/dev/icon/sprites/"
local K, WHITE, LIGHT, MID, SHADE, INK = PA.key, "#FFFFFF", "#E4F1FF", "#BBD9F8", "#7FA6DC", "#28081A"

-- title snow: sit on every top run of the glyphs, humped, with a few drips down the face
local title = Image{ fromFile = OUT .. "banner_title.png" }
local ink = app.pixelColor.rgba(0x28, 0x08, 0x1A, 255)
local function face(x, y)
  if x < 0 or x >= title.width or y < 0 or y >= title.height then return false end
  local v = title:getPixel(x, y)
  return app.pixelColor.rgbaA(v) > 0 and v ~= ink
end
local UP, px = 4, {}
local x = 0
while x < title.width do
  if face(x, 1) then
    local a = x
    while face(x + 1, 1) do x = x + 1 end
    local b = x
    local n = b - a + 1
    local right = (face(b + 2, 1) or face(b + 3, 1)) and b or b + 1
    for i = a - 1, right do
      local over = i < a or i > b
      local h = over and 0 or (i == a or i == b) and 1 or 2
      if n >= 6 and ((i - a) % 4 == 2 or (i - a) % 4 == 3) and i < b then h = 3 end
      for j = 0, h do px[K(i, UP + 1 - j)] = j == h and WHITE or (j == 0 and MID or WHITE) end
      px[K(i, UP + 2)] = over and INK or "#4A6AA8"
      if over then px[K(i, UP + 2)] = SHADE end
    end
    for _, o in ipairs({ 1, n - 2 }) do
      local i = a + o
      if n > 3 and (i % 3) ~= 1 then
        px[K(i, UP + 2)] = WHITE
        px[K(i, UP + 3)] = MID
        px[K(i, UP + 4)] = "#4A6AA8"
      end
    end
  end
  x = x + 1
end
local solid = {}
for k in pairs(px) do solid[k] = true end
for k in pairs(solid) do
  local i, j = k % 4096, k // 4096
  for _, d in ipairs({ {-1,0},{1,0},{0,-1},{-1,-1},{1,-1} }) do
    local n = K(i + d[1], j + d[2])
    if not solid[n] and j + d[2] < UP + 2 and i + d[1] >= 0 then px[n] = px[n] or INK end
  end
end
PA.save_pixels(OUT .. "banner_title_snow", title.width, title.height + UP, px)

-- corner drifts on the 192 x 64 grid
local W, H = 192, 64
local function drift(name, humps_bottom, humps_top, drips)
  local p = {}
  local function top_of(humps, x)
    local h = 0
    for _, m in ipairs(humps) do
      local cx, w, tall = m[1], m[2], m[3]
      local u = (x + 0.5 - cx) / w
      if math.abs(u) < 1 then h = math.max(h, math.floor(tall * math.sqrt(1 - u * u) + 0.5)) end
    end
    return h
  end
  for x = 0, W - 1 do
    local h = top_of(humps_bottom, x)
    for j = 1, h do
      local y, depth = H - j, h - j
      local c = depth == 0 and WHITE or depth <= 2 and LIGHT or depth <= 5 and MID or SHADE
      if depth == 3 and (x + y) % 2 == 0 then c = LIGHT end
      if depth == 6 and (x + y) % 2 == 0 then c = MID end
      p[K(x, y)] = c
    end
    if h > 0 then p[K(x, H - h - 1)] = INK end
    local t = top_of(humps_top, x)
    for y = 0, t - 1 do p[K(x, y)] = y == t - 1 and SHADE or y == t - 2 and MID or y >= 1 and LIGHT or WHITE end
    if t > 0 then
      local len = drips[x] or 0
      for j = 0, len - 1 do p[K(x, t + j)] = j == len - 1 and WHITE or MID end
      p[K(x, t + len)] = INK
    end
  end
  PA.save_pixels(OUT .. name, W, H, p)
end
drift("banner_drift",
  { {2, 22, 14}, {26, 17, 9}, {46, 19, 5}, {190, 20, 15}, {170, 20, 10}, {146, 24, 7} },
  { {0, 20, 8}, {20, 13, 4}, {34, 10, 2}, {192, 20, 8}, {172, 13, 4}, {158, 10, 2} },
  { [3] = 4, [8] = 2, [13] = 5, [19] = 2, [25] = 3, [31] = 2, [188] = 4, [183] = 2, [178] = 5, [172] = 2, [166] = 3, [160] = 2 })
