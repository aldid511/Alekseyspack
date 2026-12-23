# AE2 stock room: run at the fort centre. Creative energy cell + drive + cable; terminal and creative cell given to you.
setblock ~-1 ~ ~-3 ae2:creative_energy_cell
setblock ~ ~ ~-3 ae2:drive[facing=south]
setblock ~1 ~ ~-3 ae2:cable_bus{cable:{id:"ae2:fluix_glass_cable"}}
give @s ae2:creative_storage_cell
give @s ae2:terminal
tellraw @s {"text":"AE2 stock: put the creative cell in the drive, attach the terminal to the cable. Load items in the cell via its menu.","color":"aqua"}
