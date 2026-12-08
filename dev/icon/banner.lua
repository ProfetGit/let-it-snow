dofile("/home/emppu/Projects/Minecraft Datapacks/.claude/skills/pack-icon-animation/assets/pixel_art.lua")
local OUT = "/home/emppu/Projects/Minecraft Datapacks/mods/LetItSnow/dev/icon/sprites/"
local bands = {"#FFF7BD","#FFE89A","#FFE14D","#FFE14D","#FBC53A","#FBB829","#FBB829","#F0A222","#E8891C","#E8891C"}
PA.title_sprite(OUT .. "banner_title", "LET IT SNOW!", { bands = bands, extrude = {"#B3561A", "#7A3510"} })
PA.label_sprite(OUT .. "banner_tagline", "SNOW THAT SETTLES ON EVERYTHING", function() return "#FFFFFF" end)
