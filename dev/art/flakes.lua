-- Falling snow: four flake shapes in 8 x 8 cells. '#' is the white heart, '+' the soft edge, '.' a faint haze.
-- Run from mods/LetItSnow: aseprite --batch --script dev/art/flakes.lua
local shapes = {
  { "........", "........", "........", "...##...", "...##...", "........", "........", "........" },
  { "........", "........", "...++...", "..+##+..", "..+##+..", "...++...", "........", "........" },
  { "........", "...+....", "...#....", ".+###+..", "...#....", "...+....", "........", "........" },
  { "...++...", ".+.##.+.", "..####..", "+######+", "+######+", "..####..", ".+.##.+.", "...++..." },
}
local ink = { ["#"] = app.pixelColor.rgba(255, 255, 255, 255), ["+"] = app.pixelColor.rgba(226, 238, 252, 170) }
local sprite = Sprite(40, 8, ColorMode.RGB)
local image = sprite.cels[1].image
for n, shape in ipairs(shapes) do
  for y, row in ipairs(shape) do
    for x = 1, #row do
      local c = ink[row:sub(x, x)]
      if c then image:drawPixel((n - 1) * 8 + x - 1, y - 1, c) end
    end
  end
end
-- 5th cell: a wind streak for blizzards, bright head at the top, tail fading out
for y, a in ipairs({ 150, 255, 235, 190, 145, 105, 65, 30 }) do
  for x = 3, 4 do image:drawPixel(32 + x, y - 1, app.pixelColor.rgba(244, 249, 255, a)) end
end
sprite:saveCopyAs("src/main/resources/assets/let_it_snow/textures/particle/flakes.png")
