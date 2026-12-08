dofile("/home/emppu/Projects/Minecraft Datapacks/.claude/skills/pack-icon-animation/assets/pixel_art.lua")
local OUT = "/home/emppu/Projects/Minecraft Datapacks/mods/LetItSnow/dev/icon/sprites/"
PA.title_sprite(OUT .. "banner_title", "LET IT SNOW!", {
  bands = {"#FFFFFF","#FFFFFF","#F2F9FF","#E4F1FF","#D3E8FD","#D3E8FD","#BBD9F8","#BBD9F8","#9FC4EE","#9FC4EE"},
  extrude = {"#4A6AA8","#33497F"}, outline = "#28081A" })
local white = #"SNOW ON "
PA.label_sprite(OUT .. "banner_tagline", "SNOW ON EVERYTHING.", function(i) return i <= white and "#FFFFFF" or "#FFD65A" end, "#28081A")
