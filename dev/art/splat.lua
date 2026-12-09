-- Snowball splats: 3 wide ones (12 x 12, for walls and big bodies) over 3 small ones (8 x 8).
-- 'o' is the lump standing a texel proud, '#' the flat splash, '+' the shaded drops around it. The tones are painted
-- from the pattern: the lump lit from the top left, a shadow where it meets the splash below. A lump texel is opaque
-- (alpha 255), a flat one 254: the game reads which stands proud from that.
-- Run from mods/LetItSnow: aseprite --batch --script dev/art/splat.lua
local big = {
  { "............", "..+.....+...", "......##....", "...##oo#+...", "..#ooooo##..", ".+#oooooo#..",
    "..#oooooo#+.", "..+#oooo#...", "...#+##+....", "..+..#...+..", ".....+......", "............" },
  { "....+.......", ".+......+...", ".....##.....", "...+#oo##...", "..##ooooo#..", "..#oooooo#+.",
    "+##ooooo##..", "..#oooo#+...", "...##o#.....", ".+....#...+.", "......+.....", "............" },
  { "............", "...+....+...", "..##.##.....", "..#o##oo#+..", "...ooooooo#.", "..#oooooo##.",
    ".+##oooooo#.", "...#ooooo+..", "..+##+##....", "..+...#..+..", "..........+.", "............" },
}
local small = {
  { "........", "..+..+..", "..#o#...", ".#oooo+.", ".+ooo#..", "..#o#...", ".+..+...", "........" },
  { "...+....", ".+.##...", "..#oo#..", "..oooo#.", ".##oo#..", "..+##...", ".....+..", "........" },
  { "........", ".+...+..", "..##o#..", "..#ooo..", ".+#oo#..", "...##+..", "..+.....", "........" },
}
local function rgb(h, a) return app.pixelColor.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), a or 254) end
local white, mid, flat, shade, drop = rgb("ffffff", 255), rgb("dcebee", 255), rgb("eef8f9"), rgb("bfd4d8"), rgb("c9dede")
local function is(rows, x, y, c) return rows[y] ~= nil and rows[y]:sub(x, x) == c and x >= 1 end
local function tone(rows, x, y)
  local c = rows[y]:sub(x, x)
  if c == "+" then return drop end
  if c == "#" then
    if is(rows, x, y - 1, "o") or is(rows, x - 1, y - 1, "o") then return shade end
    return flat
  end
  if c ~= "o" then return nil end
  -- the lump's lower and right rim turns away from the light
  if not is(rows, x, y + 1, "o") or not is(rows, x + 1, y, "o") and is(rows, x, y - 1, "o") then return mid end
  return white
end
local spr = Sprite(36, 20, ColorMode.RGB)
local img = spr.cels[1].image
local function put(rows, ox, oy)
  for y, row in ipairs(rows) do
    for x = 1, #row do
      local c = tone(rows, x, y)
      if c then img:drawPixel(ox + x - 1, oy + y - 1, c) end
    end
  end
end
for i, rows in ipairs(big) do put(rows, (i - 1) * 12, 0) end
for i, rows in ipairs(small) do put(rows, (i - 1) * 8, 12) end
spr:saveCopyAs("src/main/resources/assets/let_it_snow/textures/entity/splat.png")
