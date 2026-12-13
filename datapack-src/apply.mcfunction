tag @s add hivisual
scoreboard players set @s hiticks 0
gamemode creative @s
# high contrast test backdrop: alternating one-block stripes, 4 blocks north of the player
fill -10 -60 -4 10 -53 -4 minecraft:white_concrete
fill -10 -60 -4 -10 -53 -4 minecraft:black_concrete
fill -8 -60 -4 -8 -53 -4 minecraft:black_concrete
fill -6 -60 -4 -6 -53 -4 minecraft:black_concrete
fill -4 -60 -4 -4 -53 -4 minecraft:black_concrete
fill -2 -60 -4 -2 -53 -4 minecraft:black_concrete
fill 0 -60 -4 0 -53 -4 minecraft:black_concrete
fill 2 -60 -4 2 -53 -4 minecraft:black_concrete
fill 4 -60 -4 4 -53 -4 minecraft:black_concrete
fill 6 -60 -4 6 -53 -4 minecraft:black_concrete
fill 8 -60 -4 8 -53 -4 minecraft:black_concrete
fill 10 -60 -4 10 -53 -4 minecraft:black_concrete
# wall behind the player so the third person camera pushes in close (bigger preview framing)
fill -5 -60 2 5 -53 2 minecraft:white_concrete
tp @s 0.5 -60 0.5 180 0
